# Bundle archive

This directory stores compiled Morphe bundles. It is separate from `patches/`, which contains the Kotlin source used to build the integrated source bundle.

## Layout

- `releases/` — versioned, integrated `.mpp` bundles and their provenance/checksum files. The current published release is v2.2.0; check [GitHub Releases](https://github.com/zahid450/zee-morphe-patches/releases/latest) for the active download.
- `legacy/per-app/` — historical per-app `.mpp` snapshots and related selection metadata, retained for recovery and reference. These are not the current integrated Morphe source.

Do not combine source files and compiled bundle artifacts. The source project, release output, and historical recovery files serve different purposes.
