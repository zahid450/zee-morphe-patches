# Gradle dependency locking

The root build enables dependency locking for every Gradle project and all configurations. The generated lockfiles in this repository record the resolved versions used by the patch project and the Beeper, E171, and Vivaldi extension projects.

## What is covered

- Project dependency configurations are locked, including compile, runtime, patcher-provided, signature, and Kotlin tooling configurations that are resolved by the build.
- The extension lockfiles currently contain only Gradle's `empty=` configuration records. They are retained so that those projects participate in dependency locking even when the selected build task resolves no external modules for them.
- Plugin resolution performed by `pluginManagement` in `settings.gradle.kts` is separate from project dependency resolution and is not covered by these lockfiles. The Gradle dependency verification metadata separately verifies artifact checksums.

## Updating lockfiles

Use the repository's pinned Gradle wrapper and Java version:

```sh
./gradlew --write-locks :patches:generatePatchesList --no-daemon --console=plain
```

Then review every changed `gradle.lockfile` and confirm that version changes are intentional. Do not hand-edit lockfiles. If a new extension or configuration is introduced, make sure its resolved dependency state is captured by running the relevant build task with `--write-locks`.

For a focused project refresh, Gradle's generated lockfile header lists the corresponding `dependencies --write-locks` command.

## Relationship to dependency verification

Dependency locking records selected module versions. `gradle/verification-metadata.xml` verifies artifact checksums. Both controls are needed: a lockfile does not authenticate artifact bytes, and checksum verification alone does not prevent an intentional or accidental version selection change when metadata permits it.
