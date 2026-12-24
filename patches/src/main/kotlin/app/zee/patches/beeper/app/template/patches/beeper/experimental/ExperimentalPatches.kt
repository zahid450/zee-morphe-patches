package app.template.patches.beeper.experimental

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch
import app.template.patches.beeper.premium.SdkAccountCapsFingerprint
import app.template.patches.shared.Constants.COMPATIBILITY_BEEPER
import app.template.patches.shared.addInstructionsAtControlFlowLabelChecked
import app.template.patches.shared.addInstructionsChecked
import app.template.patches.shared.requireNoBranchTargetAt
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference
import org.w3c.dom.Element

private fun Method.strings(): Set<String> =
    implementation?.instructions?.mapNotNull {
        if (it.opcode == Opcode.CONST_STRING)
            ((it as? ReferenceInstruction)?.reference as? StringReference)?.string else null
    }?.toSet() ?: emptySet()

// ---- Hide upgrade / lapsed banners ----
@Suppress("unused")
val hideUpgradeBannersPatch = bytecodePatch(
    name = "Hide upgrade banners",
    description = "Hides lapsed-subscription banner, remaining-accounts upgrade text and incognito advert.",
) {
    compatibleWith(COMPATIBILITY_BEEPER)
    execute {
        // SubscriptionWarningPopover ctor: force showFrom=dismissAt=-1 (never visible)
        val pop = mutableClassDefBy(
            "Lcom/beeper/chat/booper/inbox/view/popover/PopoverKind\$SubscriptionWarningPopover;"
        )
        val ctor = pop.methods.singleOrNull {
            it.name == "<init>" && it.parameterTypes.size == 6 &&
                it.parameterTypes[1].toString() == "Ljava/time/Instant;" &&
                it.parameterTypes[2].toString() == "Z" &&
                it.parameterTypes.drop(3).map(CharSequence::toString) == listOf("J", "J", "J")
        } ?: throw PatchException("Hide upgrade: SubscriptionWarningPopover ctor not found")
        if (ctor.implementation?.registerCount != 10)
            throw PatchException("Hide upgrade: popover ctor registers ${ctor.implementation?.registerCount}, expected 10")
        ctor.addInstructionsChecked(0, "const-wide/16 v4, -0x1\nconst-wide/16 v6, -0x1")

        // RemainingAccountsUpgradeText -> return-void
        val screen = mutableClassDefBy(
            "Lcom/beeper/chat/booper/connect/ui/AddAccountsV2ScreenKt;"
        )
        val rem = screen.methods.filter { it.name == "RemainingAccountsUpgradeText" }
        if (rem.size != 1) throw PatchException("Hide upgrade: RemainingAccountsUpgradeText ${rem.size}, expected 1")
        rem.single().addInstructionsChecked(0, "return-void")

        // Incognito advert/expired state ctor (ZZZZInteger): advertise=expired=false
        val types = mutableListOf<String>()
        classDefForEach { cd ->
            val all = cd.methods.flatMap { it.strings() }.toSet()
            if ("State(advertise=" in all && ", expired=" in all && ", optedIn=" in all) types += cd.type
        }
        if (types.size != 1) throw PatchException("Hide upgrade: incognito state classes ${types.size}: $types")
        val state = mutableClassDefBy(types.single())
        val sctor = state.methods.singleOrNull {
            it.name == "<init>" && it.parameterTypes.map(CharSequence::toString) ==
                listOf("Z", "Z", "Z", "Z", "Ljava/lang/Integer;")
        } ?: throw PatchException("Hide upgrade: incognito state ctor not found")
        if (sctor.implementation?.registerCount != 6)
            throw PatchException("Hide upgrade: incognito ctor registers ${sctor.implementation?.registerCount}, expected 6")
        sctor.addInstructionsChecked(0, "const/4 v1, 0x0\nconst/4 v2, 0x0")
    }
}

// ---- Hide non-essential popovers ----
@Suppress("unused")
val hidePopoversPatch = bytecodePatch(
    name = "Hide non-essential popovers",
    description = "Hides Rate, Connect-more, Play/nightly update and Labels migration popovers. Safety popovers kept.",
) {
    compatibleWith(COMPATIBILITY_BEEPER)
    execute {
        // Producer collectors: cast-string unique per kind. Condition field X:Z loaded at insn 2 into v1.
        // 1.0.2: one pass over all classes collects every collector (was one full scan per kind
        // plus one for Nightly); exact-one checks and edit order are unchanged.
        val kinds = listOf("RateBeeperPopover", "GooglePlayUpdatePopover", "LabelsV2MigrationPromptPopover")
        fun castString(kind: String) = "null cannot be cast to non-null type " +
            "com.beeper.chat.booper.inbox.view.popover.PopoverKind.$kind"
        val foundByKind = kinds.associateWith { mutableListOf<Pair<String, String>>() }
        val nightlyFound = mutableListOf<Pair<String, String>>()
        classDefForEach { cd ->
            for (m in cd.methods) {
                val strs = m.strings()
                if (strs.isEmpty()) continue
                val sig = "${m.name}(${m.parameterTypes.joinToString("")})${m.returnType}"
                if ("Unknown popover type: " in strs) {
                    for (kind in kinds) if (castString(kind) in strs) foundByKind.getValue(kind) += cd.type to sig
                }
                if (castString("NightlyUpdatePopover") in strs) nightlyFound += cd.type to sig
            }
        }
        for (kind in kinds) {
            val found = foundByKind.getValue(kind)
            if (found.size != 1) throw PatchException("Hide popovers: $kind collectors ${found.size}: $found")
            val (type, sig) = found.single()
            val method = mutableClassDefBy(type).methods.single {
                "${it.name}(${it.parameterTypes.joinToString("")})${it.returnType}" == sig
            }
            val insns = method.implementation!!.instructions.toList()
            // first iget-boolean into a register <=15 near start is the show condition
            val idx = insns.indices.firstOrNull { i ->
                i < 10 && insns[i].opcode == Opcode.IGET_BOOLEAN
            } ?: throw PatchException("Hide popovers: $kind no condition iget-boolean")
            val reg = (insns[idx] as TwoRegisterInstruction).registerA
            if (reg > 15) throw PatchException("Hide popovers: $kind condition v$reg >15")
            // A jump straight to the next instruction would skip the force.
            method.requireNoBranchTargetAt(idx + 1, "Hide popovers $kind condition force")
            method.addInstructionsChecked(idx + 1, "const/4 v$reg, 0x0")
        }
        // Nightly: force showFrom=-1 before both copy$default invokes on named class
        if (nightlyFound.size != 1) throw PatchException("Hide popovers: Nightly collectors ${nightlyFound.size}")
        val (type, sig) = nightlyFound.single()
        val method = mutableClassDefBy(type).methods.single {
            "${it.name}(${it.parameterTypes.joinToString("")})${it.returnType}" == sig
        }
        val insns = method.implementation!!.instructions.toList()
        val sites = insns.indices.filter { i ->
            val ref = (insns[i] as? ReferenceInstruction)?.reference as? MethodReference
            ref != null && ref.name == "copy\$default" &&
                ref.definingClass.endsWith("PopoverKind\$NightlyUpdatePopover;")
        }
        if (sites.size != 2) throw PatchException("Hide popovers: Nightly copy sites ${sites.size}, expected 2")
        for (i in sites.sortedDescending()) {
            val start = (insns[i] as RegisterRangeInstruction).startRegister
            val showFrom = start + 2
            if (showFrom > 255) throw PatchException("Hide popovers: Nightly showFrom v$showFrom >255")
            method.addInstructionsAtControlFlowLabelChecked(i, "const-wide/16 v$showFrom, -0x1")
        }
        // ConnectMoreAccounts: verified dead/unreachable in 4.70.2, no producer to hook.
    }
}

@Suppress("unused")
val enableRemainingFlagsPatch = bytecodePatch(
    name = "Enable remaining feature flags",
    description = "Enables undo-send. Polls/delete/disappearing/archive flags are dead columns in 4.70.2.",
) {
    compatibleWith(COMPATIBILITY_BEEPER)
    execute { forceBooleanFlagAndSeed("undo-send", "Enable remaining flags") }
}

@Suppress("unused")
val developerToolsPatch = bytecodePatch(
    name = "Show Developer Tools",
    description = "Opt-in: shows Developer Tools and enables dev mode. Contains destructive tools; bug reports can send logs/plan to Beeper.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_BEEPER)
    execute { forceBooleanFlagAndSeed("show-developer-tools", "Developer Tools") }
}

// Shared flag force+seed, mirroring Enable Premium's proven pattern.
private fun app.morphe.patcher.patch.BytecodePatchContext.forceBooleanFlagAndSeed(key: String, label: String) {
    // 1.0.2: drop any stale fingerprint match from an earlier patch run in the same
    // process (Manager re-patch); re-resolving finds the same mutable method in-run,
    // so Enable Premium's edits to it are preserved. Same guard GmsCore already uses.
    SdkAccountCapsFingerprint.clearMatch()
    val caps = SdkAccountCapsFingerprint.method
    val insns = caps.implementation!!.instructions.toList()
    val keyIndex = insns.indexOfFirst {
        it.opcode == Opcode.CONST_STRING &&
            ((it as ReferenceInstruction).reference as StringReference).string == key
    }
    if (keyIndex < 0) throw PatchException("$label: flag \"$key\" not found")
    // flow field
    val fieldIndex = (keyIndex + 1 until minOf(keyIndex + 25, insns.size)).firstOrNull { i ->
        insns[i].opcode == Opcode.IGET_OBJECT &&
            ((insns[i] as ReferenceInstruction).reference as FieldReference).definingClass == caps.definingClass
    } ?: throw PatchException("$label: no flow field after \"$key\"")
    val field = (insns[fieldIndex] as ReferenceInstruction).reference as FieldReference
    // write call
    val callIndex = (keyIndex + 1 until minOf(keyIndex + 32, insns.size)).firstOrNull { i ->
        val ref = (insns[i] as? ReferenceInstruction)?.reference as? MethodReference
        insns[i].opcode == Opcode.INVOKE_STATIC && ref != null && ref.returnType == "V" &&
            ref.parameterTypes.size == 3 && ref.parameterTypes[0].toString() == "Z" &&
            ref.parameterTypes[2].toString() == "Ljava/lang/Object;"
    } ?: (keyIndex + 1 until minOf(keyIndex + 32, insns.size)).firstOrNull { i ->
        val ref = (insns[i] as? ReferenceInstruction)?.reference as? MethodReference
        insns[i].opcode == Opcode.INVOKE_STATIC && ref != null && ref.name == "valueOf" &&
            ref.definingClass == "Ljava/lang/Boolean;" &&
            ref.parameterTypes.map(CharSequence::toString) == listOf("Z")
    } ?: throw PatchException("$label: no flag write after \"$key\"")
    val reg = (insns[callIndex] as FiveRegisterInstruction).registerC
    if (reg > 15) throw PatchException("$label: flag register v$reg >15")
    caps.addInstructionsAtControlFlowLabelChecked(callIndex, "const/4 v$reg, 0x1")
    // seed in constructor via flow setter discovered after max-accounts
    val setterIndex = run {
        val mk = insns.indexOfFirst {
            it.opcode == Opcode.CONST_STRING &&
                ((it as ReferenceInstruction).reference as StringReference).string == "max-accounts"
        }
        (mk + 1 until minOf(mk + 32, insns.size)).firstOrNull { i ->
            val ref = (insns[i] as? ReferenceInstruction)?.reference as? MethodReference
            insns[i].opcode == Opcode.INVOKE_VIRTUAL && ref != null &&
                ref.definingClass == field.type && ref.returnType == "Z" &&
                ref.parameterTypes.map(CharSequence::toString) ==
                listOf("Ljava/lang/Object;", "Ljava/lang/Object;")
        } ?: throw PatchException("$label: no flow setter")
    }
    val setter = (insns[setterIndex] as ReferenceInstruction).reference as MethodReference
    val init = mutableClassDefBy(caps.definingClass).methods.singleOrNull {
        it.name == "<init>" && it.parameterTypes.isEmpty()
    } ?: throw PatchException("$label: SDK constructor not found")
    val rc = init.implementation?.registerCount ?: throw PatchException("$label: ctor no impl")
    if (rc < 4) throw PatchException("$label: ctor registers $rc")
    val thisReg = rc - 1
    val initInsns = init.implementation!!.instructions.toList()
    val ret = initInsns.lastIndex
    if (initInsns[ret].opcode != Opcode.RETURN_VOID) throw PatchException("$label: ctor no return-void end")
    init.requireNoBranchTargetAt(ret, "$label flag seed")
    init.addInstructionsChecked(
        ret,
        "iget-object v0, v$thisReg, ${field.definingClass}->${field.name}:${field.type}\n" +
            "const/4 v1, 0x0\n" +
            "sget-object v2, Ljava/lang/Boolean;->TRUE:Ljava/lang/Boolean;\n" +
            "invoke-virtual {v0, v1, v2}, ${field.type}->${setter.name}" +
            "(Ljava/lang/Object;Ljava/lang/Object;)Z",
    )
}

// ---- Screenshot privacy ----
@Suppress("unused")
val screenshotPrivacyPatch = bytecodePatch(
    name = "Screenshot privacy",
    description = "Blocks screenshots/recording and blanks recents preview (FLAG_SECURE), incl. auth WebView and note screens.",
) {
    compatibleWith(COMPATIBILITY_BEEPER)
    execute {
        // 1.0.1: WebViewActivity (bridge auth login/passkey/QR) and
        // NoteInBeeperActivity (shared-note content) were not covered in 1.0.0,
        // so those screens could still be captured / shown in recents.
        for (type in listOf(
            "Lcom/beeper/chat/booper/MainActivity;",
            "Lcom/beeper/chat/booper/BubbleActivity;",
            "Lcom/beeper/chat/booper/connect/WebViewActivity;",
            "Lcom/beeper/chat/booper/NoteInBeeperActivity;",
        )) {
            val cls = mutableClassDefBy(type)
            val onCreate = cls.methods.singleOrNull {
                it.name == "onCreate" &&
                    it.parameterTypes.map(CharSequence::toString) == listOf("Landroid/os/Bundle;")
            } ?: throw PatchException("Screenshot privacy: $type onCreate not found")
            val rc = onCreate.implementation?.registerCount
                ?: throw PatchException("Screenshot privacy: $type no impl")
            // Insert uses v0/v1 as scratch; they must be locals, not this/Bundle.
            if (rc < 4) throw PatchException("Screenshot privacy: $type registers $rc, expected >=4")
            val p0 = rc - 2
            onCreate.addInstructionsChecked(
                0,
                "invoke-virtual/range {v$p0 .. v$p0}, Landroid/app/Activity;->getWindow()Landroid/view/Window;\n" +
                    "move-result-object v0\n" +
                    "const/16 v1, 0x2000\n" +
                    "invoke-virtual {v0, v1}, Landroid/view/Window;->addFlags(I)V",
            )
        }
    }
}

// ---- Lapsed account disabling ----
@Suppress("unused")
val disableLapsedDisablingPatch = bytecodePatch(
    name = "Disable lapsed-account disabling",
    description = "Opt-in: composer stays enabled even if server marks account lapsed. Sends are server-visible and may be refused.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_BEEPER)
    execute {
        val needle = "isDisabledFromLapsedSubscription: opening CV to a disabled account "
        val found = mutableListOf<Pair<String, String>>()
        classDefForEach { cd ->
            for (m in cd.methods) if (needle in m.strings()) found +=
                cd.type to "${m.name}(${m.parameterTypes.joinToString("")})${m.returnType}"
        }
        if (found.size != 1) throw PatchException("Lapsed: methods ${found.size}: $found")
        val (type, sig) = found.single()
        val method = mutableClassDefBy(type).methods.single {
            "${it.name}(${it.parameterTypes.joinToString("")})${it.returnType}" == sig
        }
        val insns = method.implementation!!.instructions.toList()
        val strIndex = insns.indexOfFirst {
            it.opcode == Opcode.CONST_STRING &&
                ((it as ReferenceInstruction).reference as StringReference).string == needle
        }
        val emitIndex = (strIndex + 1 until insns.size).firstOrNull { i ->
            val ref = (insns[i] as? ReferenceInstruction)?.reference as? MethodReference
            insns[i].opcode == Opcode.INVOKE_INTERFACE && ref != null && ref.name == "emit" &&
                ref.parameterTypes.size == 2
        } ?: throw PatchException("Lapsed: no emit after log string")
        val arg = (insns[emitIndex] as FiveRegisterInstruction).registerD
        if (arg > 255) throw PatchException("Lapsed: emit arg v$arg >255")
        method.addInstructionsAtControlFlowLabelChecked(
            emitIndex,
            "sget-object v$arg, Ljava/lang/Boolean;->FALSE:Ljava/lang/Boolean;",
        )
    }
}

// ---- Backup / device transfer (D2D only, cloud stays off) ----
@Suppress("unused")
val backupDeviceTransferPatch = resourcePatch(
    name = "Backup / device transfer",
    description = "Opt-in: device-to-device transfer only (Android 12+). Cloud backup stays off. Tokens/E2EE keys transfer; restore may break.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_BEEPER)
    execute {
        document("res/xml/data_extraction_rules.xml").use { doc ->
            val transfers = doc.getElementsByTagName("device-transfer")
            if (transfers.length != 1)
                throw PatchException("Backup: device-transfer sections ${transfers.length}, expected 1")
            val section = transfers.item(0) as Element
            val excludes = mutableListOf<Element>()
            val children = section.childNodes
            for (i in 0 until children.length) {
                val n = children.item(i)
                if (n is Element && n.tagName == "exclude") excludes += n
            }
            if (excludes.size != 5)
                throw PatchException("Backup: device-transfer excludes ${excludes.size}, expected 5")
            excludes.forEach { section.removeChild(it) }
            // cloud-backup section untouched; allowBackup stays false. Assert its shape
            // so a rules change can never silently turn this into a cloud-backup patch.
            val cloud = doc.getElementsByTagName("cloud-backup")
            if (cloud.length != 1)
                throw PatchException("Backup: cloud-backup sections ${cloud.length}, expected 1")
            val cloudExcludes = (cloud.item(0) as Element).childNodes.let { nodes ->
                (0 until nodes.length).count { i ->
                    val n = nodes.item(i); n is Element && n.tagName == "exclude"
                }
            }
            if (cloudExcludes != 5)
                throw PatchException("Backup: cloud-backup excludes $cloudExcludes, expected 5 untouched")
        }
    }
}
