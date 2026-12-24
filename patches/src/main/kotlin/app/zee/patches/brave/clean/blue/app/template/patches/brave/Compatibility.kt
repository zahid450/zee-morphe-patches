// Ported for Zahid Brave Patches from zimza1abim/blue-morphe-patches (GPL-3.0). Original authors retain copyright.
package zahid.blue.patches.brave

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility

internal const val BRAVE_PACKAGE_NAME = "com.brave.browser"

/**
 * Stable Brave releases whose APK passed the compat check (scripts/compat).
 * .github/workflows/compat-check.yml appends new versions through a pull request.
 */
internal val BRAVE_VERSIONS = listOf(
    "1.102.72",
)

internal fun braveCompatibility() = Compatibility(
    name = "Brave Browser",
    packageName = BRAVE_PACKAGE_NAME,
    apkFileType = ApkFileType.APK,
    targets = BRAVE_VERSIONS.map { AppTarget(version = it) },
)
