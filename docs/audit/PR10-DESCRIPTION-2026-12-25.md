# PR #10 — Fix Brave patch audit findings (non-removal repair)

> Paste-ready updated PR description (API token cannot edit PR body — 403). Replace the PR #10 description with the text below.

## Current candidate: v2.1.8 (test branch only, main untouched)

- Head: `de3618d` on `fix/brave-patch-audit-2026-12-25`; base `test/zee-brave-latest-2026-12-25`. **Not merged to main; main remains v1.2.1 (160 patches / 105 default ON).**
- CI: Build .mpp run 51759018228 PASS; userscript fixtures PASS; Chromium wall fixtures PASS.
- Artifact: `patches-2.1.8.mpp`, 159 patches / 101 default ON; Brave 69 compatible / 55 default ON; Vivaldi 38 / 23. `classes.dex` present, 15 `.mpe` payloads. SHA-256 `3007ab6346e9aa3e7d51c2f213564fae9a250df77015470f9e599728bfe4c1ec`. Provenance: `bundles/patches-2.1.8.provenance.json`.

## Decisions applied (Zahid, 25 Dec 2026)

- Brave Origin VPN switch **and** VPN library removed (`removeVpnLibrary` default ON); Rewards/News/Wallet/Leo preserved.
- Social Embeds Blocked preserved, default **OFF**.
- Block Third-Party Cookies default **OFF**.
- Hosts parsers (Adobo + Blaze): IP-as-domain rejected; exact-source tests 43/43 + 43/43, zero regressions.
- Locale PAK Slimmer + Skip First Run are **Vivaldi-only** — they no longer show for Brave 1.102.72 (Brave has dedicated Remove Extra Locale PAKs + Skip Welcome Screens). Patches preserved, not deleted.
- PR #8 and PR #9 excluded/unmerged. No premium/security patch deleted or weakened.

## Verification

- All-selectable test-patch vs stock: Brave 1.102.72 Monoarm64 **69/69 applied, 0 failed**; Vivaldi 8.3.4192.96 **38/38**; Video Downloader 10/10, Beeper 10/10, ADM 3/3, ARY PLUS 3/3, 1DM 21.0 2/2.
- Non-Brave audit items addressed (Vivaldi exactly-one reflection, DelayedPrefTask fail-loud, Video Downloader HLS/hosts/manifest, ADM ABI arm64-only, ARY branding diagnostics, release workflow tag validation/no-clobber/SHA-256).
- Runtime gate still open: Zahid clone device test. Safe Browsing default decision pending.
- Promotion to main only via clean integration branch after clone test + Zahid approval.
