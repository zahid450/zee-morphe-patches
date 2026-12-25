# PR #10 updated description (apply manually — API token returned 403 on PR edit)

## Status (2026-12-25, v2.1.7 test build, head 0b84b24, CI run 51755507008 PASS — DO NOT MERGE yet)

This PR branch is the repair/test branch only. **Main is untouched** (v1.2.1, 160/105). PR #8 and #9 are excluded/unmerged. No merge or release without Zahid's explicit approval after clone device test.

### Current build
- Version **2.1.7**, inventory **159 patches / 101 default ON** (Brave 71/57, Vivaldi 38/23, Beeper 10/6, Video Downloader 10/9, ADM 3/3, ARY PLUS 3/3, 1DM 2/2)
- Previous head `4fc9ffe` CI run 51753797419 PASS; exact artifact committed as `bundles/patches-2.1.6.mpp` with `bundles/patches-2.1.6.provenance.json` (CI run + head SHA + sha256). Release workflow now verifies provenance and refuses overwrite.

### Zahid's decisions applied
- Brave Origin VPN switch **and** VPN library removed (`removeVpnLibrary` default ON); Rewards/News/Wallet/Leo preserved
- Social Embeds Blocked preserved, default **OFF**
- Block Third-Party Cookies default **OFF**; Anti-Adblock Wall opt-in OFF; Site Access merged into SafeSearch patch (ECH + Secure DNS preserved, one owner)
- Hosts parsers reject IP-as-domain

### Verified
- Parser fixtures on exact integration sources: Adobo 43/43, Blaze 43/43, zero regressions
- Regression tests 16/16
- All-patches patch-time (2.1.6 artifact, stock APKs): ADM 3/3, ARY 3/3, Beeper 10/10, 1DM 21.0 2/2; Brave 71/71 and Video Downloader 10/10 on the exact 2.1.7 artifact, Vivaldi 36/38 all-enabled (Force Screen Timeout + Strip Logging pass alone; all-enabled interaction, both default OFF)
- Privacy Permissions re-inventory vs Brave 1.102.72 manifest: `docs/audit/PRIVACY-PERMISSIONS-REINVENTORY-1.102.72.md`

### Still pending (gates)
- Zahid clone device test (runtime: browsing, notifications, downloads, wall sites, Origin settings)
- Runtime matrix rows in `docs/runtime-test-matrix.md`
- Safe Browsing default decision
- Clean integration branch from main after gates; final audit

Earlier audit docs contain superseded intermediate positions (VPN preservation, Social Embeds default ON) — correction notes appended 2026-12-25; this description and the final repair list are current.
