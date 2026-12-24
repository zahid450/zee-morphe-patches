# Brave e171 runtime extension

This module builds the Zee-original Brave runtime helpers from the canonical sources in
`extension-sources/brave-runtime/e171/src/`:

- Anti-adblock wall runtime
- Deferred profile preference helpers
- Parallel download feature switch
- Encrypted ClientHello and DNS-over-HTTPS feature setup

The `Profile` and `ProfileManager` files under `extension-sources/brave-runtime/e171/stubs/org/chromium/`
are compile-only API stubs. They are compiled into an intermediate JAR used by javac and
must not be packaged into `extensions/e171.mpe`.

Build and review gates:

1. `compileChromiumStubs` must succeed.
2. `generatePatchesList` and `buildAndroid` must pass.
3. Inspect the generated `extensions/e171.mpe`: it must contain the four runtime helper classes
   and must not contain stub packages `org/chromium/chrome/browser/profiles`.
4. Patch-test and clone-device test Brave 1.102.72 before treating runtime behaviour as verified.

The released v1.2.1 bundle is not changed by this source-integration branch.
