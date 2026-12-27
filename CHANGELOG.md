## Unreleased — current `main` source update (updated 27 December 2026)

> **Status:** These changes are committed to `main` but are not yet included in a newly published release. The latest published release remains [v2.1.9](https://github.com/zahid450/zee-morphe-patches/releases/tag/v2.1.9). Do not treat the main-branch inventory below as the contents of the v2.1.9 download.

### Current source inventory
- The generated `patches-list.json` on `main` contains **261 patches**: **172 enabled by default** and **89 disabled by default**.
- This is a net increase of **103 patch definitions** over the 158-patch v2.1.9 release inventory: 71 additional default-ON entries and 32 additional default-OFF entries.
- The inventory contains **34 universal patches**, all disabled by default.
- App coverage is **60 app/app-family entries across 61 Android package IDs**. Brave stable, Beta and Nightly are represented as separate package targets.
- The detailed app-by-app patch totals and defaults are maintained in [README.md](README.md) and the generated [patches-list.json](patches-list.json).

### Imported patch source and maintenance
- Imports 176 Kotlin source files from the New-patches (mightymich) collection; the resulting generated inventory adds 103 patch definitions relative to v2.1.9.
- Renames imported package namespaces and patch-facing identifiers from `mightymich` to `app.zee.patches`, including preferences, string keys and icon assets.
- Adds the upstream GPLv3 attribution/notice in [NOTICE](NOTICE).
- Migrates 99 imported patch files from deprecated `bytecodePatch`, `resourcePatch` and `rawResourcePatch` builders to Morphe Patcher 2.9.1's `patch()` API.
- Adds shared instruction-text helpers and fixes brittle `Instruction.toString()` checks in several imported patches.
- Replaces unsafe non-null method lookups with `methodOrNull` handling in affected patches, and adds targeted register/null guards to reduce crash risks.
- Removes an unused empty Scoreboard Compatibility stub that contained no patches.
- Uses `gradle.properties` as the single bundle version source in `patches/build.gradle.kts` (`cea14cb`).
- Corrects generated patch metadata instructions in `patches/src/main/kotlin/util/PatchListGenerator.kt` (`ab2c862`).
- Enlarges and emphasizes the **Add to Morphe** button (`assets/add-to-morphe.svg`) and updates README presentation (`fa843c2`, `cdefe1f`).

### Verification recorded on latest main commit
- Inventory verified again on 27 December 2026 against `patches-list.json`: 261 patches, 172 default ON. Documentation/presentation audit recorded in `docs/audit/PROFESSIONAL-AUDIT-2026-12-27.md` (branch, pending owner review).
- GitHub Actions **Build patches bundle** and **Regression tests** completed successfully on the 261-patch main branch (`4e092d5` recorded `:patches:generatePatchesList`, `:patches:checkAndroidApi` and `:patches:buildAndroid` passing with 261 patches, 172 default ON, 34 universal patches and `classes.dex` present).
- These are source/build/regression checks. They do **not** establish that every imported patch has been tested against its listed APK version or run successfully on a physical Android device. New and imported patches require patch-time and runtime validation before being described as fully verified or included in a release.

---

## v2.1.9 — integrated release (25 December 2026)

### Highlights
- Consolidates patches for **Brave, Vivaldi, 1DM, ADM, ARY PLUS, Beeper and Video Downloader** into one Morphe Manager-compatible `.mpp` bundle.

> **Tested Brave build:** Brave **1.102.72** (Chromium 160.0.8195.60), `BraveMonoarm64.apk`, downloaded from the official [Brave v1.102.72 GitHub release](https://github.com/brave/brave-browser/releases/tag/v1.102.72). This is a GitHub release build; it should not be interpreted as a Google Play Store rollout status. For the tested result, download that specific Monoarm64 build from Brave's GitHub releases. `Bravearm64Universal.apk` is untested with this bundle.

- The published v2.1.9 bundle contains **158 patches**, with **101 enabled by default**. This is the historical release inventory; later additions are documented in the Unreleased section above.
- Builds the e171 runtime extension from source in this repository. Other prebuilt runtime inputs are documented in [PREBUILT.md](PREBUILT.md).

### Included changes
- Integrates the finalized Brave repairs, including the bookmark speed-dial fix for Brave 1.102.72, Hosts parser corrections and default-setting cleanup.
- Keeps **Social Embeds Blocked** and **Block Third-Party Cookies** disabled by default.
- Keeps **Disable Google Safe Browsing in WebView** enabled by default. This disables Safe Browsing checks in Android WebView content; it does not change Safe Browsing in Brave's main browser engine. This is a deliberate security trade-off.
- Removes the internal **Anti-Adblock Wall Off** patch and the **Move2Link/Siendu Cleaner** userscript. Brave's native Shields remain unchanged; use Chrome for sites that block access because of anti-adblock detection.
- Removes the Brave Origin VPN switch and its associated library; Rewards, News, Wallet and Leo are retained.

### Build and verification
- Source commit: [`5565022`](https://github.com/zahid450/zee-morphe-patches/commit/5565022158e13109b235b0cbb0f654a8be963576) (PR #16).
- GitHub Actions build [#51809910698](https://github.com/zahid450/zee-morphe-patches/actions/runs/51809910698) and regression tests [#51809910620](https://github.com/zahid450/zee-morphe-patches/actions/runs/51809910620) passed for that commit.
- The published bundle contains `classes.dex` and exactly one source-built `extensions/e171.mpe`. The CI artifact and published file were downloaded and SHA-256 verified; the exact values are recorded in [the provenance file](bundles/patches-2.1.9.provenance.json).
- Owner-reported clone-device testing was completed before publication on an arm64-v8a Android 16 device; the reported ECH trace included `sni=encrypted`. This is not a claim that every app, device or patch combination has been runtime-tested.

### Compatibility and safety
- Recorded patch-time target versions are listed in [README.md](README.md). Compatibility with other app builds is not guaranteed.
- Back up app data and test unfamiliar patch combinations in a clone before applying them to a primary installation.
- Some runtime extension files remain prebuilt upstream binaries; see [PREBUILT.md](PREBUILT.md) for the inventory and provenance.

---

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

## Userscripts audit — 24 December 2026

- The Anti-Anti-Adblock, Anti-Adblock Wall and Move2Link/Siendu Cleaner scripts were reviewed as a historical audit. The later v2.1.9 integration decision supersedes that candidate set: the internal Anti-Adblock Wall Off patch and Move2Link/Siendu Cleaner are not part of the release. Brave's native Shields remain the supported ad-blocking path.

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
