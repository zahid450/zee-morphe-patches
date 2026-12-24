/* Zahid additions for 2.8.0. GPL-3.0-only */
package app.zahid.patches.videodownloader

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction

private fun Method.literals(): List<Int> =
    implementation?.instructions?.filterIsInstance<NarrowLiteralInstruction>()
        ?.map { it.narrowLiteral } ?: emptyList()

@Suppress("unused")
val hideNotificationPermissionPopupPatch = bytecodePatch(
    name = "Hide notification permission popup",
    description = "Stops the 'Why do we need permissions?' notification popup. " +
        "Storage permission popup is kept. Download progress notifications " +
        "need notification permission allowed in Android settings.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_VIDEO_DOWNLOADER)
    execute {
        val candidates = mutableListOf<Pair<String, Method>>()
        classDefForEach { cd ->
            cd.methods.filter { m ->
                AccessFlags.STATIC.isSet(m.accessFlags) && m.returnType == "V" &&
                    m.parameterTypes == listOf("Landroid/app/Activity;", "Z") &&
                    0x7f0d01bc in m.literals() && 0x7f1202aa in m.literals()
            }.forEach { candidates.add(cd.type to it) }
        }
        if (candidates.size != 1) throw PatchException(
            "Video Downloader 2.8.0: expected 1 need-permission popup, found ${candidates.size}")
        val (type, found) = candidates.single()
        mutableClassDefBy(type).methods.single {
            it.name == found.name && it.parameterTypes == found.parameterTypes
        }.addInstructions(0, """
            if-eqz p1, :zahid_continue
            return-void
            :zahid_continue
        """)
    }
}
