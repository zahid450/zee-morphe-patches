// Ported for Zahid Brave Patches from BlazeFTL/FTL-Patches (Codeberg) (GPL-3.0). Original authors retain copyright.
package zahid.blaze.patches.removeadslite.ads.topon

import app.morphe.patcher.Fingerprint
import com.android.tools.smali.dexlib2.AccessFlags

internal object AtSdkInitFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    returnType = "V",
    strings = listOf("init: Context is null!", "anythink")
)

internal object AtRewardedVideoAdLoadManagerShowFingerprint : Fingerprint(
    returnType = "V",
    strings = listOf("4001", "", "No Cache.")
)
