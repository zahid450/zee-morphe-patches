package app.template.patches.beeper.premium

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.template.patches.beeper.misc.telemetry.applyDisableTelemetry
import app.template.patches.shared.Constants.COMPATIBILITY_BEEPER
import app.template.patches.shared.addInstructionsAtControlFlowLabelChecked
import app.template.patches.shared.addInstructionsChecked
import app.template.patches.shared.requireNoBranchTargetAt
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference

// Beeper's account limits come from the backend: the SDK parses "max-accounts" and
// "max-accounts-per-bridge" from a JSON config into two Integer flows, ChatAccountList turns them
// into ChatAccountListState.canAddAccount / maxAccountsPerBridge, and ChatAccountsRepo derives the
// remaining-accounts counters from the same value. -1 is the app's own "unlimited" value.

/**
 * Forces a server cap parsed after the const-string [key] to -1. The parse is the first one-argument
 * static call returning Integer (the JSON element's intOrNull) followed by move-result-object.
 * With [atBoxing] the value is forced where the SDK boxes the final int with Integer.valueOf(I), so
 * the field's built-in defaults (used when the server omits the key) become -1 too; otherwise the
 * parsed Integer itself is replaced, and an omitted key already means "unlimited" (null).
 */
private fun MutableMethod.forceParsedCap(key: String, atBoxing: Boolean) {
    val instructions = implementation!!.instructions.toList()
    val keyIndex = instructions.indexOfFirst {
        it.opcode == Opcode.CONST_STRING && ((it as ReferenceInstruction).reference as StringReference).string == key
    }
    if (keyIndex < 0) throw PatchException("Enable Premium: \"$key\" not found in $definingClass->$name")
    val callIndex = (keyIndex + 1 until minOf(keyIndex + 16, instructions.size)).firstOrNull { i ->
        val ref = (instructions[i] as? ReferenceInstruction)?.reference as? MethodReference
        instructions[i].opcode == Opcode.INVOKE_STATIC && ref != null &&
            ref.returnType == "Ljava/lang/Integer;" && ref.parameterTypes.size == 1
    } ?: throw PatchException("Enable Premium: no Integer parse after \"$key\" in $definingClass->$name")
    val move = instructions.getOrNull(callIndex + 1)
    if (move == null || move.opcode != Opcode.MOVE_RESULT_OBJECT) {
        throw PatchException("Enable Premium: parse after \"$key\" has no move-result-object in $definingClass->$name")
    }
    if (!atBoxing) {
        val register = (move as OneRegisterInstruction).registerA
        if (register > 15) throw PatchException("Enable Premium: \"$key\" register v$register does not fit const/4")
        // A jump to the instruction after the parse would skip the replacement.
        requireNoBranchTargetAt(callIndex + 2, "cap \"$key\" replacement")
        addInstructionsChecked(
            callIndex + 2,
            """
                const/4 v$register, -0x1
                invoke-static {v$register}, Ljava/lang/Integer;->valueOf(I)Ljava/lang/Integer;
                move-result-object v$register
            """.trimIndent(),
        )
        return
    }
    val boxIndex = (callIndex + 2 until minOf(callIndex + 24, instructions.size)).firstOrNull { i ->
        val ref = (instructions[i] as? ReferenceInstruction)?.reference as? MethodReference
        instructions[i].opcode == Opcode.INVOKE_STATIC && ref?.name == "valueOf" &&
            ref.definingClass == "Ljava/lang/Integer;" && ref.parameterTypes.map(CharSequence::toString) == listOf("I")
    } ?: throw PatchException("Enable Premium: no Integer.valueOf(I) after the \"$key\" parse in $definingClass->$name")
    val register = (instructions[boxIndex] as FiveRegisterInstruction).registerC
    if (register > 15) throw PatchException("Enable Premium: \"$key\" boxing register v$register does not fit const/4")
    addInstructionsAtControlFlowLabelChecked(boxIndex, "const/4 v$register, -0x1")
}
// The per-feature allowances (incognito, reminders, scheduled messages, labels, transcription,
// blasts) are "freebies". Their local counters are advanced by one suspend function, which also
// asks the server to consume the freebie. Up to 4.67.0 it was found by its parameter list
// (FreebiesRepository$Freebie, FreebiePromptSurface, String, ContinuationImpl); in 4.70.2 every
// one of those types is R8-renamed (checked: Lhf6;.k(Lze6;Lme6;String;Lvo3;)Object), so the
// method is found by shape (Object return, 4 parameters, third a String) plus two strings only
// it holds: the "FreebiesRepository" log tag and the reversible-freebie warning. Must match once.
private fun Method.isFreebieConsumer(): Boolean {
    if (returnType != "Ljava/lang/Object;" || implementation == null) return false
    val params = parameterTypes.map(CharSequence::toString)
    if (params.size != 4 || params[2] != "Ljava/lang/String;") return false
    val strings = implementation!!.instructions.mapNotNull { insn ->
        if (insn.opcode == Opcode.CONST_STRING) {
            ((insn as? ReferenceInstruction)?.reference as? StringReference)?.string
        } else {
            null
        }
    }.toSet()
    return "FreebiesRepository" in strings &&
        " is reversible, use setFreebieUsage with an absolute value instead" in strings
}

// Audit 2026-12-23 (4.70.2): the same SDK method also reads a per-bridge override
// "bridge:<name>:maxaccounts"; when the server sends it, that int (not the patched global
// per-bridge flow) becomes the bridge's maxAccounts. Force it to -1 where the per-bridge
// state object (I,String,Z,Z) is constructed after the ":maxaccounts" key.
private fun MutableMethod.forcePerBridgeCap() {
    val instructions = implementation!!.instructions.toList()
    val keyIndex = instructions.indexOfFirst {
        it.opcode == Opcode.CONST_STRING &&
            ((it as ReferenceInstruction).reference as StringReference).string == ":maxaccounts"
    }
    if (keyIndex < 0) throw PatchException("Enable Premium: \":maxaccounts\" not found in $definingClass->$name")
    val ctorIndex = (keyIndex + 1 until instructions.size).firstOrNull { i ->
        val ref = (instructions[i] as? ReferenceInstruction)?.reference as? MethodReference
        instructions[i].opcode == Opcode.INVOKE_DIRECT && ref != null && ref.name == "<init>" &&
            ref.parameterTypes.map(CharSequence::toString) ==
            listOf("I", "Ljava/lang/String;", "Z", "Z")
    } ?: throw PatchException("Enable Premium: no per-bridge state constructor after \":maxaccounts\"")
    val register = (instructions[ctorIndex] as FiveRegisterInstruction).registerD
    if (register > 15) throw PatchException("Enable Premium: per-bridge cap register v$register does not fit const/4")
    addInstructionsAtControlFlowLabelChecked(ctorIndex, "const/4 v$register, -0x1")
}


// Plus Plus feature entitlement also arrives as server feature flags parsed in the same
// SDK method as the caps (4.70.2: Lrw5;.f): each boolean key is parsed, unboxed, and
// written to its StateFlow by one static call (Z, flow, Object)V. Force the boolean
// register to 1 right before that write, per key, so direct flag readers (custom app
// icon, auto-transcription, labels/blasts/reminders/scheduled/stealth/snooze status)
// see the entitlement even when the server sends false/absent. Selective keys only:
// rollout/debug flags (dummy, nudge, developer tools, perf tracking) are untouched.
private fun MutableMethod.forceBooleanFlag(key: String) {
    val instructions = implementation!!.instructions.toList()
    val keyIndex = instructions.indexOfFirst {
        it.opcode == Opcode.CONST_STRING &&
            ((it as ReferenceInstruction).reference as StringReference).string == key
    }
    if (keyIndex < 0) throw PatchException("Enable Premium: flag \"$key\" not found in $definingClass->$name")
    val callIndex = (keyIndex + 1 until minOf(keyIndex + 32, instructions.size)).firstOrNull { i ->
        val ref = (instructions[i] as? ReferenceInstruction)?.reference as? MethodReference
        instructions[i].opcode == Opcode.INVOKE_STATIC && ref != null &&
            ref.returnType == "V" && ref.parameterTypes.size == 3 &&
            ref.parameterTypes[0].toString() == "Z" &&
            ref.parameterTypes[2].toString() == "Ljava/lang/Object;"
    } ?: (keyIndex + 1 until minOf(keyIndex + 32, instructions.size)).firstOrNull { i ->
        // scheduled-message is boxed with Boolean.valueOf(Z) and written via the flow's
        // own setter instead of the shared (Z, flow, Object)V helper.
        val ref = (instructions[i] as? ReferenceInstruction)?.reference as? MethodReference
        instructions[i].opcode == Opcode.INVOKE_STATIC && ref != null &&
            ref.name == "valueOf" && ref.definingClass == "Ljava/lang/Boolean;" &&
            ref.parameterTypes.map(CharSequence::toString) == listOf("Z")
    } ?: throw PatchException("Enable Premium: no flag flow write after \"$key\" in $definingClass->$name")
    val register = (instructions[callIndex] as FiveRegisterInstruction).registerC
    if (register > 15) throw PatchException("Enable Premium: flag \"$key\" register v$register does not fit const/4")
    addInstructionsAtControlFlowLabelChecked(callIndex, "const/4 v$register, 0x1")
}

// Plus Plus (highest tier, audit 2026-12-23, 4.70.2): the current-plan id lives in
// SubscriptionRepository as a StateFlow<String>, written from whoami by two methods in one
// class: on sync ("Subscription plan from sync: ") and from stored account data
// ("Loaded subscription plan from stored account data: "). Both extract the plan with one
// static call String(whoami) (4.70.2: Lekk;.b(Lwfh;)String, active subscription's plan or "").
// Force that result to "PLUS_PLUS" so every consumer (ChatAccountsRepo plan selection,
// upgrade prompts, plan-gated UI) sees the highest tier. In the stored-data method the
// blank/exception paths bypass the extractor and write ""/null, so the value is forced
// again where all paths join, just before the lock/monitor-enter that guards the flow write.
private fun Method.strings(): Set<String> =
    implementation?.instructions?.mapNotNull { insn ->
        if (insn.opcode == Opcode.CONST_STRING) {
            ((insn as? ReferenceInstruction)?.reference as? StringReference)?.string
        } else {
            null
        }
    }?.toSet() ?: emptySet()

private fun MutableMethod.forcePlusPlusPlan(forceAtJoin: Boolean) {
    val instructions = implementation!!.instructions.toList()
    val calls = instructions.indices.filter { i ->
        val ref = (instructions[i] as? ReferenceInstruction)?.reference as? MethodReference
        instructions[i].opcode == Opcode.INVOKE_STATIC && ref != null &&
            ref.returnType == "Ljava/lang/String;" && ref.parameterTypes.size == 1 &&
            ref.parameterTypes.single().toString() != "Ljava/lang/String;" &&
            instructions.getOrNull(i + 1)?.opcode == Opcode.MOVE_RESULT_OBJECT
    }
    if (calls.size != 1) {
        throw PatchException("Enable Premium: $definingClass->$name has ${calls.size} plan extractor calls, expected 1")
    }
    val moveIndex = calls.single() + 1
    val register = (instructions[moveIndex] as OneRegisterInstruction).registerA
    if (register > 255) throw PatchException("Enable Premium: plan register v$register does not fit const-string")
    if (!forceAtJoin) {
        requireNoBranchTargetAt(moveIndex + 1, "PLUS_PLUS plan force")
        addInstructionsChecked(moveIndex + 1, "const-string v$register, \"PLUS_PLUS\"")
        return
    }
    // The first monitor-enter after the extractor call guards the flow write at the join
    // (an earlier synchronized block at method entry must not be used).
    val monitorIndex = (moveIndex + 1 until instructions.size)
        .firstOrNull { instructions[it].opcode == Opcode.MONITOR_ENTER } ?: -1
    if (monitorIndex < 1) throw PatchException("Enable Premium: no monitor-enter join in $definingClass->$name")
    // Insert before the iget that loads the lock, moving its label so the blank and
    // exception branches that jump to the join also run the force.
    addInstructionsAtControlFlowLabelChecked(monitorIndex - 1, "const-string v$register, \"PLUS_PLUS\"")
}


// The flow field a config key is published into: the first iget-object of this class after
// the key (4.70.2: 12-16 instructions later for every cap/flag key). R8-renamed field names
// are read from the instruction, never named here.
private fun MutableMethod.flowFieldAfter(key: String): FieldReference {
    val instructions = implementation!!.instructions.toList()
    val keyIndex = instructions.indexOfFirst {
        it.opcode == Opcode.CONST_STRING && ((it as ReferenceInstruction).reference as StringReference).string == key
    }
    if (keyIndex < 0) throw PatchException("Enable Premium: \"$key\" not found in $definingClass->$name")
    val fieldIndex = (keyIndex + 1 until minOf(keyIndex + 25, instructions.size)).firstOrNull { i ->
        instructions[i].opcode == Opcode.IGET_OBJECT &&
            ((instructions[i] as ReferenceInstruction).reference as FieldReference).definingClass == definingClass
    } ?: throw PatchException("Enable Premium: no flow field after \"$key\" in $definingClass->$name")
    return (instructions[fieldIndex] as ReferenceInstruction).reference as FieldReference
}

// The StateFlow set-value the config method itself uses after a cap key:
// m(null, value) sets unconditionally (a null expected value skips the compare).
// The renamed method name is read from the call site, never named here.
private fun MutableMethod.flowSetterAfter(key: String, flowType: String): MethodReference {
    val instructions = implementation!!.instructions.toList()
    val keyIndex = instructions.indexOfFirst {
        it.opcode == Opcode.CONST_STRING && ((it as ReferenceInstruction).reference as StringReference).string == key
    }
    if (keyIndex < 0) throw PatchException("Enable Premium: \"$key\" not found in $definingClass->$name")
    val callIndex = (keyIndex + 1 until minOf(keyIndex + 32, instructions.size)).firstOrNull { i ->
        val ref = (instructions[i] as? ReferenceInstruction)?.reference as? MethodReference
        instructions[i].opcode == Opcode.INVOKE_VIRTUAL && ref != null &&
            ref.definingClass == flowType && ref.returnType == "Z" &&
            ref.parameterTypes.map(CharSequence::toString) ==
            listOf("Ljava/lang/Object;", "Ljava/lang/Object;")
    } ?: throw PatchException("Enable Premium: no flow setter after \"$key\" in $definingClass->$name")
    return (instructions[callIndex] as ReferenceInstruction).reference as MethodReference
}

@Suppress("unused")
val enablePremiumPatch = bytecodePatch(
    name = "Enable Premium",
    description = "Unlocks Beeper Plus Plus: unlimited accounts and free-tier usage limits. Includes telemetry disabling (analytics carry plan_id).",
) {
    compatibleWith(COMPATIBILITY_BEEPER)
    // Audit 1.0.2: stock analytics attach the local plan to events
    // (Eventserv plan_id, RudderStack plan=PLUSPLUS). If telemetry stayed on
    // while Premium forced PLUS_PLUS, the client would report a paid plan the
    // server knows is free. dependsOn does not force a named patch on when
    // unchecked (verified morphe-desktop 2.8.0), so the telemetry hooks are
    // applied directly in execute below; double-apply is idempotent.

    execute {
        applyDisableTelemetry()
        // Drop stale fingerprint matches from an earlier patch run in the same
        // process (Manager re-patch would otherwise edit the previous run's methods
        // and silently miss this APK). Same guard GmsCore uses for its fingerprints.
        SdkAccountCapsFingerprint.clearMatch()
        RepoAccountCapFingerprint.clearMatch()
        // One pass collects the freebie-consumer and subscription-repository
        // classes (was two full scans, after earlier edits); anchors read pristine.
        val consumerTypes = mutableListOf<String>()
        val repoTypes = mutableListOf<String>()
        classDefForEach { classDef ->
            if (classDef.methods.any { it.isFreebieConsumer() }) consumerTypes += classDef.type
            val all = classDef.methods.flatMap { it.strings() }.toSet()
            if ("Subscription plan from sync: " in all &&
                "Loaded subscription plan from stored account data: " in all
            ) repoTypes += classDef.type
        }
        // 1. The parsed server caps become -1 (the app's own "unlimited" value): the SDK's two cap flows
        //    (total and per bridge) that decide canAddAccount, and the repo's remaining-accounts counter.
        //    Audit 1.0.4: the config method returns at once while the server config is still
        //    null, so until it arrives (first launch, offline) the flows keep their stock
        //    initial values (5 accounts, 1 per bridge, flags false) and caps/paywall revert
        //    despite the PLUS_PLUS plan seed. Capture each key's flow field first, then seed
        //    the entitled values in the SDK constructor below.
        val capsMethod = SdkAccountCapsFingerprint.method
        val booleanKeys = listOf(
            "blasts", "custom-app-icon", "labels-v2", "merge-chats-keep-over-limit",
            "remind-later", "scheduled-message", "snooze", "stealth-mode",
            "voice-transcription",
        )
        val capKeys = listOf(
            "max-accounts", "max-accounts-per-bridge", "max-merge-chats",
            "free-reminders-per-month", "free-scheduled-sends-per-month",
        )
        val booleanFields = booleanKeys.map { capsMethod.flowFieldAfter(it) }
        val capFields = capKeys.map { capsMethod.flowFieldAfter(it) }
        val flowTypes = (booleanFields + capFields).map { it.type }.distinct()
        if (flowTypes.size != 1) {
            throw PatchException("Enable Premium: cap/flag flows have ${flowTypes.size} types, expected 1: $flowTypes")
        }
        val flowType = flowTypes.single()
        val flowSetter = capsMethod.flowSetterAfter("max-accounts", flowType)
        if ((booleanFields + capFields).map { it.name }.distinct().size != booleanFields.size + capFields.size) {
            throw PatchException("Enable Premium: cap/flag keys do not map to distinct flow fields")
        }
        capsMethod.apply {
            forceParsedCap("max-accounts", atBoxing = true)
            forceParsedCap("max-accounts-per-bridge", atBoxing = true)
            forcePerBridgeCap()
            // Audit 2026-12-23 (4.70.2): the same method publishes "max-merge-chats", the merged
            // chats quota (initial flow value 0, omitted key means -1, and the quota check
            // treats a negative maximum as entitled). It was not patched before 1.0.2, so the
            // merged-chats paywall still applied. atBoxing = false: the only Integer.valueOf
            // after this key is the omitted-key default branch, which the parsed value jumps
            // over, so the parsed Integer itself is replaced.
            forceParsedCap("max-merge-chats", atBoxing = false)
        }
        RepoAccountCapFingerprint.method.forceParsedCap("max-accounts", atBoxing = false)
        capsMethod.apply {
            for (key in booleanKeys) forceBooleanFlag(key)
            forceParsedCap("free-reminders-per-month", atBoxing = true)
            forceParsedCap("free-scheduled-sends-per-month", atBoxing = true)
            // 1.0.3 also forced "max-merge-chats" atBoxing = true here. That was redundant
            // (the atBoxing = false force above already replaced the parsed value, and the
            // second search only matched the Integer.valueOf that force inserted), so it
            // is removed; the constructor seed below covers the pre-config value.
        }
        // Seed the entitled initial values at the end of the SDK constructor, so the
        // flows are entitled before the first server config arrives. v0-v2 are locals
        // (no parameters, this is the last register); the stock initial values are
        // overwritten through the same unconditional setter the config method uses.
        val capsInit = mutableClassDefBy(capsMethod.definingClass).methods.singleOrNull { method ->
            method.name == "<init>" && method.parameterTypes.isEmpty()
        } ?: throw PatchException("Enable Premium: SDK constructor not found")
        val capsRegisterCount = capsInit.implementation?.registerCount
            ?: throw PatchException("Enable Premium: SDK constructor has no implementation")
        if (capsRegisterCount < 4) {
            throw PatchException("Enable Premium: SDK constructor has $capsRegisterCount registers, expected at least 4")
        }
        val capsThis = capsRegisterCount - 1
        val capsInitInsns = capsInit.implementation!!.instructions.toList()
        val returnIndex = capsInitInsns.lastIndex
        if (capsInitInsns[returnIndex].opcode != Opcode.RETURN_VOID) {
            throw PatchException("Enable Premium: SDK constructor does not end with return-void")
        }
        capsInit.requireNoBranchTargetAt(returnIndex, "entitled flow seed")
        fun seedLines(fields: List<FieldReference>) = fields.joinToString("\n") { field ->
            "iget-object v0, v$capsThis, ${field.definingClass}->${field.name}:${field.type}\n" +
                "const/4 v1, 0x0\n" +
                "invoke-virtual {v0, v1, v2}, $flowType->${flowSetter.name}" +
                "(Ljava/lang/Object;Ljava/lang/Object;)Z"
        }
        capsInit.addInstructionsChecked(
            returnIndex,
            "sget-object v2, Ljava/lang/Boolean;->TRUE:Ljava/lang/Boolean;\n" +
                seedLines(booleanFields) + "\n" +
                "const/4 v2, -0x1\n" +
                "invoke-static {v2}, Ljava/lang/Integer;->valueOf(I)Ljava/lang/Integer;\n" +
                "move-result-object v2\n" +
                seedLines(capFields),
        )

        // 2. Freebie consumption: return the Kotlin Unit instance the method itself returns, so the
        //    app's local counter stays at zero and no consume request is sent.
        if (consumerTypes.size != 1) {
            throw PatchException("Enable Premium: found ${consumerTypes.size} freebie consumers, expected 1: $consumerTypes")
        }
        val consumer = mutableClassDefBy(consumerTypes.single()).methods.single { it.isFreebieConsumer() }
        // The Unit field is a self-typed singleton the method loads with sget-object and later returns
        // through the same register (the coroutine-suspended marker is excluded); the R8-renamed field
        // is never named here.
        val consumerInsns = consumer.implementation!!.instructions.toList()
        val unitCandidates = consumerInsns.indices.mapNotNull { i ->
            val get = consumerInsns[i]
            if (get.opcode != Opcode.SGET_OBJECT) return@mapNotNull null
            val field = (get as ReferenceInstruction).reference as FieldReference
            val register = (get as OneRegisterInstruction).registerA
            val returned = consumerInsns.drop(i + 1).any {
                it.opcode == Opcode.RETURN_OBJECT && (it as OneRegisterInstruction).registerA == register
            }
            if (returned && field.type == field.definingClass &&
                field.definingClass != "Lkotlin/coroutines/intrinsics/CoroutineSingletons;" &&
                // 4.70.2 renames CoroutineSingletons too (La24; in the checked APK), so also
                // exclude by kind: it is an enum, kotlin.Unit is not.
                classDefByOrNull(field.definingClass)?.superclass != "Ljava/lang/Enum;"
            ) field else null
        }.distinct()
        if (unitCandidates.size != 1) {
            throw PatchException("Enable Premium: ${consumer.definingClass}->${consumer.name} has ${unitCandidates.size} candidate Unit instances: $unitCandidates")
        }
        val unit = unitCandidates.single()
        val earlyUnit = """
            sget-object v0, ${unit.definingClass}->${unit.name}:${unit.type}
            return-object v0
        """.trimIndent()
        consumer.addInstructionsChecked(0, earlyUnit)

        // 3. Reversible counted freebies bypass the consumer: setFreebieUsage(freebie, count, cont)
        //    in the same class writes the absolute usage locally and to the server (audit
        //    2026-12-23, 4.70.2: Lhf6;.j(Lze6;ILvo3;)Object, unique string below). Return Unit
        //    at once there too, so that path records nothing either.
        val consumerParams = consumer.parameterTypes.map(CharSequence::toString)
        val setters = mutableClassDefBy(consumerTypes.single()).methods.filter { method ->
            method.returnType == "Ljava/lang/Object;" && method.implementation != null &&
                method.parameterTypes.map(CharSequence::toString) ==
                listOf(consumerParams[0], "I", consumerParams[3]) &&
                method.implementation!!.instructions.any { insn ->
                    insn.opcode == Opcode.CONST_STRING &&
                        ((insn as? ReferenceInstruction)?.reference as? StringReference)?.string ==
                        "Failed to set freebie usage for "
                }
        }
        if (setters.size != 1) {
            throw PatchException("Enable Premium: found ${setters.size} freebie usage setters, expected 1")
        }
        setters.single().addInstructionsChecked(0, earlyUnit)

        // 4. Availability (audit 2026-12-23, 4.70.2): blocking consumption does not help a user
        //    whose freebies were already exhausted on a stock install, because availability is
        //    computed from the server-synced usage and still answers NeedsSubscription, which
        //    is what triggers the paywall. In the consumer's class, the availability method
        //    (freebie) -> availability type is the only one-parameter method on the freebie type
        //    that returns a self-typed singleton (the entitled state, returned when the
        //    feature flag is on) and delegates the counted cases to two static helpers
        //    returning the same type. The Compose availability path and the other counted
        //    callers go through those same two helpers, so the availability method and both
        //    helpers now return the entitled singleton at once. All anchors are shape-based
        //    and exactly-one-match enforced; no renamed type is named.
        val consumerClass = mutableClassDefBy(consumerTypes.single())
        fun Method.entitledSingleton(): FieldReference? {
            val insns = implementation?.instructions?.toList() ?: return null
            val candidates = insns.indices.mapNotNull { i ->
                val get = insns[i]
                if (get.opcode != Opcode.SGET_OBJECT) return@mapNotNull null
                val field = (get as ReferenceInstruction).reference as FieldReference
                val register = (get as OneRegisterInstruction).registerA
                val returned = insns.drop(i + 1).any {
                    it.opcode == Opcode.RETURN_OBJECT && (it as OneRegisterInstruction).registerA == register
                }
                if (returned && field.type == field.definingClass) field else null
            }.distinct()
            return candidates.singleOrNull()
        }
        val availabilityMethods = consumerClass.methods.filter { method ->
            method.implementation != null &&
                method.parameterTypes.map(CharSequence::toString) == listOf(consumerParams[0]) &&
                method.returnType.startsWith("L") && method.returnType != "Ljava/lang/Object;" &&
                method.entitledSingleton() != null &&
                method.implementation!!.instructions.any { insn ->
                    val ref = (insn as? ReferenceInstruction)?.reference as? MethodReference
                    insn.opcode == Opcode.INVOKE_STATIC && ref != null &&
                        ref.returnType == method.returnType
                }
        }
        if (availabilityMethods.size != 1) {
            throw PatchException("Enable Premium: found ${availabilityMethods.size} freebie availability methods, expected 1")
        }
        val availability = availabilityMethods.single()
        val entitled = availability.entitledSingleton()
            ?: throw PatchException("Enable Premium: no entitled singleton in ${availability.definingClass}->${availability.name}")
        val earlyEntitled = """
            sget-object v0, ${entitled.definingClass}->${entitled.name}:${entitled.type}
            return-object v0
        """.trimIndent()
        val helpers = availability.implementation!!.instructions.mapNotNull { insn ->
            val ref = (insn as? ReferenceInstruction)?.reference as? MethodReference
            if (insn.opcode == Opcode.INVOKE_STATIC && ref != null &&
                ref.returnType == availability.returnType
            ) ref else null
        }.distinctBy {
            "${it.definingClass}->${it.name}(${it.parameterTypes.joinToString("")})${it.returnType}"
        }
        if (helpers.size != 2 || helpers.map { it.definingClass }.distinct().size != 1) {
            throw PatchException("Enable Premium: found ${helpers.size} freebie availability helpers, expected 2 in one class: $helpers")
        }
        availability.addInstructionsChecked(0, earlyEntitled)
        for (helper in helpers) {
            val mutableHelper = mutableClassDefBy(helper.definingClass).methods.single { candidate ->
                candidate.name == helper.name && candidate.returnType == helper.returnType &&
                    candidate.parameterTypes.map(CharSequence::toString) ==
                    helper.parameterTypes.map(CharSequence::toString)
            }
            mutableHelper.addInstructionsChecked(0, earlyEntitled)
        }

        // 5. Highest tier: current plan becomes PLUS_PLUS (see forcePlusPlusPlan). The
        //    repository class is R8-renamed (4.70.2: Lnlf;), found by its two log strings.
        if (repoTypes.size != 1) {
            throw PatchException("Enable Premium: found ${repoTypes.size} subscription repositories, expected 1: $repoTypes")
        }
        val repo = mutableClassDefBy(repoTypes.single())
        val sync = repo.methods.filter { "Subscription plan from sync: " in it.strings() }
        val stored = repo.methods.filter { "Loaded subscription plan from stored account data: " in it.strings() }
        if (sync.size != 1 || stored.size != 1) {
            throw PatchException("Enable Premium: plan writers sync=${sync.size} stored=${stored.size}, expected 1 each")
        }
        sync.single().forcePlusPlusPlan(forceAtJoin = false)
        stored.single().forcePlusPlusPlan(forceAtJoin = true)
        // Seed the plan flow itself: the repository constructor creates it with a null
        // initial value (unique static factory call taking one Object, 4.70.2:
        // Lcbf;.a(Object)Lbbf; after const/4 v0, 0), so consumers see nothing until the
        // first writer. Start it at PLUS_PLUS instead.
        val repoInit = repo.methods.singleOrNull { method ->
            method.name == "<init>" && method.parameterTypes.isEmpty()
        } ?: throw PatchException("Enable Premium: subscription repository constructor not found")
        val initInsns = repoInit.implementation!!.instructions.toList()
        val factoryCalls = initInsns.indices.filter { i ->
            val ref = (initInsns[i] as? ReferenceInstruction)?.reference as? MethodReference
            initInsns[i].opcode == Opcode.INVOKE_STATIC && ref != null &&
                ref.parameterTypes.map(CharSequence::toString) == listOf("Ljava/lang/Object;")
        }
        if (factoryCalls.size != 1) {
            throw PatchException("Enable Premium: repository constructor has ${factoryCalls.size} plan flow factory calls, expected 1")
        }
        val factoryIndex = factoryCalls.single()
        val factoryRegister = (initInsns[factoryIndex] as FiveRegisterInstruction).registerC
        if (factoryRegister > 255) {
            throw PatchException("Enable Premium: plan factory register v$factoryRegister does not fit const-string")
        }
        repoInit.requireNoBranchTargetAt(factoryIndex, "PLUS_PLUS plan seed")
        val planFlowType =
            ((initInsns[factoryIndex] as ReferenceInstruction).reference as MethodReference).returnType
        repoInit.addInstructionsChecked(factoryIndex, "const-string v$factoryRegister, \"PLUS_PLUS\"")

        // Audit 1.0.4: one more plan writer sits outside the repository - the logout /
        // delete-all-data reset (4.70.2: Ldwg;.invokeSuspend) sets the plan flow back to
        // null under the repository lock, so PLUS_PLUS was lost after logout until the
        // next sync/stored writer ran. It is the only (Object)V call on the plan flow
        // type whose receiver is loaded from a repository field outside the repository
        // itself. Force PLUS_PLUS there too, restoring the argument register to null
        // afterwards so its later stock uses are unchanged.
        val resetSites = mutableListOf<Triple<String, String, Int>>()
        classDefForEach { classDef ->
            if (classDef.type == repoTypes.single()) return@classDefForEach
            for (method in classDef.methods) {
                val insns = method.implementation?.instructions?.toList() ?: continue
                for (i in 1 until insns.size) {
                    val ref = (insns[i] as? ReferenceInstruction)?.reference as? MethodReference
                    if (insns[i].opcode != Opcode.INVOKE_VIRTUAL || ref == null ||
                        ref.definingClass != planFlowType || ref.returnType != "V" ||
                        ref.parameterTypes.map(CharSequence::toString) != listOf("Ljava/lang/Object;")
                    ) continue
                    val load = insns[i - 1]
                    val field = (load as? ReferenceInstruction)?.reference as? FieldReference
                    if (load.opcode == Opcode.IGET_OBJECT && field != null &&
                        field.definingClass == repoTypes.single() && field.type == planFlowType &&
                        (load as TwoRegisterInstruction).registerA ==
                        (insns[i] as FiveRegisterInstruction).registerC
                    ) {
                        resetSites += Triple(
                            classDef.type,
                            "${method.name}(${method.parameterTypes.joinToString("")})${method.returnType}",
                            i,
                        )
                    }
                }
            }
        }
        if (resetSites.size != 1) {
            throw PatchException("Enable Premium: found ${resetSites.size} plan reset sites, expected 1: $resetSites")
        }
        val (resetClass, resetSignature, resetIndex) = resetSites.single()
        val reset = mutableClassDefBy(resetClass).methods.single { method ->
            "${method.name}(${method.parameterTypes.joinToString("")})${method.returnType}" == resetSignature
        }
        val resetArg = (reset.implementation!!.instructions.toList()[resetIndex]
            as FiveRegisterInstruction).registerD
        if (resetArg > 255) {
            throw PatchException("Enable Premium: plan reset register v$resetArg does not fit const-string")
        }
        // No branch-target check on the restore: a jump straight to the instruction
        // after the reset call never ran the const-string, so the register still holds
        // its stock null there and skipping the restore is correct.
        reset.addInstructionsChecked(resetIndex + 1, "const/16 v$resetArg, 0x0")
        reset.addInstructionsAtControlFlowLabelChecked(
            resetIndex,
            "const-string v$resetArg, \"PLUS_PLUS\"",
        )

        // 6. The PlusPlus plan object itself carries server caps (maxAccounts /
        //    maxAccountsPerBridge from PlanFeatures); force both to -1 (unlimited) in its
        //    primary constructor so raisesLimit/upgrade UI agree with the caps above.
        //    The class name is kept by R8 (sealed BeeperPlan subclass, referenced by name).
        val plusPlus = mutableClassDefBy(
            "Lcom/beeper/chat/booper/connect/viewmodel/BeeperPlan\$PlusPlus;",
        )
        val ctor = plusPlus.methods.singleOrNull { method ->
            method.name == "<init>" &&
                method.parameterTypes.map(CharSequence::toString) ==
                listOf("Ljava/lang/Integer;", "Ljava/lang/Integer;", "Ljava/lang/String;")
        } ?: throw PatchException("Enable Premium: BeeperPlan\$PlusPlus primary constructor not found")
        // Registers (4.70.2): 5 total, ins 4, so p0=v1, maxAccounts=v2,
        // maxAccountsPerBridge=v3, id=v4, v0 is the free local.
        val registerCount = ctor.implementation?.registerCount
            ?: throw PatchException("Enable Premium: PlusPlus constructor has no implementation")
        if (registerCount != 5) {
            throw PatchException("Enable Premium: PlusPlus constructor has $registerCount registers, expected 5")
        }
        ctor.addInstructionsChecked(
            0,
            """
                const/4 v0, -0x1
                invoke-static {v0}, Ljava/lang/Integer;->valueOf(I)Ljava/lang/Integer;
                move-result-object v0
                move-object v2, v0
                move-object v3, v0
            """.trimIndent(),
        )

        // 7. Merged-chats availability (audit 2026-12-23, Experimental 1.0.2): the quota
        //    check is a pure static function (quotaState, plan) -> availability that
        //    answers NeedsSubscription when the quota state is still null, before it
        //    ever looks at the plan. The quota state is a stateIn flow with a null
        //    initial value (combine of the max-merge-chats flow and the merged-chats
        //    count from the database), so on a cold start / before the first emission
        //    merged chats paywalled despite the PLUS_PLUS plan seed and the -1 cap
        //    seed above - the same pre-load window 1.0.4 closed for caps and plan.
        //    Every other freebie availability path checks its (forced) feature flag
        //    first or is hooked in section 4; this one does neither. Return the
        //    entitled singleton at once, like the availability helpers in section 4.
        //    Anchor is shape-based and exactly-one enforced: the only static
        //    two-parameter method (second parameter String) returning an object type
        //    that holds both "PLUS" and "PLUS_PLUS" and returns a self-typed
        //    singleton (4.70.2: Lc9l;.c(Lbfa;Ljava/lang/String;)Lje6;).
        val mergedAvailability = mutableListOf<Pair<String, Method>>()
        classDefForEach { classDef ->
            for (method in classDef.methods) {
                if (method.implementation == null ||
                    !AccessFlags.STATIC.isSet(method.accessFlags)
                ) continue
                val params = method.parameterTypes.map(CharSequence::toString)
                if (params.size != 2 || params[1] != "Ljava/lang/String;" ||
                    !params[0].startsWith("L") ||
                    !method.returnType.startsWith("L") ||
                    method.returnType == "Ljava/lang/Object;"
                ) continue
                val strings = method.strings()
                if ("PLUS" in strings && "PLUS_PLUS" in strings &&
                    method.entitledSingleton() != null
                ) mergedAvailability += classDef.type to method
            }
        }
        if (mergedAvailability.size != 1) {
            throw PatchException(
                "Enable Premium: found ${mergedAvailability.size} merged-chats availability " +
                    "methods, expected 1: ${mergedAvailability.map { "${it.first}->${it.second.name}" }}",
            )
        }
        val (mergedClass, mergedRef) = mergedAvailability.single()
        val mergedEntitled = mergedRef.entitledSingleton()
            ?: throw PatchException("Enable Premium: no entitled singleton in merged-chats availability")
        if (mergedEntitled.type == mergedRef.returnType) {
            throw PatchException(
                "Enable Premium: merged-chats entitled singleton ${mergedEntitled.type} " +
                    "is not a subtype of ${mergedRef.returnType}",
            )
        }
        val merged = mutableClassDefBy(mergedClass).methods.single { candidate ->
            candidate.name == mergedRef.name && candidate.returnType == mergedRef.returnType &&
                candidate.parameterTypes.map(CharSequence::toString) ==
                mergedRef.parameterTypes.map(CharSequence::toString)
        }
        merged.addInstructionsChecked(
            0,
            """
                sget-object v0, ${mergedEntitled.definingClass}->${mergedEntitled.name}:${mergedEntitled.type}
                return-object v0
            """.trimIndent(),
        )
    }
}
