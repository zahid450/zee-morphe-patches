# Prebuilt inputs (honest inventory)

The patch source in `patches/src/main/kotlin/` is complete and compiles as one
module. Three extension modules are built from source in this repo:

- `extensions/vivaldi` -> `extensions/extension.mpe` (Vivaldi runtime;
  `ChromiumExtension.java` by kveld9, GPL-3.0, credit in file)
- `extensions/beeper` -> `extensions/gmscore.mpe` (heval GmsCore support
  source, GPL-3.0; also used by the Brave GmsCore patch)
- `extensions/ru` -> `extensions/ru.mpe` (Basil-AS/ru-apps-patches
  1.5.0-beta.3 `VpnMask`, GPL-3.0; wired 25 Dec 2026, first vendored
  module — CI build + Brave test-patch in its PR, device test pending)

The remaining runtime extensions are **prebuilt binaries**, shipped as Gradle
resources under `patches/src/main/resources/` so the bundle layout matches the
hand-assembled merged bundle exactly.

**Update 25 Dec 2026:** upstream source for every remaining prebuilt `.mpe`
below has been vendored (with attribution) under
`extension-sources/upstream/<name>/`, plus the blue native font-engine C
source. Those modules are **not wired into the build yet** — the bundle
still contains their prebuilt binaries. The first module, `ru`, is wired
from `extensions/ru/` and its prebuilt resource is deleted. See
`docs/VENDORING.md` for the per-extension table, dex class-set comparison,
wiring order, and risks; `NOTICE` (repo root) for attribution. Until a
module is wired and verified, it stays listed here as prebuilt.

| Resource | Origin | Vendored source |
|---|---|---|
| `extensions/blue.mpe` | zimza1abim/blue-morphe-patches 0.7.2 (GPL-3.0), Brave subset | `extension-sources/upstream/blue/` |
| `extensions/brave.mpe`, `extensions/bravemonkey.mpe`, `extensions/exacttimes.mpe`, `extensions/hevalcontrols.mpe` | heval99/Heval-Morphe-Patches 3.6.0 (GPL-3.0) | `extension-sources/upstream/{brave,bravemonkey,exacttimes,hevalcontrols}/` |
| `extensions/exp2b.mpe` | Package-renamed (`exp2x.*`) heval99 brave extension — **not Zee-original** (corrected 25 Dec; earlier label was wrong) | `extension-sources/upstream/exp2b/` (source-level rename) |
| `extensions/e171.mpe`, `extensions/zahid-exr.mpe` | Zee-original Brave runtime; source retained in `extension-sources/brave-runtime/` (manual rebuild, not a Gradle module yet) | already in repo |
| `extensions/kveld.mpe` | kveld9/kveld-morphe-patches 2.14.0 (GPL-3.0), 3-file subset | `extension-sources/upstream/kveld/` |
| `extensions/proteus.mpe` | ineednotitle/Proteus-Patches 2.5.0 (GPL-3.0-only), 2-file subset | `extension-sources/upstream/proteus/` |
| `extensions/signature.mpe` | Dex union of heval `SignatureSpoof` + BlazeFTL FTL `SignatureHookApp` (both GPL-3.0) + LSPosed HiddenApiBypass 4.3 (Apache-2.0), as merged in patches-1.1.0 | `extension-sources/upstream/signature/` (HiddenApiBypass as Maven dependency) |
| `extensions/videodownloader.mpe` | BlazeFTL/FTL-Patches 1.43.7.6 (GPL-3.0) | `extension-sources/upstream/videodownloader/` |
| `brave/native/arm64-v8a/libfontism_brave_233.so` | Blue native font engine 2.3.3-brave2 (GPL-3.0), committed prebuilt upstream | C source: `extension-sources/upstream/blue/native/brave/font/` (NDK rebuild not verified) |
| `helium/native/arm64-v8a/libshadowhook.so` | ByteDance ShadowHook (MIT), prebuilt | header only; `.so` stays prebuilt (see VENDORING.md) |
| `*.user.js` (4 files) | Zee userscripts bundled for the Brave Userscripts patch | source (JS) |

All prebuilt files are byte-identical to the shipped merged bundle
`patches-1.1.0.mpp` (md5-verified at integration time, 24 Dec 2026).
SHA-256 of the prebuilt inputs (25 Dec 2026, for wiring-PR comparison;
`ru.mpe` below is the former prebuilt, kept for dex comparison):

```
47faa4accb97257a34d0817bbd82c643a093be418658ed1a9a674e843f91c0b7  blue.mpe
f94c19e1e079a3ca8762f4b7bf0c7765336638da5f313e424170f0170ed85f9d  brave.mpe
63a97aa9c2b84055dea7c053a4459bd7574675a2b96c836cdd0df9c755b2ccd4  bravemonkey.mpe
3baaec538b9ac09fff90e3776d4d74495b9dd295290d0c66029c3a464459a5e1  e171.mpe
2a3041543922570b94b2d39d4b709b94b2d6aa55d70608cbe01990ff7f4e77e8  exacttimes.mpe
ffc23a1a9df8125f3da31183d60b7ea757a1d09b4140ce4b2e8311e270e23a05  exp2b.mpe
b4843de5f439e1f6a3e226be1169b9f337fef0e5d00c6226f4bd9b706e64c166  hevalcontrols.mpe
7f1f67c4d70f2195697ad4a9b811ea7f64fe93df464c6fd89a274c948815a080  kveld.mpe
5427f6619659789738430b540179bdb0c24cdc11b7103205fc9afc415bd33116  proteus.mpe
03ae93b843b085f0f7ab00a6d92daddbc78f4fce087ce0ae8b413662523eba5c  ru.mpe
a2897b61c2ea6a6a7f388060597a4d7e05c8de75c956a44f825d4f6eddc39c5d  signature.mpe
67e3a89b3c6d8b8501faccb30d36d2c2c59b91f59948c760f97b02e46d32b341  videodownloader.mpe
a9539388e738c421a0a115e0b222154c1ffe683ffc6acce6314741a82a7f495b  zahid-exr.mpe
8f099c69794040b8846bb67c5276dd9e472cd614a30c1f6c21722b91f18db1d6  libfontism_brave_233.so
f19b315b75f59166e874995f96e70a870522e3d78002d8686509a686bf563911  libshadowhook.so
```

This project is **source-complete for patches, partially prebuilt for
runtime extensions** — it does not claim full source reproducibility until
the vendored modules are wired and verified per `docs/VENDORING.md`.
