// Ported for Zahid Brave Patches from beepboopmachine/brave-patches (GPL-3.0). Original authors retain copyright.
package zahid.beepboop.patches.shared

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility

val COMPATIBILITY_BRAVE = Compatibility(
    name = "Brave Browser",
    packageName = "com.brave.browser",
    apkFileType = ApkFileType.APK,
    targets = listOf(
        AppTarget(
            version = "1.102.72",
            minSdk = 26
        )
    )
)
