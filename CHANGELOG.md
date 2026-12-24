## Userscripts fixes — 24 Dec 2026

- Anti-Adblock Wall 1.4.1: reset the per-sweep wall-removal state; inspect orphan full-screen backdrops before removal; only remove a detected backdrop during content restoration after a wall signal.
- General Anti-Anti-Adblock 1.1.1: restore the missing initialization guard and add idempotence markers to XHR wrappers.
- Added structural regression tests and a browser fixture/manual checklist for black-screen recovery and legitimate-modal preservation. Browser/device verification remains pending.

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
