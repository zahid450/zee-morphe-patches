## v2.1.9 — integrated release (25 Dec 2026)

- One integrated `patches-2.1.9.mpp` (158 patches, 101 default ON; Brave-compatible 70, 57 default ON) for Brave, Vivaldi, 1DM, ADM, ARY PLUS, Beeper and Video Downloader, built from source in CI on main commit `5565022158e13109b235b0cbb0f654a8be963576` (merge of PR #16, source-built e171 runtime from PR #14 on latest main).
- CI: Build patches bundle run 51809910698 and Regression tests run 51809910620 both succeeded on the exact main head. Exact CI artifact `zee-morphe-patches-mpp` (id 17857433966, 3,594,024 bytes, sha256 `9e67375f40552acb400e63cb0e8736db1cd30f7dbd05b5aa6627fd8c57a99acf`) downloaded and verified; `patches-2.1.9.mpp` is 3,718,302 bytes, sha256 `03faa3acbedc63b1e1179aec6033a740132360430a267789d245fba5610c0c5d`, 997 entries including `classes.dex` and exactly one source-built `extensions/e171.mpe`.
- Includes finalized PR #10 Brave repairs, defaults cleanup (Social Embeds Blocked default OFF, Block Third-Party Cookies default OFF, single-owner SafeSearch-off + ECH + resilient Secure DNS, duplicate patches one per app), Bookmark speed dial fix for Brave 1.102.72, Hosts parser and release-workflow security fixes, and owner decisions: Brave Origin VPN switch/library removed, Disable Google Safe Browsing in WebView default ON, internal Anti-Adblock Wall Off patch and Move2Link/Siendu cleaner removed (Brave native Shields remain).
- Owner clone-device test reported before release; ECH trace included `sni=encrypted`. Build/patch-time success is not runtime proof for every app/selection — test unfamiliar combinations in a clone first.
- Some runtime extension `.mpe` files remain prebuilt upstream binaries — see `PREBUILT.md`. e171 is now source-built.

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
