// Ported for Zahid Brave Patches from zimza1abim/blue-morphe-patches (GPL-3.0). Original authors retain copyright.
package zahid.blue.patches.brave.font

import app.morphe.patcher.Fingerprint
import com.android.tools.smali.dexlib2.AccessFlags

internal object ChildProcessLaunchFingerprint : Fingerprint(
    definingClass = "Lorg/chromium/content/browser/ChildProcessLauncherHelperImpl;",
    name = "createAndStart",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    returnType = "Lorg/chromium/content/browser/ChildProcessLauncherHelperImpl;",
    parameters = listOf(
        "J",
        "[Ljava/lang/String;",
        "[Lorg/chromium/base/process_launcher/IFileDescriptorInfo;",
        "Z",
        "Z",
        "Z",
    ),
)
