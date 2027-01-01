# Android ARM64 patch verification

## Goal

The full package-by-package status list is maintained in [ANDROID-ARM64-APP-QUEUE.md](ANDROID-ARM64-APP-QUEUE.md).

Verify every app-specific patch in the integrated Zee Morphe Patches source against the exact stock app version it declares, one patch at a time, then test the app's combined default-enabled set. The campaign covers the current catalogue first and repeats when target versions or patch code change.

The current main catalogue is v2.2.0: 262 patch definitions, 61 Android package IDs, and 34 universal patches. Catalogue counts are inventory, not evidence that every patch works at runtime.

## Test environment

The GitHub Actions workflow runs on an x86-64 GitHub-hosted Linux runner. The Android emulator (QEMU2) refuses to boot an arm64-v8a guest on an x86_64 host, so the workflow boots the Android 16 / API 36 x86_64 Google APIs system image with KVM acceleration. That image's ABI list includes arm64-v8a via ARM64 translation, so install/launch smoke tests exercise ARM64 native code through translation. This is not a native ARM64 guest, kernel, or hardware: native ARM64 evidence still requires a physical ARM64 device (or an ARM64 host with a supported emulator), and a translation pass must not be recorded as a native ARM64 pass.

The workflow first proves the guest ABI and API level. App runs build the current integrated MPP, download a pinned Morphe Desktop CLI JAR (SHA-256 checked), and fetch the exact stock package from `config/android-stock-sources.json`. The registry pins the package/version identity, source page, published whole-file SHA-256 when available, expected signing-certificate SHA-256, allowed download hosts, and expected ABI when native shared libraries are present. The fetcher follows the source page's download link, calculates the actual whole-file SHA-256, and independently checks the APK package name, version name/code, native-library ABI and signing certificate before patching. Java/Kotlin-only packages with no `.so` libraries are recorded as ABI-independent rather than rejected for lacking an `aapt native-code` line. A blank source URL/hash input uses the registry automatically; a manual upload is not required.

## Per-app execution

For the selected package and exact stock APK version, the runner:

1. Verifies package name, version name / version code, and catalogue compatibility. It never uses Morphe's compatibility bypass.
2. Selects every explicit app-specific patch compatible with that exact version. Experimental targets are excluded unless explicitly enabled.
3. Runs every selected patch individually, with exclusive patch selection, fingerprint uniqueness validation, and Android SDK DEX/APK verification.
4. Optionally installs each generated APK into the Android guest (ARM64 translation), launches it, checks that the app process remains alive, and captures logcat.
5. Runs a separate combined-default pass to check the default-enabled patch set.
6. Uploads JSON and Markdown results plus emulator, ADB and app logs.

Universal patches are tracked as a separate test family. They must be assessed for their individual permission, manifest, privacy, and behavior impact; they are not blindly enabled during every app-specific run.

## Result meanings

- **Patch/DEX PASS:** Morphe applied the requested patch; fingerprint uniqueness validation passed; Android SDK DEX/APK verification passed.
- **Install/launch PASS:** The generated APK installed on the Android guest (x86_64 with arm64-v8a translation on GitHub-hosted runners; native arm64-v8a only on a physical ARM64 device) and the app process remained alive after launch with no app-associated fatal exception detected. A translation pass is not a native ARM64 pass.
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

ADM 14.0.44 has a source-registry entry. APK.GOLD publishes a multi-ABI APK for the exact package/version, the whole-file SHA-256 and the developer signing-certificate SHA-256; APKPure independently lists the same version/code and an arm64-v8a XAPK variant with the same developer signing SHA-1. The registry uses the matching multi-ABI APK because its file and signer hashes are independently pinned and the package advertises arm64-v8a. The runner checks the actual downloaded bytes, exact package/version and signer. It also checks the ARM64 ABI when native libraries exist; if ADM contains no native `.so` libraries, it records the package as ABI-independent and can still be installed and exercised in the Android guest. The catalogue's APKS package-type hint is recorded separately from this verified APK source.

## Historical evidence

The existing docs/runtime-test-matrix.md contains useful older physical-device observations (including Realme C85 4G / Android 16), but those observations are historical and do not count as a fresh run of the current v2.2.0 integrated bundle. They remain separate from this campaign's evidence.

## Run

The verification branch automatically runs the registered ADM source through the full workflow on push. For later manual runs, open Actions → Android app verification (ARM64 translation guest) → Run workflow and choose a package that already has a verified entry in `config/android-stock-sources.json`. Leave the optional URL/hash override fields blank to let the registry fetch and verify the package automatically. New apps are added to the registry only after their exact version, source provenance and signer have been checked; if no reliable exact package can be sourced, that app is marked BLOCKED rather than patched against a guessed build.

Never submit credentials, personal account exports, or private app data as test inputs. Use clean stock packages and synthetic/test accounts where a feature-level check requires sign-in.
