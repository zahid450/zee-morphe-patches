# Brave runtime extension source (not Gradle modules yet)

- `e171/src/exp2/runtime/` — Zee-Brave 2.0.7 black-screen runtime
  (AntiAdblock, DelayedPrefTask2, ParallelDownload, SiteAccess).
  `e171/stubs/` are compile-only android/chromium stubs and must NOT be
  dexed into the .mpe.
- `zahid-exr/src/` — Exp1 DelayedPrefTask runtime (latest surviving tree;
  not yet verified byte/behaviour-equal to shipped `zahid-exr.mpe`).

These are retained as canonical source for audit and reproducible builds.
The e171 runtime is now built by the `extensions/e171` Gradle module. Its
compile-only Chromium profile stubs are excluded from the runtime dex, and
`AntiAdblock.java` is deliberately excluded from the module. The separate
`zahid-exr` and `exp2b` extensions remain prebuilt resources pending their
own source-build work (see `PREBUILT.md`).
