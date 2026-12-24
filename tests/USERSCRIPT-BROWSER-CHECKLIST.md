# Anti-adblock wall 1.5.0 — Brave Android fixture checklist
Enable only anti-adblock-wall.user.js 1.5.0 in Brave clone. For each case reload page.
1. Wall + dark backdrop (rgba 0,0,0,.82): both removed, content visible, scroll works.
2. Wall + transparent overlay (rgba 0,0,0,0) / low-alpha modal backdrop (.1): overlay stays.
3. Near-opaque backdrop alone, no wall, content visible: stays (legit modal).
4. Neutral grey-blur promo backdrop (rgba(150,150,150,.6)) + hidden content: backdrop removed, content unhidden.
4b. Coloured blurred overlay (rgba(20,80,160,.7)) after a wall: overlay stays.
5. Wall flash-and-gone leaving hidden/black content: content restored.
6. Wall killed, near-opaque orphan backdrop (rgba(0,0,0,.9)) appears within 25s: removed. After 25s: stays.
7. Timer re-lock (content re-hidden minutes later): restored on next sweep.
8. move2link/siendu: script inactive there (cleaner owns DOM).
Record pass/fail per case; Node fixtures (wall-fixtures.test.cjs 7/7) do not replace this.
