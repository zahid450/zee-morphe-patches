# Brave Defaults Cleanup — 25 Dec 2026 (Zahid decisions)
> **Superseded decisions (25 Dec 2026, owner):** Brave Origin VPN switch **and** VPN library removal is the decision (`removeVpnLibrary` default ON; Rewards/News/Wallet/Leo preserved). Any earlier section below saying preserve VPN by default / default false is historical and superseded. Internal Anti-Adblock Wall Off patch removed; Brave native Shields retained. Safe Browsing OFF patch default ON. Current integration inventory: 158 patches / 101 default ON, Brave 70/57.



## DNS two patches — exact names, same work?
1. **SafeSearch Always Off (Secure DNS)** — writes Chromium prefs
   `dns_over_https.mode=secure` + `dns_over_https.templates` (was 3 resolvers:
   Cloudflare/Google/Quad9), write-once, respects user's own provider.
   Purpose: bypass network DNS that locks Google SafeSearch (forcesafesearch).
2. **Site Access (ECH + Resilient Secure DNS)** — two mechanisms:
   (a) ECH feature flags via CommandLine (EncryptedClientHello etc.) — unique,
   not DNS-pref writing; (b) DNS helper that upgraded the same
   `dns_over_https.templates` pref from the 3-resolver string to 8 resolvers.
Overlap: both wrote the SAME pref (`dns_over_https.templates`) — duplicate
ownership, order-dependent. Difference: SafeSearch set mode+templates
(write-once); Site Access only upgraded templates when mode already secure,
plus ECH flags.
**Resolution (single owner, both tasks):** one patch **SafeSearch Always Off +
Site Access (ECH + Resilient Secure DNS)** owns all three tasks: SafeSearch-off,
8 resilient unfiltered resolvers (AdGuard **unfiltered** subdomain), and ECH
feature hooks (applySiteAccessEch merged into owner execute, e171 runtime).
Separate Site Access patch removed. No function lost.

## Duplicates — exact names, same work?
Each pair = one Brave-dedicated patch + one shared Brave+Vivaldi patch, both
ON for Brave. Resolution: shared patch restricted to Vivaldi only (its
Brave compatibility target was stale 1.96.59); Brave keeps dedicated patch;
Vivaldi keeps shared patch. Nothing deleted, one per app.
1. **Disable Battery Status API** (Brave 1.102.72, hooks BatteryStatusManager
   onReceive) vs **Disable Battery Status API & OS Listener** (shared;
   same receiver fingerprint, answers spec-default status). Same mechanism.
2. **Block Motion Sensors** (Brave; PlatformSensorProvider.hasSensorType +
   PlatformSensor.create) vs **Sensor Privacy Guard** (shared;
   hasSensorType only). Overlap hasSensorType; Brave one is superset.
3. **Strip tracking parameters** (Brave 1.102.72; share/copy URL param strip)
   vs **Clean Share URL** (shared; share-intent + clipboard hooks, same
   utm/fbclid/gclid stripping). Same purpose, different hook points.

## Other decisions
- **Anti-Adblock Wall Off**: default OFF (opt-in). Userscript primary for
  Zahid; patch kept for patch-only users. Not deleted.
- **Social Embeds Blocked**: this patch was removed in the initial cleanup
  branch, but was restored on `fix/brave-patch-audit-2026-12-25` with its
  original default ON and helper ID 7 to preserve the existing feature.
- **Block Third-Party Cookies (cookie pref)**: general default OFF
  (SSO/payment/embedded-login breakage); opt-in.

## Counts
- Before: 160 patches / 105 default ON; Brave-compatible 75 / 64 default ON.
- After: **158 patches / 101 default ON**; Brave-compatible **70 / 57 default ON**
  (Social removed −1/−1, Site Access merged into owner −1/−1, Anti-Adblock OFF −1,
  Cookies OFF −1, shared-3 Brave compatibility removed −3 Brave/−3 defaults;
  Vivaldi unchanged).
- No premium/security patch removed or weakened.

## Master QC (inspect first)
- Battery: stock Brave 1.102.72 classes2.dex Lji1; onReceive registers=14,
  holder Lmi1;, status Lhi1; ctor() no-arg fields b:Z c/d/e:D. Shared
  spec-default logic expects ctor(I) — porting it to Brave would fail loud /
  crash-risk, so Brave keeps device-verified return-void; Vivaldi keeps
  spec-default. Unique-function merge NOT done here, documented honestly.
- Sensor: Brave Block Motion Sensors is superset (hasSensorType+create with
  JniRawPtr release); shared Guard hasSensorType only. No loss.
- Share: Strip tracking (clipboard+share-sheet+plain-text hooks) superset of
  Clean Share URL (share-intent+clipboard). No loss for Brave.
- ECH merge clash check: owner now extendWith e171 (same extension other
  Exp2 patches use, already merged in bundle); applySiteAccessEch hooks
  LibraryLoader only, no pref writes, no clash with SafeSearch helper
  (different class/method). DNS pref single writer now.
- The initial cleanup temporarily freed helper ID 7 by removing Social Embeds.
  The audit continuation restores that patch using the original helper ID 7;
  do not treat the historical count below as the post-restoration inventory.
- Compile/test-patch: CI branch build (local Gradle daemon socket blocked).
- CI branch build success (run 51686980497), artifact patches-list verified
  158/101, Brave 70/57, classes.dex present.
- QC caught unintended No Translate/Autofill Cloud default flip (shared
  2.0.5 comment string); restored ON, CI re-run success.
- Test-patch Brave 1.102.72 defaults (hosts patch disabled, its required
  hosts option not supplied in CLI test): exit 0, 54 applied, single-owner
  SafeSearch+ECH applied (ECH hooks loader/initialize verified in log).
- Test-patch Vivaldi defaults (hosts disabled same reason): exit 0,
  23 applied incl. Battery & OS Listener, Sensor Privacy Guard, Clean Share URL.
- Device/runtime test pending Zahid clone. Not merged, no release.


## Continuation update — 25 Dec 2026

The first integrated test branch had removed `Social Embeds Blocked`. That was not approved as a permanent feature deletion, so the patch implementation was restored on the Brave audit branch. It keeps the original FB/Twitter/LinkedIn embed preferences, `zahidSocialEmbeds` helper ID 7, and original default ON. A regression guard now checks that the patch remains in source. The 158 / 101 and 70 / 57 counts above describe the pre-restoration build only; the current branch must regenerate its inventory before any new counts are published.


## Correction / superseded note (2026-12-25, v2.1.6 head 4fc9ffe)

Earlier sections above describe an intermediate position and are superseded by Zahid's later decisions, which the code now implements: Brave Origin VPN switch **and** VPN library are removed (`removeVpnLibrary` default ON; Rewards, News, Wallet and Leo preserved), and `Social Embeds Blocked` is preserved with default **OFF** (not ON). Integration inventory: 158 patches / 101 default ON, Brave 70/57, CI run 51779718984 PASS on head 7a90bb1. Parser fixtures: exact integration Adobo and Blaze sources each 43/43 pass, zero regressions. Clone device test remains the runtime gate; main untouched, no merge/release without Zahid's approval.
