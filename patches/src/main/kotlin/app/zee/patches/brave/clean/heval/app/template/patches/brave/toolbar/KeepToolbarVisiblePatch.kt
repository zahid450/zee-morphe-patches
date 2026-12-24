// Ported for Zahid Brave Patches from heval99/Heval-Morphe-Patches (GPL-3.0). Original authors retain copyright.
package zahid.heval.patches.brave.toolbar

import app.morphe.patcher.patch.bytecodePatch
import zahid.heval.patches.brave.userscripts.ApplicationOnCreateFingerprint
import zahid.heval.patches.shared.Constants.COMPATIBILITY_BRAVE_EXPERIMENTAL
import zahid.heval.patches.shared.addInstructionsChecked

@Suppress("unused")
val keepToolbarVisiblePatch = bytecodePatch(
    name = "Keep toolbar visible",
    description = "Stops the toolbars from hiding while you scroll.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_BRAVE_EXPERIMENTAL)

    dependsOn(browserControlsHookPatch)

    execute {
        // The shared constraints hook maps BOTH (hide on scroll) to SHOWN once this is switched on at app
        // start, before any tab exists. HIDDEN (HTML5 video fullscreen) and SHOWN stay as they are, and
        // "Fullscreen mode", while it is on, takes precedence.
        ApplicationOnCreateFingerprint.method.addInstructionsChecked(
            0,
            "invoke-static {}, $BROWSER_CONTROLS->enableKeepToolbarVisible()V",
        )
    }
}
