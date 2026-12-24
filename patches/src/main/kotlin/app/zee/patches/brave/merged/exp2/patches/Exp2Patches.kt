// Experimental 2 (GPL-3.0). Lessons from Experimental 1: upstream patterns
// with credit (Blue/Heval/kveld9, ReVanced lazy/toggle-write), once-ever
// deferred writes, no main-thread disk IO, verified prefs only.
package exp2.patches

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.morphe.patcher.util.proxy.mutableTypes.MutableField.Companion.toMutable
import com.android.tools.smali.dexlib2.immutable.ImmutableField
import zahid.kveld.patches.shared.Constants
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodParameter
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodImplementation

private const val PROFILE = "Lorg/chromium/chrome/browser/profiles/Profile;"
private const val PROFILE_MANAGER = "Lorg/chromium/chrome/browser/profiles/ProfileManager;"
private const val PREF_SERVICE = "Lorg/chromium/components/prefs/PrefService;"

private sealed interface PrefValue {
    val key: String
    data class Bool(override val key: String, val value: Boolean) : PrefValue
    data class IntVal(override val key: String, val value: Int) : PrefValue
    data class Str(override val key: String, val value: String) : PrefValue
}

/**
 * Third resolver anchor (duplicate-Origin fix): PrefService.getBoolean is
 * the (String)Z thin JNI wrapper with the smallest JNI index (38 in
 * Brave 1.102.72; hasValue is 43, the other (String)Z wrappers are
 * 39-42 and 44). Same identification Brave Clean New Tab uses. This
 * anchor survives every Brave Origin variant, because none of them
 * rewrite PrefService itself.
 */
private fun resolveGetBooleanByJniIndex(
    prefClass: com.android.tools.smali.dexlib2.iface.ClassDef,
): String {
    val candidates = prefClass.methods.filter { method ->
        method.accessFlags and AccessFlags.STATIC.value == 0 &&
            !method.name.startsWith("<") &&
            method.returnType == "Z" &&
            method.parameterTypes == listOf("Ljava/lang/String;")
    }
    val indexed = candidates.mapNotNull { method ->
        val instructions = method.implementation?.instructions?.toList() ?: return@mapNotNull null
        val invokes = instructions.filter {
            it is ReferenceInstruction && it.reference is MethodReference
        }
        if (invokes.size != 1) return@mapNotNull null
        val invoke = invokes.single()
        if (invoke.opcode != com.android.tools.smali.dexlib2.Opcode.INVOKE_STATIC &&
            invoke.opcode != com.android.tools.smali.dexlib2.Opcode.INVOKE_STATIC_RANGE
        ) return@mapNotNull null
        val ref = (invoke as ReferenceInstruction).reference as MethodReference
        if (ref.returnType != "Z" ||
            ref.parameterTypes != listOf("I", "J", "Ljava/lang/Object;")
        ) return@mapNotNull null
        val firstArgReg = (invoke as? com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction)?.registerC
        val constInst = instructions.takeWhile { it !== invoke }
            .filterIsInstance<com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction>()
            .firstOrNull { inst ->
                firstArgReg == null ||
                    (inst as? com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction)?.registerA == firstArgReg
            } ?: return@mapNotNull null
        method.name to constInst.narrowLiteral
    }
    return indexed.minByOrNull { it.second }?.first
        ?: throw PatchException("PrefService.getBoolean not resolved")
}

/** Resolves PrefService accessors + resolver, injects a helper into ProfileManager. */
private fun app.morphe.patcher.patch.BytecodePatchContext.injectPrefHelper(
    helperName: String,
    taskId: Int,
    prefs: List<PrefValue>,
) {
    // Resolver: (Profile) -> PrefService, resolved from BraveOriginPreferences
    // onCreatePreferences references (same proven route as Brave Origin patch).
    val initRefs = Fingerprint(
        definingClass = "Lorg/chromium/chrome/browser/settings/BraveOriginPreferences;",
        returnType = "V",
        parameters = listOf("Ljava/lang/String;", "Landroid/os/Bundle;"),
    ).method.implementation?.instructions
        ?.filterIsInstance<ReferenceInstruction>()
        ?.mapNotNull { it.reference as? MethodReference }
        ?: emptyList()
    val resolver = initRefs.firstOrNull {
        it.returnType == PREF_SERVICE && it.parameterTypes.size == 1 &&
            it.parameterTypes[0] in setOf(PROFILE, "Lorg/chromium/content_public/browser/BrowserContextHandle;")
    } ?: throw PatchException("PrefService resolver not found")

    val prefClass = classDefByOrNull(PREF_SERVICE)
        ?: throw PatchException("PrefService class not found")
    fun setter(params: List<String>): String = prefClass.methods
        .firstOrNull { it.parameterTypes == params && it.returnType == "V" }?.name
        ?: throw PatchException("PrefService setter $params not found")
    val setBool = setter(listOf("Ljava/lang/String;", "Z"))
    // Resolve PrefService.getBoolean(String)Z from stock gatekeeper call order
    // (hasValue first, then getBoolean; same (String)Z signature), same route
    // as Brave Origin patch. 1.0.4: hasValue itself is NOT emitted as a gate.
    // Chromium HasPrefPath = pref exists AND value != default, so gating on
    // it skipped enforcement exactly on fresh profiles where the default
    // differs from our target (cookie/https/webrtc/DNT). The get+compare
    // below (inside the per-pref try/catch; an unregistered get throws and
    // is caught) is the only gate, with write-if-different kept.
    // Audit fix: string-only fingerprint became ambiguous once Clean
    // Brave Origin ran first (it rewrites the stock gatekeeper body,
    // removing the string there, and injects the string into
    // BraveOriginPreferences H4(String)V setup + z2(Preference,Object)Z
    // onPreferenceChange); combined --validate failed 9 pref patches,
    // and without validate match() could resolve getBoolean from the
    // wrong method. Two pinned anchors, either patch order:
    // (1) stock gatekeeper (Profile)Z containing the string (sole stock
    //     occurrence, classes2.dex; calls hasValue then getBoolean);
    // (2) Clean-injected H4(String)V restore hook (same call order).
    // Third anchor if both are gone: a duplicate Brave Origin patch from
    // another source (dh6k/D-moniak, default ON) rewrote the gatekeepers
    // AND the setup method without injecting the string into either, so
    // anchors (1) and (2) both miss (device report 23 Dec 2026). Then
    // resolve getBoolean from PrefService itself by JNI index.
    val gatekeeperMethod = Fingerprint(
        returnType = "Z",
        parameters = listOf(PROFILE),
        strings = listOf("brave.rewards.disabled_by_policy"),
    ).matchOrNull()?.method ?: Fingerprint(
        definingClass = "Lorg/chromium/chrome/browser/settings/BraveOriginPreferences;",
        returnType = "V",
        parameters = listOf("Ljava/lang/String;"),
        strings = listOf("brave.rewards.disabled_by_policy"),
    ).matchOrNull()?.method
    val boolGetters = gatekeeperMethod?.implementation?.instructions
        ?.filterIsInstance<ReferenceInstruction>()
        ?.mapNotNull { it.reference as? MethodReference }
        ?.filter { it.definingClass == PREF_SERVICE && it.parameterTypes == listOf("Ljava/lang/String;") && it.returnType == "Z" }
        ?.map { it.name }?.distinct() ?: emptyList()
    // boolGetters[0] is hasValue (resolution anchor only, never called);
    // boolGetters[1] is getBoolean.
    val getBoolName = boolGetters.getOrNull(1)
        ?: resolveGetBooleanByJniIndex(prefClass)
    fun getter(ret: String): String = prefClass.methods
        .firstOrNull { it.parameterTypes == listOf("Ljava/lang/String;") && it.returnType == ret }?.name
        ?: throw PatchException("PrefService getter $ret not found")
    val getIntName = getter("I")
    val getStrName = getter("Ljava/lang/String;")
    val setInt = setter(listOf("I", "Ljava/lang/String;"))
    val setStr = setter(listOf("Ljava/lang/String;", "Ljava/lang/String;"))

    val onAdded = Fingerprint(
        definingClass = PROFILE_MANAGER,
        name = "onProfileAdded",
        returnType = "V",
        parameters = listOf(PROFILE),
    )
    val pmClass = onAdded.classDef
    if (pmClass.methods.any { it.name == helperName }) {
        throw PatchException("Helper $helperName already present")
    }

    // 1.0.6: helper returns boolean success (registers=5: v0 PrefService,
    // v1/v2 scratch, v3 failure count, p0=v4 Profile). Previously void, so
    // DelayedPrefTask flagged the helper done even when every pref write
    // had thrown inside the per-pref catch — once-ever then suppressed a
    // helper that never actually applied. Now any caught pref failure (or
    // null profile/PrefService) returns false and the flag is NOT set, so
    // the helper retries next launch.
    val body = StringBuilder()
    body.appendLine("const/4 v3, 0x0")
    body.appendLine("if-eqz p0, :retfail")
    body.appendLine("invoke-static {p0}, ${resolver.definingClass}->${resolver.name}(${resolver.parameterTypes.joinToString("")})$PREF_SERVICE")
    body.appendLine("move-result-object v0")
    body.appendLine("if-eqz v0, :retfail")
    for ((i, p) in prefs.withIndex()) {
        // Guard every write: an unregistered pref throws RuntimeException
        // (device crash 2026-12-23). Catch per-write so one bad pref
        // can never crash Brave; unregistered writes become no-ops.
        body.appendLine(":try_$i")
        body.appendLine("const-string v1, \"${p.key}\"")
        // No hasValue gate (1.0.4, see resolver note): get+compare directly.
        // Skip the write when the pref already holds the desired value:
        // set* fires pref observers + schedules a pref-file commit on the
        // startup (main) thread. After first run this makes startup a
        // read-only no-op instead of ~17 writes across the 8 patches.
        when (p) {
            is PrefValue.Bool -> {
                body.appendLine("invoke-virtual {v0, v1}, $PREF_SERVICE->$getBoolName(Ljava/lang/String;)Z")
                body.appendLine("move-result v2")
                body.appendLine(if (p.value) "if-nez v2, :next_$i" else "if-eqz v2, :next_$i")
            }
            is PrefValue.IntVal -> {
                body.appendLine("invoke-virtual {v0, v1}, $PREF_SERVICE->$getIntName(Ljava/lang/String;)I")
                body.appendLine("move-result v2")
                body.appendLine("const/4 v1, ${p.value}")
                body.appendLine("if-eq v2, v1, :next_$i")
            }
            is PrefValue.Str -> {
                body.appendLine("invoke-virtual {v0, v1}, $PREF_SERVICE->$getStrName(Ljava/lang/String;)Ljava/lang/String;")
                body.appendLine("move-result-object v2")
                body.appendLine("if-eqz v2, :write_$i")
                body.appendLine("const-string v1, \"${p.value}\"")
                body.appendLine("invoke-virtual {v2, v1}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z")
                body.appendLine("move-result v2")
                body.appendLine("if-nez v2, :next_$i")
                body.appendLine(":write_$i")
            }
        }
        when (p) {
            is PrefValue.Bool -> {
                body.appendLine("const-string v1, \"${p.key}\"")
                body.appendLine("const/4 v2, ${if (p.value) "0x1" else "0x0"}")
                body.appendLine("invoke-virtual {v0, v1, v2}, $PREF_SERVICE->$setBool(Ljava/lang/String;Z)V")
            }
            is PrefValue.IntVal -> {
                body.appendLine("const-string v1, \"${p.key}\"")
                body.appendLine("const/4 v2, ${p.value}")
                body.appendLine("invoke-virtual {v0, v2, v1}, $PREF_SERVICE->$setInt(ILjava/lang/String;)V")
            }
            is PrefValue.Str -> {
                body.appendLine("const-string v1, \"${p.key}\"")
                body.appendLine("const-string v2, \"${p.value}\"")
                body.appendLine("invoke-virtual {v0, v1, v2}, $PREF_SERVICE->$setStr(Ljava/lang/String;Ljava/lang/String;)V")
            }
        }
        body.appendLine(":try_end_$i")
        body.appendLine("goto :next_$i")
        body.appendLine(":catch_$i")
        body.appendLine("move-exception v1")
        body.appendLine("const/4 v1, 0x1")
        body.appendLine("add-int/2addr v3, v1")
        body.appendLine(":next_$i")
        // 1.0.71 audit: NO .catch directive here. Morphe's smali
        // assembler silently drops .catch lines in addInstructions, so
        // every helper shipped with tries=0 and an unreachable
        // move-exception (verified in patched output dex): the
        // per-pref guard never existed. Real try blocks are added
        // via MutableMethodImplementation.addCatch below.
    }
    body.appendLine("if-nez v3, :retfail")
    body.appendLine("const/4 v0, 0x1")
    body.appendLine("return v0")
    body.appendLine(":retfail")
    body.appendLine("const/4 v0, 0x0")
    body.appendLine("return v0")

    val helper = MutableMethod(
        ImmutableMethod(
            pmClass.type,
            helperName,
            listOf(ImmutableMethodParameter(PROFILE, null, null)),
            "Z",
            AccessFlags.PRIVATE.value or AccessFlags.STATIC.value,
            null,
            null,
            ImmutableMethodImplementation(5, emptyList(), emptyList(), emptyList()),
        ),
    )
    helper.addInstructions(0, body.toString())
    // 1.0.71: real per-pref try blocks (see .catch note above).
    // Generated layout per pref: :try const-string ... goto :next,
    // then move-exception handler (3 insns: move-exception, const/4,
    // add-int). First try starts after the 5-insn prologue; each
    // later try starts right after the previous handler. Pattern is
    // asserted so a layout change fails patching loudly instead of
    // emitting a wrong try range.
    val helperImpl = helper.implementation
        ?: throw PatchException("$helperName has no implementation")
    val helperInsns = helperImpl.instructions
    val handlerIdxs = helperInsns.indices.filter {
        helperInsns[it].opcode ==
            com.android.tools.smali.dexlib2.Opcode.MOVE_EXCEPTION
    }
    if (handlerIdxs.size != prefs.size) {
        throw PatchException(
            "$helperName handler count ${handlerIdxs.size} != prefs ${prefs.size}")
    }
    var tryStart = 5
    for (handlerIdx in handlerIdxs) {
        if (helperInsns[tryStart].opcode !=
                com.android.tools.smali.dexlib2.Opcode.CONST_STRING ||
            helperInsns[handlerIdx - 1].opcode !=
                com.android.tools.smali.dexlib2.Opcode.GOTO
        ) {
            throw PatchException("$helperName try layout unexpected at $tryStart/$handlerIdx")
        }
        helperImpl.addCatch(
            "Ljava/lang/RuntimeException;",
            helperImpl.newLabelForIndex(tryStart),
            helperImpl.newLabelForIndex(handlerIdx - 1),
            helperImpl.newLabelForIndex(handlerIdx),
        )
        tryStart = handlerIdx + 3
    }
    pmClass.methods.add(helper)
    // onProfileAdded(Profile) is STATIC in Brave 1.102.72 (registers=3, ins=1),
    // so the Profile argument is p0 (=v2), NOT p1. Using p1 encoded v3, which is
    // out of range and made ART reject the class with VerifyError at startup.
    if (onAdded.method.accessFlags and AccessFlags.STATIC.value == 0) {
        throw PatchException("onProfileAdded is not static; register assumption broken")
    }
    // Inject at the START of onProfileAdded (index 0), and ONLY
    // schedule: no pref resolution/writes on the startup path at all.
    // 1.0.27: was insns.size-1 (before return) - unreachable, same bug
    // as Experimental 1 1.0.23: stock method exits only via branches
    // straight to return-void, jumping over end-injected code, so the
    // deferred pref helpers never ran. v0 is an uninitialized local at
    // entry (stock overwrites it first), p0 preserved.
    // DelayedPrefTask (extension dex, 1.0.4) Handler(main).postDelayed +6s,
    // helpers staggered 1.5s apart on the main thread (PrefService is
    // UI-thread only), once per process, no thread spawn. v1.0.1 still ANR'd on device
    // (5-10s slow start) with synchronous writes in onProfileAdded.
    val insns = onAdded.method.implementation?.instructions?.toList()
        ?: throw PatchException("onProfileAdded has no implementation")
    onAdded.method.addInstructions(
        0,
        // const/16, not const/4: taskId 8 (cookie split) exceeds const/4's
        // signed 4-bit range (-8..7).
        "const/16 v0, $taskId\n" +
            "invoke-static {v0, p0}, Lexp2/runtime/DelayedPrefTask2;->schedule(ILjava/lang/Object;)V",
    )
    println("[Experimental 2] $helperName schedules ${prefs.size} prefs (delayed, off startup path)")
}


@Suppress("unused")
val autoplayOffPatch = bytecodePatch(
    name = "Video Autoplay Off",
    description = "Block video/media autoplay (media.block_autoplay=true, verified present in 1.102.72 libchrome). Videos should start only when you tap play; per-site autoplay exceptions in Brave site settings can still override this. Disabling later does NOT revert the written value; toggle in Brave site settings if needed.",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_BRAVE)
    extendWith("extensions/e171.mpe")
    execute { injectPrefHelper("exp2AutoplayOff", 1, listOf(PrefValue.Bool("media.block_autoplay", true))) }
}

@Suppress("unused")
val web3OffPatch = bytecodePatch(
    name = "Web3/IPFS Off",
    description = "IPFS disabled and ENS/SNS/Unstoppable/IPFS domain resolving set to disabled (brave.ipfs.enabled=false, brave.ens/sns/unstoppable_domains/ipfs.resolve_method=1 (1=Disabled; 0 is Ask - fixed in 1.0.1); all verified in 1.102.72 libchrome). .eth/.crypto/IPFS links will not resolve. Disabling later does NOT revert written values.",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_BRAVE)
    extendWith("extensions/e171.mpe")
    execute { injectPrefHelper("exp2Web3Off", 2, listOf(
        PrefValue.Bool("brave.ipfs.enabled", false),
        PrefValue.IntVal("brave.ens.resolve_method", 1),
        PrefValue.IntVal("brave.sns.resolve_method", 1),
        PrefValue.IntVal("brave.unstoppable_domains.resolve_method", 1),
        PrefValue.IntVal("brave.ipfs.resolve_method", 1),
    )) }
}

// SafeSearch Always Off (1.0.7). Zahid screenshot: Google "SafeSearch is
// locked to filter by your network or device" - that lock is DNS-level:
// the network resolver maps google.com to forcesafesearch.google.com
// (Google's documented SafeSearch VIP), so safe=off parameters and
// account toggles are ignored and no login helps. The only in-browser
// lever is Secure DNS (DoH) to a resolver that does not force it, which
// bypasses the network resolver entirely. Pattern credit: Blue
// (zimza1abim/blue-morphe-patches, GPL-3.0) DisableTelemetryPatch -
// LocalStatePrefs.setNativePrefsLoaded hook + local-state PrefService
// writes, the same proven route the clean bundle ships default ON.
// dns_over_https.mode/.templates verified present in 1.102.72 libchrome
// strings; they are Chromium local-state prefs (not profile prefs).
// Unlike Blue's writes, ours are try/catch-guarded and write-if-
// different, so an unexpected pref state can never crash Brave.
@Suppress("unused")
val safeSearchOffPatch = bytecodePatch(
    name = "SafeSearch Always Off + Site Access (ECH + Resilient Secure DNS)",
    description = "Single owner for SafeSearch-off, resilient Secure DNS and Site Access ECH. SafeSearch always OFF from the start, no login: sets Secure DNS (dns_over_https.mode=secure, templates=8 resilient unfiltered DoH resolvers (Cloudflare/Google/Quad9/AdGuard unfiltered/NextDNS/ControlD/LibreDNS/dns.sb), single Secure DNS owner, verified in 1.102.72 libchrome) so Brave stops using the network DNS that locks Google SafeSearch on (forcesafesearch). Pair with safesearch-off.user.js in this bundle (Google safe=off, Brave Search safesearch=off cookie, Bing/DuckDuckGo off). 1.0.8: applied ONCE - if Secure DNS is already on with your own provider it is left alone, and if you later change Secure DNS in Brave settings that choice now sticks (1.0.7 re-enforced it every launch, so the setting could not be changed while the patch was installed). HONEST LIMITS: if your network also blocks DoH endpoints, sites may fail to load in secure mode - set Settings > Privacy > Secure DNS back to Automatic/Off (now respected) or use a VPN. Disabling the patch later does NOT revert written values; change them in Brave settings.",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_BRAVE)
    extendWith("extensions/e171.mpe") // Site Access ECH runtime
    execute {
        val localState = "Lorg/chromium/chrome/browser/prefs/LocalStatePrefs;"
        val getter = Fingerprint(
            definingClass = localState,
            accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
            returnType = PREF_SERVICE,
            parameters = emptyList(),
        ).matchAll(1..1).single().method
        val loaded = Fingerprint(
            definingClass = localState,
            name = "setNativePrefsLoaded",
            returnType = "V",
            parameters = emptyList(),
        ).matchAll(1..1).single()
        if (loaded.classDef.methods.any { it.name == "exp2SafeSearchOff" }) {
            throw PatchException("exp2SafeSearchOff helper already present")
        }
        val prefClass = classDefByOrNull(PREF_SERVICE)
            ?: throw PatchException("PrefService class not found")
        fun unique(params: List<String>, ret: String): String {
            val found = prefClass.methods.filter {
                it.parameterTypes == params && it.returnType == ret
            }
            if (found.size != 1) throw PatchException(
                "PrefService $params->$ret not unique: ${found.map { it.name }}")
            return found.single().name
        }
        val getStr = unique(listOf("Ljava/lang/String;"), "Ljava/lang/String;")
        val setStr = unique(listOf("Ljava/lang/String;", "Ljava/lang/String;"), "V")
        println("[Experimental 2] SafeSearch: getString=$getStr setString=$setStr getter=${getter.name}")

        // 1.0.8 fixes: (a) 1.0.7 re-enforced mode+templates on EVERY
        // launch, so the user could not change Secure DNS in Brave
        // settings while the patch was installed - the description's
        // own escape hatch (set it back to Automatic) silently did not
        // stick. Now applied once: mode already "secure" (user's own
        // provider) is respected, and templates already equal to ours
        // means we applied before, so a later user mode change sticks.
        // (b) 1.0.7 wrote mode=secure BEFORE templates, a window where
        // secure mode ran with stale/empty templates; templates first.
        val templates =
            "https://cloudflare-dns.com/dns-query https://dns.google/dns-query https://dns.quad9.net/dns-query https://unfiltered.adguard-dns.com/dns-query https://dns.nextdns.io/dns-query https://freedns.controld.com/p0 https://doh.libredns.gr/dns-query https://doh.dns.sb/dns-query"
        val body = StringBuilder()
        body.appendLine("invoke-static {}, ${getter.definingClass}->${getter.name}()$PREF_SERVICE")
        body.appendLine("move-result-object v0")
        body.appendLine("if-eqz v0, :done")
        body.appendLine(":try_all")
        body.appendLine("const-string v1, \"dns_over_https.mode\"")
        body.appendLine("invoke-virtual {v0, v1}, $PREF_SERVICE->$getStr(Ljava/lang/String;)Ljava/lang/String;")
        body.appendLine("move-result-object v3")
        body.appendLine("const-string v1, \"secure\"")
        body.appendLine("invoke-virtual {v1, v3}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z")
        body.appendLine("move-result v2")
        body.appendLine("if-nez v2, :done")
        body.appendLine("const-string v1, \"dns_over_https.templates\"")
        body.appendLine("invoke-virtual {v0, v1}, $PREF_SERVICE->$getStr(Ljava/lang/String;)Ljava/lang/String;")
        body.appendLine("move-result-object v4")
        body.appendLine("const-string v1, \"$templates\"")
        body.appendLine("invoke-virtual {v1, v4}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z")
        body.appendLine("move-result v2")
        body.appendLine("if-nez v2, :done")
        body.appendLine("const-string v1, \"dns_over_https.templates\"")
        body.appendLine("const-string v2, \"$templates\"")
        body.appendLine("invoke-virtual {v0, v1, v2}, $PREF_SERVICE->$setStr(Ljava/lang/String;Ljava/lang/String;)V")
        body.appendLine("const-string v1, \"dns_over_https.mode\"")
        body.appendLine("const-string v2, \"secure\"")
        body.appendLine("invoke-virtual {v0, v1, v2}, $PREF_SERVICE->$setStr(Ljava/lang/String;Ljava/lang/String;)V")
        body.appendLine(":try_end")
        body.appendLine("goto :done")
        body.appendLine(":catch_all")
        body.appendLine("move-exception v1")
        body.appendLine(":done")
        body.appendLine("return-void")
        // 1.0.71: no .catch directive (Morphe assembler drops it,
        // tries=0 in output); real try block added via addCatch below.
        // This helper runs on the startup path with no caller catch,
        // so the guard must actually exist.

        val helper = MutableMethod(
            ImmutableMethod(
                loaded.classDef.type,
                "exp2SafeSearchOff",
                emptyList(),
                "V",
                AccessFlags.PRIVATE.value or AccessFlags.STATIC.value,
                null,
                null,
                ImmutableMethodImplementation(5, emptyList(), emptyList(), emptyList()),
            ),
        )
        helper.addInstructions(0, body.toString())
        // 1.0.71 real try block: try starts after the 3-insn prologue
        // (invoke getter, move-result, if-eqz), ends at the goto
        // before the move-exception handler. Pattern asserted.
        val helperImpl = helper.implementation
            ?: throw PatchException("exp2SafeSearchOff has no implementation")
        val helperInsns = helperImpl.instructions
        val handlerIdxs = helperInsns.indices.filter {
            helperInsns[it].opcode ==
                com.android.tools.smali.dexlib2.Opcode.MOVE_EXCEPTION
        }
        if (handlerIdxs.size != 1 ||
            helperInsns[3].opcode !=
                com.android.tools.smali.dexlib2.Opcode.CONST_STRING ||
            helperInsns[handlerIdxs.single() - 1].opcode !=
                com.android.tools.smali.dexlib2.Opcode.GOTO
        ) {
            throw PatchException("exp2SafeSearchOff try layout unexpected")
        }
        helperImpl.addCatch(
            "Ljava/lang/RuntimeException;",
            helperImpl.newLabelForIndex(3),
            helperImpl.newLabelForIndex(handlerIdxs.single() - 1),
            helperImpl.newLabelForIndex(handlerIdxs.single()),
        )
        loaded.classDef.methods.add(helper)

        // Blue pattern: run after the loaded-flag store (getter returns
        // null before it); stub builds get it at entry.
        val impl = loaded.method.implementation
            ?: throw PatchException("setNativePrefsLoaded has no implementation")
        val storeIndex = impl.instructions.withIndex().firstOrNull { (_, insn) ->
            val field = (insn as? ReferenceInstruction)?.reference as?
                com.android.tools.smali.dexlib2.iface.reference.FieldReference
            insn.opcode == com.android.tools.smali.dexlib2.Opcode.SPUT_BOOLEAN &&
                field?.definingClass == loaded.classDef.type
        }?.index
        val isStub = impl.instructions.all {
            it.opcode == com.android.tools.smali.dexlib2.Opcode.RETURN_VOID ||
                it.opcode == com.android.tools.smali.dexlib2.Opcode.NOP
        }
        // 1.0.38 crash audit: combined with Clean bundle, its telemetry
        // patch inserts a call into the stub setNativePrefsLoaded first,
        // so isStub is false and no flag store exists - this threw and
        // aborted the whole patching run. Entry insertion is the same
        // route the stub/telemetry cases use; getter null-guards.
        val insertIndex = if (storeIndex != null) storeIndex + 1 else 0
        loaded.method.addInstructions(
            insertIndex,
            "invoke-static {}, ${loaded.classDef.type}->exp2SafeSearchOff()V",
        )
        println("[Experimental 2] SafeSearch helper injected at $insertIndex (stub=$isStub)")
        applySiteAccessEch()
    }
}

// Anti-Adblock Wall Off (1.0.51). Zahid: def.siendu.com "Access Blocked"
// wall despite every Brave content filter + custom rule on. Brave's
// anti-adblock list / uBO quick-fixes are cosmetic+scriptlet rules; when
// a site's wall is not in those lists, no filter toggle removes it.
// This patch injects a small script on navigation finish (proven
// 1.0.40 javascript: URL route, never a3) that removes text-matched
// anti-adblock overlays, unlocks scroll, spoofs detection globals for
// rechecks, and re-sweeps via MutationObserver (walls re-add).
// Hook: same NavigationFinish fingerprint route as Brave Core
// (beepboopmachine GPL-3.0 credit), TabImpl iget-object register.
@Suppress("unused")
val antiAdblockWallPatch = bytecodePatch(
    name = "Anti-Adblock Wall Off",
    description = "Removes anti-adblock walls/popups (\"Access Blocked - disable your ad blocker\") that Brave content filters miss: on page load it deletes the overlay, unlocks scrolling, spoofs common adblock-detection globals, and keeps watching for re-added walls. Ads stay blocked. HONEST LIMITS: if a site withholds the article server-side until ads load, or replaces the whole page body, there is no content underneath to reveal - then only disabling Shields for that site or Reader mode helps. Clone-test first.",
    default = false, // Zahid 25 Dec: script primary, patch opt-in
) {
    compatibleWith(Constants.COMPATIBILITY_BRAVE)
    extendWith("extensions/e171.mpe")
    execute {
        val method = Fingerprint(
            definingClass = "Lj6k;",
            name = "didFinishNavigationInPrimaryMainFrame",
            returnType = "V",
            parameters = listOf("Lorg/chromium/content_public/browser/NavigationHandle;"),
        ).matchAll(1..1).single().method
        val instructions = method.implementation?.instructions?.toList()
            ?: throw PatchException("didFinishNavigation has no implementation")
        val tabFieldIdx = instructions.indices.indexOfFirst { idx ->
            val inst = instructions[idx]
            if (inst.opcode != com.android.tools.smali.dexlib2.Opcode.IGET_OBJECT) return@indexOfFirst false
            val fieldRef = (inst as? ReferenceInstruction)?.reference as?
                com.android.tools.smali.dexlib2.iface.reference.FieldReference ?: return@indexOfFirst false
            fieldRef.type == "Lorg/chromium/chrome/browser/tab/TabImpl;"
        }
        if (tabFieldIdx < 0) throw PatchException("TabImpl iget-object not found in didFinishNavigation")
        val tabReg = (instructions[tabFieldIdx] as
            com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction).registerA
        method.addInstructions(
            tabFieldIdx + 1,
            "invoke-static {v$tabReg}, Lexp2/runtime/AntiAdblock;->onNavigationFinished(Ljava/lang/Object;)V",
        )
        println("[Experimental 2] Anti-adblock wall hook injected, tabReg=v$tabReg")
    }
}
