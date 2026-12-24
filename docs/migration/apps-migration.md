# Non-Brave apps migration — 24 Dec 2026

Scope: Vivaldi, 1DM, ADM, ARY PLUS, Beeper, Video Downloader source moved
into `patches/src/main/kotlin/app/zee/patches/<app>/`, original package
declarations and relative paths preserved byte-for-byte (md5-verified at
copy time). Runtime extension source under `extensions/{vivaldi,beeper}/`.
Settings/build files were NOT touched by this migration. Nothing published.

## Counts

| App | Source migrated from | Files | Patches (last bundle list) |
|---|---|---|---|
| vivaldi | `~/workspace/vivaldi-patches/bundle-src` | 22 kt | 40 (Zee-Vivaldi 1.1.1) |
| idm | `~/workspace/idm-patches/build/src` | 5 kt | 2 (Zee-IDM 1.0.3) |
| adm | `~/workspace/adm-patches/build/src` | 7 kt | 3 (Zee-ADM 1.0.2) |
| ary | `~/workspace/ary-patches/build/src` | 7 kt | 3 (Zee-ARY-PLUS 1.0.1) |
| beeper | `~/workspace/beeper-patches/build/src-final-1.1.0` | 14 kt | 10 (Zahid Beeper 1.1.0 final) |
| video | `~/workspace/video-downloader-patches/build/src` + `build/tools` | 9 kt + 4 java tools + package.py | 10 (Video Downloader 1.1.0) |

Total patch source: 64 kt. Plus extensions: vivaldi 10 java, beeper 1 java.

Beeper note: `build/src` is the old 1.0.0 tree (13 kt, 3 patches). The
final merged 1.1.0 source is `build/src-final-1.1.0` (14 kt, 10 patches,
adds `ExperimentalPatches.kt`); that is what was migrated. The older
`src-exp*` snapshots were not copied.

## Extensions

- `extensions/vivaldi/src/main/java/` — 9 java from `vivaldi-patches/ext-src`
  (android stubs + `zee.vivaldi.runtime`) PLUS the back-ported
  `com/kveld9/morphe/extension/ChromiumExtension.java` (456 lines) from
  `vivaldi-patches/kveld-v1.46/extensions/extension/...` (kveld9 v1.46.0,
  GPL-3.0 — credit retained). This replaces the prebuilt
  `ext-classes/.../ChromiumExtension.class` the hand-rolled
  `build-bundle.sh` used to inject. Verified: compiles with the ext-src
  stubs (`javac --release 8`, 15 classes incl. inner) and
  `javap -p` API is identical to the prebuilt class.
- `extensions/beeper/src/main/java/app/template/extension/gmscore/GmsCoreSupport.java`
  — heval (Heval-Morphe-Patches, GPL-3.0) source from
  `brave-1.102.72-patches/sources/heval/extensions/gmscore/`. The shipped
  bundle instead copied `extensions/gmscore.mpe` (8,452 B) byte-for-byte
  from heval-3.6.0.mpp; this source is the corresponding upstream code so
  the .mpe can be built instead of copied. NOT compile-tested here: no
  android.jar / platform in the local SDK (only build-tools/cmdline-tools);
  the Gradle extension module must supply it. Its `build.gradle.kts` and
  `AndroidManifest.xml` were deliberately not copied (build wiring is the
  project owner's call).

## Video Downloader — honest upstream status

Own/derived patch source DOES exist and was migrated (9 kt,
`app.zahid.patches.*`, derived from BlazeFTL FTL-Patches + Wagg13
Wagg13Patch_Morphe, both GPL-3.0, credits in file headers). What does NOT
exist as source here: the two runtime extensions
`extensions/videodownloader.mpe` + `extensions/signature.mpe`
(`app.ftl.extension.*`), copied byte-for-byte from BlazeFTL 1.43.7.6
(`build/blaze-1.43.7.6.mpp`) by `video/tools/package.py`. They are an
upstream binary dependency until BlazeFTL extension source is vendored
with credit; do not claim the Video bundle is fully source-reproducible
without them. `video/tools/` also holds the dex-scan tools
(Dump/Scan/Scan2/Scan3.java, compile against morphe-desktop jar's dexlib2)
and the original `package.py` (absolute paths, reference only — Gradle
build replaces it). Wagg upstream clone under
`video-downloader-patches/sources/wagg` was NOT copied in.

## Duplicate / clash analysis (vs merged bundle 160 patches / 105 ON)

Class-level clashes if all apps compile in ONE module (packages preserved):

1. `app.template.patches.shared.CheckedInstructions` ×4
   (idm, adm, ary, beeper). adm == beeper byte-identical (full 170-line
   version); idm/ary are trimmed 114-line subsets (only the
   (index, String) wrapper; comment in-file says so). The full version is
   a superset.
2. `app.morphe.util.Shim` ×2 here (adm, beeper, byte-identical) — and a
   third copy exists in the Brave tree (`brave/clean/shim/...`), so ×3
   project-wide.

Proven dedup recipe: keep ONE full CheckedInstructions (adm's) + ONE Shim,
delete the other 3 + 1 copies. Nothing else clashes: all other packages
are app-specific (`zahid.<app>.*`, `app.morphe.patches.vivaldi/chromium/
shared`, `app.template.patches.beeper.*`, `app.zahid.patches.*`).
Note Vivaldi's `app.morphe.patches.shared` vs Brave kveld tree packages
must still be checked by the Brave migration owner.

Patch-name duplicates among these six apps (merged bundle renamed its
16 duplicates; same treatment needed here):
- "Disable ads" — 1DM and ADM.
- "Increase connection limits" — 1DM and ADM.
All other patch names in the six apps are unique within this set
("Hide ads" ARY / "Remove Ads" Video / "Disable telemetry" Beeper are
distinct names; cross-check against Brave names still required).

## Compile attempts (Zahid approved 24 Dec 23:31)

Toolchain: JDK 21.0.13.1, kotlinc 2.4 (`kotlinc24`), `-jvm-target 11`,
classpath `morphe-patcher-2.9.1.jar:patcher-api.jar` — same as the
hand-rolled builds. Per-app (as originally built), all exit 0, 0 errors:

| App | Classes | Warnings |
|---|---|---|
| vivaldi | 56 | 94 |
| idm | 7 | 2 |
| adm | 11 | 18 |
| ary | 8 | 14 |
| beeper (final 1.1.0) | 29 | 76 |
| video | 16 | 47 |

Warnings are deprecations only (bytecodePatch/mutableClassDefBy/document).
Video tools: 4 classes, compile vs morphe-desktop-2.8.0-all.jar (dexlib2).
Vivaldi extension: 15 classes, javac --release 8, exit 0 (above).

Combined one-module compile of all 64 kt as migrated: FAILS, 98 errors,
all from the CheckedInstructions/Shim duplicates above (conflicting
overloads / overload ambiguity). With the dedup recipe applied
(60 files): exit 0, 123 classes, 0 errors — proven.

Gradle build itself was not run (settings/build files owned elsewhere);
these are direct kotlinc/javac proofs that the migrated source compiles.

## Remains / next steps

1. Apply dedup recipe (delete 3 CheckedInstructions + 1 Shim copies, or
   move canonical copies to a shared location) — decision for project
   owner, not done here to keep migration byte-faithful.
2. Rename the 2 duplicate patch-name pairs (and any Brave cross-dupes)
   following the merged bundle's renaming.
3. Wire extensions in Gradle: vivaldi extension.mpe from
   `extensions/vivaldi`, beeper gmscore.mpe from `extensions/beeper`
   (needs android.jar; verify built .mpe class set matches the copied
   8,452 B one), Video .mpe pair still upstream-binary (BlazeFTL credit)
   until vendored.
4. Exclude `video/tools/` from the patches source set (standalone tools,
   default package, dexlib2 dependency) or move to a tools module.
5. Gradle build + test-patch each stock app from Gradle output before
   claiming reproducibility; runtime/device testing unchanged.
