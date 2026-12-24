# Safe v1.2.2 candidate — audit removals and verification gates

Status: **draft candidate only; not released and not for installation yet**.

Base: current released v1.2.1 (ec0517806ea4b773a4cedd7bd544f424c4995878).

## Why this candidate exists

The v1.2.1 source inventory included patches that crossed from privacy, UI or compatibility behaviour into paid-entitlement, licensing, signing/integrity, payment-system or environment/security-control bypass. The safe candidate removes those capabilities rather than merely setting them OFF; an OFF patch was still compiled into the source bundle.

## Excluded source capabilities

- ARY PLUS PairIP / Play licence-dialog bypass.
- Beeper Plus/Premium unlock and client-side lapsed-account disabling; also removed the Beeper upgrade/lapsed-banner concealment patch.
- Brave Origin subscription predicates/tokens forced to active.
- Video Downloader Remove Ads purchase-state unlock and its dependent signature-spoof requirement. The separate popup-blocker patch is retained without that dependency.
- App signature / certificate spoofing for Heval, Kveld, Proteus and Video Downloader.
- Signature and certificate-spoof runtime payloads signature.mpe and proteus.mpe.
- Widevine / DRM security-level spoofing.
- Screenshot-protection removal.
- User-installed CA trust with pin override, Play Billing neutralization and the unused BillingHookHelper.
- Install-source, emulator, USB-debugging, VPN, installed-VPN-app, network-interface-MTU, proxy/DNS and VPN telemetry spoofing.
- PairIP string-logger helper and Firebase certificate-hash spoofing helper.

## Preserved intent

Ordinary privacy reductions, ad/tracker removal, UI customization, performance settings, download features, userscript management, and app compatibility patches remain where they do not emulate paid purchases, licensing, signatures, or security/environment state.

## Important user-visible behaviour

Some retained settings patches write profile preferences that do not revert when the patch is later unticked. Their descriptions/documentation must be treated as part of the feature: users may need to reverse those settings in the app itself. Permission-removal options are opt-in and can break app functionality. Test in clones.

## Verification still required

Automated gates are complete for the current candidate:
1. Node userscript regression suite passes and verifies source/resource byte parity.
2. Headless Chromium fixture passes 8/8, including the synthetic Siendu cleaner scenario.
3. Gradle generatePatchesList and buildAndroid pass; classes.dex verification passes.
4. The exact final MPP and its DEX/MPE payloads were inspected; inventory and hashes are recorded below.

Still required before release:
1. Patch-time test the supported target APK stocks (defaults, no --force) and compare actual applications/failures with the 129-patch inventory.
2. Test patched clones on Android 16 arm64: startup, login/account state, downloads, privacy settings, GmsCore-independent push behaviour, userscript wall fixture, Vivaldi and Beeper flows.
3. On a Brave clone, test the actual affected live wall site and complete the Move2Link/Siendu flow with the dedicated cleaner enabled. Wait for the site timer and verify Proceed/final navigation remain intact; the Chromium case is synthetic and does not verify the live site.

The Brave e171 runtime is source-built in this candidate. Its final MPE has the four runtime helpers plus generated R entries, and no compile-only Chromium Profile/ProfileManager or Android stub classes.

The root `patches-list.json` and `patches-bundle.json` intentionally still describe published v1.2.1. They must only be regenerated/retargeted when a reviewed v1.2.2 release is actually approved; the candidate's generated 129/87 patch list is inside the CI artifact.

No release tag, GitHub release, or update to the published v1.2.1 branch is made by this candidate branch.


## Additional audit findings and cleanup

- Removed WebView Safe Browsing disabling and developer-options/USB-state masking.
- Removed the Kveld extension payload after DEX inspection found a compiled `SpoofSignaturePatch` helper alongside the Play Store update helper. The only source consumer of that runtime module was removed as well.
- Removed the RU extension payload after DEX inspection found its `VpnMask` helper; the remaining unused VPN instruction-flow helper was removed.
- Removed Vivaldi's unused `VpnMask` and `WindowMask` runtime classes after their corresponding Vivaldi patches were removed.
- Removed Video Downloader's premium-coupled fast multi-thread part expansion. Retained HLS seeking, manifest cleanup, notification-popup cleanup and popup blocking without signature-spoof dependencies.
- SafeSearch/DoH override patches are default OFF in Brave and Vivaldi, with descriptions warning that they may override family, school or network content-filtering policies. These settings write preferences once and do not automatically restore them when unticked.
- The anti-adblock wall 1.5.1 script is byte-identical in `userscripts/` and `patches/src/main/resources/`; a Node test enforces parity.

## Opaque upstream extension review limits

- Heval Controls: checked the upstream source for its feature registry and settings logic. Its DEX "premium" string maps an icon name to a star; it is not a purchase or entitlement gate. The upstream source is public but is not yet vendored into this repository.
- Beeper GmsCore/MicroG support: removed. Source inspection found it wrote the original Beeper signing SHA-1/package name to MicroG RE manifest metadata (`SPOOFED_PACKAGE_SIGNATURE`), which is signature spoofing even though the patch is intended for FCM compatibility.
- e171: source-built in this candidate. PR #5 built the module successfully and DEX class-definition inspection confirmed the compile-only Chromium Profile stubs were absent. The final candidate artifact re-verifies this: e171 contains the four runtime helpers plus generated R, with no Profile/ProfileManager or Android stub classes.
- Other remaining upstream `.mpe` files and native libraries are still prebuilt, and their full source is not vendored here. A DEX/class-name/string scan did not show the audited bypass class patterns in the remaining candidates, but that is not equivalent to a complete source audit or a formal security proof. See `PREBUILT.md`.

## Candidate verification record

- Latest candidate PR head: `08a808e732c1d67a6e219bb18cb19ae0c5b56bdb` (PR #9).
- PR CI run #51689185790 (#98): Node userscript regression tests passed; root script and bundled resource byte-parity check passed at version 1.5.1.
- PR CI run #51689185820 (#67): headless Chromium wall fixture passed 8/8, including the dedicated synthetic Siendu cleaner case that keeps the Proceed control visible.
- PR CI run #51689185769 (#95): patch-list generation, `:patches:buildAndroid`, and the explicit `classes.dex` verification passed.
- Exact final candidate MPP: `patches-1.2.2.mpp`, **3,090,346 bytes**, SHA-256 `53f6fb8a6b102875ef90f9ed74a84ee67bd73fbced311858c226ae5666714387`.
- MPP contains **862 archive entries**, `classes.dex` (1,834,920 bytes), and DEX header `class_defs_size=1332`.
- Generated patch inventory: **129 patches / 87 default ON**.
- Runtime MPE count: **10** — blue, brave, bravemonkey, e171, exacttimes, exp2b, Vivaldi `extension.mpe`, hevalcontrols, videodownloader and zahid-exr. No `gmscore.mpe`, `signature.mpe`, `proteus.mpe`, `kveld.mpe` or `ru.mpe`.
- The exact `classes.dex` contains no `SPOOFED_PACKAGE_SIGNATURE`, `SPOOFED_PACKAGE_NAME` or `BEEPER_SIGNATURE_SHA1` strings. Class-definition scans across the MPP and all 10 MPEs found none of the audited PairIP, premium-entitlement unlock, signature-spoof, VPN-mask, Widevine/DRM-spoof, Play-Billing-neutralization or certificate-bypass classes.
- e171 MPE has its four runtime helpers plus generated `R` entries and no compile-only Chromium `Profile`/`ProfileManager` or Android stub classes. Vivaldi MPE has no `VpnMask`/`WindowMask`.
- Heval Controls remains prebuilt. Its upstream source was inspected: the DEX string `premium` is an icon key mapped to a star by `Icons.java`, not a purchase/entitlement gate. The upstream source is not vendored, so it is not claimed to be fully source-reproducible.
- Other remaining upstream MPEs/native libraries are still prebuilt; DEX/class-name scans are not equivalent to full upstream source audits or a formal security proof. See `PREBUILT.md`.
- Important scope: the Siendu browser case uses an intercepted synthetic `def.siendu.com` fixture, not the live website. Live-site/network/timer/final-token behaviour remains unverified.
- Patch-time tests against the supported stock APKs and Android 16 arm64 clone/device runtime tests have **not** been performed for this candidate. Do not tag or release until those manual gates pass.

## Beeper GmsCore signature metadata removed

The optional Beeper GmsCore support patch was default OFF, but its shared patch helper wrote the original Beeper signing SHA-1 and package name into MicroG RE manifest metadata (the MicroG `SPOOFED_PACKAGE_SIGNATURE` / `SPOOFED_PACKAGE_NAME` mechanism). This is a compatibility path for FCM on re-signed Beeper builds, not a Beeper Premium unlock, but it is still signature spoofing. To keep the safe candidate free of signature-spoofing capabilities, the Beeper GmsCore patch, shared helper sources, SHA-1 fingerprint, Java runtime helper and `extensions/gmscore.mpe` module were removed. Beeper itself remains supported; MicroG-based push compatibility is no longer offered by this candidate.

## Residual DEX strings classified

The exact MPP's DEX string scan also found three strings that initially looked concerning. Their owners and source definitions were checked:

- **Moises / PairIP wording** is in `zahid.dmoniak.patches.shared.Constants`, in the `COMPATIBILITY_MOISES` display description for package `ai.moises`. It states that v2.72.0 is the recommended target and versions 2.73+ are protected by Google Play PairIP. It is compatibility metadata only; the candidate patch list has no registered patch targeting `ai.moises`. No PairIP/Play licence check patch for Moises is included.
- **Table Notes / entitlement field wording** is in `zahid.proteus.patches.shared.Constants`, in the `TABLE_NOTES_COMPATIBILITY` description for package `vivekagarwal.playwithdb`. The string says the app's R8 field names were verified at patch time. The generated candidate patch list contains no patch targeting that package, so this is an unused compatibility description, not an entitlement override patch in the candidate.
- **`com.psiphon3.subscription`** is the package-name field of the `PSIPHON_COMPATIBILITY` metadata object for Psiphon Pro. The generated candidate patch list contains no patch targeting that package. The separate Psiphon mention in Site Access is only in the description's list of VPN/tunnel examples.

- **SHAREit Premium** and **Zutobi / Driver License** strings are also in the same Proteus `Constants` compatibility metadata object (`SHAREIT_COMPATIBILITY`, `DRIVERLICENSE_COMPATIBILITY`). Their package names are `shareit.premium` and `com.driverlicenseapp`; the generated 129-patch inventory has no patch targeting either package. These are app labels/package metadata, not a purchase unlock or driving-licence bypass.
- **Safe Browsing** DEX string `safebrowsing.scout_reporting_enabled` is a preference key. The remaining patch disables Scout reporting only; it does not switch off Google Safe Browsing protection. The separate WebView Safe Browsing-disable patch was removed.

These strings are therefore metadata only in this candidate; they do not correspond to included patches that alter those apps' licences, subscriptions or entitlements.
