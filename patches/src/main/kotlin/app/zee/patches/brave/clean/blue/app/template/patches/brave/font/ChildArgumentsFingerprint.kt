// Ported for Zahid Brave Patches from zimza1abim/blue-morphe-patches (GPL-3.0). Original authors retain copyright.
package zahid.blue.patches.brave.font

import app.morphe.patcher.Fingerprint
import com.android.tools.smali.dexlib2.AccessFlags

/** Receives Chromium's child argument object before the child-main thread wakes. */
internal object ChildArgumentsFingerprint : Fingerprint(
    definingClass = "Lorg/chromium/content/app/ContentChildProcessServiceDelegate;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf(
        "Lorg/chromium/base/process_launcher/IChildProcessArgs;",
        "Ljava/util/List;",
    ),
)
