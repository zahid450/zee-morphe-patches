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

## Findings and fixes on this branch

### High priority — userscript lifecycle and scope

- **Fixed: General Anti-Anti-Adblock idempotence guard.** The initialization assignment was accidentally commented out on the same line as the early-return guard. It now sets `window.__zeeAntiAnti` explicitly before installing wrappers.
- **Fixed: XHR wrapper idempotence.** Both wrapped `XMLHttpRequest.open` and `send` functions now carry the `__zeeWrapped` marker, matching the existing fetch/DOM insertion guards.
- **Fixed: Anti-Adblock Wall sticky state.** The `killed` flag is now local to each `sweep()`, so one detected wall cannot keep triggering restoration on later sweeps.
- **Fixed: unconditional backdrop removal.** Backdrops are first inspected without removal. An orphan backdrop only counts as a recovery signal when page content is also hidden; actual backdrop removal happens inside `unlock()`, after a wall signal has been established.
- **Remaining limitation:** `contentHidden()` is still a heuristic. The combined hidden-content + orphan-backdrop condition is narrower than hidden-content alone, but can still misclassify a site that intentionally hides its main content behind a full-screen dark/blurred modal. The browser fixture below includes this negative case and should be run before merging.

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
- Release workflow, README, and userscript fixes: committed on this branch only.
- Structural regression tests: added under `tests/userscripts-regression.test.cjs`; GitHub Actions is configured to run them.
- Browser fixture: added at `tests/fixtures/userscript-regression.html` for wall recovery, orphan-backdrop recovery, ordinary modal preservation, and hidden-content/modal negative cases. Serve the repository over localhost and run one userscript at a time.
- GitHub Actions results: pending; do not treat test files existing as proof the workflow passed.
- Actual Brave/Android runtime: not tested in this session. The fixture must still be exercised in a real browser, especially the black-screen recovery case.
- `.mpp` compilation, patch application, and Android runtime behavior: not tested.
- `main`: unchanged by this review branch.
