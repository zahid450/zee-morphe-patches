#!/usr/bin/env python3
"""Unit tests for the pinned stock-package download resolver."""
from __future__ import annotations

import unittest

from fetch_stock_android_package import find_download_link, _host_allowed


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


if __name__ == "__main__":
    unittest.main()
