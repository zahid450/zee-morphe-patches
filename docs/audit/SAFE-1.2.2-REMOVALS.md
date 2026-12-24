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

1. Run generatePatchesList followed by buildAndroid and confirm classes.dex exists.
2. Inspect the resulting MPP: verify no signature/proteus MPE, no excluded patch names/classes, and no duplicate/missing resources.
3. Check the generated patch list count/defaults and every dependency after exclusions.
4. Patch-test the supported target APK stocks (defaults, no --force) and compare expected patch counts.
5. Test patched clones on Android 16 arm64: startup, login/account state, downloads, privacy settings, push/GmsCore, userscript wall fixture, Vivaldi and Beeper flows.
6. The anti-adblock userscript 1.5.1 is now synchronized between root source and the bundle resource and has Node + MPP CI coverage. Actual Brave website behaviour still requires the manual Android clone fixture/site test.

The Brave e171 runtime is now a source-built Gradle module in this candidate. Its compile-only Chromium stubs were verified absent from the PR #5 DEX class definitions. The same module configuration is carried into this candidate and must be re-verified by its own CI.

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
- GmsCore support: reviewed the source-built `GmsCoreSupport.java`; no purchase/licence/signature spoofing was found in the inspected source.
- e171: source-built in this candidate. PR #5 built the module successfully and DEX class-definition inspection confirmed the compile-only Chromium Profile stubs were absent. The candidate's own build must still re-verify this.
- Other remaining upstream `.mpe` files and native libraries are still prebuilt, and their full source is not vendored here. A DEX/class-name/string scan did not show the audited bypass class patterns in the remaining candidates, but that is not equivalent to a complete source audit or a formal security proof. See `PREBUILT.md`.

## Candidate verification record

- Wall userscript Node regression workflow: passed on candidate head `f7bf9228abb11bf47b1eee0332ddc9429f56c879`.
- Wall userscript parity is asserted by the regression suite; both source and bundled resource report version 1.5.1.
- The candidate PR's full `.mpp` build and exact-artifact inspection are still required. Do not treat previous PR6/PR5 artifacts as the final candidate artifact.
- Patch-time tests against current supported APK stocks and Android 16 arm64 clone/device runtime tests have not yet been performed for this candidate.
