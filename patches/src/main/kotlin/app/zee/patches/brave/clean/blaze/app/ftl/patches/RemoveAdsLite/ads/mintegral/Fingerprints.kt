// Ported for Zahid Brave Patches from BlazeFTL/FTL-Patches (Codeberg) (GPL-3.0). Original authors retain copyright.
package zahid.blaze.patches.removeadslite.ads.mintegral

import app.morphe.patcher.Fingerprint
import com.android.tools.smali.dexlib2.AccessFlags

internal object MBridgeSdkInitFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PRIVATE),
    returnType = "V",
    strings = listOf(
        "com.mbridge.msdk",
        "INIT FAIL",
    )
)
