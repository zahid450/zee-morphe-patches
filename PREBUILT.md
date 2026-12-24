# Prebuilt inputs (honest inventory)

The patch source in `patches/src/main/kotlin/` is complete and compiles as one
module. Three runtime extension modules are built from source in this repo:

- `extensions/vivaldi` -> `extensions/extension.mpe` (Vivaldi runtime;
  `ChromiumExtension.java` by kveld9, GPL-3.0, credit in file)
- `extensions/beeper` -> `extensions/gmscore.mpe` (heval GmsCore support
  source, GPL-3.0; also used by the Brave GmsCore patch)
- `extensions/e171` -> `extensions/e171.mpe` (Zee-original Brave runtime;
  `AntiAdblock`, `DelayedPrefTask2`, `ParallelDownload`, and `SiteAccess` are
  built from `extension-sources/brave-runtime/e171/src/`; `Profile` and
  `ProfileManager` compile stubs are kept out of the packaged extension dex)

The remaining runtime extensions are **prebuilt binaries**, shipped as Gradle
resources under `patches/src/main/resources/` so the bundle layout matches the
hand-assembled merged bundle exactly. They are labelled prebuilt because their
upstream extension source is not vendored in this repo yet:

| Resource | Origin |
|---|---|
| `extensions/blue.mpe` | zimza1abim/blue-morphe-patches (GPL-3.0) |
| `extensions/brave.mpe`, `extensions/bravemonkey.mpe`, `extensions/exacttimes.mpe`, `extensions/hevalcontrols.mpe` | heval99/Heval-Morphe-Patches (GPL-3.0) |
| `extensions/exp2b.mpe`, `extensions/zahid-exr.mpe` | Zee-original Brave runtime; `zahid-exr` source is retained in `extension-sources/brave-runtime/` but has not yet been verified against the shipped binary |
| `extensions/kveld.mpe` | kveld9/kveld-morphe-patches (GPL-3.0) |
| `extensions/proteus.mpe` | ineednotitle/Proteus-Patches (GPL-3.0) |
| `extensions/ru.mpe` | Basil-AS/ru-apps-patches (GPL-3.0) |
| `extensions/signature.mpe` | Dex union of heval `SignatureSpoof` + BlazeFTL FTL `SignatureHookApp` (both GPL-3.0), as merged in patches-1.1.0 |
| `extensions/videodownloader.mpe` | BlazeFTL/FTL-Patches (GPL-3.0) |
| `brave/native/arm64-v8a/libfontism_brave_233.so`, `helium/native/arm64-v8a/libshadowhook.so` | Native helpers shipped with the Brave font patches (upstream binaries) |
| `*.user.js` (4 files) | Zee userscripts bundled for the Brave Userscripts patch |

All remaining prebuilt files are byte-identical to the shipped merged bundle
`patches-1.1.0.mpp` (md5-verified at integration time, 24 Dec 2026).
Vendoring the upstream extension sources with credit is future work; until
then this project is **source-complete for patches, partially prebuilt for
runtime extensions** — it does not claim full source reproducibility.
