<p align="center">
  <img src="assets/banner.svg" alt="Zee Morphe Patches" width="100%">
</p>

<p align="center">
  <a href="https://github.com/zahid450/zee-morphe-patches/releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/zahid450/zee-morphe-patches?style=flat-square&logo=github"></a>
  <a href="https://github.com/zahid450/zee-morphe-patches/actions/workflows/build.yml"><img alt="Source build" src="https://img.shields.io/github/actions/workflow/status/zahid450/zee-morphe-patches/build.yml?branch=main&style=flat-square&label=source%20build"></a>
  <a href="https://github.com/zahid450/zee-morphe-patches/actions/workflows/validate.yml"><img alt="Validation" src="https://img.shields.io/github/actions/workflow/status/zahid450/zee-morphe-patches/validate.yml?branch=main&style=flat-square&label=repo%20checks"></a>
  <a href="https://github.com/zahid450/zee-morphe-patches/stargazers"><img alt="Stars" src="https://img.shields.io/github/stars/zahid450/zee-morphe-patches?style=flat-square"></a>
  <a href="LICENSE"><img alt="License" src="https://img.shields.io/badge/license-GPL--3.0-blue?style=flat-square"></a>
</p>

<p align="center">
  <strong>Privacy · Performance · Practical customisation</strong><br>
  A community Morphe patch collection for selected Android apps. No root required.
</p>

<p align="center">
  <a href="#quick-start">Quick start</a> ·
  <a href="#supported-apps">Supported apps</a> ·
  <a href="#verification-and-release-status">Verification</a> ·
  <a href="#userscripts">Userscripts</a> ·
  <a href="#build-from-source">Build from source</a> ·
  <a href="#contributing">Contributing</a>
</p>

---

## Project at a glance

| | Current information |
|---|---|
| Primary distribution | One integrated Morphe source |
| Published integrated bundle | **1.1.0** — 160 patches, 105 enabled by default |
| App coverage | 7 Android apps |
| Source project | Kotlin / Gradle; configured bundle version **1.2.0** |
| Patch source | 321 Kotlin files |
| Runtime extensions | A mix of source-built modules and documented prebuilt binaries |
| Root access | Not required |

> [!IMPORTANT]
> **The published 1.1.0 bundle and the 1.2.0 source project are not the same release.** A successful source build or patch-time check does not prove that the resulting bundle works at runtime on a device. Check the verification notes below before installing.

## Quick start

<p align="center">
  <a href="https://morphe.software/add-source?github=zahid450/zee-morphe-patches&name=Zee%20Morphe%20Patches">
    <img src="assets/add-to-morphe.svg" alt="Add Zee Morphe Patches to Morphe" width="440">
  </a>
</p>

1. Install [Morphe Manager](https://morphe.software) on your Android device.
2. Open the **Add to Morphe** link above on that device and review the source details in Morphe Manager.
3. Use a clean stock version of the target app that matches the version listed below. Do not patch an already-patched APK.
4. Start with the documented default selection. Test optional patches in a clone or other disposable setup first.
5. Keep the original APK and back up important app data before replacing an installed app. A patched APK has a different signature, so installing over the stock app may fail.

Manual source URL:

**https://github.com/zahid450/zee-morphe-patches**

In Morphe Manager, use **Sources → + → Remote** and enter the URL.

## Supported apps

The integrated source contains patches for these seven app families. The standalone files are fallback downloads for users who want one app's patches separately; they are not seven separate primary sources.

| App | Target app version | Standalone fallback bundle |
|---|---|---|
| **Brave** | 1.102.72 Monoarm64 | Zee-Brave-2.0.7.mpp |
| **Vivaldi** | 8.3.4192.96 arm64 | Zee-Vivaldi-1.1.1.mpp |
| **1DM** | 20.0 / 21.0 arm64 | Zee-IDM-1.0.3.mpp |
| **ADM** | See release notes | Zee-ADM-1.0.2.mpp |
| **ARY PLUS** | 3.8.3 | Zee-ARY-PLUS-1.0.1.mpp |
| **Beeper** | See release notes | Zee-Beeper-1.1.1.mpp |
| **Video Downloader** | 2.8.0 arm64 | Zee-Video-Downloader-1.1.1.mpp |

Get fallback bundles from the [latest release](https://github.com/zahid450/zee-morphe-patches/releases/latest). Always check the release notes for exact package and version fingerprints before patching.

### Patch areas

- **Privacy:** selected telemetry, tracking, sensor and browser-API controls.
- **Ads and interruptions:** selected advertising UI and intrusive prompt customisations.
- **Performance:** selected app debloating, download and connection settings.
- **Customisation:** selected themes, branding and external-downloader options.
- **Brave userscripts:** optional scripts for supported websites and flows.

Patch availability and defaults vary by app and release. Read the per-release notes rather than assuming every feature applies to every app.

> [!WARNING]
> Some older release entries and bundled components require a fresh scope review. Do not enable or distribute patches that bypass paid subscriptions, premium entitlements, licensing or payment checks, account restrictions, signature verification, or Android/device integrity protections. ARY PLUS and Beeper legacy entries are **not recommended pending that review**. This documentation update does not remove or rebuild those entries from already-published binaries.

## Userscripts

The scripts in [userscripts/](userscripts/) are optional and are intended for Brave's built-in Userscripts support.

| Script | Intended purpose |
|---|---|
| anti-anti-adblock.user.js | General anti-adblock compatibility helpers |
| anti-adblock-wall.user.js | Detects selected anti-adblock walls and attempts to restore hidden page content |
| move2link-siendu-cleaner.user.js | Targeted cleanup for supported Move2Link / Siendu flows |

**Important:** these scripts can overlap. Enable and test one at a time, only on sites where it is relevant. A black screen can also be caused by a site's own modal, scripts, or browser settings; do not assume every dark overlay is an adblock wall.

## Verification and release status

Testing is reported in separate categories because they prove different things.

| Check | What it establishes | What it does not establish |
|---|---|---|
| Kotlin compilation / Gradle build | Source compiles and a bundle can be assembled | That patches match a stock APK or work at runtime |
| Patch-time verification | A patch selection applies to a matching target APK without forcing fingerprints | That the patched app launches or behaves correctly |
| Device runtime testing | The tested app/build was exercised on the named device and Android version | That other app versions, bundles or devices work |
| Userscript Node checks | Syntax and selected structural regressions pass | Real browser behaviour on every website |
| Browser/device fixture | The tested scenarios behave as observed in that browser/device | Universal compatibility with all sites |

The v1.1.0 release notes record patch-time checks for the seven target app builds and runtime testing of per-app builds on an arm64-v8a Android 16 device. The integrated bundle itself should not be described as device-runtime verified on that basis.

The Gradle source project is configured for bundle version **1.2.0**. Its build workflow runs the source build and patch-list generation; it does not automatically test-patch all seven stock APKs or perform Android runtime tests. A newly built bundle must pass those release checks before it is presented as a verified release.

The userscript regression tests added in the current review branch are structural Node tests. The browser fixture and Brave Android test still need manual execution. See [the browser regression checklist](tests/USERSCRIPT-BROWSER-REGRESSION.md), [the repository audit](docs/REPOSITORY-AUDIT-2026-12-24.md), and [the repository quality review](docs/REPOSITORY-QUALITY-REVIEW-2026-12-25.md) for completed changes and outstanding work.

## Build from source

Requirements: **JDK 21** and the Android SDK.

Run:

**./gradlew :patches:buildAndroid**

The configured source bundle version is 1.2.0. The build workflow is defined in [build.yml](.github/workflows/build.yml); validation checks are defined in [validate.yml](.github/workflows/validate.yml).

The Kotlin patch definitions are present in this repository. Some runtime extension files are still prebuilt upstream binaries rather than reproducible source modules. See [PREBUILT.md](PREBUILT.md) for the inventory and attribution, and [the integration record](docs/migration/integration-1.2.0.md) for the source integration notes. Do not describe the project as fully source-reproducible while those prebuilt inputs remain.

## Troubleshooting

| Problem | Suggested check |
|---|---|
| Fingerprint mismatch | Confirm the exact target app version and use a clean stock APK. Never use --force to hide a mismatch. |
| App crashes after patching | Re-test with default selections in a clone, then isolate optional patches one at a time. |
| Ads still appear | Confirm the correct app/source and relevant patch are selected; avoid enabling overlapping duplicates. |
| Black screen on a website | Disable all userscripts, reload, then test one relevant script at a time. Check the site's own modal and browser Shields separately. |
| Build fails in CI | Open the failed workflow run and inspect the first compiler or Gradle error, not only the final summary. |
| Still stuck | [Open an issue](https://github.com/zahid450/zee-morphe-patches/issues/new/choose) with app name, package, exact version, selected patches and relevant logs. Never attach private account data or signing keys. |

## Contributing

Bug reports and patch requests are welcome through [GitHub Issues](https://github.com/zahid450/zee-morphe-patches/issues/new/choose). Include:

- App name, package name and exact version.
- Expected behaviour and actual behaviour.
- The selected patch names and whether defaults were used.
- Reproduction steps and relevant logs, with personal data removed.

Before proposing a patch, verify that the requested behaviour is controlled locally by the app and is within the supported scope described above.

## Credits and licensing

This project builds on the Morphe ecosystem and work by upstream patch and extension authors. Their notices and licenses must remain with the corresponding source or binary; see the individual source headers and [PREBUILT.md](PREBUILT.md) for attribution details.

Licensed under [GPL-3.0](LICENSE). This project is independent and is not affiliated with Morphe, Brave, Vivaldi, 1DM, ADM, ARY, Beeper or the Video Downloader app publisher.

---

<p align="center">
  <sub>Maintained by Zee · Issues and contributions are welcome</sub>
</p>
