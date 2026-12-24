// Vendored upstream extension source; see ../../../docs/VENDORING.md and ../../../NOTICE.
// NOT wired into the build yet: this tree lives under extension-sources/ so the Morphe
// Gradle plugin does not auto-discover it. To wire: move to extensions/kveld/,
// delete the prebuilt patches/src/main/resources/extensions/kveld.mpe, build in CI, compare dex
// class sets against the prebuilt .mpe, test-patch, then device-test.
extension {
    name = "extensions/kveld.mpe"
}

android {
    namespace = "com.kveld9.morphe.extension"
}

// Pure-Java extension: exclude AGP's default kotlin-stdlib (heval pattern, GPL-3.0).
configurations.configureEach {
    exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib")
}
