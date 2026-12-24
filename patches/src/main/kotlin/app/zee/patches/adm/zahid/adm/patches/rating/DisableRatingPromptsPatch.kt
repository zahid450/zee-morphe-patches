package zahid.adm.patches.rating

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import zahid.adm.patches.shared.Constants.COMPATIBILITY_ADM
import zahid.adm.patches.shared.constLiteral
import zahid.adm.patches.shared.builderInstructions
import zahid.adm.patches.shared.replaceConst
import zahid.adm.patches.shared.sig
import zahid.adm.patches.shared.singleOrFail
import zahid.adm.patches.shared.strings

// ADM 14.0.44 rating prompt (dex analysis 2026-12-23): Pref.a()I returns the
// RATE_APP10 counter, or 9 when already rated/premium. The automatic trigger
// is in Main.K: if Pref.a() == 8, postDelayed(..., 800ms) shows the rating
// dialog. Changing the comparison const 8 -> -1 disables only the automatic
// prompt; Pref.a() itself is untouched (its 9 value also gates ads-on-exit),
// and the menu item that opens the rating dialog on request still works.

@Suppress("unused")
val disableRatingPromptsPatch = bytecodePatch(
    name = "Disable rating prompts",
    description = "Skip ADM's automatic rating prompt. The menu item that " +
        "opens the same dialog on request is left intact.",
    default = true
) {
    compatibleWith(COMPATIBILITY_ADM)

    execute {
        val main = mutableClassDefBy("Lcom/dv/get/Main;")
        val candidates = main.methods.filter { method ->
            val strings = method.strings()
            // Main.K also carries the Telegram gate keys; pin to that method.
            "TELE1_KEY" in strings && "TELE2_KEY" in strings
        }
        val method = candidates.singleOrFail("Disable rating prompts: Main trigger method")
        val insns = method.builderInstructions()
        val prefACalls = insns.indices.filter { i ->
            val ref = (insns[i] as? ReferenceInstruction)?.reference as? MethodReference
            ref != null && ref.definingClass == "Lcom/dv/get/Pref;" &&
                ref.name == "a" && ref.parameterTypes.isEmpty() && ref.returnType == "I"
        }
        val constIndices = prefACalls.flatMap { callIndex ->
            (callIndex + 1..minOf(callIndex + 4, insns.lastIndex))
                .filter { insns[it].constLiteral() == 8L }
        }.distinct()
        val constIndex = constIndices.singleOrFail(
            "Disable rating prompts: const 8 after Pref.a() in ${method.sig()}"
        )
        method.replaceConst(constIndex, 8, -1, "Disable rating prompts: trigger const 8->-1")
    }
}
