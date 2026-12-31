#!/usr/bin/env python3
"""Unit tests for exact ARM64 patch-target selection."""
from __future__ import annotations

import unittest

from verify_android_arm64_app import target_matches


IDENTITY = {
    "package_name": "com.dv.adm",
    "version_name": "14.0.44",
    "version_code": "140044",
}


class TargetMatchesTests(unittest.TestCase):
    def test_exact_version_name_and_arm64_code_match(self) -> None:
        target = {
            "version": "14.0.44",
            "versionCodes": {"ARM64_V8A": 140044, "X86_64": 140045},
        }
        self.assertTrue(target_matches(target, IDENTITY))

    def test_version_name_match_with_wrong_arm64_code_is_rejected(self) -> None:
        target = {
            "version": "14.0.44",
            "versionCodes": {"ARM64_V8A": 140099},
        }
        self.assertFalse(target_matches(target, IDENTITY))

    def test_arm64_code_match_with_wrong_version_name_is_rejected(self) -> None:
        target = {
            "version": "14.0.45",
            "versionCodes": {"ARM64_V8A": 140044},
        }
        self.assertFalse(target_matches(target, IDENTITY))

    def test_x86_only_target_is_not_selected_for_arm64_campaign(self) -> None:
        target = {
            "version": "14.0.44",
            "versionCodes": {"X86_64": 140044},
        }
        self.assertFalse(target_matches(target, IDENTITY))

    def test_version_only_target_without_build_codes_matches_exact_version(self) -> None:
        self.assertTrue(target_matches({"version": "14.0.44"}, IDENTITY))
        self.assertFalse(target_matches({"version": "14.0.45"}, IDENTITY))

    def test_unversioned_target_without_codes_matches_any_version(self) -> None:
        self.assertTrue(target_matches({}, IDENTITY))


if __name__ == "__main__":
    unittest.main()
