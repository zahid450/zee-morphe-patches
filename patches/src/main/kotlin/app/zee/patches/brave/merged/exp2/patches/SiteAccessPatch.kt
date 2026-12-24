// Experimental 2 (GPL-3.0): Site Access - ECH + resilient Secure DNS
// (1.0.67).
//
// Zahid: adult sites sometimes open, sometimes not; retry sometimes
// works, some never open. Diagnosis: Pakistan filtering is mostly at
// the TLS handshake - the SNI site name is visible in ClientHello and
// the connection is reset after it (ERR_CONNECTION_RESET). Secure DNS
// (DoH) alone cannot fix that; it only hides the lookup, not the
// connection name. Two levers a patch actually has:
//  1. ECH (Encrypted ClientHello) encrypts the SNI name, but only for
//     sites publishing an ECH config in their DNS HTTPS record
//     (mostly Cloudflare-fronted; pornhub.com/xnxx.com publish no
//     HTTPS record at all - verified dns.google type=HTTPS - so ECH
//     cannot help there). Chromium kEncryptedClientHello is
//     FEATURE_DISABLED_BY_DEFAULT and normally Finch-enabled, which
//     Brave does not fully receive, so we enable it explicitly:
//     EncryptedClientHello + EncryptedClientHelloQuic +
//     UseDnsHttpsSvcb (verified in 1.102.72 libchrome) +
//     UseDnsHttpsSvcbAlpn via merged --enable-features, same route as
//     ParallelDownloadPatch (Blue FontismBootstrap method, GPL-3.0).
//  2. Resilient DoH: Cloudflare/Google/Quad9 DoH endpoints are
//     themselves intermittently blocked/throttled on Pakistani mobile
//     networks (reported since Oct 2025), and secure mode has no
//     insecure fallback, so one blocked resolver = flaky resolution =
//     retry-sometimes-works. The SafeSearch patch's 3 templates are
//     upgraded to 8 unfiltered resolvers (adds AdGuard default - NOT
//     Family - NextDNS, ControlD p0 unfiltered, LibreDNS, dns.sb) so
//     Chromium can fall over to a reachable one. Only upgrades when
//     mode is already "secure" and templates are exactly the old
//     3-resolver string or empty; a custom provider or Secure DNS
//     turned off by the user is respected, never re-forced.
// HONEST LIMIT: sites with no ECH whose SNI is reset by the ISP will
// still not open reliably - no browser patch can hide a plaintext SNI
// the server does not support encrypting. For those, only a tunnel
// (VPN/WARP/Psiphon/Tor) works. This patch makes everything else as
// reliable as a patch can: ECH where supported + DoH that survives
// single-resolver blocking.
package exp2.patches

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodImplementation
import zahid.kveld.patches.shared.Constants

private const val SA_COMMAND_LINE = "Lorg/chromium/base/CommandLine;"
private const val SA_RUNTIME = "Lexp2/runtime/SiteAccess;"
private const val SA_PREF_SERVICE = "Lorg/chromium/components/prefs/PrefService;"

// Blue LibraryLoaderFingerprint.isChromiumLibraryLoader (GPL-3.0).
private fun saIsChromiumLibraryLoader(method: Method): Boolean {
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

private fun saIsLibraryInitialize(method: Method, loaderClass: String): Boolean {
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
        it is MethodReference && it.definingClass == SA_COMMAND_LINE &&
            it.returnType == "Z" && it.parameterTypes.isEmpty()
    } && references.any {
        it is MethodReference && it.definingClass == SA_COMMAND_LINE &&
            it.returnType == "V" &&
            it.parameterTypes.map(CharSequence::toString) == listOf("[Ljava/lang/String;")
    }
}

@Suppress("unused")
val siteAccessPatch = bytecodePatch(
    name = "Site Access (ECH + Resilient Secure DNS)",
    description = "Makes blocked/flaky sites open as reliably as a patch can. (1) Enables Encrypted Client Hello (ECH) + HTTPS DNS records (EncryptedClientHello, EncryptedClientHelloQuic, UseDnsHttpsSvcb, UseDnsHttpsSvcbAlpn via merged enable-features) so the site name in the TLS handshake is encrypted where the site supports ECH (mostly Cloudflare-fronted sites) - this is what ISP SNI filtering resets on. (2) Upgrades Secure DNS from 3 DoH resolvers (Cloudflare/Google/Quad9, themselves intermittently blocked on Pakistani mobile networks) to 8 unfiltered resolvers (adds AdGuard default not Family, NextDNS, ControlD unfiltered, LibreDNS, dns.sb) so one blocked resolver no longer makes sites fail until retry. Only upgrades the old template string; your own provider or Secure DNS off is respected. HONEST LIMIT: sites without ECH (e.g. Pornhub/XNXX publish no ECH) whose name the ISP resets will still not open reliably - no patch can hide a plaintext name the server cannot encrypt; those need a VPN/WARP/Psiphon/Tor tunnel. Verify in logcat: Exp2SiteAccess. Clone-test first; untick and re-patch to revert (written DNS templates stay until changed in Settings > Privacy > Secure DNS).",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_BRAVE)
    extendWith("extensions/e171.mpe")

    execute {
        // --- ECH feature hooks (same window as ParallelDownload) ---
        val loaders = mutableListOf<Method>()
        classDefForEach { classDef ->
            classDef.methods.filterTo(loaders, ::saIsChromiumLibraryLoader)
        }
        if (loaders.size != 1) {
            throw PatchException(
                "Chromium library loader must be unique: ${loaders.size} candidates"
            )
        }
        val loaderFound = loaders.single()
        val loader: MutableMethod = Fingerprint(
            definingClass = loaderFound.definingClass,
            name = loaderFound.name,
            returnType = "V",
            parameters = listOf("Landroid/content/pm/ApplicationInfo;"),
        ).match(loaderFound).method

        val initializes = mutableListOf<Method>()
        classDefForEach { classDef ->
            classDef.methods.filterTo(initializes) {
                saIsLibraryInitialize(it, loader.definingClass)
            }
        }
        if (initializes.size != 1) {
            throw PatchException(
                "LibraryLoader.initialize must be unique: ${initializes.size} candidates"
            )
        }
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
            val ref = (instructions[idx] as? ReferenceInstruction)?.reference
                as? MethodReference
            instructions[idx].opcode == Opcode.INVOKE_STATIC &&
                ref?.definingClass == SA_COMMAND_LINE && ref.returnType == "V" &&
                ref.parameterTypes.map(CharSequence::toString) ==
                listOf("[Ljava/lang/String;")
        }
        if (initCallIndex < 0) throw PatchException("CommandLine.init call not found")
        val insertIndex = (initCallIndex + 1 until instructions.size).firstOrNull { idx ->
            val ref = (instructions[idx] as? ReferenceInstruction)?.reference
                as? FieldReference
            instructions[idx].opcode == Opcode.SGET_OBJECT &&
                ref?.type == SA_COMMAND_LINE
        } ?: throw PatchException("CommandLine singleton sget after init not found")
        // 1.0.71 audit: insert AFTER the sget, not before it. The
        // already-initialized branch jumps straight to that sget, so
        // inserting before it (1.0.70 output dex verified) skipped
        // this hook on exactly that path. After the sget both paths
        // converge, still before monitor-enter/native handoff; the
        // no-arg call touches no registers (v0 singleton preserved).
        initialize.addInstructions(
            insertIndex + 1,
            "invoke-static {}, $SA_RUNTIME->apply()V",
        )
        loader.addInstructions(
            0,
            "invoke-static {}, $SA_RUNTIME->apply()V",
        )
        println(
            "[Experimental 2] Site Access ECH hooks: loader=" +
                "${loader.definingClass}->${loader.name}, initialize=" +
                "${initialize.definingClass}->${initialize.name} at ${insertIndex + 1}"
        )

        // --- Resilient DoH templates upgrade ---
        // Same LocalStatePrefs route as SafeSearch patch (Blue
        // DisableTelemetry pattern, GPL-3.0 credit there).
        val localState = "Lorg/chromium/chrome/browser/prefs/LocalStatePrefs;"
        val getter = Fingerprint(
            definingClass = localState,
            accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
            returnType = SA_PREF_SERVICE,
            parameters = emptyList(),
        ).matchAll(1..1).single().method
        val loaded = Fingerprint(
            definingClass = localState,
            name = "setNativePrefsLoaded",
            returnType = "V",
            parameters = emptyList(),
        ).matchAll(1..1).single()
        if (loaded.classDef.methods.any { it.name == "exp2SiteAccessDns" }) {
            throw PatchException("exp2SiteAccessDns helper already present")
        }
        val prefClass = classDefByOrNull(SA_PREF_SERVICE)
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

        val oldTemplates =
            "https://cloudflare-dns.com/dns-query https://dns.google/dns-query https://dns.quad9.net/dns-query"
        val newTemplates = oldTemplates +
            " https://dns.adguard-dns.com/dns-query" +
            " https://dns.nextdns.io/dns-query" +
            " https://freedns.controld.com/p0" +
            " https://doh.libredns.gr/dns-query" +
            " https://doh.dns.sb/dns-query"

        // Only when mode=="secure" and templates are the old string or
        // empty. Custom provider / mode changed by user: untouched.
        val body = StringBuilder()
        body.appendLine("invoke-static {}, ${getter.definingClass}->${getter.name}()$SA_PREF_SERVICE")
        body.appendLine("move-result-object v0")
        body.appendLine("if-eqz v0, :done")
        body.appendLine(":try_all")
        body.appendLine("const-string v1, \"dns_over_https.mode\"")
        body.appendLine("invoke-virtual {v0, v1}, $SA_PREF_SERVICE->$getStr(Ljava/lang/String;)Ljava/lang/String;")
        body.appendLine("move-result-object v3")
        body.appendLine("const-string v1, \"secure\"")
        body.appendLine("invoke-virtual {v1, v3}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z")
        body.appendLine("move-result v2")
        body.appendLine("if-eqz v2, :done")
        body.appendLine("const-string v1, \"dns_over_https.templates\"")
        body.appendLine("invoke-virtual {v0, v1}, $SA_PREF_SERVICE->$getStr(Ljava/lang/String;)Ljava/lang/String;")
        body.appendLine("move-result-object v4")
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
        body.appendLine("const-string v2, \"$newTemplates\"")
        body.appendLine("invoke-virtual {v0, v1, v2}, $SA_PREF_SERVICE->$setStr(Ljava/lang/String;Ljava/lang/String;)V")
        body.appendLine(":try_end")
        body.appendLine("goto :done")
        body.appendLine(":catch_all")
        body.appendLine("move-exception v1")
        body.appendLine(":done")
        body.appendLine("return-void")
        // 1.0.71: no .catch directive (Morphe assembler drops it,
        // tries=0 in output); real try block added via addCatch below.

        val helper = MutableMethod(
            ImmutableMethod(
                loaded.classDef.type,
                "exp2SiteAccessDns",
                emptyList(),
                "V",
                AccessFlags.PRIVATE.value or AccessFlags.STATIC.value,
                null,
                null,
                ImmutableMethodImplementation(5, emptyList(), emptyList(), emptyList()),
            ),
        )
        helper.addInstructions(0, body.toString())
        // 1.0.71 real try block (see .catch note above): try starts
        // after the 3-insn prologue, ends at the goto before the
        // move-exception handler. Pattern asserted.
        val helperImpl = helper.implementation
            ?: throw PatchException("exp2SiteAccessDns has no implementation")
        val helperInsns = helperImpl.instructions
        val handlerIdxs = helperInsns.indices.filter {
            helperInsns[it].opcode == Opcode.MOVE_EXCEPTION
        }
        if (handlerIdxs.size != 1 ||
            helperInsns[3].opcode != Opcode.CONST_STRING ||
            helperInsns[handlerIdxs.single() - 1].opcode != Opcode.GOTO
        ) {
            throw PatchException("exp2SiteAccessDns try layout unexpected")
        }
        helperImpl.addCatch(
            "Ljava/lang/RuntimeException;",
            helperImpl.newLabelForIndex(3),
            helperImpl.newLabelForIndex(handlerIdxs.single() - 1),
            helperImpl.newLabelForIndex(handlerIdxs.single()),
        )
        loaded.classDef.methods.add(helper)
        val impl = loaded.method.implementation
            ?: throw PatchException("setNativePrefsLoaded has no implementation")
        val storeIndex = impl.instructions.withIndex().firstOrNull { (_, insn) ->
            val field = (insn as? ReferenceInstruction)?.reference as?
                com.android.tools.smali.dexlib2.iface.reference.FieldReference
            insn.opcode == Opcode.SPUT_BOOLEAN &&
                field?.definingClass == loaded.classDef.type
        }?.index
        // 1.0.71 audit: run AFTER SafeSearch's helper. Both patches
        // inserted at index 0 of the stub setNativePrefsLoaded and
        // SafeSearch executes first, so this call landed BEFORE
        // exp2SafeSearchOff (verified in 1.0.70 output dex): on a
        // fresh profile mode was not yet "secure", the 8-resolver
        // upgrade silently waited until the next launch. Inserting
        // after the SafeSearch call (when present) fixes the order
        // in either patch execution order: if SiteAccess runs first,
        // SafeSearch's index-0 insert still lands before this call.
        val safeSearchCallIndex = impl.instructions.withIndex()
            .firstOrNull { (_, insn) ->
                val ref = (insn as? ReferenceInstruction)?.reference
                    as? MethodReference
                insn.opcode == Opcode.INVOKE_STATIC &&
                    ref?.definingClass == loaded.classDef.type &&
                    ref.name == "exp2SafeSearchOff"
            }?.index
        val insertDnsIndex = when {
            safeSearchCallIndex != null -> safeSearchCallIndex + 1
            storeIndex != null -> storeIndex + 1
            else -> 0
        }
        loaded.method.addInstructions(
            insertDnsIndex,
            "invoke-static {}, ${loaded.classDef.type}->exp2SiteAccessDns()V",
        )
        println("[Experimental 2] Site Access DNS helper injected at $insertDnsIndex")
    }
}
