# Repository quality review — 25 December 2026

This note records the documentation and presentation review carried out on the userscript review branch. It separates completed documentation changes from work that still needs source review or real-device testing.

## Issues corrected in this branch

| Area | Previous problem | Change made |
|---|---|---|
| Repository landing page | The README mixed the integrated source and seven standalone bundles as if they were the same distribution. | Rewrote the overview and app table: one integrated source is primary; per-app files are fallback downloads. |
| Release versioning | The published integrated 1.1.0 bundle and the Gradle source configured for 1.2.0 were not clearly distinguished. | Added a prominent version distinction and explained that a source build is not automatically a published release. |
| Verification claims | Build, patch-time checks and device runtime testing were conflated in older wording. | Added a verification table and corrected the changelog. |
| Source completeness | README wording could be read as claiming every runtime component was reproducible from source. | Clarified that Kotlin patch definitions are present while some runtime extensions remain prebuilt; linked PREBUILT.md. |
| Installation guidance | The old FAQ and patch table reflected a previous per-app-only distribution plan. | Consolidated installation guidance around the integrated source and documented the fallback bundles. |
| Userscript troubleshooting | Previous advice suggested broadly enabling scripts for a black screen. | Changed guidance to disable all scripts first, then test one relevant script at a time and isolate browser Shields/site behaviour. |
| Visual presentation | The old banner used emoji artwork and had limited visual hierarchy. | Replaced it with a scalable SVG wordmark-style banner and simplified README badges/navigation. |
| Historical changelog | The old wording said all bundles were runtime verified without distinguishing integrated and per-app builds. | Kept patch-time verification separate from runtime testing of per-app builds. |

## Important scope and safety finding

Older ARY PLUS and Beeper entries need a fresh review for any behaviour that changes paid entitlements, subscriptions, licensing, payment checks, account restrictions, signature verification, or device-integrity protections. Those behaviours are outside the supported scope for this project.

This documentation change does **not** remove code, modify a prebuilt extension, regenerate an MPP bundle, or change binaries already attached to a release. Treat those older entries as not recommended until the relevant source and bundled components have been reviewed and a clean bundle has been rebuilt.

## Verification completed for this branch

- README and changelog content updated.
- Repository banner SVG updated.
- Userscript source syntax and structural regression checks were already added to the review branch.
- The README now distinguishes CI build, patch-time verification, runtime tests and browser regression tests.

## Work still outstanding

1. Muse should review the userscript lifecycle changes, especially backdrop-removal conditions and the legitimate-modal negative case.
2. Open tests/fixtures/userscript-regression.html in Brave and complete tests/USERSCRIPT-BROWSER-REGRESSION.md. The Android device test is still outstanding.
3. Review the source and prebuilt components for the access-control and integrity behaviours described above; remove unsupported entries from source and bundle before recommending those legacy app targets.
4. Build the 1.2.0 source bundle in CI, test-patch each supported stock APK without force, and record the exact app versions and results.
5. Test the resulting patched apps on-device before publishing the source-built bundle as a runtime-verified release.

## What this review did not do

- It did not change Kotlin patch implementation files.
- It did not rebuild or replace any .mpp or .mpe binary.
- It did not run the browser fixture on Brave Android.
- It did not perform new stock APK patch tests or app runtime tests.
- It did not merge the pull request or change the default branch.
