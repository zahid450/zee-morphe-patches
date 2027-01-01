#!/usr/bin/env python3
"""Unit tests for the pinned stock-package download resolver."""
from __future__ import annotations

import unittest

from fetch_stock_android_package import (
    find_download_link, _host_allowed, check_native_abi,
    parse_signer_certificate_sha256,
)


class DownloadLinkTests(unittest.TestCase):
    def test_extracts_explicit_start_download_link(self) -> None:
        page = '''
        <html><body>
          <a href="https://apk.gold/go/?file_id=123&b=token"><strong>Start Download</strong></a>
        </body></html>
        '''
        self.assertEqual(
            find_download_link(page, "https://apk.gold/download?file_id=1", ["apk.gold"]),
            "https://apk.gold/go/?file_id=123&b=token",
        )

    def test_rejects_unapproved_download_host(self) -> None:
        page = '<a href="https://evil.example/go/?file_id=123"><strong>Start Download</strong></a>'
        with self.assertRaises(RuntimeError):
            find_download_link(page, "https://apk.gold/download?file_id=1", ["apk.gold"])

    def test_allows_apkgold_cdn_subdomain(self) -> None:
        self.assertTrue(_host_allowed("https://srv006.apkgold-vn.com/file.apk", ["apkgold-vn.com"]))
        self.assertFalse(_host_allowed("http://srv006.apkgold-vn.com/file.apk", ["apkgold-vn.com"]))
        self.assertFalse(_host_allowed("https://evilapkgold-vn.com/file.apk", ["apkgold-vn.com"]))

    def test_accepts_abi_independent_apk_without_native_libraries(self) -> None:
        abis, status = check_native_abi(
            "arm64-v8a",
            [],
            ["AndroidManifest.xml", "classes.dex", "resources.arsc"],
        )
        self.assertEqual(abis, [])
        self.assertIn("ABI-independent", status)

    def test_accepts_arm64_native_libraries(self) -> None:
        abis, status = check_native_abi(
            "arm64-v8a",
            ["arm64-v8a"],
            ["lib/arm64-v8a/libexample.so"],
        )
        self.assertEqual(abis, ["arm64-v8a"])
        self.assertIn("verified", status)

    def test_rejects_native_libraries_without_arm64_abi(self) -> None:
        with self.assertRaises(RuntimeError):
            check_native_abi(
                "arm64-v8a",
                ["armeabi-v7a"],
                ["lib/armeabi-v7a/libexample.so"],
            )


    def test_parses_contiguous_sha256_signer_digest(self) -> None:
        digest = "0123456789abcdef" * 4
        output = f"Signer #1 certificate SHA-256 digest: {digest}\n"
        self.assertEqual(parse_signer_certificate_sha256(output), digest)

    def test_parses_version_prefixed_apksigner_v3_output(self) -> None:
        digest = "9c2db70513515fdbfbbc585b3edf3d7123d4dc67c94ffd306361c1d79bbf18ac"
        output = f"V3.0 Signer: certificate SHA-256 digest: {digest}\n"
        self.assertEqual(parse_signer_certificate_sha256(output), digest)

    def test_parses_colon_separated_digest_on_following_line(self) -> None:
        raw = bytes(range(32)).hex()
        colon_digest = ":".join(raw[i:i + 2] for i in range(0, len(raw), 2))
        output = f"Signer #1 certificate SHA-256 digest:\n{colon_digest}\n"
        self.assertEqual(parse_signer_certificate_sha256(output), raw)

    def test_parses_digest_with_blank_line_and_wrapped_apksigner_format(self) -> None:
        raw = "ABCDEF0123456789" * 4
        output = "Signer #1 certificate SHA-256 digest:\n\n" + raw + "\n"
        self.assertEqual(parse_signer_certificate_sha256(output), raw.lower())

    def test_rejects_missing_or_malformed_signer_digest(self) -> None:
        self.assertIsNone(parse_signer_certificate_sha256("Verified using v2 scheme (APK Signature Scheme v2): true\n"))
        self.assertIsNone(parse_signer_certificate_sha256("Signer #1 certificate SHA-256 digest:\nxyz\n"))


if __name__ == "__main__":
    unittest.main()
