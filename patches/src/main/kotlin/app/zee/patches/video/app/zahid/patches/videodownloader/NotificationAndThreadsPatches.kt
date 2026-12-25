/* Zahid additions for 2.8.0. GPL-3.0-only */
package app.zahid.patches.videodownloader

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.zahid.patches.spoofsignature.spoofSignaturePatch
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction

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
    dependsOn(spoofSignaturePatch)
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

// VID-04 PENDING DEVICE TEST: description states the 12/16-part counts
// "with Unlock Premium", but this patch does not dependOn
// unlockPremiumPatch, and patch source alone cannot prove whether the
// stock connection-count adapter's base count is gated by the premium
// state field. Do not add the dependency or drop the qualifier on a
// guess: test Fast multi-thread alone (Unlock Premium off) on device
// and observe the actual part count for a <50 MiB and a 50 MiB+ file.
@Suppress("unused")
val fastMultiThreadDownloadPatch = bytecodePatch(
    name = "Fast multi-thread download",
    description = "Downloads large files in more parallel parts like ADM/IDM: " +
        "with Unlock Premium, 12 parts under 50 MiB and 16 parts at 50 MiB+. " +
        "Only new downloads; existing partials keep their old split. " +
        "Some servers limit connections, then speed may not increase.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_VIDEO_DOWNLOADER)
    dependsOn(spoofSignaturePatch)
    execute {
        val candidates = mutableListOf<Pair<String, Method>>()
        classDefForEach { cd ->
            cd.methods.filter { m ->
                m.returnType == "I" &&
                    m.parameterTypes == listOf("J", "Ljava/lang/String;") &&
                    listOf(1048576, 5242880, 52428800).all { it in m.literals() } &&
                    104857600 !in m.literals()
            }.forEach { candidates.add(cd.type to it) }
        }
        if (candidates.size != 1) throw PatchException(
            "Video Downloader 2.8.0: expected 1 connection-count adapter, found ${candidates.size}")
        val (type, found) = candidates.single()
        val method = mutableClassDefBy(type).methods.single {
            it.name == found.name && it.parameterTypes == found.parameterTypes &&
                it.returnType == found.returnType
        }
        var changed = 0
        method.instructions.toList().forEachIndexed { index, ins ->
            if (ins.opcode == Opcode.MUL_INT_LIT8 && ins is NarrowLiteralInstruction &&
                ins is TwoRegisterInstruction
            ) {
                val newLit = when (ins.narrowLiteral) { 3 -> 6; 4 -> 8; else -> null }
                if (newLit != null) {
                    method.replaceInstruction(index,
                        "mul-int/lit8 v${ins.registerA}, v${ins.registerB}, 0x${newLit.toString(16)}")
                    changed++
                }
            }
        }
        if (changed != 2) throw PatchException(
            "Video Downloader 2.8.0: expected 2 part multipliers, changed $changed")
    }
}
