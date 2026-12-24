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
