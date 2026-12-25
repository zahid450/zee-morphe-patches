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
4. The exact CI artifact (`patches-VERSION.mpp`, `patches-VERSION.provenance.json`, `patches-list.json`) is handed to the release workflow automatically by CI run id; download it only for local testing and record its SHA-256 digest.
5. Run `list-patches` against that artifact and compare the version, patch count, defaults and names with `patches-list.json`.
6. Run default-selection `test-patch` checks against every supported stock app version, without `--force`. Record app versions, results and any exceptions.
7. Test the integrated bundle on a clone device. Report this separately from build and patch-time verification; do not describe a successful build as runtime verification.

## Publish

1. Create the `vVERSION` tag on the exact commit the successful **Build patches bundle** CI run built. The build workflow generates `patches-VERSION.provenance.json` (version, bundle SHA-256, head commit, CI run id, repository, patch counts), signs a GitHub artifact attestation for the bundle (`actions/attest-build-provenance`), and uploads bundle + provenance as the `zee-morphe-patches-mpp` CI artifact. No manual copying into `bundles/` is required or used.
2. Confirm that `patches-bundle.json` uses the same version and points to the intended release asset.
3. Update the README's current-release details and supported-target notes.
4. Run the **Release bundles** workflow with the `vVERSION` tag and the exact CI run id. The workflow fails closed unless all of these verify: tag exists and points to the CI run head commit; the run belongs to this repository, is the build workflow, completed with success; exactly one unexpired `zee-morphe-patches-mpp` artifact exists on that run; the downloaded provenance matches version/bundle/run/head/repository and the recomputed bundle SHA-256; the bundle contains `classes.dex`; and the signed GitHub attestation verifies for the exact bundle file.
5. Confirm that the release contains `patches-VERSION.mpp`, its `.sha256`, the provenance JSON and the attestation bundle, and that the bundle includes `classes.dex`.
6. Review the published release page and Morphe source metadata.

## Reporting standard

Use precise labels in release notes:

- **Build verified:** CI completed and the bundle passed structural checks.
- **Patch-time verified:** Morphe accepted the bundle and applied patches to the stated stock APK versions.
- **Device runtime verified:** the patched app was installed and exercised on the stated device / Android version.

Always disclose pending tests, unsupported versions, prebuilt runtime inputs and known limitations. Never imply that every patch is enabled by default or that every target app was runtime-tested unless the evidence says so.
