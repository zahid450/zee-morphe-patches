// Output name must match extendWith("extensions/gmscore.mpe") in the Beeper patches.
extension {
    name = "extensions/gmscore.mpe"
}

android {
    namespace = "app.template.extension"
}

// Pure-Java extension: exclude AGP's default kotlin-stdlib so the .mpe does not
// grow by ~2 MB or merge an unobfuscated Kotlin stdlib into the target app
// (pattern from heval99/Heval-Morphe-Patches extension builds, GPL-3.0).
configurations.configureEach {
    exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib")
}
