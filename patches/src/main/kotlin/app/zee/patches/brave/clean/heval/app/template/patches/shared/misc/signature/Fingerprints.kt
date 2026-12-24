// Ported for Zahid Brave Patches from heval99/Heval-Morphe-Patches (GPL-3.0). Original authors retain copyright.
package zahid.heval.patches.shared.misc.signature

import app.morphe.patcher.Fingerprint

internal fun attachBaseContextFingerprint(applicationClass: String) = Fingerprint(
    definingClass = applicationClass,
    name = "attachBaseContext",
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
)
