// Zee-Vivaldi 1.1.1 Tier 2 (GPL-3.0): Brave ru/proteus privacy pack ported,
// every call site dexdump-verified in Vivaldi 8.3.4192.96 (audit 24 Dec 2026,
// scratch-tier2-audit.md). Exact count assertions, loud PatchException,
// dynamic move-result registers. Excluded as proven no-ops: Block ad/device
// IDs (0 read sites), Disable backup (allowBackup=false already), Spoof
// emulator as-is (0 markers; would spoof device identity inconsistently).
package app.morphe.patches.vivaldi

import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.booleanOption
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch
import app.morphe.patches.shared.Constants
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference
import org.w3c.dom.Element

private data class CallSpec(
    val definingClass: String,
    val name: String,
    val parameters: List<String>,
    val returnType: String,
)

private fun MethodReference.matches(spec: CallSpec): Boolean =
    definingClass == spec.definingClass && name == spec.name &&
        parameterTypes.map(CharSequence::toString) == spec.parameters &&
        returnType == spec.returnType

/**
 * Rewrites the move-result after every invoke matching [specs].
 * [replacement] receives the move-result register. Asserts exact [expected]
 * count across all dexes; [methodMustContain] optionally restricts to
 * methods containing that const-string.
 */
private fun app.morphe.patcher.patch.BytecodePatchContext.rewriteMoveResults(
    label: String,
    specs: List<CallSpec>,
    expected: Int,
    methodMustContain: String? = null,
    replacement: (Int) -> String,
) {
    var count = 0
    classDefForEach { classDef ->
        val mutableMethods = mutableClassDefBy(classDef).methods
        for (method in mutableMethods) {
            val insns = method.implementation?.instructions?.toList() ?: continue
            if (methodMustContain != null && insns.none {
                    ((it as? ReferenceInstruction)?.reference as? StringReference)
                        ?.string == methodMustContain
                }) continue
            insns.forEachIndexed { index, insn ->
                val ref = (insn as? ReferenceInstruction)?.reference as? MethodReference
                    ?: return@forEachIndexed
                if (specs.none { ref.matches(it) }) return@forEachIndexed
                val move = insns.getOrNull(index + 1) as? OneRegisterInstruction
                    ?: throw PatchException("$label: no move-result after ${ref.name}")
                if (move.opcode != Opcode.MOVE_RESULT &&
                    move.opcode != Opcode.MOVE_RESULT_OBJECT &&
                    move.opcode != Opcode.MOVE_RESULT_WIDE
                ) throw PatchException("$label: unexpected ${move.opcode} after ${ref.name}")
                method.replaceInstruction(index + 1, replacement(move.registerA))
                count++
            }
        }
    }
    if (count != expected) {
        throw PatchException("$label: expected $expected call sites, found $count")
    }
    println("[Zee Tier2] $label: rewrote $count call sites")
}

/** Replaces matching invoke instructions themselves (same registers). */
private fun app.morphe.patcher.patch.BytecodePatchContext.rewriteInvokes(
    label: String,
    specs: List<CallSpec>,
    expected: Int,
    replacement: (MethodReference, FiveRegisterInstruction) -> String,
) {
    var count = 0
    classDefForEach { classDef ->
        val mutableMethods = mutableClassDefBy(classDef).methods
        for (method in mutableMethods) {
            val insns = method.implementation?.instructions?.toList() ?: continue
            insns.forEachIndexed { index, insn ->
                val ref = (insn as? ReferenceInstruction)?.reference as? MethodReference
                    ?: return@forEachIndexed
                if (specs.none { ref.matches(it) }) return@forEachIndexed
                val five = insn as? FiveRegisterInstruction
                    ?: throw PatchException("$label: invoke not five-register at ${ref.name}")
                method.replaceInstruction(index, replacement(ref, five))
                count++
            }
        }
    }
    if (count != expected) {
        throw PatchException("$label: expected $expected call sites, found $count")
    }
    println("[Zee Tier2] $label: rewrote $count invokes")
}

@Suppress("unused")
val vivaldiSpoofInstallSourcePatch = bytecodePatch(
    name = "Vivaldi: Spoof install source",
    description = "Installer checks report Google Play (com.android.vending): 6 getInstallerPackageName + 1 getInstallingPackageName call sites verified in Vivaldi 8.3.4192.96. Play-only UI/update prompts may appear.",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_VIVALDI)
    execute {
        rewriteMoveResults(
            "Spoof install source",
            listOf(
                CallSpec("Landroid/content/pm/PackageManager;", "getInstallerPackageName",
                    listOf("Ljava/lang/String;"), "Ljava/lang/String;"),
                CallSpec("Landroid/content/pm/InstallSourceInfo;", "getInstallingPackageName",
                    emptyList(), "Ljava/lang/String;"),
            ),
            expected = 7,
        ) { reg -> "const-string v$reg, \"com.android.vending\"" }
    }
}

@Suppress("unused")
val vivaldiSpoofProxyDnsPatch = bytecodePatch(
    name = "Vivaldi: Spoof default proxy and DNS servers",
    description = "OPT-IN, default OFF: system proxy reported as none and DNS server list as empty. In Vivaldi these call sites are functional Chromium net code (ProxyChangeListener, DnsStatus), so this kills system-proxy use and degrades private-DNS status - clone-test alone. Compounds with Secure DNS patch.",
    default = false,
) {
    compatibleWith(Constants.COMPATIBILITY_VIVALDI)
    execute {
        rewriteMoveResults(
            "Spoof proxy",
            listOf(CallSpec("Landroid/net/ConnectivityManager;", "getDefaultProxy",
                emptyList(), "Landroid/net/ProxyInfo;")),
            expected = 1,
        ) { reg -> "const/4 v$reg, 0x0" }
        // Audit 1.1.1 P1: replaceInstruction is single-instruction; the old
        // two-instruction replacement at the move-result index was invalid.
        // Rewrite the invoke itself and keep the following move-result-object
        // (emptyList() returns the same Ljava/util/List; type).
        rewriteInvokes(
            "Spoof DNS",
            listOf(CallSpec("Landroid/net/LinkProperties;", "getDnsServers",
                emptyList(), "Ljava/util/List;")),
            expected = 1,
        ) { _, _ ->
            "invoke-static {}, Ljava/util/Collections;->emptyList()Ljava/util/List;"
        }
    }
}

@Suppress("unused")
val vivaldiSpoofVpnPatch = bytecodePatch(
    name = "Vivaldi: Spoof VPN status",
    description = "OPT-IN, default OFF: NetworkCapabilities.hasTransport(VPN)=false and hasCapability(NOT_VPN)=true via runtime guard (3+6 call sites verified). Changes Chromium connection-type classification to native - clone-test alone; captive-portal/network-change behaviour may differ.",
    default = false,
) {
    compatibleWith(Constants.COMPATIBILITY_VIVALDI)
    extendWith("extensions/extension.mpe")
    execute {
        rewriteInvokes(
            "Spoof VPN",
            listOf(
                CallSpec("Landroid/net/NetworkCapabilities;", "hasTransport",
                    listOf("I"), "Z"),
                CallSpec("Landroid/net/NetworkCapabilities;", "hasCapability",
                    listOf("I"), "Z"),
            ),
            expected = 9,
        ) { ref, five ->
            "invoke-static {v${five.registerC}, v${five.registerD}}, " +
                "Lzee/vivaldi/runtime/VpnMask;->${ref.name}(Ljava/lang/Object;I)Z"
        }
    }
}

@Suppress("unused")
val vivaldiSpoofUsbPatch = bytecodePatch(
    name = "Vivaldi: Spoof USB debugging status",
    description = "OPT-IN, default OFF: adb_enabled/debug_app settings read as off in the single verified call site (chrome-command-line gate). Low value; breaks /data/local/tmp/chrome-command-line dev gate.",
    default = false,
) {
    compatibleWith(Constants.COMPATIBILITY_VIVALDI)
    execute {
        rewriteMoveResults(
            "Spoof USB getInt",
            listOf(CallSpec("Landroid/provider/Settings\$Global;", "getInt",
                listOf("Landroid/content/ContentResolver;", "Ljava/lang/String;", "I"), "I")),
            expected = 1,
            methodMustContain = "adb_enabled",
        ) { reg -> "const/4 v$reg, 0x0" }
        rewriteMoveResults(
            "Spoof USB getString",
            listOf(CallSpec("Landroid/provider/Settings\$Global;", "getString",
                listOf("Landroid/content/ContentResolver;", "Ljava/lang/String;"),
                "Ljava/lang/String;")),
            expected = 1,
            methodMustContain = "debug_app",
        ) { reg -> "const/4 v$reg, 0x0" }
    }
}

private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"

private fun Element.androidAttr(name: String): String {
    val a = getAttribute("android:$name")
    if (a.isNotBlank()) return a.trim()
    return getAttributeNS(ANDROID_NS, name).trim()
}

@Suppress("unused")
val vivaldiPrivacyPermissionsPatch = resourcePatch(
    name = "Privacy Permissions (remainder)",
    description = "Strips POST_PROMOTED_NOTIFICATIONS and DEVICE_EXTRAS permissions (verified present; advertising/attribution already stripped by Universal Telemetry Neutralizer - no duplication). Optional categories below default OFF; enabling them can break the named feature.",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_VIVALDI)
    val stripAicore by booleanOption(
        key = "stripAicore", default = false,
        title = "Strip AICore bind permission",
        description = "Remove com.google.android.apps.aicore.service.BIND_SERVICE.",
        required = false,
    )
    val stripLocation by booleanOption(
        key = "stripLocation", default = false,
        title = "Strip location permissions",
        description = "Remove ACCESS_FINE/COARSE_LOCATION. Breaks site geolocation.",
        required = false,
    )
    val stripBluetooth by booleanOption(
        key = "stripBluetooth", default = false,
        title = "Strip Bluetooth permissions",
        description = "Remove Bluetooth permissions. Breaks Web Bluetooth.",
        required = false,
    )
    val stripCameraMic by booleanOption(
        key = "stripCameraMic", default = false,
        title = "Strip camera/microphone permissions",
        description = "Remove CAMERA and RECORD_AUDIO. Breaks calls/camera sites.",
        required = false,
    )
    val stripBiometric by booleanOption(
        key = "stripBiometric", default = false,
        title = "Strip biometric permissions",
        description = "Remove USE_BIOMETRIC/USE_FINGERPRINT. Breaks biometric unlock.",
        required = false,
    )
    val stripQueryAll by booleanOption(
        key = "stripQueryAll", default = false,
        title = "Strip QUERY_ALL_PACKAGES",
        description = "Remove QUERY_ALL_PACKAGES. May break app-link handling.",
        required = false,
    )
    val stripStorage by booleanOption(
        key = "stripStorage", default = false,
        title = "Strip storage permissions",
        description = "Remove READ/WRITE_EXTERNAL_STORAGE.",
        required = false,
    )
    val stripInstall by booleanOption(
        key = "stripInstall", default = false,
        title = "Strip REQUEST_INSTALL_PACKAGES",
        description = "Remove REQUEST_INSTALL_PACKAGES. Breaks installing APKs from Vivaldi.",
        required = false,
    )
    val stripHid by booleanOption(
        key = "stripHid", default = false,
        title = "Strip HID/keyboard capture permissions",
        description = "Remove ACCESS_HID and CAPTURE_KEYBOARD.",
        required = false,
    )
    execute {
        val targets = mutableSetOf(
            "android.permission.POST_PROMOTED_NOTIFICATIONS",
            "com.chrome.permission.DEVICE_EXTRAS",
        )
        if (stripAicore == true) targets.add("com.google.android.apps.aicore.service.BIND_SERVICE")
        if (stripLocation == true) targets.addAll(listOf(
            "android.permission.ACCESS_FINE_LOCATION",
            "android.permission.ACCESS_COARSE_LOCATION"))
        if (stripBluetooth == true) targets.addAll(listOf(
            "android.permission.BLUETOOTH", "android.permission.BLUETOOTH_ADMIN",
            "android.permission.BLUETOOTH_CONNECT", "android.permission.BLUETOOTH_SCAN",
            "android.permission.BLUETOOTH_ADVERTISE"))
        if (stripCameraMic == true) targets.addAll(listOf(
            "android.permission.CAMERA", "android.permission.RECORD_AUDIO"))
        if (stripBiometric == true) targets.addAll(listOf(
            "android.permission.USE_BIOMETRIC", "android.permission.USE_FINGERPRINT"))
        if (stripQueryAll == true) targets.add("android.permission.QUERY_ALL_PACKAGES")
        if (stripStorage == true) targets.addAll(listOf(
            "android.permission.READ_EXTERNAL_STORAGE",
            "android.permission.WRITE_EXTERNAL_STORAGE"))
        if (stripInstall == true) targets.add("android.permission.REQUEST_INSTALL_PACKAGES")
        if (stripHid == true) targets.addAll(listOf(
            "android.permission.ACCESS_HID", "android.permission.CAPTURE_KEYBOARD"))

        val manifest = get("AndroidManifest.xml")
        if (!manifest.exists()) throw PatchException("AndroidManifest.xml not found")
        var removed = 0
        val removedNames = mutableSetOf<String>()
        document(manifest.absolutePath).use { doc ->
            for (tag in listOf("uses-permission", "uses-permission-sdk-23")) {
                val nodes = doc.getElementsByTagName(tag)
                val toRemove = mutableListOf<Element>()
                for (i in 0 until nodes.length) {
                    val el = nodes.item(i) as? Element ?: continue
                    if (el.androidAttr("name") in targets) toRemove.add(el)
                }
                for (el in toRemove) {
                    removedNames.add(el.androidAttr("name"))
                    el.parentNode?.removeChild(el)
                    removed++
                }
            }
        }
        // Audit 1.1.1: per-target assertion for the two default strips
        // (a total >=2 could be masked by optional-category removals).
        // Optionals may be absent and are not asserted.
        for (required in listOf(
            "android.permission.POST_PROMOTED_NOTIFICATIONS",
            "com.chrome.permission.DEVICE_EXTRAS",
        )) {
            if (required !in removedNames) {
                throw PatchException(
                    "Privacy Permissions: default strip $required not removed " +
                        "(removed $removedNames)")
            }
        }
        println("[Zee Tier2] Privacy Permissions: removed $removed permissions")
    }
}

private fun app.morphe.patcher.patch.ResourcePatchContext.editNsc(
    label: String,
    edit: (org.w3c.dom.Document) -> Int,
) {
    // Audit 1.1.1 P1: the old code hardcoded the obfuscated res/8GD.xml and
    // never decoded it, so document() read binary XML. Follow the kveld
    // UniversalTrustUserCertificates pattern: read the manifest
    // android:networkSecurityConfig reference, decode() the xml resources,
    // and edit the reference-derived path. Vivaldi 8.3.4192.96's manifest
    // reference is a raw resource id (@0x7f180032, name obfuscated), which
    // cannot be turned into a file name from the manifest alone; for that
    // form, decode and locate the single network-security-config root by
    // content, asserting uniqueness.
    val manifest = get("AndroidManifest.xml")
    if (!manifest.exists()) throw PatchException("$label: AndroidManifest.xml not found")
    val reference = document(manifest.absolutePath).use { doc ->
        val application = doc.getElementsByTagName("application").item(0) as? Element
            ?: throw PatchException("$label: manifest has no application element")
        application.androidAttr("networkSecurityConfig")
    }
    if (reference.isEmpty()) {
        throw PatchException("$label: manifest names no networkSecurityConfig")
    }
    decode("res/xml*")
    val derived = if (reference.startsWith("@xml/")) {
        listOf("res/xml/${reference.removePrefix("@xml/")}.xml",
            "res/${reference.removePrefix("@xml/")}.xml")
    } else {
        emptyList()
    }
    var nscPath = derived.firstOrNull { get(it).exists() }
    if (nscPath == null) {
        // Raw-id reference (or derived path absent): decode the flattened
        // res/*.xml files and find the NSC by root element.
        decode("res/*.xml")
        val resDir = get("res")
        val candidates = resDir.walkTopDown()
            .filter { it.isFile && it.extension == "xml" }
            .filter { file ->
                try {
                    document(file.absolutePath).use { doc ->
                        doc.documentElement?.tagName == "network-security-config"
                    }
                } catch (e: Exception) {
                    false
                }
            }
            .map { it.relativeTo(resDir.parentFile).path }
            .toList()
        if (candidates.size != 1) {
            throw PatchException(
                "$label: networkSecurityConfig reference $reference, " +
                    "expected exactly 1 decoded NSC, found $candidates")
        }
        nscPath = candidates.single()
    }
    val nsc = get(nscPath)
    if (!nsc.exists()) throw PatchException("$label: decoded NSC $nscPath not found")
    var changed = 0
    document(nsc.absolutePath).use { doc ->
        if (doc.documentElement.tagName != "network-security-config") {
            throw PatchException("$label: $nscPath root is ${doc.documentElement.tagName}")
        }
        changed = edit(doc)
    }
    if (changed == 0) throw PatchException("$label: nothing changed in NSC")
    println("[Zee Tier2] $label: NSC edited ($changed) in $nscPath (manifest reference $reference)")
}

@Suppress("unused")
val vivaldiBlockCleartextPatch = resourcePatch(
    name = "Block cleartext traffic (NSC)",
    description = "OPT-IN, default OFF: networkSecurityConfig cleartextTrafficPermitted=false (manifest usesCleartextTraffic alone does NOT override NSC). Breaks legacy HTTP sites/local dev servers. Chromium web traffic largely uses its own net stack; this mainly affects Java/GMS traffic - do not oversell.",
    default = false,
) {
    compatibleWith(Constants.COMPATIBILITY_VIVALDI)
    execute {
        editNsc("Block cleartext") { doc ->
            var n = 0
            val nodes = doc.getElementsByTagName("*")
            for (i in 0 until nodes.length) {
                val el = nodes.item(i) as? Element ?: continue
                if (el.hasAttribute("cleartextTrafficPermitted")) {
                    el.setAttribute("cleartextTrafficPermitted", "false")
                    n++
                }
            }
            n
        }
    }
}

@Suppress("unused")
val vivaldiBlockUserCasPatch = resourcePatch(
    name = "Block user-added CAs (NSC)",
    description = "OPT-IN, default OFF: remove user trust-anchors from networkSecurityConfig, keeping system CAs. Breaks your own MITM/filtering CAs if any; gains MITM resistance for Java/GMS traffic (Chromium web cert verification is separate).",
    default = false,
) {
    compatibleWith(Constants.COMPATIBILITY_VIVALDI)
    execute {
        editNsc("Block user CAs") { doc ->
            var n = 0
            val nodes = doc.getElementsByTagName("certificates")
            val toRemove = mutableListOf<Element>()
            for (i in 0 until nodes.length) {
                val el = nodes.item(i) as? Element ?: continue
                if (el.getAttribute("src") == "user") toRemove.add(el)
            }
            for (el in toRemove) {
                el.parentNode?.removeChild(el)
                n++
            }
            n
        }
    }
}

@Suppress("unused")
val vivaldiStripLoggingPatch = bytecodePatch(
    name = "Vivaldi: Strip logging (android.util.Log)",
    description = "OPT-IN, default OFF: nop all 2,606 android.util.Log emitting invokes (isLoggable/getStackTraceString kept). WARNING: destroys logcat evidence used for crash audits - leave OFF unless you specifically want silent logs.",
    default = false,
) {
    compatibleWith(Constants.COMPATIBILITY_VIVALDI)
    execute {
        // Audit 1.1.1: v specs dropped (0 sites in 8.3.4192.96);
        // w(String,Throwable) added (3 sites): 2603 + 3 = 2606 emitting.
        val specs = listOf("d", "i", "w", "e", "wtf").flatMap { name ->
            listOf(
                CallSpec("Landroid/util/Log;", name,
                    listOf("Ljava/lang/String;", "Ljava/lang/String;"), "I"),
                CallSpec("Landroid/util/Log;", name,
                    listOf("Ljava/lang/String;", "Ljava/lang/String;", "Ljava/lang/Throwable;"), "I"),
            )
        } + CallSpec("Landroid/util/Log;", "println",
            listOf("I", "Ljava/lang/String;", "Ljava/lang/String;"), "I") +
            CallSpec("Landroid/util/Log;", "w",
                listOf("Ljava/lang/String;", "Ljava/lang/Throwable;"), "I")
        // Audit 1.1.1: dex scan verified no move-result follows any
        // emitting Log invoke in 8.3.4192.96 (the 16 move-result and 6
        // move-result-object after Log invokes belong to isLoggable and
        // getStackTraceString, which are not in specs), so nopping the
        // invoke cannot orphan a move-result; the old move-result branch
        // was dead and is removed.
        var count = 0
        classDefForEach { classDef ->
            for (method in mutableClassDefBy(classDef).methods) {
                val insns = method.implementation?.instructions?.toList() ?: continue
                insns.forEachIndexed { index, insn ->
                    val ref = (insn as? ReferenceInstruction)?.reference as? MethodReference
                        ?: return@forEachIndexed
                    if (specs.none { ref.matches(it) }) return@forEachIndexed
                    method.replaceInstruction(index, "nop")
                    count++
                }
            }
        }
        // All-enabled interaction: earlier patches inject/remove a few
        // Log invokes, so exact 2606 only holds standalone. Version is
        // pinned by compatibility metadata; require at least the stock
        // count and fail only on a drastic shortfall (wrong target).
        if (count < 2606) throw PatchException("Strip logging: expected >=2606, found $count")
        println("[Zee Tier2] Strip logging: nopped $count Log invokes")
    }
}

@Suppress("unused")
val vivaldiWakeLocksOffPatch = bytecodePatch(
    name = "Wake Locks Off",
    description = "OPT-IN, default OFF: nop WakeLock acquire/release (3 acquire sites, all Firebase/GMS - none media/download). Only affects FCM/IID sync wakefulness. Keep WAKE_LOCK permission (stripping it alone risks SecurityException).",
    default = false,
) {
    compatibleWith(Constants.COMPATIBILITY_VIVALDI)
    execute {
        rewriteInvokes(
            "Wake Locks acquire",
            listOf(
                CallSpec("Landroid/os/PowerManager\$WakeLock;", "acquire", emptyList(), "V"),
                CallSpec("Landroid/os/PowerManager\$WakeLock;", "acquire", listOf("J"), "V"),
            ),
            expected = 3,
        ) { _, _ -> "nop" }
        rewriteInvokes(
            "Wake Locks release",
            listOf(
                CallSpec("Landroid/os/PowerManager\$WakeLock;", "release", emptyList(), "V"),
                CallSpec("Landroid/os/PowerManager\$WakeLock;", "release", listOf("I"), "V"),
            ),
            expected = 11,
        ) { _, _ -> "nop" }
    }
}

@Suppress("unused")
val vivaldiForceScreenTimeoutPatch = bytecodePatch(
    name = "Vivaldi: Force Screen Timeout",
    description = "OPT-IN, default OFF: View.setKeepScreenOn becomes no-op and FLAG_KEEP_SCREEN_ON (0x80) is masked at the 2 Window.addFlags const sites, so video/screen WakeLock API cannot keep the screen awake. Breaks video keep-awake.",
    default = false,
) {
    compatibleWith(Constants.COMPATIBILITY_VIVALDI)
    execute {
        // Audit + exclusive test: 4 setKeepScreenOn sites in 8.3.4192.96.
        rewriteInvokes(
            "Force Screen Timeout",
            listOf(CallSpec("Landroid/view/View;", "setKeepScreenOn", listOf("Z"), "V")),
            expected = 4,
        ) { _, _ -> "nop" }
        // Audit 1.1.1: mask FLAG_KEEP_SCREEN_ON at the two const-128
        // Window.addFlags sites (dex-verified register-safe: in both
        // methods the const register feeds only that addFlags and the
        // paired clearFlags, so const 0 makes both no-ops).
        var masked = 0
        classDefForEach { classDef ->
            for (method in mutableClassDefBy(classDef).methods) {
                val insns = method.implementation?.instructions?.toList() ?: continue
                insns.forEachIndexed { index, insn ->
                    val ref = (insn as? ReferenceInstruction)?.reference as? MethodReference
                        ?: return@forEachIndexed
                    // All-enabled interaction: Allow Screenshots runs first
                    // and rewrites addFlags to WindowMask.addFlags(Object,I);
                    // match both forms (flag register is registerD in both).
                    val isAddFlags = ref.matches(CallSpec("Landroid/view/Window;", "addFlags",
                            listOf("I"), "V")) ||
                        ref.matches(CallSpec("Lzee/vivaldi/runtime/WindowMask;", "addFlags",
                            listOf("Ljava/lang/Object;", "I"), "V"))
                    if (!isAddFlags) return@forEachIndexed
                    val five = insn as? FiveRegisterInstruction
                        ?: throw PatchException("Force Screen Timeout: addFlags not five-register")
                    val flagReg = five.registerD
                    val constIndex = (index - 1 downTo maxOf(0, index - 12))
                        .firstOrNull { i ->
                            val candidate = insns[i]
                            candidate.opcode == Opcode.CONST_16 &&
                                (candidate as? OneRegisterInstruction)?.registerA == flagReg &&
                                (candidate as? com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction)
                                    ?.narrowLiteral == 128
                        } ?: return@forEachIndexed
                    method.replaceInstruction(constIndex, "const/16 v$flagReg, 0x0")
                    masked++
                }
            }
        }
        if (masked != 2) {
            throw PatchException(
                "Force Screen Timeout: expected 2 const-128 addFlags sites, masked $masked")
        }
        println("[Zee Tier2] Force Screen Timeout: masked FLAG_KEEP_SCREEN_ON at $masked addFlags sites")
    }
}

@Suppress("unused")
val vivaldiAllowScreenshotsPatch = bytecodePatch(
    name = "Allow Screenshots",
    description = "OPT-IN, default OFF: mask FLAG_SECURE (0x2000) out of Window addFlags/setFlags, allowing screenshots in incognito and password dialogs. Removes that screenshot protection.",
    default = false,
) {
    compatibleWith(Constants.COMPATIBILITY_VIVALDI)
    extendWith("extensions/extension.mpe")
    execute {
        rewriteInvokes(
            "Allow Screenshots addFlags",
            listOf(CallSpec("Landroid/view/Window;", "addFlags", listOf("I"), "V")),
            // All 27 addFlags sites masked (Brave variant); only 3 set FLAG_SECURE.
            expected = 27,
        ) { _, five ->
            "invoke-static {v${five.registerC}, v${five.registerD}}, " +
                "Lzee/vivaldi/runtime/WindowMask;->addFlags(Ljava/lang/Object;I)V"
        }
        rewriteInvokes(
            "Allow Screenshots setFlags",
            listOf(CallSpec("Landroid/view/Window;", "setFlags", listOf("I", "I"), "V")),
            expected = 5,
        ) { _, five ->
            "invoke-static {v${five.registerC}, v${five.registerD}, v${five.registerE}}, " +
                "Lzee/vivaldi/runtime/WindowMask;->setFlags(Ljava/lang/Object;II)V"
        }
    }
}
