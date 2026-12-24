// Zee-Vivaldi 1.1.1 Tier 1 (GPL-3.0): Brave Exp1/Exp2 pref pack ported.
// Mechanism proven in Zee-Brave: helper injected into ProfileManager,
// scheduled delayed/once-ever from onProfileAdded (extension
// zee.vivaldi.runtime.DelayedPrefTask), per-pref RuntimeException catch via
// addCatch, write-if-different. Vivaldi differences (audit 24 Dec 2026):
// resolver resolved from https_only_mode_enabled call sites
// ((BrowserContextHandle)->PrefService, sole definition), getBoolean by
// min JNI index, Profile.i()=OTR / h()=native-alive in runtime.
// Every pref verified exact-string in Vivaldi 8.3.4192.96 libchrome;
// brave.* prefs and brave.background_video_playback excluded (absent).
package app.morphe.patches.vivaldi

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.morphe.patches.shared.Constants
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodImplementation
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodParameter

private const val PROFILE = "Lorg/chromium/chrome/browser/profiles/Profile;"
private const val PROFILE_MANAGER = "Lorg/chromium/chrome/browser/profiles/ProfileManager;"
private const val PREF_SERVICE = "Lorg/chromium/components/prefs/PrefService;"
private const val LOCAL_STATE = "Lorg/chromium/chrome/browser/prefs/LocalStatePrefs;"
private const val COMMAND_LINE = "Lorg/chromium/base/CommandLine;"
private const val RUNTIME_TASK = "Lzee/vivaldi/runtime/DelayedPrefTask;"
private const val RUNTIME_FEATURES = "Lzee/vivaldi/runtime/CommandLineFeatures;"

private sealed interface PrefValue {
    val key: String
    data class Bool(override val key: String, val value: Boolean) : PrefValue
    data class IntVal(override val key: String, val value: Int) : PrefValue
    data class Str(override val key: String, val value: String) : PrefValue
}

private fun resolveGetBoolean(
    prefClass: com.android.tools.smali.dexlib2.iface.ClassDef,
): String {
    val candidates = prefClass.methods.filter { method ->
        method.accessFlags and AccessFlags.STATIC.value == 0 &&
            !method.name.startsWith("<") &&
            method.returnType == "Z" &&
            method.parameterTypes == listOf("Ljava/lang/String;")
    }
    if (candidates.size != 2) {
        throw PatchException("PrefService (String)Z candidates != 2: ${candidates.map { it.name }}")
    }
    val indexed = candidates.mapNotNull { method ->
        val instructions = method.implementation?.instructions?.toList() ?: return@mapNotNull null
        val invokes = instructions.filter {
            it is ReferenceInstruction && it.reference is MethodReference
        }
        if (invokes.size != 1) return@mapNotNull null
        val invoke = invokes.single()
        val ref = (invoke as ReferenceInstruction).reference as MethodReference
        if (ref.returnType != "Z" ||
            ref.parameterTypes != listOf("I", "J", "Ljava/lang/Object;")
        ) return@mapNotNull null
        val firstArgReg = (invoke as? FiveRegisterInstruction)?.registerC
        val constInst = instructions.takeWhile { it !== invoke }
            .filterIsInstance<NarrowLiteralInstruction>()
            .firstOrNull { inst ->
                firstArgReg == null ||
                    (inst as? OneRegisterInstruction)?.registerA == firstArgReg
            } ?: return@mapNotNull null
        method.name to constInst.narrowLiteral
    }
    // Audit 1.1.1: both candidates must resolve to a JNI index; picking
    // the min of a partial list could silently select hasValue.
    if (indexed.size != 2) {
        throw PatchException(
            "PrefService (String)Z JNI-indexed candidates != 2: $indexed")
    }
    return indexed.minByOrNull { it.second }!!.first
}

private fun app.morphe.patcher.patch.BytecodePatchContext.injectPrefHelper(
    taskId: Int,
    prefs: List<PrefValue>,
) {
    val helperName = "zeePref$taskId"
    // Resolver: scan methods containing https_only_mode_enabled for the
    // (BrowserContextHandle)->PrefService reference; assert unique.
    val resolvers = mutableSetOf<MethodReference>()
    classDefForEach { classDef ->
        for (method in classDef.methods) {
            val insns = method.implementation?.instructions ?: continue
            var hasKey = false
            val refs = mutableListOf<MethodReference>()
            for (insn in insns) {
                val ref = (insn as? ReferenceInstruction)?.reference ?: continue
                if (ref is StringReference && ref.string == "https_only_mode_enabled") hasKey = true
                if (ref is MethodReference) refs.add(ref)
            }
            if (hasKey) {
                refs.filterTo(resolvers) {
                    it.returnType == PREF_SERVICE && it.parameterTypes.size == 1 &&
                        it.parameterTypes[0] ==
                        "Lorg/chromium/content_public/browser/BrowserContextHandle;"
                }
            }
        }
    }
    if (resolvers.size != 1) {
        throw PatchException("PrefService resolver not unique: $resolvers")
    }
    val resolver = resolvers.single()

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
    val getBool = resolveGetBoolean(prefClass)
    val getInt = unique(listOf("Ljava/lang/String;"), "I")
    val getStr = unique(listOf("Ljava/lang/String;"), "Ljava/lang/String;")
    val setBool = unique(listOf("Ljava/lang/String;", "Z"), "V")
    val setInt = unique(listOf("I", "Ljava/lang/String;"), "V")
    val setStr = unique(listOf("Ljava/lang/String;", "Ljava/lang/String;"), "V")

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
    if (onAdded.method.accessFlags and AccessFlags.STATIC.value == 0) {
        throw PatchException("onProfileAdded is not static; register assumption broken")
    }

    val body = StringBuilder()
    body.appendLine("const/4 v3, 0x0")
    body.appendLine("if-eqz p0, :retfail")
    body.appendLine(
        "invoke-static {p0}, ${resolver.definingClass}->${resolver.name}" +
            "(${resolver.parameterTypes.joinToString("")})$PREF_SERVICE")
    body.appendLine("move-result-object v0")
    body.appendLine("if-eqz v0, :retfail")
    for ((i, p) in prefs.withIndex()) {
        body.appendLine(":try_$i")
        body.appendLine("const-string v1, \"${p.key}\"")
        when (p) {
            is PrefValue.Bool -> {
                body.appendLine("invoke-virtual {v0, v1}, $PREF_SERVICE->$getBool(Ljava/lang/String;)Z")
                body.appendLine("move-result v2")
                body.appendLine(if (p.value) "if-nez v2, :next_$i" else "if-eqz v2, :next_$i")
            }
            is PrefValue.IntVal -> {
                body.appendLine("invoke-virtual {v0, v1}, $PREF_SERVICE->$getInt(Ljava/lang/String;)I")
                body.appendLine("move-result v2")
                body.appendLine("const/16 v1, ${p.value}") // Audit 1.1.1: const/4 only covers -8..7
                body.appendLine("if-eq v2, v1, :next_$i")
            }
            is PrefValue.Str -> {
                body.appendLine("invoke-virtual {v0, v1}, $PREF_SERVICE->$getStr(Ljava/lang/String;)Ljava/lang/String;")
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
                body.appendLine("const/16 v2, ${p.value}")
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
            AccessFlags.PUBLIC.value or AccessFlags.STATIC.value,
            null,
            null,
            ImmutableMethodImplementation(5, emptyList(), emptyList(), emptyList()),
        ),
    )
    helper.addInstructions(0, body.toString())
    val labelIndex = mutableMapOf<String, Int>()
    var insnCount = 0
    for (line in body.lines()) {
        if (line.startsWith(":")) labelIndex[line] = insnCount
        else if (line.isNotBlank()) insnCount++
    }
    val impl = helper.implementation
        ?: throw PatchException("Helper $helperName has no implementation")
    if (impl.instructions.size != insnCount) {
        throw PatchException("Helper $helperName insn count ${impl.instructions.size} != $insnCount")
    }
    for (i in prefs.indices) {
        impl.addCatch(
            "Ljava/lang/RuntimeException;",
            impl.newLabelForIndex(labelIndex.getValue(":try_$i")),
            impl.newLabelForIndex(labelIndex.getValue(":try_end_$i")),
            impl.newLabelForIndex(labelIndex.getValue(":catch_$i")),
        )
    }
    pmClass.methods.add(helper)
    if (onAdded.method.implementation == null) {
        throw PatchException("onProfileAdded has no implementation")
    }
    onAdded.method.addInstructions(
        0,
        "const/16 v0, $taskId\n" +
            "invoke-static {v0, p0}, $RUNTIME_TASK->schedule(ILjava/lang/Object;)V",
    )
    println("[Zee Tier1] $helperName schedules ${prefs.size} prefs (delayed, once-ever)")
}

@Suppress("unused")
val vivaldiHttpsFirstPatch = bytecodePatch(
    name = "Vivaldi: HTTPS-First Always",
    description = "Always upgrade connections to HTTPS first, regular and Incognito (https_only_mode_enabled + https_first_mode_incognito_enabled, verified registered in Vivaldi 8.3.4192.96 libchrome). Sites without HTTPS show a warning page. Applied once delayed after profile load; disabling later does NOT revert written values (Vivaldi settings or data clear).",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_VIVALDI)
    extendWith("extensions/extension.mpe")
    execute {
        injectPrefHelper(1, listOf(
            PrefValue.Bool("https_only_mode_enabled", true),
            PrefValue.Bool("https_first_mode_incognito_enabled", true),
        ))
    }
}

@Suppress("unused")
val vivaldiHardPrivacyPatch = bytecodePatch(
    name = "Vivaldi: Hard Privacy Defaults",
    description = "Search suggestions off, Do Not Track on, alternate error pages and Safe Browsing scout reporting off (Chromium prefs verified in Vivaldi libchrome; Brave-only brave.* prefs excluded, absent here). Applied once delayed; disabling later does NOT revert written values.",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_VIVALDI)
    extendWith("extensions/extension.mpe")
    execute {
        injectPrefHelper(2, listOf(
            PrefValue.Bool("search.suggest_enabled", false),
            PrefValue.Bool("enable_do_not_track", true),
            PrefValue.Bool("alternate_error_pages.enabled", false),
            PrefValue.Bool("safebrowsing.scout_reporting_enabled", false),
        ))
    }
}

@Suppress("unused")
val vivaldiWebRtcPatch = bytecodePatch(
    name = "Vivaldi: WebRTC IP Leak Protection",
    description = "WebRTC IP handling = default_public_interface_only, so sites cannot enumerate local/private IPs via WebRTC. Applied once delayed; disabling later does NOT revert the written value.",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_VIVALDI)
    extendWith("extensions/extension.mpe")
    execute {
        injectPrefHelper(3, listOf(
            PrefValue.Str("webrtc.ip_handling_policy", "default_public_interface_only"),
        ))
    }
}

@Suppress("unused")
val vivaldiNoPreloadPatch = bytecodePatch(
    name = "Vivaldi: Speed: No Preload/Prediction",
    description = "Network prediction/preloading off (net.network_prediction_options=2 never), so Vivaldi does not speculatively connect to predicted sites. Applied once delayed; disabling later does NOT revert the written value.",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_VIVALDI)
    extendWith("extensions/extension.mpe")
    execute {
        injectPrefHelper(4, listOf(PrefValue.IntVal("net.network_prediction_options", 2)))
    }
}

@Suppress("unused")
val vivaldiAutoplayOffPatch = bytecodePatch(
    name = "Vivaldi: Video Autoplay Off",
    description = "Block video/media autoplay (media.block_autoplay=true, verified in Vivaldi libchrome). Videos start only when you tap play; per-site exceptions can still override. Applied once delayed; disabling later does NOT revert the written value.",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_VIVALDI)
    extendWith("extensions/extension.mpe")
    execute {
        injectPrefHelper(5, listOf(PrefValue.Bool("media.block_autoplay", true)))
    }
}

@Suppress("unused")
val vivaldiCookieControlsPatch = bytecodePatch(
    name = "Vivaldi: Block Third-Party Cookies (cookie pref)",
    description = "OPT-IN, default OFF: profile.cookie_controls_mode=1 (block third-party cookies). In Brave this persisted value was ANR-suspect; enable alone and clone-bisect first. Disabling later does NOT revert the written value.",
    default = false,
) {
    compatibleWith(Constants.COMPATIBILITY_VIVALDI)
    extendWith("extensions/extension.mpe")
    execute {
        injectPrefHelper(6, listOf(PrefValue.IntVal("profile.cookie_controls_mode", 1)))
    }
}

@Suppress("unused")
val vivaldiNoTranslateAutofillPatch = bytecodePatch(
    name = "Vivaldi: No Translate/Autofill Cloud",
    description = "OPT-IN, default OFF: page translate and autofill profile/credit-card features off, so page content and form data are not offered to cloud services. Disabling later does NOT revert written values.",
    default = false,
) {
    compatibleWith(Constants.COMPATIBILITY_VIVALDI)
    extendWith("extensions/extension.mpe")
    execute {
        injectPrefHelper(7, listOf(
            PrefValue.Bool("translate.enabled", false),
            PrefValue.Bool("autofill.profile_enabled", false),
            PrefValue.Bool("autofill.credit_card_enabled", false),
        ))
    }
}

// --- Single-owner Secure DNS: SafeSearch off + resilient resolvers ---
@Suppress("unused")
val vivaldiSecureDnsPatch = bytecodePatch(
    name = "SafeSearch Always Off + Resilient Secure DNS",
    description = "Single DNS owner: sets Secure DNS secure mode with 8 DoH resolvers (Cloudflare/Google/Quad9 (malware-blocking filtered)/AdGuard unfiltered/NextDNS/ControlD/LibreDNS/dns.sb) so network DNS cannot lock SafeSearch on (forcesafesearch) and one blocked resolver does not break resolution. Write-once logic: your own provider or later Secure DNS change in settings is respected. HONEST LIMIT: if the network blocks DoH endpoints, sites may fail in secure mode - set Settings Secure DNS back to Automatic/Off or use a VPN. Disabling later does NOT revert written values.",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_VIVALDI)
    execute {
        val getter = Fingerprint(
            definingClass = LOCAL_STATE,
            accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
            returnType = PREF_SERVICE,
            parameters = emptyList(),
        ).matchAll(1..1).single().method
        val loaded = Fingerprint(
            definingClass = LOCAL_STATE,
            name = "setNativePrefsLoaded",
            returnType = "V",
            parameters = emptyList(),
        ).matchAll(1..1).single()
        if (loaded.classDef.methods.any { it.name == "zeeSecureDns" }) {
            throw PatchException("zeeSecureDns helper already present")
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
        // Audit 1.1.1: dns.adguard-dns.com is AdGuard's filtered default;
        // unfiltered.adguard-dns.com makes the unfiltered claim true.
        val templates = "https://cloudflare-dns.com/dns-query https://dns.google/dns-query" +
            " https://dns.quad9.net/dns-query https://unfiltered.adguard-dns.com/dns-query" +
            " https://dns.nextdns.io/dns-query https://freedns.controld.com/p0" +
            " https://doh.libredns.gr/dns-query https://doh.dns.sb/dns-query"
        val oldTemplates = "https://cloudflare-dns.com/dns-query https://dns.google/dns-query" +
            " https://dns.quad9.net/dns-query"
        // 1.1.0's 8-resolver list (filtered AdGuard): recognized as ours so
        // existing installs migrate, while a later user mode change sticks.
        val old8Templates = "https://cloudflare-dns.com/dns-query https://dns.google/dns-query" +
            " https://dns.quad9.net/dns-query https://dns.adguard-dns.com/dns-query" +
            " https://dns.nextdns.io/dns-query https://freedns.controld.com/p0" +
            " https://doh.libredns.gr/dns-query https://doh.dns.sb/dns-query"
        // Logic: templates==ours -> applied before, respect later mode change.
        // mode==secure && templates non-empty && != old-3 -> user provider, respect.
        // Else write templates first, then mode=secure.
        val body = StringBuilder()
        // Audit 1.1.1: getter call inside the try, so a throw there cannot
        // crash setNativePrefsLoaded on the startup path.
        body.appendLine(":try_all")
        body.appendLine("invoke-static {}, ${getter.definingClass}->${getter.name}()$PREF_SERVICE")
        body.appendLine("move-result-object v0")
        body.appendLine("if-eqz v0, :done")
        body.appendLine("const-string v1, \"dns_over_https.templates\"")
        body.appendLine("invoke-virtual {v0, v1}, $PREF_SERVICE->$getStr(Ljava/lang/String;)Ljava/lang/String;")
        body.appendLine("move-result-object v4")
        body.appendLine("const-string v1, \"$templates\"")
        body.appendLine("invoke-virtual {v1, v4}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z")
        body.appendLine("move-result v2")
        body.appendLine("if-nez v2, :done")
        body.appendLine("const-string v1, \"dns_over_https.mode\"")
        body.appendLine("invoke-virtual {v0, v1}, $PREF_SERVICE->$getStr(Ljava/lang/String;)Ljava/lang/String;")
        body.appendLine("move-result-object v3")
        // templates == 1.1.0 list: migrate only if mode is still secure;
        // a later user mode change is respected (done).
        body.appendLine("const-string v1, \"$old8Templates\"")
        body.appendLine("invoke-virtual {v1, v4}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z")
        body.appendLine("move-result v2")
        body.appendLine("if-eqz v2, :check_user")
        body.appendLine("const-string v1, \"secure\"")
        body.appendLine("invoke-virtual {v1, v3}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z")
        body.appendLine("move-result v2")
        body.appendLine("if-nez v2, :write")
        body.appendLine("goto :done")
        body.appendLine(":check_user")
        body.appendLine("const-string v1, \"secure\"")
        body.appendLine("invoke-virtual {v1, v3}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z")
        body.appendLine("move-result v2")
        body.appendLine("if-eqz v2, :write")
        body.appendLine("if-eqz v4, :write")
        body.appendLine("invoke-virtual {v4}, Ljava/lang/String;->isEmpty()Z")
        body.appendLine("move-result v2")
        body.appendLine("if-nez v2, :write")
        body.appendLine("const-string v1, \"$oldTemplates\"")
        body.appendLine("invoke-virtual {v1, v4}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z")
        body.appendLine("move-result v2")
        body.appendLine("if-eqz v2, :done")
        body.appendLine(":write")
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

        val helper = MutableMethod(
            ImmutableMethod(
                loaded.classDef.type, "zeeSecureDns", emptyList(), "V",
                AccessFlags.PRIVATE.value or AccessFlags.STATIC.value,
                null, null,
                ImmutableMethodImplementation(5, emptyList(), emptyList(), emptyList()),
            ),
        )
        helper.addInstructions(0, body.toString())
        val impl = helper.implementation
            ?: throw PatchException("zeeSecureDns has no implementation")
        val handlerIdxs = impl.instructions.indices.filter {
            impl.instructions[it].opcode == Opcode.MOVE_EXCEPTION
        }
        if (handlerIdxs.size != 1 ||
            impl.instructions[0].opcode != Opcode.INVOKE_STATIC ||
            impl.instructions[handlerIdxs.single() - 1].opcode != Opcode.GOTO
        ) throw PatchException("zeeSecureDns try layout unexpected")
        impl.addCatch(
            "Ljava/lang/RuntimeException;",
            impl.newLabelForIndex(0),
            impl.newLabelForIndex(handlerIdxs.single() - 1),
            impl.newLabelForIndex(handlerIdxs.single()),
        )
        loaded.classDef.methods.add(helper)
        val loadedImpl = loaded.method.implementation
            ?: throw PatchException("setNativePrefsLoaded has no implementation")
        val storeIndex = loadedImpl.instructions.withIndex().firstOrNull { (_, insn) ->
            val field = (insn as? ReferenceInstruction)?.reference as? FieldReference
            insn.opcode == Opcode.SPUT_BOOLEAN && field?.definingClass == loaded.classDef.type
        }?.index ?: throw PatchException("setNativePrefsLoaded loaded-flag store not found")
        loaded.method.addInstructions(
            storeIndex + 1,
            "invoke-static {}, ${loaded.classDef.type}->zeeSecureDns()V",
        )
        println("[Zee Tier1] Secure DNS single-owner helper injected")
    }
}

// --- Command-line feature merge (ECH experimental + Parallel) ---
private fun isLibraryLoader(method: Method): Boolean {
    if (AccessFlags.STATIC.isSet(method.accessFlags) || method.returnType != "V" ||
        method.parameterTypes.map(CharSequence::toString) !=
        listOf("Landroid/content/pm/ApplicationInfo;")
    ) return false
    val references = method.implementation?.instructions?.mapNotNull {
        (it as? ReferenceInstruction)?.reference
    } ?: return false
    return references.any {
        it is FieldReference && it.definingClass == "Landroid/content/pm/ApplicationInfo;" &&
            it.name == "packageName"
    } && references.any {
        it is MethodReference &&
            it.definingClass == "Lorg/chromium/base/library_loader/ProcessInitException;" &&
            it.name == "<init>"
    } && references.any {
        it is MethodReference && it.definingClass == "Ljava/lang/System;" &&
            it.name == "loadLibrary" && it.returnType == "V" &&
            it.parameterTypes.map(CharSequence::toString) == listOf("Ljava/lang/String;")
    }
}

private fun isLibraryInitialize(method: Method, loaderClass: String): Boolean {
    if (method.definingClass != loaderClass ||
        AccessFlags.STATIC.isSet(method.accessFlags) || method.returnType != "V" ||
        method.parameterTypes.isNotEmpty()
    ) return false
    val references = method.implementation?.instructions?.mapNotNull {
        (it as? ReferenceInstruction)?.reference
    } ?: return false
    return references.any {
        it is StringReference && it.string == "Successfully loaded native library"
    } && references.any {
        it is MethodReference && it.definingClass == COMMAND_LINE &&
            it.returnType == "Z" && it.parameterTypes.isEmpty()
    } && references.any {
        it is MethodReference && it.definingClass == COMMAND_LINE &&
            it.returnType == "V" &&
            it.parameterTypes.map(CharSequence::toString) == listOf("[Ljava/lang/String;")
    }
}

private fun app.morphe.patcher.patch.BytecodePatchContext.injectFeatureMerge(runtimeMethod: String) {
    val loaders = mutableListOf<Method>()
    classDefForEach { classDef -> classDef.methods.filterTo(loaders, ::isLibraryLoader) }
    if (loaders.size != 1) throw PatchException("Library loader not unique: ${loaders.size}")
    val loaderFound = loaders.single()
    val loader: MutableMethod = Fingerprint(
        definingClass = loaderFound.definingClass,
        name = loaderFound.name,
        returnType = "V",
        parameters = listOf("Landroid/content/pm/ApplicationInfo;"),
    ).match(loaderFound).method
    val initializes = mutableListOf<Method>()
    classDefForEach { classDef ->
        classDef.methods.filterTo(initializes) { isLibraryInitialize(it, loader.definingClass) }
    }
    if (initializes.size != 1) throw PatchException("Library initialize not unique: ${initializes.size}")
    val initializeFound = initializes.single()
    val initialize: MutableMethod = Fingerprint(
        definingClass = initializeFound.definingClass,
        name = initializeFound.name,
        returnType = "V",
        parameters = emptyList(),
    ).match(initializeFound).method
    val instructions = initialize.implementation?.instructions?.toList()
        ?: throw PatchException("LibraryLoader.initialize has no implementation")
    val initCallIndex = instructions.indices.indexOfFirst { idx ->
        val ref = (instructions[idx] as? ReferenceInstruction)?.reference as? MethodReference
        instructions[idx].opcode == Opcode.INVOKE_STATIC &&
            ref?.definingClass == COMMAND_LINE && ref.returnType == "V" &&
            ref.parameterTypes.map(CharSequence::toString) == listOf("[Ljava/lang/String;")
    }
    if (initCallIndex < 0) throw PatchException("CommandLine.init call not found")
    val insertIndex = (initCallIndex + 1 until instructions.size).firstOrNull { idx ->
        val ref = (instructions[idx] as? ReferenceInstruction)?.reference as? FieldReference
        instructions[idx].opcode == Opcode.SGET_OBJECT && ref?.type == COMMAND_LINE
    } ?: throw PatchException("CommandLine singleton sget after init not found")
    // No-arg call: touches no registers (v0 holds CommandLine singleton,
    // monitor-enter follows) -- Brave audit lesson.
    initialize.addInstructions(
        insertIndex + 1,
        "invoke-static {}, $RUNTIME_FEATURES->$runtimeMethod()V",
    )
    // Loader entry: CommandLine may not be initialized yet; runtime defers
    // (returns) and initialize hook above is the convergence point. Second
    // call covers already-initialized path. v0 is a local in both.
    loader.addInstructions(
        0,
        "invoke-static {}, $RUNTIME_FEATURES->$runtimeMethod()V",
    )
    println("[Zee Tier1] feature merge injected: $runtimeMethod")
}

@Suppress("unused")
val vivaldiSiteAccessEchPatch = bytecodePatch(
    name = "Site Access ECH (experimental)",
    description = "EXPERIMENTAL, default OFF: enable EncryptedClientHello + UseDnsHttpsSvcb via merged enable-features so SNI is encrypted where sites publish ECH (mostly Cloudflare). Feature strings are weak-evidence in libchrome (same as Brave); efficacy unverified - clone-test and check chrome://version command line. Quic/Alpn variants excluded (absent). Pair with Secure DNS patch.",
    default = false,
) {
    compatibleWith(Constants.COMPATIBILITY_VIVALDI)
    extendWith("extensions/extension.mpe")
    execute { injectFeatureMerge("applyEch") }
}

@Suppress("unused")
val vivaldiParallelDownloadingPatch = bytecodePatch(
    name = "Vivaldi: Parallel Downloading 6 Connections",
    description = "Native parallel downloading raised to 6 requests / 256 KB min slice (enable-features ParallelDownloading merged, never overwritten). Helps only HTTP/1.1 Range servers throttling per connection; no gain on HTTP/2/QUIC. For 16-64 threads use ADM/IDM. Clone-test first; untick and re-patch to revert.",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_VIVALDI)
    extendWith("extensions/extension.mpe")
    execute { injectFeatureMerge("applyParallel") }
}
