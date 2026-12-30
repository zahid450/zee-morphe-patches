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
    <img src="assets/add-to-morphe.svg" alt="Add Zee Morphe Patches to Morphe Manager" width="560">
  </a>
</p>

| Item | Published status |
|---|---|
| Latest published release | [v2.1.9](https://github.com/zahid450/zee-morphe-patches/releases/tag/v2.1.9) |
| Release bundle | `patches-2.1.9.mpp` (one integrated bundle, built by GitHub Actions) |
| Previous release | [v1.2.1](https://github.com/zahid450/zee-morphe-patches/releases/tag/v1.2.1) |
| Published v2.1.9 inventory | 158 patches (release asset; see [v2.1.9 release notes](https://github.com/zahid450/zee-morphe-patches/releases/tag/v2.1.9)) |

> **Published-release Brave test:** Brave **1.102.72** (Chromium 160.0.8195.60), `BraveMonoarm64.apk`, downloaded from the official [Brave v1.102.72 GitHub release](https://github.com/brave/brave-browser/releases/tag/v1.102.72). This records the v2.1.9 release test; `Bravearm64Universal.apk` was not tested with that release bundle.

### Current `main` source inventory (unreleased)

The following counts describe the current source tree on `main`, not the published v2.1.9 `.mpp` asset. The latest main-branch inventory contains **261 patches**: **172 enabled by default**, **89 disabled by default**, including **34 universal patches (all OFF)**. It covers **60 app/app-family entries across 61 Android package IDs**; Brave stable, Beta and Nightly are separate package targets. The latest main commit's GitHub Actions build and regression-test workflows passed, but this does not establish runtime compatibility for every imported patch.

| Main-branch source status | Current result |
|---|---|
| Patch inventory | 261 total |
| Default selection | 172 ON / 89 OFF |
| Universal patches | 34, all OFF |
| App coverage | 60 app/app-family entries; 61 Android package IDs |
| Latest main CI | Build patches bundle: success; Regression tests: success |
| Published release | Still v2.1.9; the main-branch additions are not yet a new release |

## Supported apps and patch counts

The table below is generated from the current `patches-list.json` on `main`. It describes patch definitions and their configured defaults, not a claim that every patch has passed device runtime testing. The catalogue covers 60 app/app-family entries and 61 Android package IDs; Brave stable, Beta and Nightly are represented as separate package targets. Universal patches are listed separately.

| App / app family | Patches | Default ON | Default OFF |
|---|---:|---:|---:|
| 1DM | 2 | 2 | 0 |
| ADM | 3 | 3 | 0 |
| Adobe Lightroom | 3 | 3 | 0 |
| Adobe Photoshop | 1 | 1 | 0 |
| Adobe Premiere | 1 | 1 | 0 |
| Arc Player | 1 | 1 | 0 |
| ARY PLUS | 3 | 3 | 0 |
| Audio Editor | 1 | 1 | 0 |
| Beeper | 10 | 6 | 4 |
| Brave Browser | 24 | 15 | 9 |
| Brave Private Web Browser, VPN | 44 | 40 | 4 |
| Calendar | 1 | 1 | 0 |
| Call Filter | 1 | 1 | 0 |
| Camera Opus Companion | 2 | 2 | 0 |
| Days Matter | 1 | 1 | 0 |
| Device Info | 1 | 1 | 0 |
| DramaBox | 1 | 1 | 0 |
| DramaWave | 1 | 1 | 0 |
| Duolingo | 4 | 4 | 0 |
| ESET Mobile Security | 1 | 1 | 0 |
| Finch | 2 | 1 | 1 |
| HiTV | 2 | 2 | 0 |
| Hongguo | 3 | 1 | 2 |
| Huanxiu Sleep | 1 | 1 | 0 |
| iDrama | 1 | 1 | 0 |
| InShot | 2 | 2 | 0 |
| Knowunity | 1 | 1 | 0 |
| MagoVideo | 1 | 1 | 0 |
| Mangra - Manga Translator | 1 | 1 | 0 |
| MiXplorer | 4 | 0 | 4 |
| Mouse Jiggler | 1 | 1 | 0 |
| Music Pitcher Radio | 1 | 1 | 0 |
| Music Player | 1 | 1 | 0 |
| MX Player Pro | 1 | 1 | 0 |
| My Diary | 1 | 1 | 0 |
| My Drama | 1 | 1 | 0 |
| Nova Launcher | 2 | 2 | 0 |
| Photex Companion | 2 | 1 | 1 |
| PhotoApp | 1 | 1 | 0 |
| Photoshop Express | 1 | 1 | 0 |
| Polarr | 1 | 0 | 1 |
| Pou | 2 | 2 | 0 |
| ReelShort | 1 | 1 | 0 |
| Remini | 1 | 0 | 1 |
| Ringtone Maker: Music Cutter | 1 | 1 | 0 |
| Screen Translate | 2 | 2 | 0 |
| SideMe | 2 | 1 | 1 |
| SofaScore | 2 | 0 | 2 |
| Telegram | 2 | 2 | 0 |
| TikTok | 2 | 2 | 0 |
| To-Do List | 1 | 1 | 0 |
| TrebEdit | 1 | 1 | 0 |
| Video Downloader | 10 | 9 | 1 |
| Video Guru | 1 | 1 | 0 |
| VivaCut | 1 | 1 | 0 |
| Vivaldi Browser - Fast & Safe | 38 | 23 | 15 |
| Voice Changer | 1 | 1 | 0 |
| Wearfit Pro | 1 | 1 | 0 |
| WhatsApp | 20 | 11 | 9 |
| 记账助手 | 1 | 1 | 0 |
| Universal (not tied to one app) | 34 | 0 | 34 |

Target versions are recorded per patch in [`patches-list.json`](patches-list.json). Compatibility is fingerprint- and version-dependent: do not assume a patch supports an app version merely because the app appears here. Use the published v2.1.9 release notes for the compatibility claims and test new main-branch patches in a clone.

## Quick start

### Add as a Morphe source

1. Open this page on the Android device that has Morphe Manager installed.
2. Tap **Add to Morphe** above.
3. Review the source details in Morphe Manager and confirm the addition.
4. Refresh the source to see the latest published release (v2.1.9). Newer main-branch source changes are not available as a release until a new version is published.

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

| Stage | v2.1.9 release record |
|---|---|
| CI build | Successful; the release bundle was built by GitHub Actions |
| Bundle structure | Checked for `classes.dex`, which Morphe Manager requires |
| Published v2.1.9 inventory | 158 patches, 101 enabled by default; this is the released bundle, not the current main-branch source inventory |
| Direct patch test | ADM 14.0.44 default test-patch applied 3 patches without `--force` |
| Full target coverage | The same patch definitions were patch-time tested against the seven recorded stock targets during v1.2.0 validation |
| Clone-device runtime test | Owner clone-device test reported before release on an arm64-v8a Android 16 device; ECH trace included `sni=encrypted`. This does not verify every app/selection at runtime |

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

The output is written under `patches/build/libs/`. The bundle version is controlled from [`gradle.properties`](gradle.properties) as the single source of truth. The CI workflow checks that the generated `.mpp` contains `classes.dex` before uploading the artifact.

### Source availability

The patch implementation is published in this repository. Some runtime extension files are still distributed as prebuilt upstream binaries; the project does **not** claim that every binary is reproducible from the checked-in source today. The [prebuilt-input inventory](PREBUILT.md) identifies these files and their origins.

## Repository layout

| Path | Purpose |
|---|---|
| `patches/` | Main Kotlin patch project |
| `extensions/` | Extension modules built from source in this repository |
| `extension-sources/` | Additional extension source material |
| `bundles/` | Versioned integrated and historical `.mpp` bundles; only the asset attached to the latest GitHub release is the current download |
| `tools/` | Archived one-off helper tools (e.g. Video Downloader dump/scan helpers), retained for reference; not wired into build or CI |
| `patches-list.json` | Patch catalogue and defaults |
| `patches-bundle.json` | Morphe source metadata |
| `PREBUILT.md` | Inventory of prebuilt runtime inputs |
| `assets/` | README banner and Add-to-Morphe artwork |
| `docs/` | Release guide, runtime test matrix and audit notes |
| `tests/` | Regression fixtures run in CI |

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

Use patches only on apps and devices you are authorised to modify. Patching can affect stability, app data, signatures and compatibility. The project is provided without warranty and is not endorsed by Morphe or by the developers of any supported app.
