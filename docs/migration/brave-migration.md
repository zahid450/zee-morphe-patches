# Brave migration into Kotlin project — 24 Dec 2026

Target: reproduce Zee-Brave 2.0.7 (92 patches / 59 default ON, Brave
1.102.72 Monoarm64) from source. Compile/test approved by Zahid 24 Dec 23:31.
Not published. Settings/build files untouched by this migration (parent owns).

## How the shipped bundle was actually assembled

1. `custom-bundle/assemble.py` copied selected `.kt` from 11 upstream GPL-3.0
   trees, renamed packages to `zahid.<source>.patches.*`, retargeted Brave
   version strings to 1.102.72, renamed extension paths per source.
   `postprocess.py` set defaults/duplicates. Result pruned over Clean
   1.3.x iterations to `custom-bundle/src-v132` (252 files; the unpruned
   `custom-bundle/src` is 347 files — inventory's "1749" is wrong).
2. Zee-Brave 2.0.1 = Clean 1.3.25 + Exp1 1.0.32 + Exp2 1.0.71 merged at
   class level (`runs/merge-final125/build201.py`): Clean+Exp2 Clone dropped
   (Exp1 Clone kept), Exp2 `pipPatch` deleted, Experimental prefixes stripped,
   Exp2 BrowserControlsHook ASM-renamed to `zahid.exp2.toolbar.*`,
   kveld/heval `Constants` taken from Exp bundles, 13 extensions unioned.
3. 2.0.2: StopPushWakeups class removed. 2.0.3: Battery patch class added.
   2.0.4/2.0.6/2.0.7: `extensions/e171.mpe` runtime rebuilt.
   2.0.5: 12 ASM `iconst_0->1` default flips (13 names in Flip.java incl.
   Remove Unused Screen Sizes, which stayed OFF — universal patcher rejects
   default true; verified `Enabled: false` in list-207).

## What was migrated (261 .kt)

`patches/src/main/kotlin/app/zee/patches/brave/`

| Dir | Files | Origin |
|---|---|---|
| `clean/` | 253 | `src-v132` (251, beepboop Clone excluded as dropped in merge) + FullscreenModePatch + BookmarkSpeedDialPatch from unpruned `src` (Exp2-only, absent from src-v132) |
| `merged/` | 5 | `runs/merge-final125/src-merge` (Exp1 PrivacyPatches+Clone, Exp2 Exp2Patches/Parallel/SiteAccess, prefixes already stripped, pipPatch already deleted) |
| `battery/` | 1 | `runs/battery-203/src` BatteryStatusPatch (2.0.3 back-port) |
| `runtime/` | 1 | `runs/v1318/src` StopUnusedFeatureWakeupsPatch (only surviving source) |
| `exp2/` | 1 | BrowserControlsHook copy, package `zahid.exp2.toolbar`, `extendWith exp2b.mpe`, runtime `Lexp2x/template/brave/BrowserControls;` (ASM rename back-ported); FullscreenModePatch edited to depend on this copy via aliased import |

Packages preserved (`zahid.*`, `exp2.patches`, `app.morphe.util` shim);
directory layout does not match packages — Kotlin/Gradle accept this, but
patch-class discovery must scan all files, not a package path.

Defaults back-ported in source (2.0.5): Block Tracking Servers (native),
Custom Brave theme (kveld9), Brave external downloader, Userscripts,
Force copy and paste + Force picture-in-picture (PageScripts helper
`default = true`), Force max refresh rate, Hide promotional prompts,
Remove Unused AR & XR, Strip menu and settings bloat,
No Translate/Autofill Cloud, Block Third-Party Cookies (cookie pref).
Remove Unused Screen Sizes deliberately stays `default = false`.

Patch-class coverage check vs shipped 2.0.7 `patch-classes` (218 entries):
215 map to a same-named source file in the trees above; the other 3
(ChangePackageNameKt, StopUnusedFeatureWakeupsPatchKt, SiteAccessPatchKt)
exist as files whose package/filename mapping differs — all 218 have source.

## Extensions (`extensions/brave/`)

- `e171/src/exp2/runtime/*.java` — 2.0.7 black-screen runtime
  (AntiAdblock, DelayedPrefTask2, ParallelDownload, SiteAccess) from
  `runs/blackscreen-207/src`; `e171/stubs/` compile-only android/chromium
  stubs (must NOT be dexed into the .mpe).
- `zahid-exr/src/` — Exp1 DelayedPrefTask runtime from
  `custom-bundle/exp/extension-src-110` (latest surviving tree; NOT yet
  verified byte/behaviour-equal to shipped `zahid-exr.mpe`).
- `prebuilt/` — 19 binary entries extracted verbatim from shipped
  Zee-Brave-2.0.7.mpp: 13 `extensions/*.mpe`, 2 native `.so`
  (libfontism_brave_233, libshadowhook), 4 userscripts. Binary-only:
  upstream extension source for blue/brave/bravemonkey/exacttimes/exp2b/
  gmscore/hevalcontrols/kveld/proteus/ru/signature is NOT in this project.
  A Gradle build must either bundle these prebuilt files or obtain upstream
  extension source. `exacttimes.mpe`/`hevalcontrols.mpe` are not referenced
  by a literal `extendWith` in migrated source (dynamic/other reference —
  verify before dropping).

## NOTICE / credits (all GPL-3.0, headers preserved in files)

kveld9/kveld-morphe-patches (31 files), heval99/Heval-Morphe-Patches (60),
ineednotitle/Proteus-Patches (36), jkennethcarino/adobo (42),
BlazeFTL/FTL-Patches Codeberg (36), zimza1abim/blue-morphe-patches (19),
Basil-AS/ru-apps-patches (16), dh6k/morphe-patches (4),
SatanMerde/D-moniakPatches (4), beepboopmachine/brave-patches (4),
bufferk (0 files survive pruning). Zee-original: Exp1/Exp2 privacy/site-access/
parallel/battery/native/locale/runtime patches. Bundle licence GPLv3.
Upstream extension .mpe/.so binaries retain their authors' copyright.

## Known deltas vs shipped 2.0.7 (not byte-identical)

1. Theme: migrated BraveCustomThemePatch contains the 1.3.27 two-tier fix
   (default `values/colors.xml` declaration). Shipped 2.0.7 uses untouched
   1.3.25 theme code per Zahid's instruction after 1.3.27 device crash.
   Keeping the fix is arsc-correct but device-unproven; reverting
   reintroduces the known light-mode NotFound crash. Decision needed.
2. Constants: shipped kveld/heval Constants are Exp-bundle versions
   (versionCodes ARM64_V8A=430207204 superset, no minSdk). Migrated source
   has Clean Constants (minSdk present). Compatibility metadata will differ.
3. StopPushWakeups: absent from migrated source (correct, removed 2.0.2).
4. No Gradle wiring yet (parent): patch-classes generation, .mpe/.so/
   userscript packaging, manifest, d8 classes.dex, version catalog.

## Compile verification

- e171 Java: `javac --release 8` (JDK 21) src+stubs — PASS, 14 classes
  (4 runtime + lambdas + 7 stub classes to exclude from dex).
- Kotlin: `kotlinc24 -jvm-target 11 -cp morphe-patcher-2.9.1.jar:patcher-api.jar`
  over all 261 migrated .kt — PASS, exit 0, 0 errors, 586 warnings
  (mostly deprecations), 649 classes. All 218 shipped patch-classes are
  present in compiled output; all 92 shipped patch names are literal in
  migrated source (59 ON / 33 OFF in shipped list).
  First attempt with `morphe-desktop-2.8.0-all.jar` also on classpath FAILED
  (10,575 errors, dexlib2 conflict) — do not put the desktop fat jar on the
  compile classpath.
  Class-set delta vs shipped: 7 shipped classes not reproduced
  (BeepConstantsKt, SpeedDialFingerprintsKt, 1 proteus lambda, 4 ru
  WhenMappings — source/compiler drift, investigate before release);
  62 compiled classes not shipped (unused helpers/other-app code — Gradle
  packaging must filter to patch-classes + dependencies, not ship all).
- NOT done: Gradle build, .mpp packaging, list-patches/test-patch of a
  rebuilt bundle, device test. Compile success is not runtime success.
