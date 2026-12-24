# Anti-adblock wall 1.5.1 — Brave Android fixture checklist
Enable only anti-adblock-wall.user.js 1.5.1 in Brave clone. For each case reload page. Enable ONLY this script (move2link cleaner OFF except case 8 note).
1. Wall + dark backdrop (rgba 0,0,0,.82): both removed, content visible, scroll works.
2. Wall + transparent overlay (rgba 0,0,0,0) / low-alpha modal backdrop (.1): overlay stays.
3. Near-opaque backdrop alone, no wall, content visible: stays (legit modal).
4. Neutral grey-blur promo backdrop (rgba(150,150,150,.6)) + hidden content: backdrop removed, content unhidden.
4b. Coloured blurred overlay (rgba(20,80,160,.7)) after a wall: overlay stays.
5. Use the fixture's flash-and-gone button: wall disappears quickly while body is hidden; content is restored.
6. Wall killed, near-opaque orphan backdrop (rgba(0,0,0,.9)) appears within 25s: removed. After 25s: stays.
7. Use the fixture's timer re-lock button: body is re-hidden after 31 seconds and restored on the next sweep.
8. move2link/siendu: script inactive there (cleaner owns DOM).
Record pass/fail per case; Node fixtures (wall-fixtures.test.cjs 8/8) do not replace this.
