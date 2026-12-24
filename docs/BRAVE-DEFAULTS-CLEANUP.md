# Brave Defaults Cleanup — 25 Dec 2026 (Zahid decisions)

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
**Resolution:** SafeSearch patch is now single DNS owner with all 8 resilient
unfiltered resolvers merged in (AdGuard **unfiltered** subdomain, not the
ad-blocking default). Site Access renamed **Site Access (ECH)**, DNS helper
removed, ECH kept. No function lost.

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
- **Social Embeds Blocked**: REMOVED entirely (FB/Twitter/LinkedIn embed
  prefs; breaks Facebook/Instagram login/embed flows).
- **Block Third-Party Cookies (cookie pref)**: general default OFF
  (SSO/payment/embedded-login breakage); opt-in.

## Counts
- Before: 160 patches / 105 default ON; Brave-compatible 75 / 64 default ON.
- After: **159 patches / 102 default ON**; Brave-compatible **71 / 58 default ON**
  (Social removed −1/−1, Anti-Adblock OFF −1, Cookies OFF −1, shared-3 Brave
  compatibility removed −3 Brave patches/−3 Brave defaults; Vivaldi unchanged).
- No premium/security patch removed or weakened.
