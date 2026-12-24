# Userscript wall / overlay regression — Brave Android fixture checklist
Enable anti-adblock-wall.user.js 1.5.3 and anti-anti-adblock.user.js 1.1.1 in a Brave clone. For each case reload page.
1. Wall + dark backdrop (rgba 0,0,0,.82): both removed, content visible, scroll works.
2. Wall + transparent overlay (rgba 0,0,0,0) / low-alpha modal backdrop (.1): overlay stays.
3. Near-opaque backdrop alone, no wall, content visible: stays (legit modal).
4. Wall + neutral grey-blur backdrop (rgba(150,150,150,.6)) + hidden content: wall/backdrop removed, content unhidden.
4b. Coloured blurred overlay (rgba(20,80,160,.7)) after a wall: overlay stays.
5. Use flash-and-gone: wall disappears before the delayed sweep; MutationObserver signal restores hidden content.
6. Wall killed, near-opaque orphan backdrop (rgba(0,0,0,.9)) appears within 25s: removed. After 25s: stays.
7. Use timer re-lock after first showing a wall: body is re-hidden after 31 seconds and restored on the next sweep.
8. Hidden page without any wall signal: it must remain hidden; no false recovery.
9. Article text mentioning ad blockers: article stays; body is not force-unhidden.
10. After a wall is removed, open a legitimate interactive dialog while its underlying main content is hidden: dialog stays visible and underlying content is not forcibly unhidden.
11. Absolute-positioned near-opaque modal backdrop after wall: removed.
12. General Anti-Anti-Adblock: a blurred settings/modal overlay on an ordinary website, without a wall or known promo, stays visible.
13. General Anti-Anti-Adblock: an explicit adblock wall and its dark backdrop are removed.
14. Inject General Anti-Anti-Adblock twice: no duplicated XHR wrappers; the global guard markers stay set.
15. Load both userscripts together on a wall page: wall/backdrop removed, content restored, both global markers set.
16. move2link/siendu: check the targeted cleaner flow still works (the wall script is excluded on these domains).
Record pass/fail per case; the Node fixtures and headless Chromium suite do not replace this Android browser test.
