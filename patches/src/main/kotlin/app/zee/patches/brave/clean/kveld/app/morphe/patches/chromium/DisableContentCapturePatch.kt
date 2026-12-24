// Ported for Zahid Brave Patches from kveld9/kveld-morphe-patches (GPL-3.0). Original authors retain copyright.
package zahid.kveld.patches.chromium

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.patch.bytecodePatch
import zahid.kveld.patches.shared.Constants
import zahid.kveld.patches.shared.replaceWithReturnBoolean

@Suppress("unused")
val disableContentCapturePatch = bytecodePatch(
    name = "Stop Text Sharing with System",
    description = "Stops sending page text to the Android capture service.",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_BRAVE)

    execute {
        // shouldCapture is JNI-only (@CalledByNative) and gates native content capture.
        Fingerprint(
            definingClass = "Lorg/chromium/components/content_capture/OnscreenContentProvider;",
            name = "shouldCapture",
            returnType = "Z",
            parameters = listOf("Ljava/lang/String;"),
        ).method.replaceWithReturnBoolean(false)

        println("[Stop Text Sharing with System] Forced OnscreenContentProvider.shouldCapture -> false; page content no longer dispatched to ContentCapture.")
    }
}
