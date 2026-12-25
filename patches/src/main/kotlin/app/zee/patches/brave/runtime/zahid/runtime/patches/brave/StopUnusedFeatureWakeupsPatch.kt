// Zahid Brave Patches 1.3.18 — runtime RAM/battery/load audit, round 2.
// Method adapted from the bundle's existing upstream manifest-component
// patches (ru-apps Disable Firebase telemetry / Adobo Deactivate Firebase
// Analytics, GPL-3.0) and 1.3.17 StopPushWakeupsPatch: set
// android:enabled="false" on named manifest components instead of writing
// prefs or hooking runtime code. No pref writes, no startup code, nothing
// runs in the app process for this patch.
//
// Audit basis (1.3.17 defaults-patched manifest, aapt2 xmltree): this is an
// explicit all-or-nothing opt-in which disables the listed components,
// regardless of other patch settings:
// - Brave VPN: disables WireGuard VpnService + timer/disconnect receivers.
//   The current native-bloat option keeps libwg-go by default, and Brave
//   Origin exposes the VPN switch; selecting this patch still stops VPN.
// - Brave Playlist HLS/playback services: selecting this patch disables
//   Playlist playback, even if a user intends to use Playlist.
// - Leo Actor foreground service + receiver: selecting this patch disables
//   the Actor service even if the AI/Leo UI is available.
// - Home-screen widget providers/services: selecting this patch removes the
//   listed widgets entirely.
// - InstalledWebappBroadcastReceiver: disables package-change cleanup of
//   webapp records. The web app itself is not removed.
package zahid.runtime.patches.brave

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.resourcePatch
import org.w3c.dom.Element

private val UNUSED_FEATURE_COMPONENTS = setOf(
    // Brave VPN (explicit opt-in below disables VPN service/receivers).
    "org.chromium.chrome.browser.vpn.wireguard.WireguardService",
    "com.wireguard.android.backend.GoBackend\$VpnService",
    "org.chromium.chrome.browser.vpn.timer.TimerVpnActionReceiver",
    "org.chromium.chrome.browser.vpn.DisconnectVpnBroadcastReceiver",
    // Brave Playlist.
    "org.chromium.chrome.browser.playlist.hls_content.HlsService",
    "com.brave.playlist.playback_service.VideoPlaybackService",
    // Leo Actor agent.
    "org.chromium.chrome.browser.actor.ActorForegroundService",
    "org.chromium.chrome.browser.actor.notifications.ActorBroadcastReceiver",
    // Package-change wakeups for webapp cleanup.
    "org.chromium.chrome.browser.browserservices.InstalledWebappBroadcastReceiver",
    // Home-screen widgets (periodic APPWIDGET_UPDATE wakeups).
    "org.chromium.chrome.browser.widget.quickactionsearchandbookmark.QuickActionSearchAndBookmarkWidgetProvider",
    "org.chromium.chrome.browser.widget.quickactionsearchandbookmark.QuickActionSearchAndBookmarkWidgetService",
    "com.google.android.apps.chrome.appwidget.bookmarks.BookmarkThumbnailWidgetProvider",
    "org.chromium.chrome.browser.bookmarkswidget.BookmarkWidgetService",
    "org.chromium.chrome.browser.searchwidget.SearchWidgetProvider",
)

@Suppress("unused")
val stopUnusedFeatureWakeupsPatch = resourcePatch(
    name = "Stop unused feature wakeups",
    description = "OPT-IN, ALL-OR-NOTHING: disables Brave VPN WireGuard service/receivers (VPN will stop working), Playlist playback services, Leo Actor service, home-screen widgets (widgets disappear), and the package-change receiver for web-app cleanup. This is not limited to features disabled by defaults. Default OFF. Test in a clone first.",
    default = false,
) {
    compatibleWith(zahid.kveld.patches.shared.Constants.COMPATIBILITY_BRAVE)
    execute {
        document("AndroidManifest.xml").use { document ->
            val application = document.documentElement
                .getElementsByTagName("application").item(0) as? Element
                ?: throw PatchException("AndroidManifest.xml has no <application>")

            var disabled = 0
            val children = application.childNodes
            for (i in 0 until children.length) {
                val node = children.item(i) as? Element ?: continue
                if (node.nodeName !in setOf("service", "receiver", "provider", "activity")) {
                    continue
                }
                if (node.getAttribute("android:name") in UNUSED_FEATURE_COMPONENTS) {
                    node.setAttribute("android:enabled", "false")
                    node.setAttribute("android:exported", "false")
                    disabled++
                }
            }
            if (disabled != UNUSED_FEATURE_COMPONENTS.size) {
                throw PatchException(
                    "Stop unused feature wakeups: expected " +
                        "${UNUSED_FEATURE_COMPONENTS.size} components, disabled $disabled",
                )
            }
            println(
                "Stop unused feature wakeups: disabled $disabled manifest components.",
            )
        }
    }
}
