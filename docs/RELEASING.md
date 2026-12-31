# Release process

This repository publishes one integrated Morphe bundle per release. The source code and release metadata must describe the same version and patch inventory.

## Before building

1. Confirm the intended target app versions and patch defaults.
2. Update the project version in `gradle.properties`.
3. Do not hand-edit `patches-list.json`; the build generates it from source. The shared validator checks version, patch shape, default flags, universal-patch defaults and app/package metadata before the bundle build proceeds. After the verified bundle artifact is uploaded, a separate main-only sync job downloads that exact artifact and commits the generated catalogue when changed. The build job has read-only repository permission; only the sync job receives contents-write permission. Pull-request builds never write back to the repository.
4. Update `CHANGELOG.md` with user-visible changes and known limitations.

## Build and verify

1. Run the **Build patches bundle** GitHub Actions workflow on the release commit.
2. Preserve the required task order:
   - `:patches:generatePatchesList` first
   - `:patches:buildAndroid` last
3. Confirm the workflow's catalogue validator, `classes.dex` gate and e171 DEX audit pass. The validator rejects universal patches enabled by default, non-boolean default flags, malformed compatibility entries and catalogue version mismatches. Morphe Manager for Android requires the `classes.dex` entry.
4. Download the exact CI artifact and record its SHA-256 digest.
5. Run `list-patches` against that artifact and compare the version, patch count, defaults and names with `patches-list.json`.
6. Run default-selection `test-patch` checks against every supported stock app version, without `--force`. Record app versions, results and any exceptions.
7. Test the integrated bundle on a clone device. Report this separately from build and patch-time verification; do not describe a successful build as runtime verification.

## Publish

1. The release workflow stores the exact verified CI bundle at `bundles/releases/patches-VERSION.mpp`.
2. Confirm that `patches-bundle.json` uses the same version and points to the intended release asset.
3. Update the README's current-release details and supported-target notes.
4. For automatic publishing, push the release commit to `main` and let **Release bundles** process the matching successful main build. For controlled manual recovery, dispatch **Release bundles** on `main` with the exact `vVERSION` tag and the successful **Build patches bundle** run ID for that same commit.
5. Before publishing, the release workflow independently retrieves the selected run and the configured build-workflow metadata. It verifies the workflow ID, workflow name/path/state, originating repository, head repository, main branch, permitted trigger event (`push` or `workflow_dispatch`), completed-success status and exact source SHA. Pull-request, fork, wrong-workflow, stale-SHA and unsuccessful runs are rejected.
6. The workflow-level token is read-only. Only the release job receives `contents: write`, alongside `actions: read` for fetching the exact build artifact. The workflow requires exactly one unexpired artifact with the expected name and rejects missing, malformed or mismatched API SHA-256 digests.
7. Confirm that the release contains the single integrated `patches-VERSION.mpp` asset and that it includes `classes.dex`.
8. Review the published release page, the synchronized `patches-list.json`, and Morphe source metadata. The release job validates the same catalogue again, regenerates and checks the Morphe manifest version/URL/description, and records the bundle SHA-256 plus catalogue SHA-256 and inventory counts in provenance. Main-branch CI also keeps the catalogue aligned with the current source tree.

## Reporting standard

Use precise labels in release notes:

- **Build verified:** CI completed and the bundle passed structural checks.
- **Patch-time verified:** Morphe accepted the bundle and applied patches to the stated stock APK versions.
- **Device runtime verified:** the patched app was installed and exercised on the stated device / Android version.

Always disclose pending tests, unsupported versions, prebuilt runtime inputs and known limitations. Never imply that every patch is enabled by default or that every target app was runtime-tested unless the evidence says so. Build runs for the same ref are serialized; catalogue synchronization runs in a separate, least-privilege job, uses a non-force push and skips stale source snapshots rather than overwriting a newer main branch.


## GitHub Actions dependency pinning

Every external GitHub Action used by CI must be referenced by its full 40-character commit SHA, not a floating branch or version tag. Keep a human-readable upstream release tag in a trailing comment. Before updating a pin, verify that the upstream release tag resolves to the selected commit and that the commit has a valid GitHub signature; then run the full build and regression workflows.

Current pins in this repository:

| Action | Upstream release | Verified commit |
|---|---|---|
| `actions/checkout` | v7.0.1 | `3d3c42e5aac5ba805825da76410c181273ba90b1` |
| `actions/setup-java` | v6.3.0 | `d1374f8ac74474200d16ef8ecee22c7ae7a51880` |
| `actions/setup-node` | v7.2.0 | `8fccf151e3ba8038c300f83b40c8fd1e94f9c5ce` |
| `actions/upload-artifact` | v7.0.2 | `cf430e030ddbb5b0abf93d22962f4752f3646cd9` |
| `actions/download-artifact` | v8.0.2 | `9000827ccba6bdab643e8b6fd33ac0654aef8333` |

A regression test scans every workflow YAML file and rejects unpinned external actions or missing version comments. `setup-java` v6.3.0 makes compiler problem annotations opt-in, so the build workflow explicitly sets `problem-matcher: true` to preserve diagnostic annotations.
