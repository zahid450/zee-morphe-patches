// Ported for Zahid Brave Patches from kveld9/kveld-morphe-patches (GPL-3.0). Original authors retain copyright.
package zahid.kveld.patches.brave

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import zahid.kveld.patches.shared.Constants

@Suppress("unused")
val braveBackgroundSyncPatch = bytecodePatch(
    name = "Stop Background Wakeups",
    description = "Stops Brave's background sync and its wakeups.",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_BRAVE)

    execute {
        val hookedMethods = mutableListOf<String>()

        // 1. Force GooglePlayServicesChecker.shouldDisableBackgroundSync() -> true (1)
        val fp1 = Fingerprint(
            definingClass = "Lorg/chromium/chrome/browser/background_sync/GooglePlayServicesChecker;",
            name = "shouldDisableBackgroundSync",
            returnType = "Z",
            parameters = emptyList(),
        )
        fp1.method.addInstructions(
            0,
            """
                const/4 v0, 0x1
                return v0
            """.trimIndent(),
        )
        val c1 = fp1.originalClassDef.type.substringAfterLast('/').removeSuffix(";")
        hookedMethods.add("$c1.${fp1.method.name}()")

        if (hookedMethods.isEmpty()) {
            println("[Stop Background Wakeups] WARNING: applied 0 hook(s) -> this feature is NOT active on this APK; its targets moved upstream.")
        } else {
            println("[Stop Background Wakeups] Injected Smali hooks into ${hookedMethods.size} methods (${hookedMethods.joinToString(", ")})")
        }
    }
}
