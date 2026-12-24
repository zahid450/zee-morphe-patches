# Source integration 1.2.0 — 24 Dec 2026

Goal: reproduce merged `patches-1.1.0.mpp` (160 patches / 105 default ON)
from the Gradle source in this repo.

## Integration edits

- Dedup: `app.template.patches.shared.CheckedInstructions` existed x4
  (adm/ary/beeper/idm; adm==beeper full 170-line, idm/ary trimmed subsets)
  and `app.morphe.util.Shim` x3 (adm/beeper/brave, byte-identical). One
  canonical copy of each now lives in
  `patches/src/main/kotlin/app/zee/patches/shared/` (packages unchanged);
  the other 5 copies were deleted. Brave's `zahid.heval`/`zahid.proteus`
  CheckedInstructions are distinct packages and stay.
- Duplicate patch names renamed exactly as merged 1.1.0: 14 Vivaldi patches
  prefixed `Vivaldi: ` and ADM's two prefixed `ADM: ` (16 total, verified
  against `list-patches` output of patches-1.1.0.mpp).
- Theme: migrated BraveCustomThemePatch contained the 1.3.27 two-tier fix
  (declare `custom_theme_window_background` in default `values/colors.xml`).
  Shipped 2.0.7 uses untouched 1.3.25 theme code (1.3.27 crashed on Zahid's
  device), so the fix was reverted to shipped behaviour with an in-code
  note. With "Surface uses background" ON the code path is inert either way.
- Six standalone opt-in Brave patches present in source but pruned from the
  shipped selection (DNS filter, Keep All Tabs Loaded, Go Fully Offline,
  Spoof installed VPN apps list, Spoof network interface MTU, Spoof VPN
  telemetry field) are kept `private` with a note, so source builds list
  the shipped 160. Remove `private` to offer them again.
- `util.PatchListGeneratorKt` copied from the Morphe patches template
  (MorpheApp/morphe-patches-template, credit header in file).
- Extension manifests added (`<manifest/>`, template-verbatim) for
  `extensions/beeper` and `extensions/vivaldi`; both are pure-Java and
  exclude AGP's default kotlin-stdlib (heval pattern).
- `extensions/brave/` was not a standard module: prebuilt `.mpe`/userscripts/
  `.so` moved to `patches/src/main/resources/` (bundle-root layout, see
  `PREBUILT.md`), runtime source moved to `extension-sources/brave-runtime/`.
  The plugin discovers `extensions/*` as modules, so only `beeper` and
  `vivaldi` remain there. `signature.mpe` is the merged dex union
  (heval + BlazeFTL); `gmscore.mpe`/`extension.mpe` are source-built and
  are not in resources.
- Video Downloader dex-scan tools moved out of the patches source set to
  `tools/video-downloader/`.

## Local verification (before CI)

- Combined kotlinc 2.4 compile of all 321 patch Kotlin files against
  morphe-patcher-2.9.1 + patcher-api (desktop fat jar NOT on classpath):
  exit 0, 0 errors, 836 warnings (deprecations), 778 classes.
- Locally assembled test bundle from those classes + resources:
  `list-patches` = 160 patches / 105 default ON; names, defaults,
  compatible packages and versions identical to merged patches-1.1.0.mpp.
- Gradle itself cannot run in the authoring sandbox (direct TCP denied for
  Java, plugin download impossible); GitHub Actions CI is the build path.
  Compile/list success is not runtime success: CI bundle must still
  test-patch all 7 stocks (defaults, no --force) and be device-tested.

## CI + test-patch results (25 Dec 2026)

- GitHub Actions `buildAndroid` + `generatePatchesList`: SUCCESS
  (run 51652332652, commit 64caa90). CI notices: `patches-1.2.0.mpp`
  15 .mpe, 4 userscripts, 2 native libs, 778 classes;
  patches-list version 1.2.0, 160 patches, 105 default ON.
  Fixes needed on the way: `-Xcontext-parameters` compiler flag, and
  `Type.getTypeName()` replaced (not in Android API 26, AnimalSniffer).
- Locally assembled bundle from the same source classes, test-patched
  defaults with morphe-desktop, no `--force`, unsigned:
  Brave 60 applied with the 2.0.5 defaults options file (hosts option is
  required; 59 defaults + external-downloader selection), Vivaldi 23,
  1DM 2, ADM 3, ARY PLUS 3, Beeper 6, Video Downloader 9 — all exit 0,
  matching merged 1.1.0 verification counts.
- The CI artifact was then obtained via the GitHub API: the artifact
  download endpoint returns a 302 to a signed URL; capturing that redirect
  (without forwarding the credential) and fetching the signed URL
  unauthenticated downloaded artifact 17794328404
  (`zee-morphe-patches-mpp`, 4,089,578 bytes, sha256
  07a4b822e34e897191832fdb8b4a6b1f9bdfb450deb3641c36f2767497098105,
  matching the GitHub artifact digest). Inside:
  `patches-1.2.0.mpp` 2,883,102 bytes, sha256
  525a3fa806be4e81720265c1e7db35a2231daa95bf9a5ceeaa9500f1b0e79563,
  plus sources/javadoc .mpp and patches-list.json (160/105).
- Exact CI .mpp test-patched (Morphe Desktop, defaults, no --force,
  unsigned, 0 failures): Brave 1.102.72 Monoarm64 60 with the 2.0.5
  defaults options file (hosts/selection), Vivaldi 23, 1DM 2, ADM 3,
  ARY PLUS 3, Beeper 6, Video Downloader 9. Patch names and per-patch
  defaults identical to merged patches-1.1.0.mpp (order differs).
  Secret-pattern scan of the bundle: no hits.
- Released as v1.2.0 on that patch-time verification. Clone device-test
  on Zahid's arm64-v8a Android 16 device is still pending — build/
  patch-time success is not runtime success.
