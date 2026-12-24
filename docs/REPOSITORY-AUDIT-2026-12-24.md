# Repository and userscript audit — 24 December 2026

## Branch and source-project context

This review branch was created from the latest `main` after Muse published the Gradle/Kotlin source integration (commit `de18d187`) and subsequent CI fixes. Those newer source-project changes are preserved; this branch does not modify the Kotlin patch sources.

The source project is now present in the repository. The current README describes 321 Kotlin files, 160 patches / 105 default ON, and some prebuilt upstream runtime extension `.mpe` files. Muse's commit messages report a local Kotlin compile pass and ongoing Gradle CI troubleshooting. These are not equivalent to a successful CI `buildAndroid`, stock APK patch test, or Android runtime test. Check the current build workflow and `PREBUILT.md` before making stronger claims.

## Userscript fixes in this branch

### Anti-Adblock Wall 1.4.1

- The `killed` flag is local to each `sweep()`; an old wall detection cannot keep triggering restoration on later sweeps.
- `killBackdrops(remove=true)` can inspect a candidate without removing it.
- An orphan backdrop is used as a recovery signal only when page content is also hidden.
- Actual backdrop removal happens in `unlock()`, after the sweep has established a wall/recovery signal. It is no longer removed unconditionally on every sweep.
- The hidden-content heuristic remains heuristic. A real site that deliberately hides content behind a dark/blurred full-screen modal could still be misclassified. The negative browser fixture is intended to catch this class of regression.

### General Anti-Anti-Adblock 1.1.1

- The initialization guard assignment was accidentally commented out on the same line as the early-return statement. It now explicitly sets `window.__zeeAntiAnti` before wrappers are installed.
- Both XHR wrappers (`open` and `send`) now carry the `__zeeWrapped` marker, preventing repeated wrapping if initialization is attempted again.

## Regression coverage

- `tests/userscripts-regression.test.cjs`: Node built-in test runner checks per-sweep state scope, inspect-before-remove backdrop flow, gated unlock, initialization guard, XHR wrapper markers, and JavaScript parseability.
- `tests/fixtures/userscript-regression.html`: browser fixture with actions for an adblock wall, orphan black-screen backdrop, ordinary modal, and hidden content plus a legitimate modal.
- `tests/USERSCRIPT-BROWSER-REGRESSION.md`: manual browser/device steps, including a stale-state regression and one-script-at-a-time testing.
- `.github/workflows/validate.yml`: runs userscript syntax checks, the Node regression tests, and JSON validation.

The Node tests are structural regression checks, not a full DOM/browser simulation. The browser fixture still needs to be exercised in Brave, ideally on the user's Android device. The GitHub Actions run must also finish successfully before calling CI green.

## Other repository changes

- README wording now distinguishes integrated-bundle patch-time verification from per-app runtime testing and advises against enabling overlapping broad-scope scripts without isolating them first.
- Release workflow validates the manual tag and passes it through an environment variable rather than interpolating the raw input into shell commands.
- Existing Kotlin/Gradle source integration and Muse-authored changes were not edited by this branch.

## Verification boundaries

- Current `main` was inspected before branching; three newer Muse/source-build commits were preserved by basing this branch on the updated `main`.
- Userscript fixes and regression checks are committed on this review branch only.
- No live website was tested.
- No Brave Android runtime test was performed.
- No `.mpp` bundle was rebuilt or applied.
- No Kotlin/Gradle source was changed or compiled by this review.
