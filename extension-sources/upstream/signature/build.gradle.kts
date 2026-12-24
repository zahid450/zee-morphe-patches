// Vendored upstream extension source; see ../../../docs/VENDORING.md and ../../../NOTICE.
// NOT wired into the build yet: this tree lives under extension-sources/ so the Morphe
// Gradle plugin does not auto-discover it. To wire: move to extensions/signature/,
// delete the prebuilt patches/src/main/resources/extensions/signature.mpe, build in CI, compare dex
// class sets against the prebuilt .mpe, test-patch, then device-test.
extension {
    name = "extensions/signature.mpe"
}

android {
    namespace = "app.template.extension"
}

dependencies {
    implementation("org.lsposed.hiddenapibypass:hiddenapibypass:4.3") // Apache-2.0, Maven Central
}

// Pure-Java extension: exclude AGP's default kotlin-stdlib (heval pattern, GPL-3.0).
configurations.configureEach {
    exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib")
}
