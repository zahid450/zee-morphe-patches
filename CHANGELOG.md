## v1.2.2 — safe-bundle audit candidate (NOT RELEASED)

- Removes source patches that report paid subscription/purchase entitlements as active, bypass PairIP licensing, spoof application signatures/install source, spoof Widevine security level, weaken screenshot/TLS trust controls, disable Play Billing, or falsify app environment/security signals (emulator, USB debugging, VPN, proxy/DNS).
- Removes matching extension payloads signature.mpe and proteus.mpe where the candidate no longer has source references.
- Removes Beeper lapsed-account gate modification, upsell concealment, and the opt-in GmsCore/MicroG FCM signature-metadata patch. Beeper itself remains supported; MicroG-based push compatibility is not included in this safe candidate.
- Video Downloader popup-blocker code is retained, but purchase-unlock and remove-ads entitlement patches and their signature-spoof dependency are removed.
- Candidate CI passed: 129 patches / 87 default ON; full Android MPP build includes `classes.dex`; exact artifact DEX class scan found none of the audited entitlement/signature/security-bypass classes. Wall Node tests and headless Chromium fixture passed (8/8). The MPP is not released. Patch-time tests on supported APK stocks and Android clone-device tests are still required.
- Full rationale and remaining validation limits: docs/audit/SAFE-1.2.2-REMOVALS.md.

## v1.2.1 — fix: classes.dex missing, Morphe Manager could not load v1.2.0 (25 Dec 2026)

- **Bug:** Morphe Manager said "latest release has no patches Morphe can load" for v1.2.0. The bundle had no `classes.dex` (JVM `.class` files only): Desktop loads that, Android Manager cannot. Cause: CI ran `buildAndroid` (which dexes the bundle in place) and *then* `generatePatchesList`, which depends on `build` -> `jar`; re-running jar stripped the dex.
- **Fix:** CI now runs `generatePatchesList` first and `buildAndroid` last, with a hard gate that fails the build if `classes.dex` is absent; `generatePatchesList` is also `finalizedBy buildAndroid` in `patches/build.gradle.kts`. The release workflow now attaches **only** `bundles/patches-<version>.mpp` (no legacy per-app bundles) and refuses to release a bundle without `classes.dex`.
- Same patches as v1.2.0: 160 patches, 105 default ON, identical names/defaults. Built from source in CI (run 51676446835, commit 53a865a); exact artifact downloaded and hash-verified: artifact `zee-morphe-patches-mpp` 3,595,270 bytes, sha256 `f6bebd50f49e69bc684461bd1f65930bf1154b240f0847e190917cc20af6c674` (matches GitHub artifact digest); `patches-1.2.1.mpp` 3,719,210 bytes, sha256 `d6e1a20afb8a277ce82e2c57ad5afc49da6558ed6375ee18f58ebaee596033cc`, 999 entries including `classes.dex`.
- Verified with Morphe Desktop 2.8.0: `list-patches` 160 / 105 default ON; ADM 14.0.44 test-patch (defaults, no `--force`) 3 applied, exit 0. (v1.2.0 was already patch-time verified on all 7 stocks; patch code is unchanged.)
- Honest status: clone device-test on my arm64-v8a Android 16 device is still pending — test in a clone first. If Manager still shows v1.2.0, remove and re-add the source, or clear Manager's cache, then refresh.

## v1.2.0 — first source-built integrated bundle (25 Dec 2026)

- One integrated `patches-1.2.0.mpp` (160 patches, 105 default ON) built from the Kotlin source in this repo by GitHub Actions CI (`buildAndroid`, run 51652332652, commit 64caa90), replacing the hand-assembled merged v1.1.0 bundle. Same patch names and per-patch defaults as v1.1.0.
- Exact CI artifact downloaded and verified: artifact `zee-morphe-patches-mpp` 4,089,578 bytes, sha256 `07a4b822e34e897191832fdb8b4a6b1f9bdfb450deb3641c36f2767497098105` (matches the GitHub artifact digest); `patches-1.2.0.mpp` 2,883,102 bytes, sha256 `525a3fa806be4e81720265c1e7db35a2231daa95bf9a5ceeaa9500f1b0e79563`.
- Patch-time verified with Morphe Desktop, defaults, no `--force`, unsigned, 0 failures: Brave 1.102.72 Monoarm64 60 applied (59 defaults + external-downloader selection, 2.0.5 defaults options file — hosts option required), Vivaldi 8.3.4192.96 23, 1DM 21.0 2, ADM 14.0.44 3, ARY PLUS 3.8.3 3, Beeper 4.70.2 6, Video Downloader 2.8.0 9 — matching merged v1.1.0 counts.
- Honest status: build/patch-time success is not runtime success. Clone device-test of v1.2.0 on my arm64-v8a Android 16 device is still pending; per-app legacy bundles were device-verified. Test in a clone first.
- `patches-list.json` / `patches-bundle.json` updated to 1.2.0. Some runtime extension `.mpe` files remain prebuilt upstream binaries — see `PREBUILT.md`.

## Userscripts audit — 24 Dec 2026

- Anti-Anti-Adblock 1.1.0, Anti-Adblock Wall 1.4.0, Move2Link+Siendu Cleaner 1.2.0: ChatGPT-refined set audited; genuine fixes integrated (double-onload, insertBefore shim, XHR terminal state, scope separation, ad-only meta-refresh), black-screen backdrop/shadow/content-hidden recovery retained.

## v1.1.0 — integrated bundle

- One compiled `patches-1.1.0.mpp` (160 patches, 105 default ON) merging Brave 2.0.7, Vivaldi 1.1.1, 1DM 1.0.3, ADM 1.0.2, ARY PLUS 1.0.1, Beeper 1.1.1, Video Downloader 1.1.1.
- Fixed `patches-bundle.json` download_url (was empty — Add to Morphe could not download).
- 16 duplicate patch names app-prefixed (Vivaldi:/ADM:) so selection/options do not clash.
- Patch-time verified defaults on all 7 target stocks without force: Brave 59, Vivaldi 23, 1DM 2, ADM 3, ARY 3, Beeper 6, Video 9; 0 failures.
- Verified on my arm64-v8a android 16 device (per-app bundles).

# Changelog

## v1.0.0 (2026-12-24)

First public release of the Zee Morphe Patches collection.

- Zee-Brave 2.0.7 (92 patches, 59 default ON) + external-downloader selection (60)
- Zee-Vivaldi 1.1.1 (40 patches, 23 default ON), Tier 1 + Tier 2 audit-fixed
- Zee-IDM 1.0.3, Zee-ADM 1.0.2 (64 parts device-confirmed)
- Zee-ARY-PLUS 1.0.1, Zee-Beeper 1.1.1, Zee-Video-Downloader 1.1.1
- Userscripts: anti-anti-adblock, anti-adblock-wall, move2link-siendu-cleaner

Runtime status: all bundles verified on my arm64-v8a android 16 device.
