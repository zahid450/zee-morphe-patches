# Brave e171 runtime extension

This Gradle module builds the retained Brave runtime helpers from
`extension-sources/brave-runtime/e171/src/`.

Included runtime classes:
- `DelayedPrefTask2`: deferred profile preference helpers.
- `ParallelDownload`: parallel-download feature switch.
- `SiteAccess`: Encrypted ClientHello and DNS HTTPS feature setup.

`AntiAdblock.java` is intentionally excluded from this module. The project
previously discontinued its anti-adblock-wall work; this source-build must
not reintroduce or activate that functionality.

The `Profile` and `ProfileManager` files under
`extension-sources/brave-runtime/e171/stubs/org/chromium/` are compile-only
API stubs. They must not be packaged into `extensions/e171.mpe`.

Verification gates:
1. `compileChromiumStubs` succeeds.
2. `generatePatchesList` and `buildAndroid` succeed.
3. The generated extension contains the three included runtime classes.
4. The generated extension contains neither Chromium profile stubs nor
   `exp2/runtime/AntiAdblock.class`.
5. Patch-time and clone-device runtime testing are completed before release.

A successful build is not evidence of runtime verification.
