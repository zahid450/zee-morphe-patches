# Runtime test matrix — non-Brave audit (2026-12-25)

Device: Realme C85 4G (RMX5566), Android 16. Clone installs only; record pass/fail per row.
Source-fixed items still need these runtime rows before merge/release approval.

## Per-app evidence (SHARED-03)
| App | Package | Version | versionCode | Type | ABI | minSdk | Evidence |
|---|---|---|---|---|---|---|---|
| Vivaldi | com.vivaldi.browser | per Constants targets | per target | APK | arm64 | — | inventory 38 patches/23 ON (VIV-10) |
| Video Downloader | video.downloader.videodownloader | 2.8.0 | — | APK | arm64 | — | device-verified 1.1.1, YT blocked accepted |
| Beeper | com.beeper.android | 4.70.2 | 1744169600 | APK | — | — | login/patches device-verified 1.1.1 |
| 1DM | idm.internet.download.manager | 20.0 + 21.0 | per version | splits | arm64 | 32 | 21.0 device 64 parts; 20.0 patch-time only |
| ADM | com.dv.adm | 14.0.44 | 140044 | splits | arm64 only (ADM-01) | — | device 64 parts |
| ARY PLUS | com.release.arylive | 3.8.3 | 183 | APK universal | all | 24 | 1.0.0 device OK; 1.0.1 runtime pending |

Signer + exact stock SHA-256: record at integration time from genuine stock files (pending).

## Vivaldi (VIV-04/06/07/09)
- [ ] Push/web-push/reminders/download notifications with notification patch ON vs OFF
- [ ] Telemetry both ON: startup, crash reporting, Firebase, push, install-referrer
- [ ] Default-browser: Android role unchanged, external links open correctly
- [ ] navigator.getBattery() resolves; motion/orientation APIs; video playback
- [ ] DelayedPref: regular + Incognito profiles; unknown-shape logcat skip (VIV-08)
- [ ] Start Page tiles/bookmarks/favicons/wallpaper picker after Resource Slimmer

## Video Downloader (VID-04/05)
- [ ] Fast multi-thread WITHOUT Unlock Premium: actual parts <50MiB and 50MiB+ (VID-04)
- [ ] Clean install, upgrade over stock, clone, launch, downloads, HLS seek
- [ ] Notification permission, external VIEW intents, download intents, restart

## Beeper (BEE-01..05)
- [ ] Cold start, login, account refresh, logout/re-login, multi-account/bridge limits, freebie actions, update, reinstall (client UI vs server-accepted separately)
- [ ] Clone: Facebook share/content-provider authority (BEE-02 known limitation)
- [ ] GmsCore: MicroG RE present/missing × Play services present/missing × sign-in-only ON/OFF, push, credential picker, clone/non-clone
- [ ] Screenshots/recording/recents/passkey/QR/shared-note per protected screen
- [ ] Experimental combos with GmsCore + clone

## 1DM / ADM (IDM-01/02, ADM-02/03)
- [ ] 1DM 20.0 and 21.0 separately: ads cold start/banner/tabs/interstitial/resume; 32 downloads/64 parts actual; partial downloads unchanged; configured vs selected vs actual parts
- [ ] ADM: premium dialogs/purchase/Telegram links not suppressed; 3G/Wi-Fi/all sliders, per-download editor, torrent settings, persistence after restart

## ARY PLUS (ARY-01/02/03)
- [ ] Residual MobileAds/AdExperience startup+network measured, reported honestly
- [ ] Launch/playback/account/remote on genuine 3.8.3; future version = re-audit
- [ ] Launcher/recents/app-info/localized labels after branding; Original = no change

## Shared (SHARED-04)
- [ ] Universal Telemetry + Background Sync Purge (default OFF, keep) combined with app telemetry/sync patches: no masking/duplication

## Brave behavioural checks — v2.1.9 candidate (pending, ChatGPT deep audit 25 Dec 2026)
Clone-device runtime only; none of these is claimed passed yet.
- [ ] Stop Promo Notifications: ordinary scheduled notifications still fire (not only promo notifications suppressed) — patch returns early from Chromium `NotificationSchedulerTask.schedule()`
- [ ] Stop Background Wakeups: web push, background sync and deferred downloads still work with `shouldDisableBackgroundSync()` forced true
- [ ] Startup optimization: Incognito opens/works and fresh-install behaviour is sane (`isIncognitoDisabled()` forced false, partner customization gates suppressed)
- [ ] Safe Browsing: embedded WebView behaviour with Disable Google Safe Browsing in WebView default ON; security trade-off warning retained in README
- [ ] Brave Origin: entitlement-sensitive native preference/policy-gatekeeper modifications reviewed separately before merge; do not treat as cosmetic
- [ ] Hosts parsers: executable fixture tests exist locally (Adobo exact source 43/43, Blaze exact source 43/43, 25 Dec 2026, zero regressions); repo CI currently checks source patterns — add executable fixtures to CI as follow-up
