# Vendoring upstream extension sources — feasibility + staged plan (25 Dec 2026)

Status: **source vendored; first module (`ru`) wired.** Upstream extension
source for every remaining prebuilt `.mpe` lives under
`extension-sources/upstream/<name>/` (mirroring a future
`extensions/<name>/` Gradle module: `build.gradle.kts`,
`src/main/AndroidManifest.xml`, `src/main/java/...`), deliberately outside
`extensions/` so the Morphe Gradle plugin does not auto-discover it.
`ru` has moved to `extensions/ru/` and its prebuilt resource is deleted
(first wiring PR, 25 Dec 2026; root `NOTICE` landed with it). That PR's CI
build, dex class-set comparison, patch list and Brave test-patch are the
gates recorded in the PR; device testing of Spoof VPN status is still
pending, and build/patch-time success is not runtime success. Remaining
modules: do not wire until their own wiring steps below pass in CI.
Coordinate with ChatGPT PR #2 (README/userscripts branch) — this work does
not touch its files.

Provenance: copied from the local upstream clones already used to assemble
the shipped bundle (`brave-1.102.72-patches/sources/{blue,heval,kveld,
proteus,ru,blaze}`), not re-downloaded. Versions below are those clones'
`gradle.properties`. All are GPL-3.0 (Morphe template lineage, GPLv3 §7
NOTICE terms — see repo-root `NOTICE`); vendoring with attribution is permitted.
Secret scan of the vendored tree and the whole project: no token/key/
password patterns, no `gpr.*` credential refs (upstream `gradle.properties`
files were NOT copied — proteus's contains a commented token placeholder).

## Per-extension table

| Prebuilt | Upstream (version in local clone) | Vendored source | Dex class-set match | Feasibility / effort to wire |
|---|---|---|---|---|
| `blue.mpe` (113,864 B, 86 classes) | zimza1abim/blue-morphe-patches 0.7.2, GPL-3.0 | `upstream/blue/` — 10 Brave files only (upstream module also has Bare/Joplin/Notesnook/Titanium; `BravePureBlack`/`BraveThemeSettingsActivity` excluded, absent from dex) + `native/brave/font/` C source | Exact top-level; dex also has outline-only `FontismBootstrap` | **Feasible, S.** Namespace `app.fontism.extension`. Risk: newer upstream (0.7.3+) may add theme classes the patches don't register. |
| `brave.mpe` (23,152 B, 9) | heval99/Heval-Morphe-Patches 3.6.0, GPL-3.0 | `upstream/brave/` — 7-file subset of upstream `extensions/brave` (excl. Amoled/Fullscreen/SpeedDial/TwoFingerSwipe) | Exact | **Feasible, S.** Subset must stay subset or classes duplicate `exp2b` features. |
| `bravemonkey.mpe` (115,904 B, 92) | heval99 3.6.0; itself ported from Alastor-Kaneki/Morphe-Patches (GPL-3.0-or-later), parts adapted from Violentmonkey (MIT) | `upstream/bravemonkey/` — all 16 main files | Exact | **Feasible, S.** Keep Alastor/Violentmonkey credit (NOTICE). Test deps junit + org.json (literal versions, no catalog change). |
| `exacttimes.mpe` (2,560 B, 2) | heval99 3.6.0 | `upstream/exacttimes/` — 1 file | Exact (+ generated `R`) | **Feasible, XS.** Note: no literal `extendWith` in current patch source (only `EXACT_TIMES_EXTENSION` const) — verify it is still needed before wiring/dropping. |
| `exp2b.mpe` (60,124 B, 44) | **Not Zee-original**: ASM package-rename (`app.template.extension.brave` → `exp2x.template.brave`) of heval99 brave extension, fuller set than `brave.mpe` | `upstream/exp2b/` — 13 heval files, package-renamed at source level, header note added | Exact (+ `R`, R8 `-IA` classes) | **Feasible, S–M.** Source rename replaces the old ASM rename; verify string-literal class refs and patch-side `Lexp2x/...` descriptors still match. Corrects PREBUILT.md's "Zee-original" label. |
| `hevalcontrols.mpe` (181,528 B, 141) | heval99 3.6.0; framework based on SysAdminDoc/HushMessenger (GPL-3.0, commit in NOTICE) | `upstream/hevalcontrols/` — 12 UI/main + `core/` subproject (17 files) | Near-exact: source has 3 top-level classes absent from dex (`OptionIcons`, `Sections`, `ProfileShortcut` — R8-trimmed or version drift) | **Feasible, M.** Nested `:extensions:hevalcontrols:core` project must be included the same way upstream's settings plugin does; largest module, test first. |
| `kveld.mpe` (14,652 B, 6) | kveld9/kveld-morphe-patches 2.14.0, GPL-3.0 (now Forgejo/Codeberg; GitHub mirror older) | `upstream/kveld/` — 3 of 41 upstream files (excl. TikTok/Gboard; `ChromiumExtension` already vendored in `extensions/vivaldi`) | Exact | **Feasible, S.** |
| `proteus.mpe` (7,524 B, 5) | ineednotitle/Proteus-Patches 2.5.0, GPL-3.0-only | `upstream/proteus/` — 2 of 47 main files (`InstallSourceHelper`, `SignatureHookApp`) | Exact (+ outline-only `SpotifyDiagHook` remnant in dex) | **Feasible, S.** |
| `ru.mpe` (1,108 B, 1) | Basil-AS/ru-apps-patches 1.5.0-beta.3, GPL-3.0 (repo archived/beta per its bundle metadata; not found via web search 25 Dec — local clone is the record) | `extensions/ru/` — 1 file (`VpnMask`), wired | Exact | **Wired 25 Dec 2026** (first module), upstream `minSdk = 21` set in its build file. |
| `signature.mpe` (14,384 B, 19) | Dex union: heval99 `SignatureSpoof` + BlazeFTL `SignatureHookApp` (both GPL-3.0) + LSPosed HiddenApiBypass 4.3 (Apache-2.0) | `upstream/signature/` — both Java files; HiddenApiBypass as Maven Central dependency, jar not vendored | Exact (+ 2 generated `R`, HiddenApiBypass classes from dep) | **Feasible, S.** Two namespaces in one module (`app.template.extension`); Blaze's old-style build file adapted to `extension { name = ... }`. |
| `videodownloader.mpe` (37,304 B, 33) | BlazeFTL/FTL-Patches 1.43.7.6, GPL-3.0 (GitHub repo since removed — Shadowgraph "Removed", last release 23 Nov 2026; GitLab mirror exists; local clone is authoritative) | `upstream/videodownloader/` — all 12 files | Exact (+ `R`, `-IA`) | **Feasible, S.** Same build-file adaptation; upstream compileOnly morphe-extensions/annotation deps are unused by these sources (android.* + java.* imports only) and were dropped. |
| `e171.mpe`, `zahid-exr.mpe` | Zee-original | Already in `extension-sources/brave-runtime/` | e171 verified compile; zahid-exr not byte-verified | **Feasible, M** (stub exclusion from dex not wired — existing known gap). |
| `libfontism_brave_233.so` (53,752 B) | zimza1abim/blue native engine 2.3.3-brave2, GPL-3.0 | C source vendored: `upstream/blue/native/brave/font/` (`fontism_hook.c`, headers, `build-arm64.sh`) | n/a | **Feasible, M.** Needs NDK; build script hardcodes a macOS NDK path and links prebuilt `libshadowhook.so`; output not byte-identical (upstream README says engines are committed prebuilt). Keep prebuilt `.so` until a rebuilt one is device-tested. |
| `libshadowhook.so` (129,712 B) | ByteDance ShadowHook (bytedance/android-inline-hook), MIT | Header only (`shadowhook.h`, in blue native tree); `.so` remains prebuilt | n/a | **Blocked-ish / M–L.** Source is public (MIT) but not in any local clone; rebuilding needs the ShadowHook repo + NDK/CMake and ABI/version matching. Lowest priority: MIT prebuilt with attribution in NOTICE is compliant. |

## Wiring steps (per module, one PR each, smallest first)

Order: `ru` (done) → `exacttimes` (if still needed) → `kveld` → `proteus` →
`brave` → `videodownloader` → `signature` → `blue` → `bravemonkey` →
`exp2b` → `hevalcontrols` → native.

1. `git mv extension-sources/upstream/<name> extensions/<name>` (hevalcontrols:
   keep `core/` nested; confirm settings plugin includes it as upstream does).
2. Delete `patches/src/main/resources/extensions/<name>.mpe` in the same PR
   (otherwise duplicate bundle entry). Keep the prebuilt sha256 from
   PREBUILT.md in the PR description for comparison.
3. CI `./gradlew :patches:buildAndroid`; unzip the `.mpp`; compare each
   built `.mpe` dex defined-class set against the prebuilt table above
   (top-level classes must match; `R`/`-IA`/lambda numbering may differ).
4. Test-patch all affected stock apps (defaults, no `--force`), then
   device-test the features that use that extension. Build success ≠
   runtime success.
5. Only then update PREBUILT.md to move the row to "source-built" (root
   `NOTICE` already covers all vendored modules; keep it accurate).

## Risks

- **Version drift:** local clones are the versions the shipped bundle was
  assembled from; upstream HEADs have moved (blue 0.7.3, heval post-3.6.0,
  kveld 2.14.1). Vendor-from-clone is intentional; upgrading is a separate,
  device-tested change.
- **R8/dex differences:** rebuilt `.mpe` will not be byte-identical
  (lambda/`-IA` naming, dex version 035 vs 038). Class-set + behaviour
  comparison is the gate, not hashes.
- **Duplicate classes:** `brave`/`exp2b` subsets and the `signature` union
  exist precisely to avoid duplicate class definitions in the merged
  bundle (a known device-crash class in this project). Do not "complete"
  a subset from upstream without checking the other modules.
- **Namespace collisions:** several modules share `app.template.extension`
  (as upstream heval modules do); generated `R` classes differ per module.
  Watch for bundle-packaging conflicts on first CI build.
- **GPL §7 terms:** Morphe-template NOTICE terms (7b attribution
  preservation, 7c name restriction) travel with this code; root `NOTICE`
  landed with the first (`ru`) wiring PR, and the project name must stay
  distinct from "Morphe" as a primary mark.
- **Blaze/Basil availability:** both upstreams are effectively gone/archived
  publicly; the vendored copies may become the only surviving source —
  another reason to land them (with credit) rather than re-download later.
