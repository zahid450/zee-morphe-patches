// Source-built replacement for the former prebuilt extensions/ru.mpe
// (Basil-AS/ru-apps-patches v1.5.0-beta.3, GPL-3.0; see NOTICE and
// docs/VENDORING.md). Output name must match
// extendWith("extensions/ru.mpe") in the Brave Spoof VPN status patch.
extension {
    name = "extensions/ru.mpe"
}

android {
    namespace = "app.privacy.morphe"
    defaultConfig {
        // Upstream ru-apps-patches minSdk.
        minSdk = 21
    }
}

// Pure-Java extension: exclude AGP's default kotlin-stdlib (heval pattern, GPL-3.0).
configurations.configureEach {
    exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib")
}
