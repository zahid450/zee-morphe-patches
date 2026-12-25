# Integration CI evidence — 25 Dec 2026

- Branch: `integration/final-2026-12-25`
- Inventory: version 2.1.9, 158 patches / 101 default ON; Brave 70/57, Vivaldi 38/23, Beeper 10/6, Video Downloader 10/9, ADM 3/3, ARY PLUS 3/3, 1DM 2/2
- Vivaldi breakdown recount from generated `patches-list.json`: 38 Vivaldi-compatible = 36 Vivaldi-only + 2 also Brave-compatible (Locale PAK Slimmer, Skip First Run); defaults 23 = 21 Vivaldi-only + 2 shared. Earlier 33 + 5 wording was wrong and is corrected in `docs/audit/VIVALDI-AUDIT-NOTES-2026-12-25.md`.
- Safe Browsing OFF patch default ON; internal Anti-Adblock Wall Off patch absent (removed by owner decision); Brave native Shields retained
- Regression tests: 16/16 pass
- Test-patch Brave 1.102.72: 92 applied, 0 failed (with hosts file option)
- Previous code-identical build head 7a90bb1: CI run 51779718984 PASS, bundle SHA-256 b2594b43906283deeb4beebdf866c9165ac21695c123220745e1a9beea7a6a8a

## Exact-head Android builds (verified via GitHub API, 25 Dec 2026)

- Head `8c9b090fc3b6100199321453c86fd0eaa66cdd11`: Build patches bundle run 51783045223 — success
  https://github.com/zahid450/zee-morphe-patches/actions/runs/51783045223
- Head `f4373a51b8db54304c0739e11190ea1d279acd30`: Build patches bundle run 51783380800 — success, head_sha exactly `f4373a51b8db54304c0739e11190ea1d279acd30`, created 2026-12-25T12:14:29Z, completed 2026-12-25T12:17:14Z
  https://github.com/zahid450/zee-morphe-patches/actions/runs/51783380800
  Userscript regression run 51783378135 also success on that head. An audit snapshot taken before 12:17Z could not yet see the completed Android build; the run does exist and is exact-head.
- The `8c9b090` → `f4373a5` diff is documentation-only (this evidence file), so the preceding build was already code-identical; the exact-head build above removes any doubt.
- This evidence update is docs-only; a fresh CI build is dispatched on the resulting head and its run/head are reported in the handoff, since committing that run ID would itself create a new head.

## Hosts parser executable tests (local, 25 Dec 2026)

- Exact integration Adobo parser source: 43 passed, 0 failed, 43 total (executable fixture tests, not source-pattern checks).
- Exact integration Blaze parser source: 43 passed, 0 failed, 43 total.
- Zero regressions; IP-as-domain rejected in both parsers per owner decision. Local result files: `results-adobo-exact-2026-12-25.txt`, `results-blaze-exact-2026-12-25.txt` (maintainer workspace, not in repo). Adding these executable fixtures to repo CI remains a follow-up.

## Pending — not claimed

- Clone-device runtime test of the exact v2.1.9 candidate, including the behavioural rows in `docs/runtime-test-matrix.md` (ordinary scheduled notifications vs promo, background sync/push/deferred downloads, Incognito/fresh-install, Safe Browsing WebView trade-off, Brave Origin entitlement-sensitive review separately).
- Build/patch-time success is not runtime success. Main untouched until owner approval; no merge performed.
