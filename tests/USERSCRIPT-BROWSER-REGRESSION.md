# Userscript browser regression checklist

This is a manual browser/device test, separate from the Node structural regression checks in `userscripts-regression.test.cjs`.

## Setup

1. Use a test browser profile or a cloned Brave installation.
2. Serve the repository root over HTTP, for example with `python -m http.server 8000`.
3. Open `http://127.0.0.1:8000/tests/fixtures/userscript-regression.html`.
4. Initially enable **only** `anti-adblock-wall.user.js`. Disable the general and Move2Link scripts for this pass.
5. Wait at least one second after each fixture action for the mutation observer to run.

## Required cases

| Case | Fixture action | Expected result |
|---|---|---|
| Wall removal | Click **1. Show adblock wall** | The wall disappears; the page content becomes visible and unblurred. |
| Orphan black-screen recovery | After case 1, click **2. Leave black-screen backdrop** | The text wall is already gone, but the full-screen dark layer is removed and content is restored. |
| Legitimate modal | Click **3. Show legitimate modal** | The modal and its Close button remain. |
| Hidden content + legitimate modal | Click **4. Hidden content + legitimate modal** | The dialog and its Continue button remain; the script must not force the hidden page content visible just because a modal exists. |
| Clean state | Click **Reset fixture** | No wall/backdrop/modal remains; page is normal. |

## Stale-state regression

1. Click **1. Show adblock wall** and wait for it to be removed.
2. Click **4. Hidden content + legitimate modal**.
3. Confirm the legitimate modal remains and the main content stays at its deliberately hidden test state. This catches a stale `killed` flag incorrectly triggering `unlock()` on later sweeps.

## General script idempotence

1. Reset the fixture.
2. Disable the wall script and enable only `anti-anti-adblock.user.js`.
3. Reload the page, then inject/enable the same userscript a second time using the userscript manager's supported test method.
4. Confirm there is no duplicate initialization or repeated DOM observer activity. Browser extension injection behavior varies; if the manager prevents duplicate injection itself, inspect the wrapper marker in DevTools instead.

## Combination test

Only after each script passes alone:

- Enable General Anti-Anti-Adblock + Anti-Adblock Wall together and repeat the four fixture cases.
- Keep Move2Link + Siendu Cleaner disabled on this fixture; it is intended only for those domains.
- Then test the real Move2Link flow separately, with only its targeted cleaner enabled.

Record browser version, Android version, Shields state, enabled scripts, case, and result. A passing local fixture is not proof every real site behaves the same.
