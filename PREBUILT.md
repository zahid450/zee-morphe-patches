# Prebuilt inputs (honest inventory)

The patch source in `patches/src/main/kotlin/` is complete and compiles as one
module. Three extension modules are built from source in this repo:

- `extensions/vivaldi` -> `extensions/extension.mpe` (Vivaldi runtime;
  `ChromiumExtension.java` by kveld9, GPL-3.0, credit in file)
- `extensions/beeper` -> `extensions/gmscore.mpe` (heval GmsCore support
  source, GPL-3.0; also used by the Brave GmsCore patch)
- `extensions/e171` -> `extensions/e171.mpe` (Zee-original Brave runtime:
  AntiAdblock, DelayedPrefTask2, ParallelDownload, SiteAccess; source is
  retained in `extension-sources/brave-runtime/e171/src/`; compile-only
  Chromium Profile stubs are excluded from the output DEX)

The remaining runtime extensions are **prebuilt binaries**, shipped as Gradle
resources under `patches/src/main/resources/` so the bundle layout matches the
hand-assembled merged bundle exactly. They are labelled prebuilt because their
upstream extension source is not vendored in this repo yet:

| Resource | Origin |
|---|---|
| `extensions/blue.mpe` | zimza1abim/blue-morphe-patches (GPL-3.0) |
| `extensions/brave.mpe`, `extensions/bravemonkey.mpe`, `extensions/exacttimes.mpe`, `extensions/hevalcontrols.mpe` | heval99/Heval-Morphe-Patches (GPL-3.0) |
| `extensions/exp2b.mpe`, `extensions/zahid-exr.mpe` | Zee-original Brave runtime; `zahid-exr` source remains manual-rebuild only and has not yet been compared against the shipped binary |
| `extensions/videodownloader.mpe` | BlazeFTL/FTL-Patches (GPL-3.0) |
| `brave/native/arm64-v8a/libfontism_brave_233.so`, `helium/native/arm64-v8a/libshadowhook.so` | Native helpers shipped with the Brave font patches (upstream binaries) |
| `*.user.js` (4 files) | Zee userscripts bundled for the Brave Userscripts patch |

All remaining prebuilt files are byte-identical to the shipped merged bundle
`patches-1.1.0.mpp` (md5-verified at integration time, 24 Dec 2026).
Vendoring the upstream extension sources with credit is future work; until
then this project is **source-complete for patches, partially prebuilt for
runtime extensions** — it does not claim full source reproducibility.


Audit note (safe v1.2.2 candidate): the upstream Heval Controls source was inspected for the runtime UI/registry. Its DEX string `premium` is used only by `Icons.java` to select a star icon for a feature name; the inspected feature registry/settings code contains no purchase, licence or subscription entitlement implementation. The upstream source is not yet vendored here, so the module remains prebuilt and is not claimed as fully source-reproducible.
