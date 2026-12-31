import unittest

from scripts.validate_patch_catalogue import update_manifest, validate_catalogue


def patch(name, default=False, compatible=None):
    return {"name": name, "default": default, "compatiblePackages": compatible}


class CatalogueValidationTests(unittest.TestCase):
    def test_counts_supported_and_universal_patches(self):
        data = {
            "version": "3.0.0",
            "patches": [
                patch("Universal option", False, None),
                patch("App A option", True, [{"name": "App A", "packageName": "app.a"}]),
                patch("App A second option", False, [{"name": "App A", "packageName": "app.a"}]),
                patch("App B option", True, [{"name": "App B", "packageName": "app.b"}]),
            ],
        }
        self.assertEqual(
            validate_catalogue(data, "3.0.0"),
            {
                "version": "3.0.0",
                "patch_count": 4,
                "default_on_count": 2,
                "default_off_count": 2,
                "universal_count": 1,
                "app_label_count": 2,
                "package_id_count": 2,
            },
        )

    def test_universal_patch_must_default_off(self):
        with self.assertRaisesRegex(ValueError, "universal.*default OFF"):
            validate_catalogue({"version": "1.0.0", "patches": [patch("Unsafe universal", True)]})

    def test_default_must_be_boolean(self):
        with self.assertRaisesRegex(ValueError, "default must be a boolean"):
            validate_catalogue({"version": "1.0.0", "patches": [patch("Bad default", "true", [])]})

    def test_empty_compatibility_array_is_universal(self):
        with self.assertRaisesRegex(ValueError, "universal.*default OFF"):
            validate_catalogue({"version": "1.0.0", "patches": [patch("Empty compatibility", True, [])]})

    def test_expected_version_must_match(self):
        with self.assertRaisesRegex(ValueError, "does not match expected"):
            validate_catalogue({"version": "1.0.0", "patches": [patch("Patch")]}, "2.0.0")

    def test_package_entries_need_package_id(self):
        with self.assertRaisesRegex(ValueError, "packageName"):
            validate_catalogue({
                "version": "1.0.0",
                "patches": [patch("Bad app metadata", False, [{"name": "App"}])],
            })

    def test_manifest_metadata_is_regenerated_consistently(self):
        stats = {
            "patch_count": 4,
            "default_on_count": 2,
            "default_off_count": 2,
            "universal_count": 1,
            "app_label_count": 2,
            "package_id_count": 2,
        }
        manifest = {
            "created_at": "2026-12-30T20:51:17Z",
            "signature_download_url": "",
            "version": "2.2.0",
            "download_url": "https://old.invalid/bundle.mpp",
            "description": "old description",
        }
        updated = update_manifest(manifest, "3.0.0", "owner/repo", stats)
        self.assertEqual(updated["version"], "3.0.0")
        self.assertEqual(
            updated["download_url"],
            "https://github.com/owner/repo/releases/download/v3.0.0/patches-3.0.0.mpp",
        )
        self.assertIn("4 patches", updated["description"])
        self.assertIn("1 universal patches (all OFF)", updated["description"])
        self.assertEqual(updated["created_at"], manifest["created_at"])
        self.assertEqual(updated["signature_download_url"], "")

    def test_manifest_requires_created_at(self):
        with self.assertRaisesRegex(ValueError, "created_at"):
            update_manifest({"signature_download_url": ""}, "1.0.0", "owner/repo", {
                "patch_count": 1, "default_on_count": 0, "default_off_count": 1,
                "universal_count": 1, "app_label_count": 0, "package_id_count": 0,
            })


if __name__ == "__main__":
    unittest.main()
