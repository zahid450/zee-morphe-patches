# Repository audit — 24 December 2026

## Scope and method

This is a static review of the current `main` tree and the three published userscripts. It did not execute the patches, compile an `.mpp`, or run the scripts in Brave/WebView. Findings below are therefore code/repository observations, not runtime test results.

Reviewed:
- `README.md`, `CHANGELOG.md`, `patches-bundle.json`
- `.github/workflows/release.yml`
- `userscripts/anti-anti-adblock.user.js`
- `userscripts/anti-adblock-wall.user.js`
- `userscripts/move2link-siendu-cleaner.user.js`
- Repository tree and recent commit history

## Changes prepared on this review branch

1. **Release workflow shell-input hardening.** The manually supplied release tag was interpolated directly into a shell command. The branch moves it into an environment variable, validates the tag format, and quotes its use in `gh release` commands.
2. **README consistency.** Clarified that the integrated bundle is the primary Morphe source, per-app bundles are fallback downloads, and the integrated bundle's patch-time verification is distinct from per-app runtime testing.
3. **Userscript troubleshooting.** Added guidance to test overlapping userscripts one at a time rather than enabling all broad-scope scripts together.

## Findings requiring follow-up

### High priority — userscript lifecycle and scope

- **General Anti-Anti-Adblock idempotence guard is broken.** In `anti-anti-adblock.user.js`, the assignment to `window.__zeeAntiAnti` appears after a `//` comment on the same line as the early-return guard. It is therefore commented out, so the script never sets its own guard. Re-injection can repeat prototype wrapping and observers.
- **Anti-Adblock Wall keeps a sticky state.** `killed` is declared outside `sweep()` and set to `true`, but is not reset at the start of later sweeps. After one wall is detected, later sweeps continue to run the unlock path even when no wall remains.
- **Backdrop removal is not gated by wall detection.** `killBackdrops()` is called on every sweep before the `killed || wallFound` check. Its broad full-screen dark/blur/modal heuristic can remove legitimate overlays unrelated to ad-block detection.
- **Hidden-content heuristic can over-trigger.** `contentHidden()` treats generic hidden/transparent/blurred main content as evidence of an anti-adblock wall. Sites legitimately hide content during loading, transitions, consent flows, or app state changes.

### Medium priority — overlapping global scripts

- The general Anti-Anti-Adblock and Anti-Adblock Wall scripts both match nearly every site and both alter globals/DOM, install persistent mutation observers, and restore page content. Running both simultaneously increases interference and makes black-screen regressions difficult to attribute.
- The Move2Link cleaner is domain-scoped, but it also suppresses all `beforeunload` handlers on those domains and globally forces several content styles to visible/interactive. Those interventions can break legitimate navigation warnings or site UI.
- The general script's XHR prototype wrappers do not set the same `__zeeWrapped` marker used by its fetch and DOM insertion wrappers. Add explicit idempotence markers before treating repeated injection as safe.

### Repository engineering

- The current tree contains compiled `.mpp` bundles and userscripts, but no complete reproducible Kotlin/Gradle source build. Do not describe the bundles as reproducibly buildable from this repository until source, build configuration, toolchain, and generated-output comparison are present.
- There is no automated validation workflow for userscript syntax, JSON metadata, bundle presence, or release asset consistency. Add lightweight CI before making patch logic changes at scale.
- The release workflow change in this branch has not yet been exercised by a real GitHub Actions run. A dry run on a test tag is still needed.

## Recommended order

1. Merge/review the workflow and README corrections.
2. Add CI for JavaScript syntax and JSON validation.
3. Fix the Anti-Anti-Adblock guard and XHR wrapper idempotence.
4. Fix Anti-Adblock Wall's sticky state and gate backdrop removal behind a positive wall signal; reduce false-positive content restoration.
5. Test each userscript alone, then test the intended combinations on a small site matrix. Record browser version, Shields state, script combination, and result.
6. Reconcile patch bundle contents with the published patch inventory and restore a reproducible source build before claiming source-level reproducibility.

## Verification status

- Repository metadata and source files: inspected through the connected GitHub repository.
- Release workflow and README: edited on this branch only.
- JavaScript syntax/runtime: not executed in a browser or local JS runtime during this audit.
- `.mpp` compilation, patch application, and Android runtime behavior: not tested.
- `main`: unchanged by this review branch.
