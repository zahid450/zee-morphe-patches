# Brave runtime extension source

- `e171/src/exp2/runtime/` — Zee-Brave 2.0.7 runtime sources.
  `AntiAdblock.java` is retained for historical audit only and is not
  included in the source-built extension. `e171/stubs/` are compile-only
  Android/Chromium API stubs and must NOT be dexed into the .mpe.
- `zahid-exr/src/` — Exp1 DelayedPrefTask runtime (latest surviving tree;
  not yet verified byte/behaviour-equal to shipped `zahid-exr.mpe`).

These sources are retained for audit and reproducible builds. The e171
runtime is built by the `extensions/e171` Gradle module. Its compile-only
Chromium profile stubs are excluded from the runtime dex, and
`AntiAdblock.java` is deliberately excluded from the module. The separate
`zahid-exr` and `exp2b` extensions remain prebuilt resources pending their
own source-build work (see `PREBUILT.md`).
