// Ported for Zahid Brave Patches from beepboopmachine/brave-patches (GPL-3.0). Original authors retain copyright.
package zahid.beepboop.patches.perf

import app.morphe.patcher.patch.deleteResource
import app.morphe.patcher.patch.listApkEntries
import app.morphe.patcher.patch.patch
import zahid.beepboop.patches.shared.COMPATIBILITY_BRAVE

@Suppress("unused")
val removeUnusedArXrPatch = patch(
    name = "Remove Unused AR & XR",
    description = "Deletes unused ARCore native libraries from the APK to reduce install size.",
    default = true // 2.0.5 default flip back-ported
) {
    compatibleWith(COMPATIBILITY_BRAVE)

    execute {
        listApkEntries("lib/").forEach { entry ->
            if (entry.contains("libarcore_sdk_", ignoreCase = true)) {
                deleteResource(entry)
            }
        }
    }
}
