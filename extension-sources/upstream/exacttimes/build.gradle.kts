// Vendored upstream extension source; see ../../../docs/VENDORING.md and ../../../NOTICE.
// NOT wired into the build yet: this tree lives under extension-sources/ so the Morphe
// Gradle plugin does not auto-discover it. To wire: move to extensions/exacttimes/,
// delete the prebuilt patches/src/main/resources/extensions/exacttimes.mpe, build in CI, compare dex
// class sets against the prebuilt .mpe, test-patch, then device-test.
extension {
    name = "extensions/exacttimes.mpe"
}

android {
    namespace = "app.template.extension"
}

// Pure-Java extension: exclude AGP's default kotlin-stdlib (heval pattern, GPL-3.0).
configurations.configureEach {
    exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib")
}
