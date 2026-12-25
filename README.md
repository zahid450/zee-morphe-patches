<!--
  Project documentation for Zee Morphe Patches.
  Keep release counts, target versions and verification claims aligned with
  CHANGELOG.md and the latest GitHub release.
-->

<p align="center">
  <img src="assets/banner.svg" alt="Zee Morphe Patches — independent Android patch source for Morphe" width="100%">
</p>

<p align="center">
  <a href="https://github.com/zahid450/zee-morphe-patches/releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/zahid450/zee-morphe-patches?style=for-the-badge&label=release"></a>
  <a href="https://github.com/zahid450/zee-morphe-patches/actions/workflows/build.yml"><img alt="Build workflow" src="https://img.shields.io/github/actions/workflow/status/zahid450/zee-morphe-patches/build.yml?branch=main&style=for-the-badge&label=build"></a>
  <a href="LICENSE"><img alt="GPL-3.0 license" src="https://img.shields.io/badge/license-GPL--3.0-blue?style=for-the-badge"></a>
  <a href="https://github.com/zahid450/zee-morphe-patches/stargazers"><img alt="GitHub stars" src="https://img.shields.io/github/stars/zahid450/zee-morphe-patches?style=for-the-badge"></a>
</p>

<p align="center">
  <a href="#overview">Overview</a> ·
  <a href="#supported-apps">Supported apps</a> ·
  <a href="#quick-start">Quick start</a> ·
  <a href="#verification-and-compatibility">Verification</a> ·
  <a href="#build-from-source">Build from source</a> ·
  <a href="#support-and-contributing">Support</a>
</p>

---

## Overview

**Zee Morphe Patches** is an independent collection of patches for Android apps, distributed as a Morphe source. The project brings together browser, downloader, media and messaging app patches in one integrated bundle.

- **One source:** add this repository to Morphe Manager once.
- **One release bundle:** the latest published release provides a single integrated `.mpp` file.
- **No root requirement:** the documented workflow uses Morphe Manager to patch and install Android APKs.
- **Transparent status:** release notes distinguish build checks, patch-time tests and device runtime testing.

This is an independent project. It is not affiliated with Morphe or any supported app developer.

## Current release

<p align="center">
  <a href="https://morphe.software/add-source?github=zahid450/zee-morphe-patches&name=Zee%20Morphe%20Patches">
    <img src="assets/add-to-morphe.svg" alt="Add Zee Morphe Patches to Morphe Manager" width="420">
  </a>
</p>

| Item | Published status |
|---|---|
| Latest published release | [v1.2.1](https://github.com/zahid450/zee-morphe-patches/releases/tag/v1.2.1) (main) |
| Integration candidate | v2.1.9 on `integration/final-2026-12-25` — not yet released or merged to main |
| Candidate bundle | `patches-2.1.9.mpp` (one integrated bundle) |
| Patch inventory | 158 patches (Brave-compatible 70, Vivaldi 38, Beeper 10, Video Downloader 10, ADM 3, ARY PLUS 3, 1DM 2) |
| Enabled by default | 101 patches (Brave 57) |
| Build | Generated from this repository by GitHub Actions |
| Android bundle check | Required `classes.dex` entry present |

The v2.1.9 candidate carries the finalized PR #10 repairs on a clean branch from main. Owner decisions applied: Brave Origin VPN switch and VPN library removed (Rewards/News/Wallet/Leo preserved), Social Embeds Blocked preserved default OFF, Block Third-Party Cookies default OFF, Disable Google Safe Browsing in WebView default ON (enabling it disables WebView Safe Browsing — a security trade-off), and the internal Anti-Adblock Wall Off patch plus the Move2Link/Siendu cleaner userscript removed. Brave native Shields remain; sites that block access over anti-adblock walls should be opened in Chrome instead. Merge to main only after CI build, clone device test and owner approval.

## Supported apps

The current patch collection covers these app families:

| App | Category | Recorded target build* |
|---|---|---|
| Brave | Web browser | 1.102.72 Monoarm64 |
| Vivaldi | Web browser | 8.3.4192.96 arm64 |
| 1DM | Download manager | 21.0 arm64 |
| ADM | Download manager | 14.0.44 |
| ARY PLUS | Streaming app | 3.8.3 |
| Beeper | Messaging app | 4.70.2 |
| Video Downloader | Video utility | 2.8.0 arm64 |

*These are the target versions recorded in the project's patch-time validation notes. Patch compatibility is version-specific: a different app build may fail fingerprint matching and should not be assumed compatible. Check the [latest release notes](https://github.com/zahid450/zee-morphe-patches/releases/latest) before patching.

## Quick start

### Add as a Morphe source

1. Open this page on the Android device that has Morphe Manager installed.
2. Tap **Add to Morphe** above.
3. Review the source details in Morphe Manager and confirm the addition.
4. Refresh the source to see the latest published bundle (v1.2.1 until v2.1.9 is approved and merged).

To add it manually, open Morphe Manager and go to **Sources → + → Remote**, then enter:

```text
https://github.com/zahid450/zee-morphe-patches
```

### Patch an app

1. Back up important app data before changing the installed app.
2. Use a clean, unmodified APK that matches the target version listed for the patch.
3. Start with the default patch selection. Enable optional patches only when you understand their effect.
4. Patch and install through Morphe Manager.
5. If Android refuses to install over the original app because the signing certificate changed, use a clone or uninstall the original only after confirming your data is backed up.

**Safety note:** test unfamiliar patch combinations in a clone first. A successful build or patch operation does not prove that the modified app will run correctly on every device.

## Verification and compatibility

Verification is reported in separate stages so that a successful build is not confused with a successful runtime test.

| Stage | v2.1.9 integration candidate record |
|---|---|
| CI build | Successful; the release bundle was built by GitHub Actions |
| Bundle structure | Checked for `classes.dex`, which Morphe Manager requires |
| Patch inventory | Generated `patches-list.json`: 158 patches, 101 enabled by default; Brave-compatible 70, 57 default ON |
| Direct patch test | ADM 14.0.44 default test-patch applied 3 patches without `--force` |
| Full target coverage | The same patch definitions were patch-time tested against the seven recorded stock targets during v1.2.0 validation |
| Clone-device runtime test | **Pending for this exact v2.1.9 candidate.** Earlier individual bundles/patches were device-tested on an arm64-v8a Android 16 device; that does not verify this integrated candidate at runtime |

Runtime behaviour can vary with Android version, app build, device configuration and patch selection. Please report reproducible issues with the exact versions and logs.

## Build from source

The repository contains the Gradle project and patch source. GitHub Actions builds the integrated Morphe bundle.

**Requirements**
- JDK 21
- Android SDK
- Git

**Build order matters.** Generate the patch list first, then run the Android bundle task last:

```sh
./gradlew :patches:generatePatchesList
./gradlew :patches:buildAndroid
```

The output is written under `patches/build/libs/`. The CI workflow checks that the generated `.mpp` contains `classes.dex` before uploading the artifact.

### Source availability

The patch implementation is published in this repository. Some runtime extension files are still distributed as prebuilt upstream binaries; the project does **not** claim that every binary is reproducible from the checked-in source today. The [prebuilt-input inventory](PREBUILT.md) identifies these files and their origins.

## Repository layout

| Path | Purpose |
|---|---|
| `patches/` | Main Kotlin patch project |
| `extensions/` | Extension modules built from source in this repository |
| `extension-sources/` | Additional extension source material |
| `userscripts/` | Retained standalone userscripts (`anti-adblock-wall`, `anti-anti-adblock`) pending a separate owner decision; the discontinued Move2Link/Siendu cleaner was removed — use Chrome for anti-adblock-wall sites |
| `bundles/` | Versioned Morphe bundle files used by the release process; legacy per-app and older integrated bundles are retained as recovery artifacts until the v2.1.9 clone-device test passes (archive note only, not current release) |
| `tools/` | Archived one-off helper tools (e.g. Video Downloader dump/scan helpers), retained for reference; not wired into build or CI |
| `patches-list.json` | Patch catalogue and defaults |
| `patches-bundle.json` | Morphe source metadata |
| `docs/` | Release and migration notes |
| `PREBUILT.md` | Inventory of prebuilt runtime inputs |

## Support and contributing

Before opening an issue, check the [latest release notes](https://github.com/zahid450/zee-morphe-patches/releases/latest) and confirm that your app version matches a documented target.

- **Bug report:** use the [bug report template](https://github.com/zahid450/zee-morphe-patches/issues/new?template=bug_report.md).
- **Patch request:** use the [patch request template](https://github.com/zahid450/zee-morphe-patches/issues/new?template=patch_request.md).
- **Source changes:** submit a focused pull request with a clear description, test evidence and any relevant compatibility notes.

For a useful bug report, include the app name and version, Android version, Morphe Manager version, bundle version, selected patches, steps to reproduce and a relevant log. Remove personal data and tokens from logs before posting.

## Credits and licensing

This project builds on the Morphe patching ecosystem and includes third-party components. Individual source files and [PREBUILT.md](PREBUILT.md) contain the applicable attribution and origin information.

The repository is licensed under [GNU GPL-3.0](LICENSE). Third-party components remain subject to their respective notices and license terms.

## Disclaimer

Use patches only on apps and devices you are authorised to modify. Patching can affect stability, app data, signatures and compatibility. The project is provided without warranty and is not endorsed by the developers of Morphe, Brave, Vivaldi, 1DM, ADM, ARY PLUS, Beeper or Video Downloader.
