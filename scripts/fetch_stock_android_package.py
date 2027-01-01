#!/usr/bin/env python3
"""Fetch and validate a pinned stock Android package from the repository source registry.

The script resolves the registry's stable source page, follows its download link,
calculates the downloaded file SHA-256, checks the published digest when present,
and verifies package/version/native ABI/signing-certificate identity before use.
"""
from __future__ import annotations

import argparse
import hashlib
import html
from html.parser import HTMLParser
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile
import urllib.parse
import urllib.request
import urllib.error
import zipfile
from typing import Any


USER_AGENT = "Mozilla/5.0 (compatible; ZeeMorpheStockVerifier/1.0)"
MAX_DOWNLOAD_BYTES = 512 * 1024 * 1024
MAX_HTML_BYTES = 5 * 1024 * 1024


class AnchorParser(HTMLParser):
    def __init__(self) -> None:
        super().__init__(convert_charrefs=True)
        self._href: str | None = None
        self._parts: list[str] = []
        self.anchors: list[tuple[str, str]] = []

    def handle_starttag(self, tag: str, attrs: list[tuple[str, str | None]]) -> None:
        if tag.lower() == "a":
            self._href = dict(attrs).get("href")
            self._parts = []

    def handle_data(self, data: str) -> None:
        if self._href is not None:
            self._parts.append(data)

    def handle_endtag(self, tag: str) -> None:
        if tag.lower() == "a" and self._href is not None:
            self.anchors.append((self._href, " ".join(" ".join(self._parts).split())))
            self._href = None
            self._parts = []


def _host_allowed(url: str, allowed_hosts: list[str]) -> bool:
    parsed = urllib.parse.urlparse(url)
    if parsed.scheme != "https" or not parsed.hostname:
        return False
    host = parsed.hostname.lower()
    return any(host == item.lower() or host.endswith("." + item.lower()) for item in allowed_hosts)


def find_download_link(page_html: str, page_url: str, allowed_hosts: list[str]) -> str:
    parser = AnchorParser()
    parser.feed(page_html)
    candidates: list[str] = []
    for href, label in parser.anchors:
        absolute = urllib.parse.urljoin(page_url, html.unescape(href))
        parsed = urllib.parse.urlparse(absolute)
        is_download_action = (
            "start download" in label.lower()
            or (parsed.path.rstrip("/").endswith("/go") and "file_id" in parsed.query)
        )
        if is_download_action and _host_allowed(absolute, allowed_hosts):
            candidates.append(absolute)
    if not candidates:
        raise RuntimeError("Source page did not expose an approved Start Download link.")
    return candidates[0]


def check_native_abi(
    required_abi: str | None,
    aapt_abis: list[str],
    archive_names: list[str],
) -> tuple[list[str], str]:
    """Require the target ABI only when this package actually contains native code.

    Java/Kotlin-only APKs have no ABI-specific shared libraries and are
    installable across Android ABIs. For split bundles, inspect every nested
    APK rather than only the base APK.
    """
    library_paths = [
        name for name in archive_names
        if name.startswith("lib/") and name.endswith(".so")
    ]
    path_abis = {
        parts[1]
        for name in library_paths
        if len(parts := name.split("/")) >= 3 and parts[0] == "lib"
    }
    observed_abis = sorted(set(aapt_abis) | path_abis)
    has_native_code = bool(library_paths or aapt_abis)
    if not has_native_code:
        return observed_abis, "ABI-independent: no native shared libraries found"
    if required_abi and required_abi not in observed_abis:
        raise RuntimeError(
            f"Native code is present but required ABI {required_abi} is absent. "
            f"Detected ABIs: {observed_abis or 'none'}."
        )
    return observed_abis, f"Native ABI verified: {', '.join(observed_abis)}"


def stream_download(url: str, destination: Path, allowed_hosts: list[str]) -> tuple[str, int]:
    current = url
    for _ in range(5):
        if not _host_allowed(current, allowed_hosts):
            raise RuntimeError(f"Download URL host is not approved by the source registry: {urllib.parse.urlparse(current).hostname}")
        request = urllib.request.Request(current, headers={"User-Agent": USER_AGENT})
        with urllib.request.urlopen(request, timeout=60) as response:
            final_url = response.geturl()
            if not _host_allowed(final_url, allowed_hosts):
                raise RuntimeError(f"Redirected to an unapproved download host: {urllib.parse.urlparse(final_url).hostname}")
            first = response.read(8)
            if first.startswith(b"PK\x03\x04"):
                digest = hashlib.sha256()
                total = 0
                with destination.open("wb") as output:
                    output.write(first)
                    digest.update(first)
                    total += len(first)
                    while True:
                        chunk = response.read(1024 * 1024)
                        if not chunk:
                            break
                        total += len(chunk)
                        if total > MAX_DOWNLOAD_BYTES:
                            raise RuntimeError("Downloaded package exceeds the 512 MiB safety limit.")
                        digest.update(chunk)
                        output.write(chunk)
                return final_url, total

            content_type = response.headers.get("Content-Type", "").lower()
            if "text/html" not in content_type and not first.lstrip().startswith((b"<!doctype", b"<html", b"<?xml")):
                raise RuntimeError(f"Unexpected download response content type: {content_type or 'unknown'}")
            page = first + response.read(MAX_HTML_BYTES - len(first))
            next_url = find_download_link(page.decode("utf-8", "replace"), final_url, allowed_hosts)
            if next_url == current:
                raise RuntimeError("Source download link loop detected.")
            current = next_url
    raise RuntimeError("Too many landing pages while resolving the package download.")


def run(command: list[str]) -> subprocess.CompletedProcess[str]:
    return subprocess.run(command, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, check=False)



def parse_signer_certificate_sha256(output: str) -> str | None:
    """Extract signer SHA-256 from legacy and version-prefixed apksigner output."""
    label = re.compile(
        r"(?:V\d+(?:\.\d+)?\s+)?Signer(?:\s+#\d+)?\s*:?\s+"
        r"certificate\s+SHA-256\s+digest\s*:\s*(.*)$",
        flags=re.IGNORECASE,
    )
    lines = output.splitlines()
    for index, line in enumerate(lines):
        match = label.search(line)
        if not match:
            continue

        value = match.group(1).strip()
        if not value:
            # Some Build Tools versions print the digest on the following line.
            for following in lines[index + 1:]:
                if following.strip():
                    value = following.strip()
                    break

        digest = re.sub(r"[:\s]", "", value)
        if re.fullmatch(r"[0-9a-fA-F]{64}", digest):
            return digest.lower()
    return None


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--registry", type=Path, required=True)
    parser.add_argument("--package-name", required=True)
    parser.add_argument("--output-dir", type=Path, required=True)
    parser.add_argument("--aapt", type=Path, required=True)
    parser.add_argument("--apksigner", type=Path, required=True)
    parser.add_argument("--source-url", default="", help="Optional HTTPS mirror/source-page override.")
    parser.add_argument("--sha256", default="", help="Optional whole-file SHA-256 override.")
    args = parser.parse_args()

    registry = json.loads(args.registry.read_text(encoding="utf-8"))
    entry = (registry.get("apps") or {}).get(args.package_name)
    if not entry:
        raise SystemExit(
            f"No verified source is registered for {args.package_name}. "
            "Add a source entry after independently checking the exact version and signer."
        )

    source_url = args.source_url.strip() or entry["sourcePageUrl"]
    expected_sha = (args.sha256.strip() or entry.get("expectedFileSha256") or "").lower()
    if expected_sha and not re.fullmatch(r"[0-9a-f]{64}", expected_sha):
        parser.error("--sha256 must be 64 hexadecimal characters.")
    allowed_hosts = entry.get("allowedHosts") or []
    if not _host_allowed(source_url, allowed_hosts):
        parser.error("The stock source URL must use HTTPS and an allowlisted host from the registry.")

    args.output_dir.mkdir(parents=True, exist_ok=True)
    extension = str(entry.get("fileFormat") or "apk").lower()
    if extension not in {"apk", "apks", "apkm", "xapk"}:
        raise SystemExit(f"Unsupported registered package format: {extension}")
    package_path = args.output_dir / f"stock-app.{extension}"

    final_url, size = stream_download(source_url, package_path, allowed_hosts)
    actual_sha = hashlib.sha256(package_path.read_bytes()).hexdigest()
    if expected_sha and actual_sha != expected_sha:
        raise SystemExit(
            f"Stock package SHA-256 mismatch: expected {expected_sha}, got {actual_sha}."
        )

    with zipfile.ZipFile(package_path) as archive:
        bad_member = archive.testzip()
        if bad_member:
            raise SystemExit(f"Downloaded APK archive is corrupt at entry: {bad_member}")
        names = archive.namelist()
        base_candidates = [
            name for name in names
            if name.lower().endswith(".apk")
        ]
        if "AndroidManifest.xml" in names:
            base_apk = package_path
        elif base_candidates:
            preferred = [name for name in base_candidates if Path(name).name.lower() == "base.apk"]
            base_apk = args.output_dir / "stock-base.apk"
            base_apk.write_bytes(archive.read(preferred[0] if preferred else sorted(base_candidates)[0]))
        else:
            raise SystemExit("Downloaded ZIP has no Android APK payload.")

    identity_result = run([str(args.aapt), "dump", "badging", str(base_apk)])
    if identity_result.returncode:
        raise SystemExit(f"aapt could not read stock APK metadata:\n{identity_result.stdout[-4000:]}")
    match = re.search(
        r"^package:\s+name='([^']+)'\s+versionCode='([^']+)'\s+versionName='([^']*)'",
        identity_result.stdout,
        re.MULTILINE,
    )
    if not match:
        raise SystemExit("Could not read stock package name/version from aapt output.")
    package_name, version_code, version_name = match.groups()
    if package_name != args.package_name:
        raise SystemExit(f"Package mismatch: expected {args.package_name}, got {package_name}.")
    if str(version_code) != str(entry["versionCode"]) or version_name != entry["versionName"]:
        raise SystemExit(
            f"Version mismatch: expected {entry['versionName']} ({entry['versionCode']}), "
            f"got {version_name} ({version_code})."
        )

    native_match = re.search(r"^native-code:\s*(.*)$", identity_result.stdout, re.MULTILINE)
    aapt_abis = re.findall(r"'([^']+)'", native_match.group(1)) if native_match else []
    if base_apk == package_path:
        with zipfile.ZipFile(package_path) as archive:
            all_apk_names = archive.namelist()
    else:
        with zipfile.ZipFile(package_path) as archive:
            all_apk_names = []
            for member in archive.namelist():
                if member.lower().endswith(".apk"):
                    try:
                        with zipfile.ZipFile(__import__("io").BytesIO(archive.read(member))) as nested:
                            all_apk_names.extend(nested.namelist())
                    except zipfile.BadZipFile:
                        continue
    required_abi = entry.get("expectedNativeAbiIfNativeCode")
    native_abis, native_abi_status = check_native_abi(required_abi, aapt_abis, all_apk_names)

    signer_result = run([str(args.apksigner), "verify", "--print-certs", str(base_apk)])
    if signer_result.returncode:
        raise SystemExit(f"APK signature verification failed:\n{signer_result.stdout[-4000:]}")
    signer_sha = parse_signer_certificate_sha256(signer_result.stdout)
    if not signer_sha:
        raise SystemExit(
            "apksigner verified the APK but no parseable signer certificate SHA-256 "
            "was found. Raw apksigner output:\\n" + signer_result.stdout[-4000:]
        )
    expected_signer = str(entry["expectedSignerCertificateSha256"]).lower()
    if signer_sha != expected_signer:
        raise SystemExit(
            f"Signer certificate mismatch: expected {expected_signer}, got {signer_sha}."
        )

    record: dict[str, Any] = {
        "packageName": package_name,
        "versionName": version_name,
        "versionCode": str(version_code),
        "fileFormat": extension,
        "fileBytes": size,
        "fileSha256": actual_sha,
        "publishedSha256Matched": bool(expected_sha),
        "signerCertificateSha256": signer_sha,
        "nativeAbis": native_abis,
        "expectedNativeAbiIfNativeCode": required_abi,
        "nativeAbiStatus": native_abi_status,
        "sourceName": entry.get("sourceName"),
        "sourcePageUrl": source_url,
        "sourceEvidenceUrl": entry.get("sourceEvidenceUrl"),
        "secondaryEvidenceUrl": entry.get("secondaryEvidenceUrl"),
        "resolvedDownloadHost": urllib.parse.urlparse(final_url).hostname,
        "trustNote": "Identity and signature are validated locally. The source listing's hash is checked when one is pinned; a hash alone is not proof of a trusted publisher.",
    }
    record_path = args.output_dir / "stock-package.json"
    record_path.write_text(json.dumps(record, indent=2), encoding="utf-8")
    github_env = os.environ.get("GITHUB_ENV")
    if github_env:
        with open(github_env, "a", encoding="utf-8") as stream:
            stream.write(f"STOCK_APK={package_path.resolve()}\n")
            stream.write(f"STOCK_APK_SHA256={actual_sha}\n")
    print(json.dumps(record, indent=2))
    return 0


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except (OSError, RuntimeError, urllib.error.URLError, zipfile.BadZipFile) as error:
        print(f"stock-package fetch/verification failed: {error}", file=sys.stderr)
        raise SystemExit(1)
