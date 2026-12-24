package zahid.idm.patches.limits

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.classDefForEach
import app.morphe.patcher.patch.mutableClassDefBy
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.resourcePatch
import org.w3c.dom.Element
import app.template.patches.shared.addInstructionsChecked
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import zahid.idm.patches.shared.Constants.COMPATIBILITY_IDM
import zahid.idm.patches.shared.builderInstructions
import zahid.idm.patches.shared.constLiteral
import zahid.idm.patches.shared.constStringIndex
import zahid.idm.patches.shared.replaceConst
import zahid.idm.patches.shared.requireRegisterFits4Bit
import zahid.idm.patches.shared.scratchRegisters
import zahid.idm.patches.shared.sig
import zahid.idm.patches.shared.singleOrFail
import zahid.idm.patches.shared.strings
import zahid.idm.patches.shared.thisRegister

// Stock 1DM 20.0/21.0 ceilings (dex audit 2026-12-23): 10 simultaneous
// downloads and 16 parts per download; the stored slider value is
// count-1 in both cases (settings XML maxValue 9/15, defaults 2/7 =
// 3 simultaneous / 8 parts). This patch raises both slider surfaces to
// stored max 31/63 (= 32 simultaneous / 64 parts). Defaults are
// unchanged; the user moves the sliders up after patching.
//  - Settings: SeekPreference.onBindView clamps the value to its max
//    field and calls ProgressBar.setMax(maxField). The max field is
//    discovered from the iget immediately before that setMax; a keyed
//    prologue (Preference.getKey) forces it to 31/63 before the clamp.
//  - Main list: the Lidm/.../t; list builder creates seek items with
//    const max 9 for "idm_pref_download_count" and 15 for
//    "idm_pref_download_part"; both consts are raised in place.
//  - Download dialogs: layouts new_download / new_download_batch hardcode
//    the parts SeekBar android:max=15, progress=7 and endpoint text "16".
//    The dialog code clamps threadnum to getMax()+1, so a stored 64 was
//    reset to progress+1 = 8 (label still showed 64: display only, the
//    1.0.2 device bug). A resource dependency raises the layout max to
//    63 and the endpoint text to "64", so progress 63 = real 64 parts.
// The config loaders add 1 with no clamp and the download engine
// compares against the config value with no hard 10/16 clamp (audit),
// so the raised values flow through; the min-part-size logic can still
// cap parts on small files. Torrent limits are already editable
// EditText prefs defaulting to 500/500 and need no change.

private const val SEEK_PREF = "Lidm/internet/download/manager/SeekPreference;"
// The main-list builder's utility class is obfuscated differently per
// version (21.0: Lidm/internet/download/manager/t;; 20.0: Li/x73;), so
// the builder is found by its preference-key strings, never by class name.

private val downloadDialogPartsLayoutPatch = resourcePatch {
    execute {
        for (layout in listOf(
            "res/layout/new_download.xml",
            "res/layout/new_download_batch.xml"
        )) {
            document(layout).use { document ->
                val elements = document.getElementsByTagName("*")
                var seekBars = 0
                var endpoints = 0
                for (i in 0 until elements.length) {
                    val element = elements.item(i) as? Element ?: continue
                    if (element.tagName.endsWith("SeekBar") &&
                        element.getAttribute("android:max") == "15"
                    ) {
                        element.setAttribute("android:max", "63")
                        seekBars++
                    }
                    if (element.getAttribute("android:text") == "16") {
                        element.setAttribute("android:text", "64")
                        endpoints++
                    }
                }
                if (seekBars != 1 || endpoints != 1) {
                    throw PatchException(
                        "Increase connection limits: $layout expected 1 parts " +
                            "SeekBar (max 15) and 1 endpoint text 16, found " +
                            "$seekBars/$endpoints"
                    )
                }
            }
        }
    }
}

@Suppress("unused")
val increaseConnectionLimitsPatch = patch(
    name = "Increase connection limits",
    description = "Raise the download ceilings to 32 simultaneous downloads " +
        "and 64 parts per download. Move the sliders up in settings after " +
        "patching; servers may throttle or refuse many connections.",
    default = true
) {
    compatibleWith(COMPATIBILITY_IDM)

    dependsOn(downloadDialogPartsLayoutPatch)

    execute {
        // ---- 1. Settings SeekPreference max, keyed by preference key ----
        run {
            val method = mutableClassDefBy(SEEK_PREF).methods.filter {
                it.name == "onBindView" &&
                    it.parameterTypes.map { p -> p.toString() } ==
                    listOf("Landroid/view/View;") &&
                    it.returnType == "V"
            }.singleOrFail("Increase connection limits: SeekPreference.onBindView")
            val insns = method.builderInstructions()
            val firstRef = (insns.firstOrNull() as? ReferenceInstruction)?.reference
                as? MethodReference
            if (insns.firstOrNull()?.opcode != Opcode.INVOKE_SUPER ||
                firstRef?.definingClass != "Landroid/preference/Preference;" ||
                firstRef.name != "onBindView"
            ) {
                throw PatchException(
                    "Increase connection limits: unexpected prologue in ${method.sig()}"
                )
            }
            // Max field = own-class int field loaded immediately before
            // the single ProgressBar.setMax call.
            val setMaxIndices = insns.indices.filter { i ->
                val ref = (insns[i] as? ReferenceInstruction)?.reference as? MethodReference
                ref?.definingClass == "Landroid/widget/ProgressBar;" && ref.name == "setMax"
            }
            val setMaxIndex = setMaxIndices.singleOrFail(
                "Increase connection limits: ProgressBar.setMax in SeekPreference.onBindView"
            )
            val maxField = (insns.getOrNull(setMaxIndex - 1) as? ReferenceInstruction)
                ?.reference as? FieldReference
            if (insns.getOrNull(setMaxIndex - 1)?.opcode != Opcode.IGET ||
                maxField?.definingClass != SEEK_PREF || maxField.type != "I"
            ) {
                throw PatchException(
                    "Increase connection limits: no own int field load before setMax in ${method.sig()}"
                )
            }
            // Two verified dead locals + computed this register (no
            // hardcoded counts: 20.0/21.0 both have 6 registers here,
            // but the hook must not depend on that). Runs before the
            // value clamp and setMax, so a stored 31/63 survives binding.
            // "key".equals(getKey()) is null-safe for keyless preferences.
            val self = method.requireRegisterFits4Bit(
                method.thisRegister("Increase connection limits: SeekPreference.onBindView"),
                "Increase connection limits: SeekPreference.onBindView this"
            )
            val (scratchKey, scratchTmp) =
                method.scratchRegisters(2, "Increase connection limits: SeekPreference.onBindView")
            method.addInstructionsChecked(
                0,
                """
                    invoke-virtual {v$self}, Landroid/preference/Preference;->getKey()Ljava/lang/String;
                    move-result-object v$scratchKey
                    const-string v$scratchTmp, "idm_pref_download_count"
                    invoke-virtual {v$scratchTmp, v$scratchKey}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
                    move-result v$scratchTmp
                    if-eqz v$scratchTmp, :zee_part
                    const/16 v$scratchKey, 0x1f
                    iput v$scratchKey, v$self, $SEEK_PREF->${maxField.name}:I
                    goto :zee_done
                    :zee_part
                    const-string v$scratchTmp, "idm_pref_download_part"
                    invoke-virtual {v$scratchTmp, v$scratchKey}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
                    move-result v$scratchTmp
                    if-eqz v$scratchTmp, :zee_done
                    const/16 v$scratchKey, 0x3f
                    iput v$scratchKey, v$self, $SEEK_PREF->${maxField.name}:I
                    :zee_done
                """.trimIndent()
            )
        }

        // ---- 2. Main-list seek items (consts anchored on keys) ----
        run {
            data class BuilderSite(
                val classType: String, val methodName: String,
                val params: List<String>, val returnType: String
            )
            val sites = mutableListOf<BuilderSite>()
            classDefForEach { classDef ->
                for (method in classDef.methods) {
                    val strings = method.strings()
                    if ("idm_pref_download_count" in strings &&
                        "idm_pref_download_part" in strings &&
                        "nav_download_count_selection" in strings &&
                        "nav_number_parts_selection" in strings
                    ) {
                        sites += BuilderSite(
                            classDef.type, method.name,
                            method.parameterTypes.map { it.toString() },
                            method.returnType
                        )
                    }
                }
            }
            val site = sites.singleOrFail(
                "Increase connection limits: main-list builder"
            )
            val method = mutableClassDefBy(site.classType).methods.filter {
                it.name == site.methodName &&
                    it.parameterTypes.map { p -> p.toString() } == site.params &&
                    it.returnType == site.returnType
            }.singleOrFail("Increase connection limits: main-list builder lookup")
            fun raiseAfterKey(key: String, expected: Long, newValue: Int) {
                val insns = method.builderInstructions()
                val keyIndex = insns.constStringIndex(key)
                if (keyIndex < 0) {
                    throw PatchException(
                        "Increase connection limits: \"$key\" not in ${method.sig()}"
                    )
                }
                // Stock shape: const-string key; const/16 v6, <max>;
                // invoke-static yu4 seek-item factory. Allow a small window.
                val constIndices = (keyIndex + 1..minOf(keyIndex + 3, insns.lastIndex))
                    .filter { insns[it].constLiteral() == expected }
                val constIndex = constIndices.singleOrFail(
                    "Increase connection limits: const $expected after \"$key\""
                )
                method.replaceConst(
                    constIndex, expected, newValue,
                    "Increase connection limits: $key max $expected->$newValue"
                )
            }
            raiseAfterKey("idm_pref_download_count", 9, 31)
            raiseAfterKey("idm_pref_download_part", 15, 63)
        }
    }
}
