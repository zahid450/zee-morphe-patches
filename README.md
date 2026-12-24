# Zee Morphe Patches

[![Release](https://img.shields.io/github/v/release/zahid450/zee-morphe-patches?style=for-the-badge&logo=github)](https://github.com/zahid450/zee-morphe-patches/releases/latest)
[![Morphe](https://img.shields.io/badge/Morphe-Patches-8B5CF6?style=for-the-badge)](https://morphe.software)
[![License: GPL-3.0](https://img.shields.io/badge/License-GPL--3.0-blue?style=for-the-badge)](LICENSE)

Personal Morphe patch collection by **Zee** (zahid450), built and audited with AI assistance, shared publicly so others can benefit. Privacy, speed and ad-blocking patches for the apps below. No root needed.

## Add to Morphe

<p align="center">
  <a href="https://morphe.software/add-source?github=zahid450/zee-morphe-patches&name=Zee%20Morphe%20Patches">
    <img src="assets/add-to-morphe.svg" alt="Add to Morphe" width="480">
  </a>
</p>

Open the link on the phone that runs Morphe Manager. Morphe asks before adding anything.

Manual add: Morphe Manager → **Sources** → **+** → **Remote** → paste:

```text
https://github.com/zahid450/zee-morphe-patches
```

> [!NOTE]
> This repository is a **collection of per-app bundles**, not one merged bundle. The Add-to-Morphe source tracks this repo's releases; you can also download the exact `.mpp` for your app from the [latest release](https://github.com/zahid450/zee-morphe-patches/releases/latest) and import it as a local source. A single merged bundle is planned.

## Patch bundles

| App | Bundle | Version | Patches | Target app version | Status |
|---|---|---|---|---|---|
| Brave | `Zee-Brave-2.0.7.mpp` | 2.0.7 | 92 (59 default ON, 60 with selection) | Brave 1.102.72 Monoarm64 | Verified on my arm64-v8a android 16 device |
| Vivaldi | `Zee-Vivaldi-1.1.1.mpp` | 1.1.1 | 40 (23 default ON) | Vivaldi 8.3.4192.96 arm64 | Verified on my arm64-v8a android 16 device |
| 1DM | `Zee-IDM-1.0.3.mpp` | 1.0.3 | Ads off, 64 parts, 32 simultaneous | 1DM 20.0 / 21.0 arm64 | Verified on my arm64-v8a android 16 device, 64 parts confirmed |
| ADM | `Zee-ADM-1.0.2.mpp` | 1.0.2 | Ads off, 64 connections | ADM (see release notes) | Verified on my arm64-v8a android 16 device, 64 parts confirmed |
| ARY PLUS | `Zee-ARY-PLUS-1.0.1.mpp` | 1.0.1 | 3 (all default ON) | ARY PLUS 3.8.3 | Verified on my arm64-v8a android 16 device |
| Beeper | `Zee-Beeper-1.1.1.mpp` | 1.1.1 | Merged bundle | Beeper | Verified on my arm64-v8a android 16 device |
| Video Downloader | `Zee-Video-Downloader-1.1.1.mpp` | 1.1.1 | Merged bundle | Video Downloader 2.8.0 arm64 | Verified on my arm64-v8a android 16 device; YouTube blocked, accepted |

### Highlights

- **Brave:** hard privacy/anti-fingerprinting, debloat, telemetry/tracking blocks, Battery Status API block, anti-adblock wall content restore, custom theme, external downloader selection included in the release.
- **Vivaldi:** Tier 1 privacy/speed prefs (HTTPS-First, WebRTC leak protection, Secure DNS, parallel downloading) + Tier 2 spoofs/permissions, Sync login blocked at Java level, experimental native-host patches OFF by default.
- **1DM / ADM:** real 64-part progressive splitting (16 → 32 → 64), ads and promos removed.
- **ARY PLUS:** PairIP bypass, hide ads (banner/native/interstitial/sticky/consent), custom branding.

## Userscripts

In [`userscripts/`](userscripts/) for Brave's built-in Userscripts tab:

- `anti-anti-adblock.user.js` — general anti-anti-adblock layer (bait alive, fake ad globals, wall/backdrop removal)
- `anti-adblock-wall.user.js` — removes anti-adblock walls and unhides content
- `move2link-siendu-cleaner.user.js` — targeted cleaner for move2link/siendu download flows (ads, popunders, redirect traps, black-screen backdrop)

## Install

1. Install [Morphe Manager](https://morphe.software).
2. Add this source with the link above, or download the `.mpp` for your app from the [latest release](https://github.com/zahid450/zee-morphe-patches/releases/latest) and import it as a local source.
3. Get a clean, supported version of the target app (exact versions in the table). Never patch an already-patched APK.
4. Select the patches (defaults are the tested set), patch, and install. Uninstall the original first unless you patch a clone, because the signature changes.
5. If an app crashes, open an issue with the app version, bundle version, selected patches and a crash log.

## Verification policy

Build/patch-time success is **not** runtime success. Every release states exactly what was verified (compile, fingerprint matching, test-patch without `--force`) and what still needs a device test. Known-working fallbacks stay in older releases.

## Credits

These bundles were built by studying how existing Morphe/ReVanced patch creators solved the same problems, with credit to those creators and to the Morphe project. Where a method was learned from a working upstream patch, the approach was re-implemented and re-verified against the target app rather than copied blindly. ARY PLUS patches are an independent implementation from dex/resource audit.

## Disclaimer

Not affiliated with Brave, Vivaldi, 1DM, ADM, ARY, Beeper, Morphe, or any app maker. Patch only apps you have the right to modify, at your own risk. No stock APKs are distributed here.

## License

[GPL-3.0](LICENSE), consistent with the Morphe ecosystem.
