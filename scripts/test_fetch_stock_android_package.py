#!/usr/bin/env python3
"""Unit tests for the pinned stock-package download resolver."""
from __future__ import annotations

import unittest

from fetch_stock_android_package import find_download_link, _host_allowed, check_native_abi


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


if __name__ == "__main__":
    unittest.main()
