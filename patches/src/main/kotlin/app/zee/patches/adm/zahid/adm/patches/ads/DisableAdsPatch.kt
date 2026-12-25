package zahid.adm.patches.ads

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.returnEarly
import app.template.patches.shared.addInstructionsChecked
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import zahid.adm.patches.shared.Constants.COMPATIBILITY_ADM
import zahid.adm.patches.shared.constLiteral
import zahid.adm.patches.shared.builderInstructions
import zahid.adm.patches.shared.constStringIndex
import zahid.adm.patches.shared.hasMethodRef
import zahid.adm.patches.shared.instructionsOrEmpty
import zahid.adm.patches.shared.registerAOrFail
import zahid.adm.patches.shared.replaceConst
import zahid.adm.patches.shared.sig
import zahid.adm.patches.shared.singleOrFail
import zahid.adm.patches.shared.strings

// ADM 14.0.44 ad surfaces (dex analysis 2026-12-23):
//  - Lgg5; is the ad/premium manager. gg5.a()V shows the Appodeal banner,
//    gg5.b(MyActivity)V initialises Appodeal interstitials,
//    gg5.c(MyActivity)V shows an interstitial ("AppoInterShow" throttle).
//    All three are void and safe to return early. gg5.d (remote-config /
//    setup), gg5.g (buy/premium dialog) and gg5.i (RevenueCat init) are
//    deliberately left intact.
//  - Lo;.run()V is a byte-tagged runnable: case 24 creates the AppBrain
//    banner and initialises Appodeal banners, case 27 inflates the
//    "Disable ads" promo banner. Guard both cases at the switch.
//  - The Telegram join prompt is inflated in Main.K when TELE1_KEY < 2 and
//    TELE2_KEY < 9; forcing the first threshold const 2 -> 0 makes the
//    gate always skip (the counter is always >= 0).

@Suppress("unused")
val disableAdsPatch = bytecodePatch(
    name = "ADM: Disable ads",
    description = "Removes ADM ads and prompts: Appodeal banner and " +
        "interstitial ads, the AppBrain banner, the 'Disable ads' promo " +
        "banner, and the Telegram join prompt.",
    default = true
) {
    compatibleWith(COMPATIBILITY_ADM)

    execute {
        // ---- 1. Appodeal banner / interstitial init / interstitial show ----
        data class AdSite(val classType: String, val methodName: String, val params: List<String>)
        val bannerSites = mutableListOf<AdSite>()
        val initSites = mutableListOf<AdSite>()
        val showSites = mutableListOf<AdSite>()
        classDefForEach { classDef ->
            // Only ADM's own manager class carries all of these together.
            val classStrings = classDef.methods.flatMap { it.strings() }.toSet()
            if ("AppoInterShow" !in classStrings || "Disable Ads" !in classStrings) return@classDefForEach
            for (method in classDef.methods) {
                if (method.returnType != "V") continue
                val params = method.parameterTypes.map { it.toString() }
                when {
                    params.isEmpty() && method.hasMethodRef("Lcom/appodeal/ads/Appodeal;", "getBannerView") ->
                        bannerSites += AdSite(classDef.type, method.name, params)
                    params.size == 1 && method.hasMethodRef("Lcom/appodeal/ads/Appodeal;", "initialize") &&
                        method.hasMethodRef(name = "setInterstitialCallbacks") ->
                        initSites += AdSite(classDef.type, method.name, params)
                    params.size == 1 && "AppoInterShow" in method.strings() ->
                        showSites += AdSite(classDef.type, method.name, params)
                }
            }
        }
        for ((what, site) in listOf(
            "banner show" to bannerSites.singleOrFail("Disable ads: Appodeal banner method"),
            "interstitial init" to initSites.singleOrFail("Disable ads: Appodeal interstitial init method"),
            "interstitial show" to showSites.singleOrFail("Disable ads: Appodeal interstitial show method")
        )) {
            val method = mutableClassDefBy(site.classType).methods.filter {
                it.name == site.methodName &&
                    it.parameterTypes.map { p -> p.toString() } == site.params &&
                    it.returnType == "V"
            }.singleOrFail("Disable ads: $what method lookup")
            method.returnEarly()
        }

        // ---- 2. AppBrain banner init + Disable-ads promo (Lo.run cases) ----
        data class RunSite(val classType: String)
        val runSites = mutableListOf<RunSite>()
        classDefForEach { classDef ->
            for (method in classDef.methods) {
                if (method.name != "run" || method.parameterTypes.isNotEmpty() || method.returnType != "V") continue
                val strings = method.strings()
                val hasAppBrain = method.instructionsOrEmpty().any { insn ->
                    val ref = (insn as? ReferenceInstruction)?.reference
                    ref != null && ref.toString().contains("Lcom/appbrain/AppBrainBanner;")
                }
                if (hasAppBrain && "main-toolend" in strings) runSites += RunSite(classDef.type)
            }
        }
        val runSite = runSites.singleOrFail("Disable ads: AppBrain runnable class")
        run {
            val method = mutableClassDefBy(runSite.classType).methods.filter {
                it.name == "run" && it.parameterTypes.isEmpty() && it.returnType == "V"
            }.singleOrFail("Disable ads: runnable run() method")
            val insns = method.builderInstructions()
            // Expected prologue (14.0.44): move-object/from16 v0, v130;
            // iget-byte v1, v0, Lo;->a:B; const/16 v2, 8; const/4 v3, 0;
            // const/4 v4, 1; const/4 v5, 0; packed-switch v1, ...
            val switchIndex = insns.indexOfFirst { it.opcode == Opcode.PACKED_SWITCH }
            if (switchIndex < 0) throw PatchException("Disable ads: no packed-switch in ${method.sig()}")
            val iget = insns.getOrNull(1)
            val igetField = (iget as? ReferenceInstruction)?.reference as? FieldReference
            if (iget == null || iget.opcode != Opcode.IGET_BYTE ||
                igetField?.definingClass != runSite.classType || igetField.name != "a" || igetField.type != "B"
            ) {
                throw PatchException("Disable ads: unexpected runnable prologue in ${method.sig()}")
            }
            val tagRegister = iget.registerAOrFail("Disable ads: tag register")
            val const8 = insns.getOrNull(2)
            if (const8 == null || const8.constLiteral() != 8L) {
                val head = insns.take(8).mapIndexed { i, insn -> "$i:${insn.opcode}/${insn.constLiteral()}/${insn.javaClass.name}" }
                throw PatchException("Disable ads: expected const 8 after tag load in ${method.sig()}, head=$head")
            }
            val scratch = const8.registerAOrFail("Disable ads: scratch register")
            if (tagRegister > 15 || scratch > 15) {
                throw PatchException("Disable ads: tag/scratch register above v15 in ${method.sig()}")
            }
            // Case 24 = AppBrain banner + Appodeal banner init,
            // case 27 = "Disable ads" promo banner. Restore scratch=8 after.
            method.addInstructionsChecked(
                switchIndex,
                """
                    const/16 v$scratch, 0x18
                    if-ne v$tagRegister, v$scratch, :adm_not24
                    return-void
                    :adm_not24
                    const/16 v$scratch, 0x1b
                    if-ne v$tagRegister, v$scratch, :adm_not27
                    return-void
                    :adm_not27
                    const/16 v$scratch, 0x8
                """.trimIndent()
            )
        }

        // ---- 3. Telegram join prompt gate in Main.K ----
        run {
            val main = mutableClassDefBy("Lcom/dv/get/Main;")
            val candidates = main.methods.filter { method ->
                val strings = method.strings()
                "TELE1_KEY" in strings && "TELE2_KEY" in strings
            }
            val method = candidates.singleOrFail("Disable ads: Main Telegram-gate method")
            val insns = method.builderInstructions()
            val tele2Index = insns.constStringIndex("TELE2_KEY")
            if (tele2Index < 0) throw PatchException("Disable ads: TELE2_KEY not in ${method.sig()}")
            // After TELE2_KEY getInt: const/4 v8, 2 (TELE1 threshold),
            // const/4 v9, 1, if-ge v4, v8, skip. Force threshold to 0.
            val constIndex = (tele2Index + 1..minOf(tele2Index + 8, insns.lastIndex))
                .firstOrNull { insns[it].constLiteral() == 2L }
                ?: throw PatchException("Disable ads: Telegram threshold const 2 not found in ${method.sig()}")
            method.replaceConst(constIndex, 2, 0, "Disable ads: Telegram gate threshold 2->0")
        }
    }
}
