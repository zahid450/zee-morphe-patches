// Output name must match extendWith("extensions/extension.mpe") in the Vivaldi patches.
extension {
    name = "extensions/extension.mpe"
}

android {
    namespace = "zee.vivaldi"
}

// Pure-Java extension: exclude AGP's default kotlin-stdlib so the .mpe does not
// grow by ~2 MB or merge an unobfuscated Kotlin stdlib into the target app
// (pattern from heval99/Heval-Morphe-Patches extension builds, GPL-3.0).
configurations.configureEach {
    exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib")
}
