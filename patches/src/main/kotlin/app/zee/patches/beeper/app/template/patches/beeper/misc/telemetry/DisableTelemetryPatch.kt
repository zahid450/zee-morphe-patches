package app.template.patches.beeper.misc.telemetry

import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.morphe.patcher.util.returnEarly
import app.template.patches.shared.Constants.COMPATIBILITY_BEEPER
import app.template.patches.shared.addInstructionsAtControlFlowLabelChecked
import app.template.patches.shared.addInstructionsChecked
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference

// Beeper bundles Sentry with R8-minified internals: SentryAndroid itself is renamed, but the
// auto-init provider keeps its library class name and contains the same init call shape. The app's
// own crash logging (com.beeper.crashlogging) calls that same method, so making it return at once
// stops both paths with one hook.
private const val SENTRY_INIT_PROVIDER = "Lio/sentry/android/core/SentryInitProvider;"

private fun MethodReference.isSentryInit() =
    returnType == "V" &&
        parameterTypes.firstOrNull()?.toString() == "Landroid/content/Context;" &&
        parameterTypes.drop(1).all { it.toString().startsWith("Lio/sentry/") }

// Product analytics is RudderStack (added to this patch in 1.0.1; the upstream scan that called
// Sentry the whole telemetry surface missed it). In 4.70.2 the client and Beeper's wrapper are
// R8-renamed, so every hook below is found by shape plus log strings only that method holds, and
// must match exactly once. The data plane is Beeper's own rudderstack.beeper-tools.com; track
// (118 call sites), identify, login-complete, paywall and battery events all funnel into the one
// static dump method, and the client is built by one static builder (RudderClient.getInstance
// inlined into the wrapper). Returning null from the builder is the app's own analytics-disabled
// state: the stored client stays null, the track coroutine skips when it is null, the static
// optOut/dump methods null-check the uninitialised SDK, and the opt-out/reset paths are guarded
// the same way (all checked in the 4.70.2 base APK). Never constructing the client also stops the
// server-config download, the SDK metrics reporter, and flushing events queued by a stock install.
// The dump/optOut hooks are defence in depth in case another path constructs the client.
private fun Method.constStrings(): Set<String> =
    implementation?.instructions?.mapNotNull { insn ->
        if (insn.opcode == Opcode.CONST_STRING) {
            ((insn as? ReferenceInstruction)?.reference as? StringReference)?.string
        } else {
            null
        }
    }?.toSet() ?: emptySet()

private fun Method.isStatic() = AccessFlags.STATIC.isSet(accessFlags)

/**
 * Turns off Sentry crash reporting and RudderStack product analytics. The stock manifest already
 * disables Sentry's auto-init (`io.sentry.auto-init=false`), so the live path is the app's own
 * initialiser; both it and the provider end in one static method, which is located through the
 * provider and made to return at once. The RudderStack client is never constructed (see above).
 * Beeper's own backend calls and push are untouched.
 */
@Suppress("unused")
val disableTelemetryPatch = bytecodePatch(
    name = "Disable telemetry",
    description = "Disables crash reporting and product analytics.",
) {
    compatibleWith(COMPATIBILITY_BEEPER)

    execute { applyDisableTelemetry() }
}

// Shared so Enable Premium can apply the same hooks itself: Morphe
// dependsOn does not force a named patch on when the user unchecks it
// (verified with morphe-desktop 2.8.0), and stock analytics attach the
// local plan (Eventserv plan_id, RudderStack plan=PLUSPLUS), so Premium
// must never ship with telemetry live. Applying twice (both patches
// selected) is idempotent: early returns, a nop, and const inserts.
internal fun app.morphe.patcher.patch.BytecodePatchContext.applyDisableTelemetry() {
    // 1. Sentry: the shared init returns at once.
    val provider = mutableClassDefBy(SENTRY_INIT_PROVIDER)
    val onCreate = provider.methods.singleOrNull {
        it.name == "onCreate" && it.returnType == "Z" && it.parameterTypes.isEmpty() &&
            it.implementation != null
    } ?: throw PatchException("$SENTRY_INIT_PROVIDER->onCreate()Z not found")

    val init = onCreate.implementation!!.instructions
        .filterIsInstance<ReferenceInstruction>()
        .mapNotNull { it.reference as? MethodReference }
        .singleOrNull { it.definingClass != provider.type && it.isSentryInit() }
        ?: throw PatchException("no single Sentry init call in $SENTRY_INIT_PROVIDER->onCreate")

    val target = mutableClassDefBy(init.definingClass).methods.singleOrNull { method ->
        method.name == init.name && method.returnType == "V" && method.implementation != null &&
            method.parameterTypes.map(CharSequence::toString) ==
            init.parameterTypes.map(CharSequence::toString)
    } ?: throw PatchException("Sentry init ${init.definingClass}->${init.name} not found")
    target.returnEarly()

    // 2. RudderStack: the client builder returns null, so the SDK never initialises.
    val builders = mutableListOf<Pair<String, Method>>()
    classDefForEach { classDef ->
        for (method in classDef.methods) {
            if (method.implementation == null || !method.isStatic() ||
                method.parameterTypes.isNotEmpty() || !method.returnType.startsWith("L")
            ) continue
            val strings = method.constStrings()
            if ("rudderstack.beeper-tools.com" in strings &&
                "getInstance: instance null. creating instance" in strings
            ) builders += classDef.type to method
        }
    }
    if (builders.size != 1) {
        throw PatchException("Disable telemetry: found ${builders.size} RudderStack client builders, expected 1: ${builders.map { "${it.first}->${it.second.name}" }}")
    }
    val (builderClass, builderRef) = builders.single()
    val clientType = builderRef.returnType
    val builder = mutableClassDefBy(builderClass).methods.single {
        it.name == builderRef.name && it.returnType == clientType && it.parameterTypes.isEmpty()
    }
    builder.addInstructionsChecked(
        0,
        """
            const/4 v0, 0x0
            return-object v0
        """.trimIndent(),
    )

    // 3. Defence in depth on the client class the builder would have returned: the static
    //    event dump returns at once, and optOut is forced to true.
    val client = mutableClassDefBy(clientType)
    val dumps = client.methods.filter { method ->
        method.implementation != null && method.isStatic() && method.returnType == "V" &&
            method.parameterTypes.size == 1 &&
            method.parameterTypes.single().toString().startsWith("L") &&
            "User Opted out for tracking the activity, hence dropping the event" in method.constStrings() &&
            "SDK is not initialised. Hence dropping the event" in method.constStrings()
    }
    if (dumps.size != 1) {
        throw PatchException("Disable telemetry: found ${dumps.size} RudderStack event dumps in $clientType, expected 1")
    }
    dumps.single().returnEarly()

    val optOuts = client.methods.filter { method ->
        method.implementation != null && method.isStatic() && method.returnType == "V" &&
            method.parameterTypes.map(CharSequence::toString) == listOf("Z") &&
            "optOut() flag is set to " in method.constStrings()
    }
    if (optOuts.size != 1) {
        throw PatchException("Disable telemetry: found ${optOuts.size} RudderStack optOut methods in $clientType, expected 1")
    }
    val optOut = optOuts.single()
    // Static (Z)V: the boolean is the last register.
    val paramRegister = optOut.implementation!!.registerCount - 1
    if (paramRegister > 255) {
        throw PatchException("Disable telemetry: optOut register v$paramRegister does not fit const/16")
    }
    val constInsn = if (paramRegister <= 15) "const/4 v$paramRegister, 0x1" else "const/16 v$paramRegister, 0x1"
    optOut.addInstructionsChecked(0, constInsn)

    // 4. Eventserv, Beeper's own first-party analytics pipeline (audit 2026-12-23, 4.70.2),
    //    is separate from RudderStack and was not covered before 1.0.2: 32 call sites enqueue
    //    JSON events (onboarding, paywall viewed/dismissed, notification and freebie events)
    //    into one in-memory queue that posts NDJSON batches to
    //    https://es.beeper-tools.com/track, and the Go SDK is configured with the same
    //    endpoint through the gomobile BeeperAPI (configureEventserv/setEventservEnabled,
    //    native proxy methods, so the call sites are hooked instead). The queue's own
    //    disabled state is the enqueue method returning at once (its enabled flag defaults
    //    to true and only the analytics-disabled collector clears it), and the queue is
    //    in-memory only, so blocking enqueue leaves nothing to flush.
    val eventservClasses = mutableListOf<String>()
    classDefForEach { classDef ->
        val strings = classDef.methods.flatMap { it.constStrings() }.toSet()
        if ("https://es.beeper-tools.com/track" in strings &&
            "eventserv: queue full, dropping event" in strings
        ) eventservClasses += classDef.type
    }
    if (eventservClasses.size != 1) {
        throw PatchException("Disable telemetry: found ${eventservClasses.size} eventserv queue classes, expected 1: $eventservClasses")
    }
    val enqueues = mutableClassDefBy(eventservClasses.single()).methods.filter { method ->
        method.implementation != null && method.returnType == "V" &&
            method.parameterTypes.map(CharSequence::toString) == listOf("Lorg/json/JSONObject;")
    }
    if (enqueues.size != 1) {
        throw PatchException("Disable telemetry: found ${enqueues.size} eventserv enqueue methods, expected 1")
    }
    enqueues.single().returnEarly()

    // The Go SDK side: exactly two configureEventserv(String,String,String) call sites and
    // one setEventservEnabled(Z) call site in 4.70.2 (gomobile API names are kept, the
    // receiver is the BeeperAPI interface). Configure calls become NOPs (void, no result),
    // and the enable call's boolean is forced false, so the SDK is never configured with
    // the endpoint and never enabled. Counts are enforced: a new call site fails loudly
    // instead of silently keeping an analytics path.
    data class EventservCallSite(
        val classType: String,
        val method: Method,
        val index: Int,
        val configure: Boolean,
    )
    val callSites = mutableListOf<EventservCallSite>()
    classDefForEach { classDef ->
        for (method in classDef.methods) {
            val implementation = method.implementation ?: continue
            implementation.instructions.forEachIndexed { index, insn ->
                val ref = (insn as? ReferenceInstruction)?.reference as? MethodReference
                    ?: return@forEachIndexed
                val params = ref.parameterTypes.map(CharSequence::toString)
                when {
                    ref.name == "configureEventserv" && ref.returnType == "V" &&
                        params == listOf("Ljava/lang/String;", "Ljava/lang/String;", "Ljava/lang/String;") ->
                        callSites += EventservCallSite(classDef.type, method, index, configure = true)
                    ref.name == "setEventservEnabled" && ref.returnType == "V" &&
                        params == listOf("Z") ->
                        callSites += EventservCallSite(classDef.type, method, index, configure = false)
                }
            }
        }
    }
    val configureSites = callSites.count { it.configure }
    val enableSites = callSites.size - configureSites
    // 0 configure sites means a previous apply already nop-ed them
    // (Enable Premium applies these hooks too); anything else fails loudly.
    if ((configureSites != 2 && configureSites != 0) || enableSites != 1) {
        throw PatchException(
            "Disable telemetry: found $configureSites configureEventserv and $enableSites " +
                "setEventservEnabled call sites, expected 2 and 1",
        )
    }
    // Highest index first per method, so an inserted instruction cannot shift a later site.
    val mutableByKey = mutableMapOf<String, MutableMethod>()
    for (site in callSites.sortedWith(
        compareBy<EventservCallSite> { it.classType }
            .thenBy { it.method.name }
            .thenByDescending { it.index },
    )) {
        val key = "${site.classType}->${site.method.name}" +
            "(${site.method.parameterTypes.joinToString("")})${site.method.returnType}"
        val mutable = mutableByKey.getOrPut(key) {
            mutableClassDefBy(site.classType).methods.single { candidate ->
                candidate.name == site.method.name &&
                    candidate.returnType == site.method.returnType &&
                    candidate.parameterTypes.map(CharSequence::toString) ==
                    site.method.parameterTypes.map(CharSequence::toString)
            }
        }
        if (site.configure) {
            val before = mutable.implementation!!.instructions.size
            mutable.replaceInstruction(site.index, "nop")
            val after = mutable.implementation!!.instructions
            if (after.size != before || after[site.index].opcode != Opcode.NOP) {
                throw PatchException("Disable telemetry: configureEventserv call in $key was not neutralised")
            }
        } else {
            val invoke = mutable.implementation!!.instructions[site.index]
            val register = (invoke as FiveRegisterInstruction).registerD
            if (register > 255) {
                throw PatchException("Disable telemetry: setEventservEnabled register v$register does not fit const/16")
            }
            val constInsn = if (register <= 15) "const/4 v$register, 0x0" else "const/16 v$register, 0x0"
            mutable.addInstructionsAtControlFlowLabelChecked(site.index, constInsn)
        }
    }
}
