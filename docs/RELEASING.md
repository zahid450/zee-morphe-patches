# Release process

This repository publishes one integrated Morphe bundle per release. The source code and release metadata must describe the same version and patch inventory.

## Before building

1. Confirm the intended target app versions and patch defaults.
2. Update the project version in `gradle.properties`.
3. Regenerate `patches-list.json` and `patches-bundle.json` for the intended release.
4. Update `CHANGELOG.md` with user-visible changes and known limitations.

## Build and verify

1. Run the **Build patches bundle** GitHub Actions workflow on the release commit.
2. Preserve the required task order:
   - `:patches:generatePatchesList` first
   - `:patches:buildAndroid` last
3. Confirm the workflow's `classes.dex` gate passes. Morphe Manager for Android requires this entry.
4. Download the exact CI artifact (`patches-VERSION.mpp`, `patches-VERSION.provenance.json`, `patches-list.json`). The build workflow generates the provenance file binding the bundle SHA-256 to the exact CI run id and head commit; record its SHA-256 digest.
5. Run `list-patches` against that artifact and compare the version, patch count, defaults and names with `patches-list.json`.
6. Run default-selection `test-patch` checks against every supported stock app version, without `--force`. Record app versions, results and any exceptions.
7. Test the integrated bundle on a clone device. Report this separately from build and patch-time verification; do not describe a successful build as runtime verification.

## Publish

1. Copy the exact verified CI bundle to `bundles/patches-VERSION.mpp` and its generated provenance to `bundles/patches-VERSION.provenance.json`. The release workflow fails closed if the provenance is missing or its SHA-256/version/CI run/head commit do not match, and attaches the provenance file to the release.
2. Confirm that `patches-bundle.json` uses the same version and points to the intended release asset.
3. Update the README's current-release details and supported-target notes.
4. Run the **Release bundles** workflow with the matching `vVERSION` tag.
5. Confirm that the release contains the single integrated `patches-VERSION.mpp` asset and that it includes `classes.dex`.
6. Review the published release page and Morphe source metadata.

## Reporting standard

Use precise labels in release notes:

- **Build verified:** CI completed and the bundle passed structural checks.
- **Patch-time verified:** Morphe accepted the bundle and applied patches to the stated stock APK versions.
- **Device runtime verified:** the patched app was installed and exercised on the stated device / Android version.

Always disclose pending tests, unsupported versions, prebuilt runtime inputs and known limitations. Never imply that every patch is enabled by default or that every target app was runtime-tested unless the evidence says so.
