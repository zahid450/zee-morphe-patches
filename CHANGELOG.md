# Changelog

## Repository presentation and documentation — 25 Dec 2026

- Reworked the README into a clearer project overview with quick-start instructions, supported-app table, source/build details, testing boundaries and troubleshooting guidance.
- Replaced the old emoji banner with a lightweight, scalable SVG design.
- Corrected the distinction between the published integrated 1.1.0 bundle and the Gradle source project configured for 1.2.0.
- Clarified that CI build success, patch-time verification, device runtime testing and browser regression checks are separate forms of evidence.
- Added a warning that legacy ARY PLUS and Beeper entries need an access-control / entitlement scope review before they are recommended. This documentation change does not alter or rebuild published bundles.

## Userscripts fixes — 24 Dec 2026

- Anti-Adblock Wall 1.4.1: reset the per-sweep wall-removal state; inspect orphan full-screen backdrops before removal; only remove a detected backdrop during content restoration after a wall signal.
- General Anti-Anti-Adblock 1.1.1: restore the missing initialization guard and add idempotence markers to XHR wrappers.
- Added structural regression tests and a browser fixture/manual checklist for black-screen recovery and legitimate-modal preservation. Browser/device verification remains pending.

## Userscripts audit — 24 Dec 2026

- Anti-Anti-Adblock 1.1.0, Anti-Adblock Wall 1.4.0, Move2Link+Siendu Cleaner 1.2.0: reviewed the scripts for lifecycle, compatibility and scope issues; documented fixes and remaining browser-test requirements.

## v1.1.0 — integrated bundle

- One compiled integrated bundle, patches-1.1.0.mpp: 160 patches / 105 default ON, combining Brave 2.0.7, Vivaldi 1.1.1, 1DM 1.0.3, ADM 1.0.2, ARY PLUS 1.0.1, Beeper 1.1.1 and Video Downloader 1.1.1.
- Fixed the patches-bundle.json download_url, which had been empty and prevented Add to Morphe from downloading the bundle.
- Prefixed duplicate patch names with their app labels so patch selection and options do not clash.
- Patch-time verification: default selections applied to the seven target stock app builds without force; the release record reports zero patch failures.
- Runtime testing was recorded for per-app builds on an arm64-v8a Android 16 device. This does not establish runtime verification of the integrated bundle itself.

## v1.0.0 — first public per-app release (24 Dec 2026)

- Published the initial Brave, Vivaldi, 1DM, ADM, ARY PLUS, Beeper and Video Downloader patch bundles.
- Included the first versions of the Brave userscripts.
- 1DM / ADM download splitting and app-specific runtime notes are documented in the corresponding release records.
