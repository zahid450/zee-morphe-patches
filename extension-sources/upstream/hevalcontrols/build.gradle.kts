// Vendored upstream extension source; see ../../../docs/VENDORING.md and ../../../NOTICE.
// NOT wired into the build yet: this tree lives under extension-sources/ so the Morphe
// Gradle plugin does not auto-discover it. To wire: move to extensions/hevalcontrols/,
// delete the prebuilt patches/src/main/resources/extensions/hevalcontrols.mpe, build in CI, compare dex
// class sets against the prebuilt .mpe, test-patch, then device-test.
extension {
    name = "extensions/hevalcontrols.mpe"
}

android {
    namespace = "app.template.extension"
}

dependencies {
    implementation(project(":extensions:hevalcontrols:core"))
    testImplementation("junit:junit:4.13.2")
}

// Pure-Java extension: exclude AGP's default kotlin-stdlib (heval pattern, GPL-3.0).
configurations.configureEach {
    exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib")
}
