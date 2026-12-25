# Brave Patch Audit and Safe Fixes — 25 December 2026
> **Superseded decisions (25 Dec 2026, owner):** Brave Origin VPN switch **and** VPN library removal is the decision (`removeVpnLibrary` default ON; Rewards/News/Wallet/Leo preserved). Any earlier section below saying preserve VPN by default / default false is historical and superseded. Internal Anti-Adblock Wall Off patch removed; Brave native Shields retained. Safe Browsing OFF patch default ON. Current integration inventory: 158 patches / 101 default ON, Brave 70/57.



## Baseline and scope

- Audit/fix base: `test/zee-brave-latest-2026-12-25`
- Base commit: `b2a9d177344d07671e8de1307a296bf9c951bf55`
- This is the integrated working branch containing the newer Brave defaults work, anti-adblock wall 1.5.3, and the later findings fixes. The published `main` / v1.2.1 inventory is not used as the current source baseline.
- This PR is limited to Brave patch source safeguards. It does not update the published version, release inventory, or the root `patches-list.json`.

## Fixes in this review branch

### 1. Mintegral class descriptor

Fixed the missing trailing semicolon in the `MBNewInterstitialHandler` DEX class descriptor. The old malformed descriptor could make that one SDK class lookup fail inside `runCatching`, leaving part of Mintegral coverage unapplied while allowing the aggregate ad patch to continue.

A source regression test now checks every Mintegral `Lcom/...` descriptor in both independent implementations: Adobo's `Disable mobile ads` path and Blaze's `Remove Ads Lite` path. The same missing semicolon existed in the second copy and has also been corrected.

### 2. Hosts Blocker standard hosts-file rows

The working branch already added whitespace/tab tokenization and multiple-domain support. The same remaining gaps existed in both the Adobo Hosts Blocker and the separate Blaze Remove Ads Lite parser:

- A non-loopback mapping address such as `192.0.2.1` at the start of a hosts-file row could be added to the blocklist as though it were a domain.
- Domain labels were checked for length, but not for DNS label syntax.

Both parsers now skip a valid IPv4/IPv6 mapping token when it precedes hostnames, and check that each label is non-empty, within the length limit, begins/ends with an ASCII letter or digit, and contains only letters, digits, or hyphens. Plain domain lists and URL entries remain supported. The Remove Ads Lite parser still preserves its path-scoped matching behavior.

### 3. Experimental NTP four-column branch selection

The old branch finder selected the first forward `if-nez` found after a nearby `move-result`, without proving that the branch tested the same register or that its target was beyond the grid-mode write.

It now requires:
- the branch to immediately follow the relevant `move-result`;
- the branch register to match the result register;
- the DEX branch target to resolve to an instruction after the grid-mode write; and
- exactly one matching branch.

The patch remains **experimental and default OFF**. This source fix does not certify it against every Stable/Beta/Nightly APK; a patch-time test against the exact stock APK is still required before recommending it for routine use.

### 4. Preserve Brave VPN by default

The `Remove Unused AI & VPN` patch had `removeVpnLibrary=true` by default. That zeroes `libwg-go.so`, the WireGuard backend, while Brave Origin can still expose the VPN feature. This creates a configuration where VPN may be visible but its backend has been removed.

The option remains available, but now defaults to **false**. XR/AR library cleanup remains enabled as before. A user can still explicitly opt into removing WireGuard, with a clear warning that Brave VPN will stop working.

### 5. Stop Unused Feature Wakeups — opt-in impact warning

The startup patch previously guessed the obfuscated field name `b` when no `java.lang.Boolean` field was found in `PartnerBrowserCustomizations`. The injected instruction writes a `Boolean` object field, so a guessed or ambiguous field reference could fail on another APK variant. The resolver now requires exactly one matching field and aborts patch-time with a useful error if zero or multiple candidates are found. This does not remove the optimization; it prevents unsafe application to an unverified layout.

### 6. Startup optimization — fail closed on missing initialized-field fingerprint

The patch is default OFF and its existing behavior is unchanged. Its previous description incorrectly said it only disables features already turned off by defaults. In fact, selecting it unconditionally disables the listed Brave VPN services/receivers, Playlist playback services, Leo Actor service, home-screen widgets, and the web-app package-cleanup receiver. The warning and source comments now describe those direct effects. This prevents users from assuming VPN, Playlist, or Leo remain usable when the patch is enabled.

### 7. Bookmark Speed Dial Tab field on Brave 1.102.72

The Bookmark Speed Dial patch previously looked for a `TabImpl` field in `BraveNewTabPageLayout`. The 1.102.72 target declares this field using the `Tab` interface instead. The patch now resolves the interface field with a unique type lookup and retains the extension's Tab interface bridge. The patch remains experimental/default OFF; exact APK patch-time verification is still required.
## Fixes already present in the working branch (not repeated here)

- Hosts Blocker whitespace/tab and multi-domain parsing.
- Battery Status API exact unique receiver match, with stock APK evidence recorded in source comments.
- Anti-Adblock Wall 1.5.3, mutation-based wall evidence, orphan-backdrop grace handling, alpha-aware backdrop filtering, and interactive-dialog protection.
- Anti-Adblock Wall standalone/package resource parity test.
- Anti-Anti-Adblock initialization markers and wrapper guards.

On PR #10 head `85f834bd1809c4070cbdde94f1baa30ec611e6ca`, all three CI workflows completed successfully: Userscript regression, Chromium wall-browser regression, and the Android MPP bundle build. The downloaded CI artifact was inspected directly: the `.mpp` contains 999 entries, including `classes.dex`, 15 `.mpe` extensions, and 133 patch-class entries. Its generated inventory reports **159 patches / 102 default ON**; filtering compatible package IDs for `com.brave.browser`, `com.brave.browser_beta`, and `com.brave.browser_nightly` gives **71 Brave-compatible patches / 58 default ON**. These are artifact-derived counts after Social Embeds restoration. A successful source build is not proof of patch-time compatibility or installed-device runtime behavior.

## Protected features and non-removal statement

This repair adds no patch deletions and removes no user-facing feature. No payment/billing, paid/Pro/Premium, entitlement, licensing, DRM, signing, certificate-trust, or Safe Browsing patch is deleted or weakened. The only security-adjacent source edit is a preservation fix in the native-bloat option: WireGuard removal now defaults OFF, while the explicit opt-in remains available. Brave Origin and all paid-entitlement-related code remain untouched.

The base working branch contained two separate changes documented in `docs/audit/BRAVE-DEFAULTS-CLEANUP.md` (archived there 25 Dec 2026): Site Access ECH/DNS ownership was consolidated into the SafeSearch patch (the DNS/ECH behavior is retained in the merged owner), and Social Embeds was removed. This repair branch has now restored the full `Social Embeds Blocked` patch and its original helper ID 7, with its original default ON, so that feature is present again. A fresh generated patch inventory is required to confirm the post-restoration counts. The Site Access consolidation remains a single-owner refactor, not a loss of its ECH or DNS behavior.

## Security and permission review

- **Disable Google Safe Browsing in WebView** remains present and default ON. It writes `android.webkit.WebView.EnableSafeBrowsing=false`, so the impact is on embedded Android WebView content; it does not turn off Safe Browsing in Brave's main browser engine. The patch description now makes that distinction and warns about the reduced WebView phishing/malware protection. Its availability and default were not changed.
- **Brave Privacy Permissions** remains present and default ON. Its permission inventory comment is based on Brave 1.101.63, while this branch's stable compatibility target is Brave 1.102.72. The option defaults are conservative for location/camera/microphone/Bluetooth/biometrics, but the target APK's actual manifest should be re-inventoried before release so newly added permissions or declarations are not missed.
- **Brave Origin** remains present and untouched. It alters subscription checks and unlocks Origin feature toggles for Rewards, News, Wallet, VPN and AI/Leo-related features. This is entitlement-sensitive code and needs dedicated runtime regression tests; no entitlement or licensing code was removed by this audit.
- **Stop Background Wakeups** remains default ON and forces `GooglePlayServicesChecker.shouldDisableBackgroundSync()` to true. This is not just a cosmetic wakeup reduction: it disables Chromium background sync behavior. Push delivery, PWA/web-app background sync, upload completion and deferred background tasks require clone-device testing. Keep the patch available; do not change its default without a separate approval.
- **Stop Promo Notifications** remains default ON. Source inspection confirms it returns immediately from Chromium `NotificationSchedulerTask.schedule(JJ)V`, in addition to disabling Brave Rewards onboarding and retention notification hooks. The scheduler hook is broader than the patch name/description suggests and may suppress ordinary scheduled notifications, not only promotions. The patch's current behavior is unchanged; this is a high-priority review item and should be tested with ordinary web push, download notifications, reminders and non-promotional notifications on a clone. Consider an opt-in/default-OFF change only after explicit approval.
- **Skip Welcome Screens** remains default ON. It forces `FirstRunStatus.getFirstRunFlowComplete()` to true, so fresh installs skip first-run, search-choice and onboarding flows. This may also alter code paths that use first-run completion as a gate; test fresh install, sync setup, default-browser prompts and telemetry initialization before release.
- **Brave Startup Performance Optimization** remains default ON. It skips OEM partner customization initialization, forces the partner homepage/delegate gates closed, and forces `isIncognitoDisabled()` to false. The latter means a partner-imposed Incognito restriction is bypassed; this is more than a startup-only optimization. Keep the patch unchanged for now, but document the privacy/policy effect and test the target APK before release.
- **Brave Origin** is entitlement-sensitive: its source changes subscription validation and exposes Origin feature toggles for Rewards, News, Wallet, VPN and AI/Leo. This audit did not modify it. Do not conflate preserving its source with certifying its entitlement behavior; it needs explicit authorization and dedicated tests before any change.
- **Spoof default proxy and DNS servers** remains default ON, but its own source comments explicitly state that neither target has been confirmed in an app actually decompiled by this project. The patch can legitimately find zero call sites and become a no-op; that is currently logged, but users should not assume it is active merely because it is selected. Validate exact call sites against stock Brave 1.102.72 and add patch-time evidence before claiming coverage.
- **Spoof install source** remains default ON and replaces installer provenance reads with `com.android.vending` (Google Play). This is an intentional identity/provenance spoof, not a privacy-only toggle. It was not changed; verify that users understand the effect and that no app-update, installer-integrity or account workflows are broken.

## Recommendations for the next review

1. **WebView Safe Browsing:** `Disable Google Safe Browsing in WebView` remains present and default ON. Its own description says it disables Google Safe Browsing checks. Keep the patch available, but consider making it opt-in/default OFF after explicit approval; this repair intentionally does not change it.
2. **Mintegral coverage reporting:** the child SDK lookups are individually wrapped in `runCatching`. The parent patch reports a partial count, but not the failing class names or exception details. Add per-class failure diagnostics and expected/applied target counts so a partially applied SDK patch can be investigated without treating optional SDK classes as hard failures.
3. **Hosts Blocker runtime fixtures:** exercise both Kotlin hosts parsers with IPv4 and IPv6 mapping rows, tabs, multiple aliases, plain domain lists, URL entries, comments, malformed labels, wildcard subdomain matching, and Remove Ads Lite path-scoped entries.
4. **NTP and Bookmark Speed Dial compatibility:** patch-time test both features on the exact supported Stable/Beta/Nightly stock APKs. Bookmark Speed Dial and NTP four-column tiles remain experimental/default OFF until their target fingerprints are proven on those APKs.
5. **Brave VPN:** verify VPN startup, connection, reconnect, and profile settings in a patched clone with the default option state.
6. **Stop unused feature wakeups:** this patch is default OFF, but when selected it disables Brave VPN, Playlist playback, Leo Actor, all listed home-screen widgets, and the web-app package-cleanup receiver. Its former description incorrectly implied those features were already off by default. The warning and comments are now explicit; test only after deciding those features are not needed.
7. **Broad default-ON behavior:** review `Stop Promo Notifications`, `Stop Background Wakeups`, `Skip Welcome Screens`, and `Brave Startup Performance Optimization` against their actual effects above. No defaults were changed in this audit because that would alter the user's existing patch configuration without approval.
8. **Proxy/DNS spoof evidence:** verify that at least one intended call site exists in the target Brave APK; if none exists, clearly surface the no-op result to users rather than implying the protection is active.
9. **Install-source spoof:** keep it separate from ordinary privacy toggles and test installer/update/integrity-dependent workflows.
10. **Entitlement-sensitive behavior:** keep Brave Origin isolated for a separate review; preserve all related source and paid-feature code unless the user explicitly authorizes a specific change.
11. **Security-sensitive defaults:** retain the corresponding patches and options; review any proposal to change their defaults separately rather than removing source or runtime components.

## Validation limits

- The Node source regression tests cover the explicit source invariants added by this PR; they are not a substitute for executing the Kotlin parser against fixtures.
- The integrated working branch had passing userscript and headless Chromium wall regression workflows.
- The latest Android MPP build passed and the exact artifact was inspected. Patch-time tests against the current Brave stock APK and Android clone-device runtime tests remain required before release.
- The two Kotlin Hosts Blocker implementations still have source-invariant checks rather than executable Kotlin parser fixture tests; add real fixtures for IPv4/IPv6 hosts rows, tabs, aliases, URLs, malformed DNS labels, wildcard matching and path-scoped rules.
- CI test jobs run `tests/*.test.cjs` and the separate wall-browser fixture. They do not validate the full set of 71 Brave-compatible patches against stock APK bytecode.


## Correction / superseded note (2026-12-25, v2.1.6 head 4fc9ffe)

Earlier sections above describe an intermediate position and are superseded by Zahid's later decisions, which the code now implements: Brave Origin VPN switch **and** VPN library are removed (`removeVpnLibrary` default ON; Rewards, News, Wallet and Leo preserved), and `Social Embeds Blocked` is preserved with default **OFF** (not ON). Integration inventory: 158 patches / 101 default ON, Brave 70/57, CI run 51779718984 PASS on head 7a90bb1. Parser fixtures: exact integration Adobo and Blaze sources each 43/43 pass, zero regressions. Clone device test remains the runtime gate; main untouched, no merge/release without Zahid's approval.
