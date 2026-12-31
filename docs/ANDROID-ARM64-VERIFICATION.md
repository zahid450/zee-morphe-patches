# Android ARM64 patch verification

## Goal

The full package-by-package status list is maintained in [ANDROID-ARM64-APP-QUEUE.md](ANDROID-ARM64-APP-QUEUE.md).

Verify every app-specific patch in the integrated Zee Morphe Patches source against the exact stock app version it declares, one patch at a time, then test the app's combined default-enabled set. The campaign covers the current catalogue first and repeats when target versions or patch code change.

The current main catalogue is v2.2.0: 262 patch definitions, 61 Android package IDs, and 34 universal patches. Catalogue counts are inventory, not evidence that every patch works at runtime.

## Test environment

The GitHub Actions workflow creates an Android 16 / API 36 arm64-v8a guest using the Google APIs ARM64 system image. It runs on an x86-64 GitHub-hosted Linux runner with emulator acceleration disabled (software emulation). This is not native ARM64 hardware and is not KVM-accelerated. It may be slower than a physical ARM64 device.

The workflow first proves the guest ABI and API level. A workflow-dispatch run then builds the current integrated MPP, downloads a pinned Morphe Desktop CLI JAR (SHA-256 checked), and downloads the exact stock APK/APKS/APKM/XAPK supplied as an HTTPS URL plus expected SHA-256.

## Per-app execution

For the selected package and exact stock APK version, the runner:

1. Verifies package name, version name / version code, and catalogue compatibility. It never uses Morphe's compatibility bypass.
2. Selects every explicit app-specific patch compatible with that exact version. Experimental targets are excluded unless explicitly enabled.
3. Runs every selected patch individually, with exclusive patch selection, fingerprint uniqueness validation, and Android SDK DEX/APK verification.
4. Optionally installs each generated APK into the ARM64 Android guest, launches it, checks that the app process remains alive, and captures logcat.
5. Runs a separate combined-default pass to check the default-enabled patch set.
6. Uploads JSON and Markdown results plus emulator, ADB and app logs.

Universal patches are tracked as a separate test family. They must be assessed for their individual permission, manifest, privacy, and behavior impact; they are not blindly enabled during every app-specific run.

## Result meanings

- **Patch/DEX PASS:** Morphe applied the requested patch; fingerprint uniqueness validation passed; Android SDK DEX/APK verification passed.
- **Install/launch PASS:** The generated APK installed on the Android arm64-v8a guest and the app process remained alive after launch with no app-associated fatal exception detected.
- **Feature PASS:** Not inferred from the two checks above. This requires a dedicated app-specific acceptance test proving the behavior changed as intended and unrelated behavior still works.
- **FAIL / BLOCKED:** Any patch, identity, install, launch or tool failure is kept in the report with logs. Incompatible versions are blocked rather than force-patched.

## First queue entry: ADM

| Field | Target |
|---|---|
| App | Advanced Download Manager (ADM) |
| Package | com.dv.adm |
| Version | 14.0.44 |
| Version code | 140044 |
| Catalogue package type | APKS |
| Catalogue ABI target | ARM64_V8A |
| Patch count | 3 |

- ADM: Disable ads — default ON
- ADM: Increase connection limits — default ON
- Disable rating prompts — default ON

The ADM test is blocked until the exact original stock APKS/APK is supplied by the operator, or a direct HTTPS download URL and its independently obtained SHA-256 are provided. The workflow intentionally does not silently substitute an APK mirror copy.

## Historical evidence

The existing docs/runtime-test-matrix.md contains useful older physical-device observations (including Realme C85 4G / Android 16), but those observations are historical and do not count as a fresh run of the current v2.2.0 integrated bundle. They remain separate from this campaign's evidence.

## Run

After this workflow is merged, open Actions → Android ARM64 app verification → Run workflow. Choose the package name from patches-list.json, provide the exact stock package HTTPS URL and SHA-256, and leave the experimental option off for the first stable pass. The first default target is com.dv.adm.

Never submit credentials, personal account exports, or private app data as test inputs. Use clean stock packages and synthetic/test accounts where a feature-level check requires sign-in.
