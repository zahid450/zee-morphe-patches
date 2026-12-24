// Ported for Zahid Brave Patches from kveld9/kveld-morphe-patches (GPL-3.0). Original authors retain copyright.
package zahid.kveld.patches.brave

import app.morphe.patcher.patch.booleanOption
import app.morphe.patcher.patch.resourcePatch
import zahid.kveld.patches.shared.Constants
import zahid.kveld.patches.shared.childrenNamed
import zahid.kveld.patches.shared.stripPermissionsWhere

/*
 * Brave 1.101.63 (arm64) 5-Bucket Manifest Permission Triage (54 unique permissions):
 *
 * | Permission | Bucket | Owner / Handling |
 * | :--- | :--- | :--- |
 * | android.permission.ACCESS_ADSERVICES_ATTRIBUTION | RECOMMENDED_STRIP | stripAdvertisingAttribution (default = true) |
 * | android.permission.POST_PROMOTED_NOTIFICATIONS | RECOMMENDED_STRIP | stripPromotedNotifications (default = true) |
 * | android.permission.HAND_TRACKING | RECOMMENDED_STRIP | stripXrHardware (default = true) |
 * | android.permission.SCENE_UNDERSTANDING_FINE | RECOMMENDED_STRIP | stripXrHardware (default = true) |
 * | com.chrome.permission.DEVICE_EXTRAS | RECOMMENDED_STRIP | stripPartnerExtras (default = true) |
 * | com.google.android.apps.aicore.service.BIND_SERVICE | OPTIONAL_FEATURE | stripAiCoreBinding (default = false) |
 * | android.permission.ACCESS_COARSE_LOCATION | OPTIONAL_FEATURE | stripLocation (default = false) |
 * | android.permission.ACCESS_FINE_LOCATION | OPTIONAL_FEATURE | stripLocation (default = false) |
 * | android.permission.BLUETOOTH | OPTIONAL_FEATURE | stripBluetooth (default = false) |
 * | android.permission.BLUETOOTH_ADMIN | OPTIONAL_FEATURE | stripBluetooth (default = false) |
 * | android.permission.BLUETOOTH_ADVERTISE | OPTIONAL_FEATURE | stripBluetooth (default = false) |
 * | android.permission.BLUETOOTH_CONNECT | OPTIONAL_FEATURE | stripBluetooth (default = false) |
 * | android.permission.BLUETOOTH_SCAN | OPTIONAL_FEATURE | stripBluetooth (default = false) |
 * | android.permission.CAMERA | OPTIONAL_FEATURE | stripCamera (default = false) |
 * | android.permission.RECORD_AUDIO | OPTIONAL_FEATURE | stripMicrophone (default = false) |
 * | android.permission.USE_BIOMETRIC | OPTIONAL_FEATURE | stripBiometric (default = false) |
 * | android.permission.USE_FINGERPRINT | OPTIONAL_FEATURE | stripBiometric (default = false) |
 * | android.permission.QUERY_ALL_PACKAGES | OPTIONAL_FEATURE | stripPackageVisibility (default = false) |
 * | android.permission.READ_EXTERNAL_STORAGE | OPTIONAL_FEATURE | stripStorage (default = false) |
 * | android.permission.WRITE_EXTERNAL_STORAGE | OPTIONAL_FEATURE | stripStorage (default = false) |
 * | android.permission.REQUEST_INSTALL_PACKAGES | OPTIONAL_FEATURE | stripInstallPackages (default = false) |
 * | android.permission.ACCESS_HID | OPTIONAL_FEATURE | stripPeripheralInput (default = false) |
 * | android.permission.CAPTURE_KEYBOARD | OPTIONAL_FEATURE | stripPeripheralInput (default = false) |
 * | android.permission.VIBRATE | UNSAFE_MANIFEST_STRIP | Unguarded Vibrator calls throw SecurityException; kept |
 * | android.permission.WAKE_LOCK | UNSAFE_MANIFEST_STRIP | Unguarded WakeLock.acquire throws SecurityException; kept |
 * | android.permission.DOWNLOAD_WITHOUT_NOTIFICATION | UNSAFE_MANIFEST_STRIP | DownloadManager VISIBILITY_HIDDEN throws SecurityException; kept |
 * | android.permission.RUN_USER_INITIATED_JOBS | UNSAFE_MANIFEST_STRIP | User-initiated download jobs throw SecurityException; kept |
 * | com.google.android.finsky.permission.BIND_GET_INSTALL_REFERRER_SERVICE | OTHER_FAMILY | Owned by Block Telemetry (BraveBlockTelemetryPatch) |
 * | android.permission.RECEIVE_BOOT_COMPLETED | OTHER_FAMILY | Owned by Purge Background Sync (BackgroundSyncPurgePatch) |
 * | com.android.vending.BILLING | OTHER_FAMILY | Owned by Neutralize Play Billing (UniversalNeutralizePlayBillingPatch) |
 * | android.permission.INTERNET | BENIGN_CORE | Core browser networking; never stripped |
 * | android.permission.ACCESS_NETWORK_STATE | BENIGN_CORE | Core network connectivity checks; never stripped |
 * | android.permission.ACCESS_WIFI_STATE | BENIGN_CORE | Normal Wi-Fi/metered status check for downloads; never stripped |
 * | android.permission.FOREGROUND_SERVICE | BENIGN_CORE | Core foreground service lifecycle; never stripped |
 * | android.permission.FOREGROUND_SERVICE_DATA_SYNC | BENIGN_CORE | Core download/sync foreground service; never stripped |
 * | android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK | BENIGN_CORE | Core background media playback; never stripped |
 * | android.permission.FOREGROUND_SERVICE_MICROPHONE | BENIGN_CORE | Core WebRTC call foreground service; never stripped |
 * | android.permission.FOREGROUND_SERVICE_SHORT_SERVICE | BENIGN_CORE | Core short foreground task service; never stripped |
 * | android.permission.POST_NOTIFICATIONS | BENIGN_CORE | Downloads and web push notifications; never stripped |
 * | android.permission.REORDER_TASKS | BENIGN_CORE | Tab/task focus switching; never stripped |
 * | android.permission.MODIFY_AUDIO_SETTINGS | BENIGN_CORE | Normal audio routing for media and WebRTC; never stripped |
 * | android.permission.ACCESS_LOCAL_NETWORK | BENIGN_CORE | Chromium local-network permission for MediaRouter casting and WebRTC; stripping breaks local device discovery. Added upstream in 1.101.63. |
 * | android.permission.CREDENTIAL_MANAGER_QUERY_CANDIDATE_CREDENTIALS | BENIGN_CORE | Android Credential Manager passkey/autofill integration |
 * | android.permission.CREDENTIAL_MANAGER_SET_ALLOWED_PROVIDERS | BENIGN_CORE | Android Credential Manager passkey/autofill integration |
 * | android.permission.CREDENTIAL_MANAGER_SET_ORIGIN | BENIGN_CORE | Android Credential Manager passkey/autofill integration |
 * | android.permission.QUERY_ADVANCED_PROTECTION_MODE | BENIGN_CORE | Queries OS Advanced Protection Mode for stricter security rails |
 * | android.permission.REPOSITION_SELF_WINDOWS | BENIGN_CORE | Desktop/freeform multi-window management |
 * | android.permission.USE_LOOPBACK_INTERFACE | BENIGN_CORE | Chromium loopback IPC socket access |
 * | android.permission.USE_PINNED_WINDOWING_LAYER | BENIGN_CORE | Picture-in-Picture / pinned windowing layer |
 * | com.android.launcher.permission.INSTALL_SHORTCUT | BENIGN_CORE | Add to Home Screen and PWA shortcut creation |
 * | com.google.android.c2dm.permission.RECEIVE | BENIGN_CORE | FCM / web push message delivery; never stripped |
 * | com.brave.browser.permission.C2D_MESSAGE | BENIGN_CORE | Brave-internal push signature permission; never stripped |
 * | com.brave.browser.permission.READ_WRITE_BOOKMARK_FOLDERS | BENIGN_CORE | Brave-internal bookmark provider permission; never stripped |
 * | com.brave.browser.TOS_ACKED | BENIGN_CORE | Brave-internal onboarding/TOS state permission; never stripped |
 */

private val ADVERTISING_ATTRIBUTION_PERMISSIONS = setOf(
    "android.permission.ACCESS_ADSERVICES_ATTRIBUTION",
)

private val PROMOTED_NOTIFICATIONS_PERMISSIONS = setOf(
    "android.permission.POST_PROMOTED_NOTIFICATIONS",
)

private val XR_HARDWARE_PERMISSIONS = setOf(
    "android.permission.HAND_TRACKING",
    "android.permission.SCENE_UNDERSTANDING_FINE",
)

private val PARTNER_EXTRAS_PERMISSIONS = setOf(
    "com.chrome.permission.DEVICE_EXTRAS",
)

private val AICORE_BINDING_PERMISSIONS = setOf(
    "com.google.android.apps.aicore.service.BIND_SERVICE",
)

private val LOCATION_PERMISSIONS = setOf(
    "android.permission.ACCESS_COARSE_LOCATION",
    "android.permission.ACCESS_FINE_LOCATION",
)

private val BLUETOOTH_PERMISSIONS = setOf(
    "android.permission.BLUETOOTH",
    "android.permission.BLUETOOTH_ADMIN",
    "android.permission.BLUETOOTH_ADVERTISE",
    "android.permission.BLUETOOTH_CONNECT",
    "android.permission.BLUETOOTH_SCAN",
)

private val CAMERA_PERMISSIONS = setOf(
    "android.permission.CAMERA",
)

private val MICROPHONE_PERMISSIONS = setOf(
    "android.permission.RECORD_AUDIO",
)

private val BIOMETRIC_PERMISSIONS = setOf(
    "android.permission.USE_BIOMETRIC",
    "android.permission.USE_FINGERPRINT",
)

private val PACKAGE_VISIBILITY_PERMISSIONS = setOf(
    "android.permission.QUERY_ALL_PACKAGES",
)

private val STORAGE_PERMISSIONS = setOf(
    "android.permission.READ_EXTERNAL_STORAGE",
    "android.permission.WRITE_EXTERNAL_STORAGE",
)

private val INSTALL_PACKAGES_PERMISSIONS = setOf(
    "android.permission.REQUEST_INSTALL_PACKAGES",
)

private val PERIPHERAL_INPUT_PERMISSIONS = setOf(
    "android.permission.ACCESS_HID",
    "android.permission.CAPTURE_KEYBOARD",
)

private val PERMISSION_GROUPS = mapOf(
    "advertisingAttribution" to ADVERTISING_ATTRIBUTION_PERMISSIONS,
    "promotedNotifications" to PROMOTED_NOTIFICATIONS_PERMISSIONS,
    "xrHardware" to XR_HARDWARE_PERMISSIONS,
    "partnerExtras" to PARTNER_EXTRAS_PERMISSIONS,
    "aiCoreBinding" to AICORE_BINDING_PERMISSIONS,
    "location" to LOCATION_PERMISSIONS,
    "bluetooth" to BLUETOOTH_PERMISSIONS,
    "camera" to CAMERA_PERMISSIONS,
    "microphone" to MICROPHONE_PERMISSIONS,
    "biometric" to BIOMETRIC_PERMISSIONS,
    "packageVisibility" to PACKAGE_VISIBILITY_PERMISSIONS,
    "storage" to STORAGE_PERMISSIONS,
    "installPackages" to INSTALL_PACKAGES_PERMISSIONS,
    "peripheralInput" to PERIPHERAL_INPUT_PERMISSIONS,
)

private fun buildSelectedPermissions(toggleStates: Map<String, Boolean>): Set<String> =
    toggleStates.asSequence()
        .filter { it.value }
        .flatMap { (key, _) -> PERMISSION_GROUPS[key].orEmpty() }
        .toSet()

private fun shortPermissionName(permission: String): String =
    permission.removePrefix("android.permission.")

@Suppress("unused")
val bravePrivacyPermissionsPatch = resourcePatch(
    name = "Brave Privacy Permissions",
    description = "Removes the advertising, tracking and unused hardware permissions Brave does not need.",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_BRAVE)

    val stripAdvertisingAttribution by booleanOption(
        key = "stripAdvertisingAttribution",
        default = true,
        title = "Strip advertising attribution",
        description = "Removes ACCESS_ADSERVICES_ATTRIBUTION (Android Privacy Sandbox attribution reporting).",
        required = false,
    )

    val stripPromotedNotifications by booleanOption(
        key = "stripPromotedNotifications",
        default = true,
        title = "Strip promoted notifications",
        description = "Removes POST_PROMOTED_NOTIFICATIONS (Android 16 promoted ongoing notifications). Standard download and web push notifications remain active.",
        required = false,
    )

    val stripXrHardware by booleanOption(
        key = "stripXrHardware",
        default = true,
        title = "Strip XR and AR hardware tracking",
        description = "Removes HAND_TRACKING and SCENE_UNDERSTANDING_FINE permissions used only by unused XR/AR components.",
        required = false,
    )

    val stripPartnerExtras by booleanOption(
        key = "stripPartnerExtras",
        default = true,
        title = "Strip partner extras",
        description = "Removes com.chrome.permission.DEVICE_EXTRAS (unused Chrome OEM customization permission).",
        required = false,
    )

    val stripAiCoreBinding by booleanOption(
        key = "stripAiCoreBinding",
        default = false,
        title = "Strip AICore on-device AI binding",
        description = "WARNING: Breaks on-device AI features that bind to Google AICore.",
        required = false,
    )

    val stripLocation by booleanOption(
        key = "stripLocation",
        default = false,
        title = "Strip location",
        description = "WARNING: Breaks website geolocation requests (maps, local search, and location-aware sites).",
        required = false,
    )

    val stripBluetooth by booleanOption(
        key = "stripBluetooth",
        default = false,
        title = "Strip Bluetooth",
        description = "WARNING: Breaks Web Bluetooth API, BLE FIDO2/passkey security keys, and Bluetooth headset audio routing in WebRTC calls.",
        required = false,
    )

    val stripCamera by booleanOption(
        key = "stripCamera",
        default = false,
        title = "Strip camera",
        description = "WARNING: Breaks QR code scanning, WebRTC video calls, and website camera access.",
        required = false,
    )

    val stripMicrophone by booleanOption(
        key = "stripMicrophone",
        default = false,
        title = "Strip microphone",
        description = "WARNING: Breaks voice search, WebRTC voice/video calls, and website microphone access.",
        required = false,
    )

    val stripBiometric by booleanOption(
        key = "stripBiometric",
        default = false,
        title = "Strip biometric authentication",
        description = "WARNING: Breaks biometric Incognito tab lock, saved password unlock, and biometric WebAuthn/passkey prompts.",
        required = false,
    )

    val stripPackageVisibility by booleanOption(
        key = "stripPackageVisibility",
        default = false,
        title = "Strip installed package visibility",
        description = "WARNING: Breaks opening links in external apps, discovering third-party password managers, and external intent routing.",
        required = false,
    )

    val stripStorage by booleanOption(
        key = "stripStorage",
        default = false,
        title = "Strip legacy storage access",
        description = "WARNING: Breaks saving downloads and uploading local files on Android 12 and lower.",
        required = false,
    )

    val stripInstallPackages by booleanOption(
        key = "stripInstallPackages",
        default = false,
        title = "Strip direct APK installation",
        description = "WARNING: Prevents Brave from launching the Android package installer directly when opening a downloaded APK.",
        required = false,
    )

    val stripPeripheralInput by booleanOption(
        key = "stripPeripheralInput",
        default = false,
        title = "Strip HID and keyboard capture",
        description = "WARNING: Breaks WebHID peripheral access (external hardware controllers or security keys) and fullscreen Keyboard Lock API.",
        required = false,
    )

    execute {
        val manifestFile = get("AndroidManifest.xml")
        if (!manifestFile.exists()) {
            error("[Brave Privacy Permissions] AndroidManifest.xml is missing from the decoded APK.")
        }

        val selected = buildSelectedPermissions(
            mapOf(
                "advertisingAttribution" to (stripAdvertisingAttribution ?: true),
                "promotedNotifications" to (stripPromotedNotifications ?: true),
                "xrHardware" to (stripXrHardware ?: true),
                "partnerExtras" to (stripPartnerExtras ?: true),
                "aiCoreBinding" to (stripAiCoreBinding ?: false),
                "location" to (stripLocation ?: false),
                "bluetooth" to (stripBluetooth ?: false),
                "camera" to (stripCamera ?: false),
                "microphone" to (stripMicrophone ?: false),
                "biometric" to (stripBiometric ?: false),
                "packageVisibility" to (stripPackageVisibility ?: false),
                "storage" to (stripStorage ?: false),
                "installPackages" to (stripInstallPackages ?: false),
                "peripheralInput" to (stripPeripheralInput ?: false),
            ),
        )

        var totalManifestPermissions = 0
        var removedList: List<String> = emptyList()

        document(manifestFile.absolutePath).use { doc ->
            val root = doc.documentElement
            totalManifestPermissions = root.childrenNamed("uses-permission", "uses-permission-sdk-23").size
            if (selected.isNotEmpty()) {
                removedList = root.stripPermissionsWhere { it in selected }
            }
        }

        if (selected.isEmpty()) {
            println("[Brave Privacy Permissions] Stripped 0 of $totalManifestPermissions permissions (no permission groups selected).")
            return@execute
        }

        val removedNames = removedList.map(::shortPermissionName).distinct()
        println(
            "[Brave Privacy Permissions] Stripped ${removedList.size} of $totalManifestPermissions " +
                "permissions (${removedNames.joinToString(", ")})",
        )
    }
}
