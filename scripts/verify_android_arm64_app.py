#!/usr/bin/env python3
"""Patch-by-patch Morphe verification for one stock Android application package.

The runner verifies target identity/version, applies each eligible app-specific
patch separately, validates fingerprints and patched DEX/APK output, and can
install/launch each result in a connected Android guest. The GitHub-hosted
guest is x86_64 with arm64-v8a in its ABI list (ARM64 translation), not a
native ARM64 guest. A launch check
does not prove that the patch's intended feature works.
"""
from __future__ import annotations

import argparse
import hashlib
import io
import json
import re
import shutil
import subprocess
import sys
import tempfile
import time
import zipfile
from pathlib import Path
from typing import Any


def run_command(command: list[str], *, timeout: int = 120) -> subprocess.CompletedProcess[str]:
    return subprocess.run(
        command,
        text=True,
        stdout=subprocess.PIPE,
        stderr=subprocess.STDOUT,
        timeout=timeout,
        check=False,
    )


def is_direct_apk(package_path: Path) -> bool:
    try:
        with zipfile.ZipFile(package_path) as archive:
            return "AndroidManifest.xml" in archive.namelist()
    except zipfile.BadZipFile:
        return False


def find_base_apk(package_path: Path, extraction_dir: Path) -> Path:
    # The workflow may give downloaded files a neutral name; detect APK by content.
    if package_path.suffix.lower() == ".apk" or is_direct_apk(package_path):
        return package_path
    try:
        with zipfile.ZipFile(package_path) as archive:
            names = [name for name in archive.namelist() if name.lower().endswith(".apk")]
            if not names:
                raise RuntimeError("The supplied split package contains no APK entries.")
            preferred = [
                name for name in names
                if Path(name).name.lower() in {"base.apk", "base-master.apk"}
            ]
            chosen = preferred[0] if preferred else sorted(names)[0]
            target = extraction_dir / "base-for-metadata.apk"
            target.write_bytes(archive.read(chosen))
            return target
    except zipfile.BadZipFile as exc:
        raise RuntimeError(
            f"{package_path.name} is not a valid APK or split-APK ZIP archive."
        ) from exc


def apk_identity(aapt: Path, apk: Path) -> dict[str, str]:
    result = run_command([str(aapt), "dump", "badging", str(apk)], timeout=120)
    if result.returncode:
        raise RuntimeError(f"aapt could not read APK metadata:\n{result.stdout[-5000:]}")
    match = re.search(
        r"^package:\s+name='([^']+)'\s+versionCode='([^']+)'\s+versionName='([^']*)'",
        result.stdout,
        flags=re.MULTILINE,
    )
    if not match:
        raise RuntimeError("aapt dump badging did not return package, versionCode and versionName.")
    return {
        "package_name": match.group(1),
        "version_code": match.group(2),
        "version_name": match.group(3),
    }


def package_abi_evidence(package_path: Path) -> dict[str, Any]:
    """Report ARM64 split/native-library evidence without requiring every app to ship .so files."""
    names: list[str] = []
    try:
        if is_direct_apk(package_path):
            with zipfile.ZipFile(package_path) as archive:
                names = archive.namelist()
        else:
            with zipfile.ZipFile(package_path) as archive:
                for item in archive.namelist():
                    if item.lower().endswith(".apk"):
                        try:
                            with zipfile.ZipFile(io.BytesIO(archive.read(item))) as split:
                                names.extend(split.namelist())
                        except zipfile.BadZipFile:
                            continue
    except zipfile.BadZipFile:
        return {"arm64_native_library_found": False, "note": "Not a ZIP package."}
    arm64_libs = sorted({
        name.split("lib/arm64-v8a/", 1)[1].split("/", 1)[0]
        for name in names if "lib/arm64-v8a/" in name and name.endswith(".so")
    })
    arm64_split = any(
        "arm64_v8a" in name.lower() or "arm64-v8a" in name.lower() for name in names
    )
    return {
        "arm64_native_library_found": bool(arm64_libs),
        "arm64_native_libraries": arm64_libs,
        "arm64_split_name_found": arm64_split,
        "note": "Java/Kotlin-only apps may legitimately contain no ARM64 native libraries.",
    }


def target_matches(target: dict[str, Any], identity: dict[str, str]) -> bool:
    # A declared version name and ARM64 build code are a single compatibility
    # identity: matching only one must never admit a different build.
    target_version = target.get("version")
    version_match = (
        not target_version or str(target_version) == identity["version_name"]
    )
    codes = target.get("versionCodes") or {}
    if codes:
        # This campaign verifies the ARM64_V8A target specifically. Do not
        # silently fall back to a 32-bit or x86 build code when ARM64 is absent.
        arm64_code = codes.get("ARM64_V8A")
        code_match = (
            arm64_code is not None
            and str(arm64_code) == identity["version_code"]
        )
    else:
        code_match = True
    return version_match and code_match


def select_patches(
    catalogue: dict[str, Any],
    package_name: str,
    identity: dict[str, str],
    include_experimental: bool,
) -> tuple[list[dict[str, Any]], list[dict[str, Any]]]:
    eligible: list[dict[str, Any]] = []
    excluded: list[dict[str, Any]] = []
    for patch in catalogue.get("patches", []):
        for compatible in patch.get("compatiblePackages") or []:
            if compatible.get("packageName") != package_name:
                continue
            targets = compatible.get("targets") or []
            matching_targets = [
                target for target in targets if target_matches(target, identity)
            ]
            if not matching_targets:
                continue
            stable_targets = [
                target for target in matching_targets
                if not target.get("isExperimental", False)
            ]
            experimental_targets = [
                target for target in matching_targets
                if target.get("isExperimental", False)
            ]
            if stable_targets or (include_experimental and experimental_targets):
                eligible.append({
                    "name": patch["name"],
                    "default": bool(patch.get("default", False)),
                    "description": patch.get("description"),
                    "experimental": not bool(stable_targets),
                    "matched_targets": matching_targets,
                })
            elif experimental_targets:
                excluded.append({
                    "name": patch["name"],
                    "reason": "experimental target excluded",
                })
    return eligible, excluded


def adb_smoke(package_name: str, apk_path: Path, output_dir: Path) -> dict[str, Any]:
    adb = shutil.which("adb")
    if not adb:
        return {"installed": False, "launched": False, "error": "adb executable not found"}
    run_command([adb, "uninstall", package_name], timeout=60)
    install = run_command([adb, "install", "-r", "-g", str(apk_path)], timeout=300)
    (output_dir / "adb-install.log").write_text(install.stdout, encoding="utf-8")
    if install.returncode or "Success" not in install.stdout:
        return {
            "installed": False,
            "launched": False,
            "error": install.stdout[-4000:],
        }
    # Isolate this launch from earlier patch attempts so stale crashes do not contaminate the result.
    run_command([adb, "logcat", "-c"], timeout=30)
    launch = run_command([adb, "shell", "monkey", "-p", package_name, "1"], timeout=90)
    (output_dir / "adb-launch.log").write_text(launch.stdout, encoding="utf-8")
    time.sleep(12)
    pid = run_command([adb, "shell", "pidof", package_name], timeout=30)
    logs = run_command([adb, "logcat", "-d", "-v", "threadtime"], timeout=60).stdout
    (output_dir / "app-logcat.txt").write_text(logs[-1_000_000:], encoding="utf-8")
    fatal = "FATAL EXCEPTION" in logs and package_name in logs
    launched = launch.returncode == 0 and bool(pid.stdout.strip()) and not fatal
    run_command([adb, "shell", "am", "force-stop", package_name], timeout=30)
    run_command([adb, "uninstall", package_name], timeout=60)
    return {
        "installed": True,
        "launched": launched,
        "pid": pid.stdout.strip(),
        "fatal_exception_detected": fatal,
        "launch_output": launch.stdout[-2000:],
        "error": None if launched else (
            "No running process after launch or an app-associated fatal exception was found."
        ),
    }


def patch_one(
    args: argparse.Namespace,
    patch: dict[str, Any],
    stock_apk: Path,
    index: int,
    smoke_test: bool,
) -> dict[str, Any]:
    safe_name = re.sub(r"[^A-Za-z0-9._-]+", "_", patch["name"]).strip("._")
    safe_name = safe_name or f"patch-{index}"
    output_dir = args.results_dir / f"{index:03d}-{safe_name}"
    output_dir.mkdir(parents=True, exist_ok=True)
    output_apk = output_dir / "patched.apk"
    result_json = output_dir / "morphe-result.json"
    command = [
        "java", "-jar", str(args.morphe_jar), "patch",
        "--patches", str(args.mpp),
        "--exclusive", "--enable", patch["name"],
        "--validate", "--verify-with-sdk", str(args.android_sdk),
        "--disable-purge",
        "--out", str(output_apk),
        "--result-file", str(result_json),
        str(stock_apk),
    ]
    try:
        result = run_command(command, timeout=2400)
        (output_dir / "morphe-patch.log").write_text(result.stdout, encoding="utf-8")
        patch_ok = (
            result.returncode == 0
            and output_apk.is_file()
            and output_apk.stat().st_size > 0
        )
        record: dict[str, Any] = {
            "name": patch["name"],
            "default": patch["default"],
            "experimental": patch["experimental"],
            "patch_command_exit_code": result.returncode,
            "patched_apk_created": output_apk.is_file(),
            "patched_apk_bytes": output_apk.stat().st_size if output_apk.is_file() else 0,
            "patch_time_and_dex_verification": "PASS" if patch_ok else "FAIL",
            "install_launch_smoke": "NOT_RUN",
            "output_directory": str(output_dir),
            "error": None if patch_ok else result.stdout[-5000:],
        }
        if patch_ok and smoke_test:
            smoke = adb_smoke(args.package_name, output_apk, output_dir)
            record["install_launch_details"] = smoke
            record["install_launch_smoke"] = (
                "PASS" if smoke["installed"] and smoke["launched"] else "FAIL"
            )
        return record
    except subprocess.TimeoutExpired as exc:
        text = exc.stdout or ""
        if isinstance(text, bytes):
            text = text.decode("utf-8", "replace")
        (output_dir / "morphe-patch.log").write_text(
            text + "\nTIMEOUT: Morphe patch command exceeded 40 minutes.\n",
            encoding="utf-8",
        )
        return {
            "name": patch["name"],
            "default": patch["default"],
            "patch_time_and_dex_verification": "FAIL",
            "install_launch_smoke": "NOT_RUN",
            "error": "Morphe patch command timed out after 40 minutes.",
        }


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--catalogue", type=Path, required=True)
    parser.add_argument("--package-name", required=True)
    parser.add_argument("--apk", type=Path, required=True)
    parser.add_argument("--mpp", type=Path, required=True)
    parser.add_argument("--morphe-jar", type=Path, required=True)
    parser.add_argument("--android-sdk", type=Path, required=True)
    parser.add_argument("--aapt", type=Path, required=True)
    parser.add_argument("--results-dir", type=Path, required=True)
    parser.add_argument("--include-experimental", action="store_true")
    parser.add_argument("--smoke-test", action="store_true")
    args = parser.parse_args()

    for path in (
        args.catalogue, args.apk, args.mpp, args.morphe_jar,
        args.android_sdk, args.aapt,
    ):
        if not path.exists():
            parser.error(f"required path does not exist: {path}")
    args.results_dir.mkdir(parents=True, exist_ok=True)
    catalogue = json.loads(args.catalogue.read_text(encoding="utf-8"))

    with tempfile.TemporaryDirectory(prefix="arm64-apk-meta-") as temp:
        metadata_apk = find_base_apk(args.apk, Path(temp))
        identity = apk_identity(args.aapt, metadata_apk)
        abi_evidence = package_abi_evidence(args.apk)

    if identity["package_name"] != args.package_name:
        raise SystemExit(
            f"Package mismatch: requested {args.package_name}, stock APK is "
            f"{identity['package_name']}."
        )

    emulator_abi = run_command(["adb", "shell", "getprop", "ro.product.cpu.abi"], timeout=30)
    emulator_abilist = run_command(
        ["adb", "shell", "getprop", "ro.product.cpu.abilist"], timeout=30
    )
    emulator_sdk = run_command(["adb", "shell", "getprop", "ro.build.version.sdk"], timeout=30)
    actual_abi = emulator_abi.stdout.strip()
    actual_abilist = emulator_abilist.stdout.strip()
    actual_sdk = emulator_sdk.stdout.strip()
    # Accept a native arm64-v8a guest, or the x86_64 Google APIs guest whose
    # ABI list includes arm64-v8a via ARM64 translation (the only guest the
    # emulator will boot on an x86_64 GitHub-hosted runner). Anything else
    # cannot install/launch ARM64 native code and is refused.
    native_arm64 = actual_abi == "arm64-v8a"
    arm64_translation = (
        actual_abi == "x86_64" and "arm64-v8a" in actual_abilist.split(",")
    )
    if not (native_arm64 or arm64_translation) or actual_sdk != "36":
        raise SystemExit(
            "Refusing runtime verification on unexpected guest: "
            f"ABI={actual_abi}, ABI list={actual_abilist}, API={actual_sdk}. "
            "Expected API 36 with either a native arm64-v8a guest or an x86_64 "
            "guest with arm64-v8a in its ABI list (ARM64 translation)."
        )
    guest_mode = "native-arm64" if native_arm64 else "arm64-translation"

    patches, excluded = select_patches(
        catalogue, args.package_name, identity, args.include_experimental
    )
    if not patches:
        raise SystemExit(
            "No patch definitions in the current catalogue explicitly match this package "
            f"and APK version {identity['version_name']} (code {identity['version_code']}). "
            "The runner will not use --force or guess compatibility."
        )

    (args.results_dir / "input-identity.json").write_text(
        json.dumps({
            "package": identity,
            "stock_file": str(args.apk),
            "stock_sha256": hashlib.sha256(args.apk.read_bytes()).hexdigest(),
            "catalogue_version": catalogue.get("version"),
            "guest": {"abi": actual_abi, "abilist": actual_abilist, "api": actual_sdk, "mode": guest_mode},
            "stock_abi_evidence": abi_evidence,
            "include_experimental": args.include_experimental,
        }, indent=2),
        encoding="utf-8",
    )

    records = []
    for index, patch in enumerate(patches, start=1):
        print(f"[{index}/{len(patches)}] Testing: {patch['name']}", flush=True)
        records.append(patch_one(args, patch, args.apk, index, args.smoke_test))

    # Test the target app's catalogue defaults as a separate integration pass.
    defaults_dir = args.results_dir / "combined-defaults"
    defaults_dir.mkdir(parents=True, exist_ok=True)
    defaults_apk = defaults_dir / "patched-defaults.apk"
    defaults_json = defaults_dir / "morphe-default-result.json"
    default_command = [
        "java", "-jar", str(args.morphe_jar), "patch",
        "--patches", str(args.mpp),
        "--validate", "--verify-with-sdk", str(args.android_sdk),
        "--disable-purge",
        "--out", str(defaults_apk),
        "--result-file", str(defaults_json),
        str(args.apk),
    ]
    try:
        result = run_command(default_command, timeout=2400)
        (defaults_dir / "morphe-defaults.log").write_text(result.stdout, encoding="utf-8")
        default_ok = (
            result.returncode == 0
            and defaults_apk.is_file()
            and defaults_apk.stat().st_size > 0
        )
        default_record: dict[str, Any] = {
            "patch_time_and_dex_verification": "PASS" if default_ok else "FAIL",
            "output_apk_created": defaults_apk.is_file(),
            "error": None if default_ok else result.stdout[-5000:],
        }
        if default_ok and args.smoke_test:
            smoke = adb_smoke(args.package_name, defaults_apk, defaults_dir)
            default_record["install_launch_details"] = smoke
            default_record["install_launch_smoke"] = (
                "PASS" if smoke["installed"] and smoke["launched"] else "FAIL"
            )
        else:
            default_record["install_launch_smoke"] = "NOT_RUN"
    except subprocess.TimeoutExpired:
        default_record = {
            "patch_time_and_dex_verification": "FAIL",
            "install_launch_smoke": "NOT_RUN",
            "error": "Combined-default Morphe run timed out after 40 minutes.",
        }

    summary = {
        "package": identity,
        "guest": {"abi": actual_abi, "abilist": actual_abilist, "api": actual_sdk, "mode": guest_mode},
        "catalogue_version": catalogue.get("version"),
        "patches_selected": len(patches),
        "patches_excluded": excluded,
        "individual_patch_results": records,
        "combined_default_result": default_record,
        "scope_note": (
            "PASS means patch application, fingerprint uniqueness validation, DEX/APK SDK "
            "verification, and optionally install/launch smoke passed. It does not prove the "
            "intended feature behavior; each patch needs its app-specific acceptance checklist."
        ),
    }
    (args.results_dir / "summary.json").write_text(json.dumps(summary, indent=2), encoding="utf-8")

    lines = [
        f"# Android ARM64 verification — {identity['package_name']}",
        "",
        f"- Stock version: {identity['version_name']} (code {identity['version_code']})",
        f"- Guest: Android API {actual_sdk}, ABI {actual_abi} ({guest_mode})",
        f"- Catalogue: {catalogue.get('version')}",
        f"- Individually selected patches: {len(patches)}",
        "",
        "| Patch | Default | Patch/DEX check | Install/launch smoke |",
        "|---|---:|---|---|",
    ]
    for row in records:
        lines.append(
            f"| {row['name']} | {'ON' if row.get('default') else 'OFF'} | "
            f"{row['patch_time_and_dex_verification']} | {row['install_launch_smoke']} |"
        )
    lines.extend([
        "",
        f"- Combined default-set patch/DEX check: {default_record['patch_time_and_dex_verification']}",
        f"- Combined default-set install/launch: {default_record.get('install_launch_smoke', 'NOT_RUN')}",
        "",
        "This is not a feature-level pass. Validate the app-specific behavior separately.",
    ])
    (args.results_dir / "summary.md").write_text("\n".join(lines) + "\n", encoding="utf-8")

    all_individual_ok = all(
        row["patch_time_and_dex_verification"] == "PASS"
        and row["install_launch_smoke"] in {"PASS", "NOT_RUN"}
        for row in records
    )
    defaults_ok = (
        default_record["patch_time_and_dex_verification"] == "PASS"
        and default_record.get("install_launch_smoke") in {"PASS", "NOT_RUN"}
    )
    print((args.results_dir / "summary.md").read_text(encoding="utf-8"))
    return 0 if all_individual_ok and defaults_ok else 1


if __name__ == "__main__":
    sys.exit(main())
