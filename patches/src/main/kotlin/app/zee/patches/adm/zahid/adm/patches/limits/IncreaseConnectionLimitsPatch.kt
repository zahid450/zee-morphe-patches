package zahid.adm.patches.limits

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.template.patches.shared.addInstructionsChecked
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import zahid.adm.patches.shared.Constants.COMPATIBILITY_ADM
import zahid.adm.patches.shared.constLiteral
import zahid.adm.patches.shared.builderInstructions
import zahid.adm.patches.shared.constStringIndex
import zahid.adm.patches.shared.fieldRefs
import zahid.adm.patches.shared.hasMethodRef
import zahid.adm.patches.shared.instructionsOrEmpty
import zahid.adm.patches.shared.methodRefs
import zahid.adm.patches.shared.replaceConst
import zahid.adm.patches.shared.replaceConstString
import zahid.adm.patches.shared.sig
import zahid.adm.patches.shared.singleOrFail
import zahid.adm.patches.shared.strings

// Stock ADM 14.0.44 ceilings (dex analysis 2026-12-23): simultaneous downloads
// max value 5, connections per download max value 16; slider value = progress+1
// everywhere. This patch raises the ceilings to 32 simultaneous and 64
// connections per download on every surface that clamps them, and changes the
// torrent default strings 210/70 to 500/100 (defaults only; stored values are
// untouched). Download defaults (2 simultaneous / 6 connections) are unchanged:
// the user moves the sliders up after patching. The download engine itself has
// no hard 16 clamp (threads flow Pref.r() -> Ltm1.l() -> part splitting).

@Suppress("unused")
val increaseConnectionLimitsPatch = bytecodePatch(
    name = "ADM: Increase connection limits",
    description = "Raise the download ceilings to 32 simultaneous downloads and " +
        "64 connections per download, and set torrent defaults to 500 global " +
        "and 100 per torrent. Move the sliders up in settings after patching; " +
        "servers may throttle or refuse many connections.",
    default = true
) {
    compatibleWith(COMPATIBILITY_ADM)

    execute {
        // ---- 1. Settings seek-preference max (all 3 network profiles) ----
        // The seek preference class (Ljg3; in 14.0.44) is configured through a
        // method (Lo23; I Log3; String I)V that calls Preference.setKey and
        // stores the max value into its own int field "b". Hook that method:
        // after it runs, if the preference key starts with DOWN_THREADS_ force
        // max=64, if DOWN_LOADS_ force max=32. Covers 3G/Wi-Fi/both profiles.
        data class SeekSite(val classType: String, val methodName: String, val params: List<String>, val returnType: String)
        val seekSites = mutableListOf<SeekSite>()
        classDefForEach { classDef ->
            for (method in classDef.methods) {
                val params = method.parameterTypes.map { it.toString() }
                if (params.size != 5 || params[1] != "I" || params[3] != "Ljava/lang/String;" || params[4] != "I") continue
                if (!method.hasMethodRef(name = "setKey")) continue
                val storesOwnMax = method.fieldRefs().any {
                    it.definingClass == classDef.type && it.name == "b" && it.type == "I"
                }
                if (!storesOwnMax) continue
                seekSites += SeekSite(classDef.type, method.name, params, method.returnType)
            }
        }
        val seekSite = seekSites.singleOrFail("Increase connection limits: seek-preference configure method")
        val seekMethod = mutableClassDefBy(seekSite.classType).methods.filter {
            it.name == seekSite.methodName &&
                it.parameterTypes.map { p -> p.toString() } == seekSite.params &&
                it.returnType == seekSite.returnType
        }.singleOrFail("Increase connection limits: seek method")
        run {
            val impl = seekMethod.implementation
                ?: throw PatchException("Increase connection limits: ${seekMethod.sig()} has no body")
            if (impl.registerCount != 6) {
                throw PatchException(
                    "Increase connection limits: ${seekMethod.sig()} has ${impl.registerCount} registers, expected 6"
                )
            }
            val insns = impl.instructions.toList()
            val returnIndex = insns.indexOfLast { it.opcode == Opcode.RETURN_VOID }
            if (returnIndex < 0 || returnIndex != insns.lastIndex) {
                throw PatchException("Increase connection limits: ${seekMethod.sig()} does not end in return-void")
            }
            // v0 = this, v4 = key String, v1 = scratch (dead at end of method).
            seekMethod.addInstructionsChecked(
                returnIndex,
                """
                    const-string v1, "DOWN_THREADS_"
                    invoke-virtual {v4, v1}, Ljava/lang/String;->startsWith(Ljava/lang/String;)Z
                    move-result v1
                    if-eqz v1, :adm_loads
                    const/16 v1, 0x40
                    iput v1, v0, ${seekSite.classType}->b:I
                    goto :adm_done
                    :adm_loads
                    const-string v1, "DOWN_LOADS_"
                    invoke-virtual {v4, v1}, Ljava/lang/String;->startsWith(Ljava/lang/String;)Z
                    move-result v1
                    if-eqz v1, :adm_done
                    const/16 v1, 0x20
                    iput v1, v0, ${seekSite.classType}->b:I
                    :adm_done
                """.trimIndent()
            )
        }

        // ---- 2. Main-screen seek rows (max-progress providers) ----
        // Threads row max progress: a ()I provider (Lbg2; in 14.0.44) whose
        // switch returns const 15 for threads and Pref.n()-1 for the current
        // simultaneous count. Anchor: ()I + invoke Pref.n()I + const 15.
        data class ProviderSite(val classType: String, val methodName: String)
        val threadMaxSites = mutableListOf<ProviderSite>()
        val loadMaxSites = mutableListOf<ProviderSite>()
        classDefForEach { classDef ->
            for (method in classDef.methods) {
                if (method.parameterTypes.isNotEmpty() || method.returnType != "I") continue
                val insns = method.instructionsOrEmpty()
                if (insns.isEmpty()) continue
                val callsPrefN = method.methodRefs().any {
                    it.definingClass == "Lcom/dv/get/Pref;" && it.name == "n" && it.returnType == "I"
                }
                val hasConst15 = insns.any { it.constLiteral() == 15L }
                if (callsPrefN && hasConst15) {
                    threadMaxSites += ProviderSite(classDef.type, method.name)
                }
                // Loads row max progress: a ()I provider (Lyf2;) that ignores
                // its byte tag and just returns const 4; its class also
                // provides call()String reading Pref.x (the list-bottom text).
                val nonNop = insns.filter { it.opcode != Opcode.NOP }
                // 14.0.44 shape: sget-object Main.z1 (dead), const/4 4, return.
                if (nonNop.size == 3 && nonNop[1].constLiteral() == 4L &&
                    nonNop[2].opcode == Opcode.RETURN
                ) {
                    val classReadsPrefX = classDef.methods.any { other ->
                        other.methodRefs().any {
                            it.definingClass == "Lcom/dv/get/Pref;" && it.name == "x"
                        }
                    }
                    if (classReadsPrefX) loadMaxSites += ProviderSite(classDef.type, method.name)
                }
            }
        }
        val threadMaxSite = threadMaxSites.singleOrFail("Increase connection limits: threads max-progress provider")
        run {
            val method = mutableClassDefBy(threadMaxSite.classType).methods.filter {
                it.name == threadMaxSite.methodName && it.parameterTypes.isEmpty() && it.returnType == "I"
            }.singleOrFail("Increase connection limits: threads provider method")
            val insns = method.builderInstructions()
            val constIndices = insns.indices.filter { insns[it].constLiteral() == 15L }
            val index = constIndices.singleOrFail("Increase connection limits: const 15 in threads provider")
            method.replaceConst(index, 15, 63, "Increase connection limits: threads max progress 15->63")
        }
        val loadMaxSite = loadMaxSites.singleOrFail("Increase connection limits: loads max-progress provider")
        run {
            val method = mutableClassDefBy(loadMaxSite.classType).methods.filter {
                it.name == loadMaxSite.methodName && it.parameterTypes.isEmpty() && it.returnType == "I"
            }.singleOrFail("Increase connection limits: loads provider method")
            val insns = method.builderInstructions()
            val index = insns.indices.filter { insns[it].constLiteral() == 4L }
                .singleOrFail("Increase connection limits: const 4 in loads provider")
            method.replaceConst(index, 4, 31, "Increase connection limits: loads max progress 4->31")
        }

        // ---- 3. Per-site editor (ASite.onCreate) and per-download editor ----
        // ProgressBar.setMax(const) sites: ASite loads seek (field Lh7;.p)
        // const 4 -> 31, threads seek (Lh7;.u) const 15 -> 63; AEditor
        // threads seek (Lng4;.G) const 15 -> 63. Speed (945) and errors (31)
        // seeks are left alone.
        fun patchSetMax(classType: String, holderType: String, fieldName: String, expected: Long, newValue: Int, what: String) {
            val mutableClass = mutableClassDefBy(classType)
            var patched = 0
            for (method in mutableClass.methods) {
                val insns = if (method.implementation == null) continue else method.builderInstructions()
                for (i in insns.indices) {
                    val ref = (insns[i] as? ReferenceInstruction)?.reference as? MethodReference ?: continue
                    if (ref.name != "setMax" || ref.definingClass != "Landroid/widget/ProgressBar;") continue
                    // Look back a few instructions for the seek view field and
                    // the const feeding setMax.
                    // Field load is 2-3 instructions before setMax, const immediately
                    // before it; a wider window would match neighbouring seeks.
                    val window = (maxOf(0, i - 4) until i).toList()
                    val hasField = window.any { j ->
                        val f = (insns[j] as? ReferenceInstruction)?.reference as? FieldReference
                        f != null && f.definingClass == holderType && f.name == fieldName
                    }
                    if (!hasField) continue
                    val constIndex = if (insns[i - 1].constLiteral() == expected) i - 1 else null
                        ?: throw PatchException("$what: no const $expected before setMax in ${method.sig()}")
                    method.replaceConst(constIndex, expected, newValue, what)
                    patched++
                }
            }
            if (patched != 1) throw PatchException("$what: expected 1 setMax site in $classType, patched $patched")
        }
        patchSetMax("Lcom/dv/get/ASite;", "Lh7;", "p", 4, 31, "Increase connection limits: ASite loads setMax 4->31")
        patchSetMax("Lcom/dv/get/ASite;", "Lh7;", "u", 15, 63, "Increase connection limits: ASite threads setMax 15->63")
        patchSetMax("Lcom/dv/get/AEditor;", "Lng4;", "G", 15, 63, "Increase connection limits: AEditor threads setMax 15->63")

        // ---- 4. Torrent defaults 210/70 -> 500/100 (Pref init) ----
        run {
            val pref = mutableClassDefBy("Lcom/dv/get/Pref;")
            val candidates = pref.methods.filter { method ->
                val strings = method.strings()
                "TORR_MAXCONNECT" in strings && "TORR_MAXCONNECTPER" in strings &&
                    "210" in strings && "70" in strings
            }
            val method = candidates.singleOrFail("Increase connection limits: Pref torrent-defaults method")
            fun patchDefault(key: String, expected: String, newValue: String) {
                val insns = method.builderInstructions()
                val keyIndex = insns.constStringIndex(key)
                if (keyIndex < 0) throw PatchException("Increase connection limits: \"$key\" not in ${method.sig()}")
                val valueIndex = (keyIndex + 1..minOf(keyIndex + 4, insns.lastIndex)).firstOrNull { j ->
                    val s = ((insns[j] as? ReferenceInstruction)?.reference as?
                        com.android.tools.smali.dexlib2.iface.reference.StringReference)?.string
                    insns[j].opcode == Opcode.CONST_STRING && s == expected
                } ?: throw PatchException(
                    "Increase connection limits: default \"$expected\" not found after \"$key\" in ${method.sig()}"
                )
                method.replaceConstString(
                    valueIndex, expected, newValue,
                    "Increase connection limits: $key default $expected->$newValue"
                )
            }
            patchDefault("TORR_MAXCONNECT", "210", "500")
            patchDefault("TORR_MAXCONNECTPER", "70", "100")
        }
    }
}
