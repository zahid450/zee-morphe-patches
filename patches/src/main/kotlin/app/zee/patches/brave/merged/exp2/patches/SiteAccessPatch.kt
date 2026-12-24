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
import zahid.kveld.patches.shared.Constants

private const val SA_COMMAND_LINE = "Lorg/chromium/base/CommandLine;"
private const val SA_RUNTIME = "Lexp2/runtime/SiteAccess;"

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
    name = "Site Access (ECH)",
    description = "Enables Encrypted Client Hello (ECH) + HTTPS DNS records (EncryptedClientHello, EncryptedClientHelloQuic, UseDnsHttpsSvcb, UseDnsHttpsSvcbAlpn via merged enable-features) so the site name in the TLS handshake is encrypted where the site supports ECH (mostly Cloudflare-fronted sites) - this is what ISP SNI filtering resets on. Secure DNS is owned solely by SafeSearch Always Off (Secure DNS) with 8 resilient resolvers; this patch no longer writes DNS prefs (single-owner, Zahid 25 Dec). HONEST LIMIT: sites without ECH whose name the ISP resets will still not open reliably - those need a VPN/WARP/Psiphon/Tor tunnel. Clone-test first.",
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

        // Secure DNS single-owner: SafeSearch patch only (25 Dec).
    }
}
