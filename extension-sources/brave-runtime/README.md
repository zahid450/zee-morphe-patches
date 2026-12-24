# Brave runtime extension source (not Gradle modules yet)

- `e171/src/exp2/runtime/` — Zee-Brave 2.0.7 black-screen runtime
  (AntiAdblock, DelayedPrefTask2, ParallelDownload, SiteAccess).
  `e171/stubs/` are compile-only android/chromium stubs and must NOT be
  dexed into the .mpe.
- `zahid-exr/src/` — Exp1 DelayedPrefTask runtime (latest surviving tree;
  not yet verified byte/behaviour-equal to shipped `zahid-exr.mpe`).

These are retained for audit/manual rebuild. The Gradle build currently
ships the prebuilt `e171.mpe` / `zahid-exr.mpe` from
`patches/src/main/resources/extensions/` (see `PREBUILT.md`). They live
outside `extensions/` because the Morphe Gradle plugin discovers every
`extensions/*` directory as an extension module, and these trees are not
standard modules (stub exclusion from dex is not wired yet).
