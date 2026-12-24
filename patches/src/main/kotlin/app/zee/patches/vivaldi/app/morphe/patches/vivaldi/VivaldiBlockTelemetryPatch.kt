package app.morphe.patches.vivaldi

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.rawResourcePatch
import app.morphe.patcher.patch.resourcePatch
import app.morphe.patches.shared.Constants
import org.w3c.dom.Element


// ── Native host blocking: Brave method (1.0.7) ─────────────────────────────
// History: v1.0.0 NUL-padded host replacements crashed startup (embedded
// NULs in length-known string pieces). v1.0.1-v1.0.4 replaced the WHOLE
// URL literal same-length (https://0.0.0.0/<x-filler>, path destroyed,
// "{}" index preserved) and still crashed: Fatal signal 5
// (SIGTRAP/TRAP_BRKPT) in libchrome.so, register x6 = ASCII "0.0.",
// identical pcs every launch (Zahid's logs 24 Dec, BUILD-REPORT v1.0.5).
// Native replacement was removed from defaults in 1.0.5.
//
// 1.0.7 (Zahid's principle: learn from the WORKING Brave method) rewrites
// both experimental patches with the method from Zee-Brave
// NativeTrackingPatch (adapted from kveld9 "Block Tracking Servers",
// GPL-3.0, credit retained): replace ONLY the host substring inside the
// literal, preserve scheme AND original path/query/"{}" placeholder;
// sink = "0.0.0.0" + '/' padding to host length; enclosing-literal
// validation; no embedded NULs; hosts located in ONE Aho-Corasick pass,
// resolved longest-host-first with non-overlapping consumption.
//
// Evidence-based validation extensions vs Brave (stock .96 libchrome.so
// scan, 24 Dec): (1) "location.vivaldi.com" occurs in a suffix-merged
// literal "hpxphphttps://location.vivaldi.com/lookup", so a host preceded
// by "://" is accepted wherever the scheme sits in the literal, not only
// at literal start. (2) Sync stream host tail is ":61613/", so a
// ":port" tail is accepted and preserved. (3) Bare "vivaldi.com" occurs
// 80x, but only once at host position (https://vivaldi.com/bk/); the
// rest are suffixes of other hosts (downloads./return-404./help./
// mimir2./bifrost./stream./update./crash./location.vivaldi.com), i.e.
// different hosts, so suffix occurrences (preceded by '.'/alnum/'-') are
// counted and logged, not replaced and not a refusal. Any host-position
// occurrence with an unexpected tail, any occurrence in another context,
// or any listed host with zero host-position replacements fails loudly
// with PatchException -- no warning-skip.
//
// Scope note: "downloads.vivaldi.com" occurs 55x (54 https URLs + 1 bare
// host), mostly adblock/DDG list URLs. Host-only replacement therefore
// also stops adblock/DDG list updates, unlike the old 4-URL list. That
// is inherent to the Brave host method and is stated in the description.

private class NativeHostMatch(val start: Int, val hostIndex: Int)

/**
 * Single-pass Aho-Corasick search for every host occurrence, resolved to
 * the non-overlapping set longest-host-first consumption produces (ties
 * in list order, then offset). Adapted from Zee-Brave NativeTrackingPatch
 * findHostMatches (kveld9 GPL-3.0 lineage).
 */
private fun findNativeHostMatches(bytes: ByteArray, hosts: List<String>): List<NativeHostMatch> {
    val symbol = IntArray(256) { -1 }
    for (c in 'a'..'z') symbol[c.code] = c - 'a'
    symbol['.'.code] = 26
    symbol['-'.code] = 27
    val alphabet = 28

    val goto = ArrayList<IntArray>()
    val fail = ArrayList<Int>()
    val output = ArrayList<MutableList<Int>>()
    goto.add(IntArray(alphabet) { -1 })
    fail.add(0)
    output.add(mutableListOf())
    hosts.forEachIndexed { hostIndex, host ->
        var node = 0
        for (ch in host) {
            val s = symbol[ch.code]
            require(s >= 0) { "Host contains unsupported character: $host" }
            var next = goto[node][s]
            if (next < 0) {
                next = goto.size
                goto[node][s] = next
                goto.add(IntArray(alphabet) { -1 })
                fail.add(0)
                output.add(mutableListOf())
            }
            node = next
        }
        output[node].add(hostIndex)
    }

    val queue = ArrayDeque<Int>()
    for (s in 0 until alphabet) {
        val child = goto[0][s]
        if (child >= 0) {
            fail[child] = 0
            queue.add(child)
        } else {
            goto[0][s] = 0
        }
    }
    while (queue.isNotEmpty()) {
        val node = queue.removeFirst()
        output[node].addAll(output[fail[node]])
        for (s in 0 until alphabet) {
            val child = goto[node][s]
            if (child >= 0) {
                fail[child] = goto[fail[node]][s]
                queue.add(child)
            } else {
                goto[node][s] = goto[fail[node]][s]
            }
        }
    }

    val nodeCount = goto.size
    val flatGoto = IntArray(nodeCount * alphabet)
    val flatOutput = Array(nodeCount) { node -> output[node].toIntArray() }
    for (node in 0 until nodeCount) {
        goto[node].copyInto(flatGoto, node * alphabet)
    }
    val hostLengths = IntArray(hosts.size) { hosts[it].length }

    val found = ArrayList<NativeHostMatch>()
    var state = 0
    for (i in bytes.indices) {
        val s = symbol[bytes[i].toInt() and 0xFF]
        if (s < 0) {
            state = 0
            continue
        }
        state = flatGoto[state * alphabet + s]
        val outs = flatOutput[state]
        if (outs.isNotEmpty()) {
            for (hostIndex in outs) {
                found.add(NativeHostMatch(i - hostLengths[hostIndex] + 1, hostIndex))
            }
        }
    }

    found.sortWith(
        compareByDescending<NativeHostMatch> { hosts[it.hostIndex].length }
            .thenBy { it.hostIndex }
            .thenBy { it.start },
    )
    val accepted = ArrayList<NativeHostMatch>()
    for (match in found) {
        val end = match.start + hosts[match.hostIndex].length
        val overlaps = accepted.any { other ->
            match.start < other.start + hosts[other.hostIndex].length && other.start < end
        }
        if (!overlaps) accepted.add(match)
    }
    accepted.sortBy { it.start }
    return accepted
}

private fun literalExcerpt(bytes: ByteArray, idx: Int, len: Int): String {
    var start = idx
    while (start > 0 && bytes[start - 1] != 0.toByte() && idx - start <= 512) start--
    var end = idx + len
    while (end < bytes.size && bytes[end] != 0.toByte() && end - (idx + len) <= 512) end++
    return String(bytes, start, end - start, Charsets.US_ASCII)
}

/**
 * Brave-method host-only replacement for [hosts] in libchrome.so.
 * Returns per-host replacement counts. Throws PatchException if any host
 * has no host-position occurrence or any occurrence is in an unexpected
 * context. Suffix occurrences of a listed host inside a longer host are
 * logged and left alone (different host; see header note).
 */
private fun replaceNativeHostsBraveMethod(
    soFile: java.io.File,
    hosts: List<String>,
    logTag: String,
): Map<String, Int> {
    val bytes = soFile.readBytes()
    val matches = findNativeHostMatches(bytes, hosts)
    val replaced = IntArray(hosts.size)
    val suffixSkipped = IntArray(hosts.size)
    val writes = ArrayList<Pair<Int, ByteArray>>()

    for (match in matches) {
        val host = hosts[match.hostIndex]
        val idx = match.start
        val len = host.length
        val prev = if (idx == 0) 0 else bytes[idx - 1].toInt() and 0xFF
        val atHostPosition = when {
            idx == 0 || prev == 0 -> true // bare host literal
            idx >= 3 &&
                bytes[idx - 3] == ':'.code.toByte() &&
                bytes[idx - 2] == '/'.code.toByte() &&
                bytes[idx - 1] == '/'.code.toByte() -> true // scheme://host (any scheme, incl. suffix-merged literal)
            prev == '.'.code || prev == '-'.code ||
                prev in 'a'.code..'z'.code || prev in 'A'.code..'Z'.code ||
                prev in '0'.code..'9'.code -> false // suffix of a longer, different host
            else -> throw PatchException(
                "Host $host in unexpected literal '${literalExcerpt(bytes, idx, len)}'; refusing",
            )
        }
        if (!atHostPosition) {
            suffixSkipped[match.hostIndex]++
            continue
        }
        // Tail must be end-of-literal, '/', or ':port' then end/'/'.
        val tailStart = idx + len
        val tailOk = when {
            tailStart >= bytes.size || bytes[tailStart] == 0.toByte() -> true
            bytes[tailStart] == '/'.code.toByte() -> true
            bytes[tailStart] == ':'.code.toByte() -> {
                var j = tailStart + 1
                while (j < bytes.size && bytes[j].toInt() and 0xFF in '0'.code..'9'.code) j++
                j > tailStart + 1 &&
                    (j >= bytes.size || bytes[j] == 0.toByte() || bytes[j] == '/'.code.toByte())
            }
            else -> false
        }
        if (!tailOk) {
            throw PatchException(
                "Host $host with unexpected tail in literal '${literalExcerpt(bytes, idx, len)}'; refusing",
            )
        }
        // Brave sink: "0.0.0.0" + '/' padding to host length. Scheme and
        // original path/query/"{}"/port bytes are untouched.
        val replacement = ByteArray(len) { '/'.code.toByte() }
        "0.0.0.0".toByteArray(Charsets.US_ASCII).copyInto(replacement)
        writes.add(idx to replacement)
        replaced[match.hostIndex]++
    }

    val missing = hosts.filterIndexed { i, _ -> replaced[i] == 0 }
    if (missing.isNotEmpty()) {
        throw PatchException("Native hosts not found at host position in libchrome.so: $missing; refusing")
    }
    // Write only the changed ranges; no whole-file rewrite.
    java.io.RandomAccessFile(soFile, "rw").use { raf ->
        for ((offset, replacement) in writes) {
            raf.seek(offset.toLong())
            raf.write(replacement)
        }
    }
    hosts.forEachIndexed { i, host ->
        val suffixNote = if (suffixSkipped[i] > 0) {
            " (${suffixSkipped[i]} suffix occurrence(s) inside other hosts left alone)"
        } else {
            ""
        }
        println("[$logTag] $host -> 0.0.0.0 + '/' padding x${replaced[i]}$suffixNote")
    }
    return hosts.mapIndexed { i, host -> host to replaced[i] }.toMap()
}

// ── Experimental native Hosts Blocker (Brave method, default OFF) ──────
@Suppress("unused")
val vivaldiHostsBlockerPatch = rawResourcePatch(
    name = "Vivaldi Hosts Blocker Layer (experimental native hosts)",
    description = "EXPERIMENTAL, default OFF, clone test pending: Brave-method host-only replacement in libchrome.so (scheme/path preserved, host -> 0.0.0.0 + '/' padding) for update/crash/crashpad/downloads/location/vivaldi.com. Previous whole-URL method crashed startup; this method is not known-to-crash and not proven safe. downloads host block also stops adblock/DDG list updates. Enable only in a clone, one experimental patch at a time.",
    default = false,
) {
    compatibleWith(Constants.COMPATIBILITY_VIVALDI)

    execute {
        val soFile = get("lib/arm64-v8a/libchrome.so")
        if (!soFile.exists()) {
            throw PatchException("lib/arm64-v8a/libchrome.so not found; refusing")
        }
        // Hosts derived from the old whole-URL list, deduped:
        // update/rep, crash/submit, crashpad (x2 literals),
        // downloads (directmatch/partners/search templates + every other
        // downloads URL, 55 occurrences), location/lookup, vivaldi.com/bk.
        val hosts = listOf(
            "crashpad.chromium.org",
            "downloads.vivaldi.com",
            "location.vivaldi.com",
            "update.vivaldi.com",
            "crash.vivaldi.com",
            "vivaldi.com",
        )
        val counts = replaceNativeHostsBraveMethod(soFile, hosts, "Hosts Blocker")
        println("[Hosts Blocker] Redirected ${counts.values.sum()} host literals to 0.0.0.0 in libchrome.so (Brave method)")
    }
}

// ── Experimental native Sync blocker (Brave method, default OFF) ───────
@Suppress("unused")
val vivaldiBlockSyncPatch = rawResourcePatch(
    name = "Block Vivaldi Sync (experimental native hosts)",
    description = "EXPERIMENTAL, default OFF, clone test pending: Brave-method host-only replacement in libchrome.so (scheme/path/port preserved, host -> 0.0.0.0 + '/' padding) for Sync endpoints bifrost/login/stream. Previous whole-URL method crashed startup; this method is not known-to-crash and not proven safe. Java UI Sync block is already default ON; this native layer is extra. Enable only in a clone, one experimental patch at a time.",
    default = false,
) {
    compatibleWith(Constants.COMPATIBILITY_VIVALDI)

    execute {
        val soFile = get("lib/arm64-v8a/libchrome.so")
        if (!soFile.exists()) {
            throw PatchException("lib/arm64-v8a/libchrome.so not found; refusing")
        }
        val hosts = listOf(
            "bifrost.vivaldi.com",
            "stream.vivaldi.com",
            "login.vivaldi.net",
        )
        val counts = replaceNativeHostsBraveMethod(soFile, hosts, "Block Vivaldi Sync native")
        println("[Block Vivaldi Sync native] Redirected ${counts.values.sum()} sync host literals to 0.0.0.0 in libchrome.so (Brave method)")
    }
}

// ── Resource Patch: Disables Google DataTransport schedulers in AndroidManifest.xml ─────
private val vivaldiDataTransportResourcePatch = resourcePatch(
    name = "Vivaldi DataTransport Neutralizer",
    description = "Disables Google DataTransport background job and alarm schedulers in AndroidManifest.xml.",
    default = false,
) {
    compatibleWith(Constants.COMPATIBILITY_VIVALDI)

    execute {
        val manifestFile = get("AndroidManifest.xml")
        if (!manifestFile.exists()) return@execute

        val disabledComponents = setOf(
            "com.google.android.datatransport.runtime.scheduling.jobscheduling.JobInfoSchedulerService",
            "com.google.android.datatransport.runtime.scheduling.jobscheduling.AlarmManagerSchedulerBroadcastReceiver",
        )

        var disabledCount = 0
        document(manifestFile.absolutePath).use { doc ->
            val tags = listOf("service", "receiver")
            for (tag in tags) {
                val elements = doc.getElementsByTagName(tag)
                for (i in 0 until elements.length) {
                    val elem = elements.item(i) as? Element ?: continue
                    val name = elem.getAttribute("android:name")
                    if (name in disabledComponents) {
                        elem.setAttribute("android:enabled", "false")
                        disabledCount++
                    }
                }
            }
        }
        if (disabledCount > 0) {
            println("[Block Telemetry] Disabled $disabledCount DataTransport schedulers in AndroidManifest.xml")
        }
    }
}

// ── Bytecode Patch: Neutralizes Crash Dump Upload services ─────
@Suppress("unused")
val vivaldiBlockTelemetryPatch = bytecodePatch(
    name = "Block Vivaldi Telemetry",
    description = "Java-level blocks: crash-dump upload, DirectMatch, install referrer, wallpaper polling, UKM, DataTransport schedulers. Native libchrome endpoint redirection is a separate experimental default-OFF patch (old whole-URL method crashed startup; 1.0.7 Brave-method rewrite clone-test pending); by default telemetry endpoints are not redirected.",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_VIVALDI)

    // v1.0.5: vivaldiHostsBlockerPatch dependency REMOVED (native crash).
    dependsOn(vivaldiDataTransportResourcePatch)

    execute {
        val hookedMethods = mutableListOf<String>()

        // 1. Minidump Upload Service: Primary point
        Fingerprint(
            definingClass = "Lorg/chromium/chrome/browser/crash/MinidumpUploadServiceImpl;",
            name = "tryUploadCrashDumpWithLocalId",
            returnType = "V",
            parameters = listOf("Ljava/lang/String;"),
        ).method.apply {
            addInstructions(0, "return-void")
            hookedMethods.add("MinidumpUploadServiceImpl.tryUploadCrashDumpWithLocalId")
        }

        // 2. Crash Upload Job Service: Defense in depth
        Fingerprint(
            definingClass = "Lorg/chromium/chrome/browser/crash/ChromeMinidumpUploadJobService;",
            name = "onStartJob",
            returnType = "Z",
            parameters = listOf("Landroid/app/job/JobParameters;"),
        ).method.apply {
            addInstructions(0, "const/4 v0, 0x0\nreturn v0")
            hookedMethods.add("ChromeMinidumpUploadJobService.onStartJob")
        }

        // 3. Google Play Install Referrer: Neutralize feedback reporting
        try {
            Fingerprint(
                returnType = "V",
                parameters = listOf("I"),
                strings = listOf("https://feedback.vivaldi.com/store-referrer-data"),
            ).method.apply {
                addInstructions(0, "return-void")
                hookedMethods.add("InstallReferrerHelper.storeReferrerData")
            }
        } catch (e: Exception) {
            println("[Block Telemetry] Install Referrer hook note: ${e.message}")
        }

        // 4. Daily Wallpaper Background Downloader: Neutralize image-mobile.json fetch
        try {
            Fingerprint(
                returnType = "V",
                parameters = emptyList(),
                strings = listOf("https://downloads.vivaldi.com/background/image-mobile.json"),
            ).method.apply {
                addInstructions(0, "return-void")
                hookedMethods.add("DailyWallpaperDownloader.run")
            }
        } catch (e: Exception) {
            println("[Block Telemetry] Daily Wallpaper hook note: ${e.message}")
        }

        // 5. DirectMatch Java Layer: Return empty list and neutralize download callbacks
        try {
            // Audit 1.0.6: skip native DirectMatch init entirely. <init>
            // calls LJ/N.JOO(46,this,profile) creating the native object
            // that downloads units/icons; return before the const/16 46
            // (after Object.<init> + observer-list field init) leaves
            // native ptr a=0, which every caller guards (a() returns
            // empty list, destroy paths skip native destroy).
            val fpDmInit = Fingerprint(
                definingClass = "Lorg/vivaldi/browser/common/DirectMatchBridge;",
                name = "<init>",
                returnType = "V",
                parameters = listOf("Lorg/chromium/chrome/browser/profiles/Profile;"),
            )
            val dmInsns = fpDmInit.method.implementation?.instructions?.toList().orEmpty()
            val dmIdx = dmInsns.indexOfFirst {
                (it as? com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction)?.registerA == 0 &&
                    it.opcode == com.android.tools.smali.dexlib2.Opcode.CONST_16 &&
                    (it as? com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction)?.narrowLiteral == 46
            }
            if (dmIdx < 0) {
                throw PatchException("DirectMatchBridge.<init>: const/16 46 native-init marker not found")
            }
            fpDmInit.method.addInstructions(dmIdx, "return-void")
            hookedMethods.add("DirectMatchBridge.<init>SkipNative")

            Fingerprint(
                definingClass = "Lorg/vivaldi/browser/common/DirectMatchBridge;",
                name = "a",
                returnType = "Ljava/util/ArrayList;",
                parameters = emptyList(),
            ).method.apply {
                addInstructions(
                    0,
                    """
                        new-instance v0, Ljava/util/ArrayList;
                        invoke-direct {v0}, Ljava/util/ArrayList;-><init>()V
                        return-object v0
                    """,
                )
                hookedMethods.add("DirectMatchBridge.a")
            }

            Fingerprint(
                definingClass = "Lorg/vivaldi/browser/common/DirectMatchBridge;",
                name = "directMatchIconsDownloadFinished",
                returnType = "V",
                parameters = emptyList(),
            ).method.apply {
                addInstructions(0, "return-void")
                hookedMethods.add("DirectMatchBridge.directMatchIconsDownloadFinished")
            }

            Fingerprint(
                definingClass = "Lorg/vivaldi/browser/common/DirectMatchBridge;",
                name = "directMatchUnitsDownloadFinished",
                returnType = "V",
                parameters = emptyList(),
            ).method.apply {
                addInstructions(0, "return-void")
                hookedMethods.add("DirectMatchBridge.directMatchUnitsDownloadFinished")
            }
        } catch (e: Exception) {
            println("[Block Telemetry] DirectMatch bridge hook note: ${e.message}")
        }

        // 6. Google Privacy Sandbox Attestations & Metrics Permitted By User: Return false
        try {
            Fingerprint(
                returnType = "Z",
                parameters = emptyList(),
                strings = listOf("Chrome.Privacy.UsageAndCrashReportingPermittedByUser"),
            ).method.apply {
                addInstructions(0, "const/4 v0, 0x0\nreturn v0")
                hookedMethods.add("PrivacyPreferencesManagerImpl.isUsageAndCrashReportingPermitted")
            }
        } catch (e: Exception) {
            println("[Block Telemetry] Privacy preferences hook note: ${e.message}")
        }

        // 7. UKM (URL-Keyed Metrics): Neutralize event recording dispatch to native
        try {
            Fingerprint(
                definingClass = "Lorg/chromium/components/ukm/UkmRecorder;",
                name = "c",
                returnType = "V",
                parameters = emptyList(),
            ).method.apply {
                addInstructions(0, "return-void")
                hookedMethods.add("UkmRecorder.c")
            }
        } catch (e: Exception) {
            println("[Block Telemetry] UKM recorder hook note: ${e.message}")
        }

        // Audit 1.0.6: loud count assertion -- a silently skipped hook
        // (rename/multi-match swallowed by try/catch) must be visible.
        if (hookedMethods.size != 10) {
            throw PatchException(
                "Block Telemetry expected 10 hooks, applied ${hookedMethods.size}: $hookedMethods",
            )
        }
        val targetClasses = hookedMethods.map { it.substringBefore('.') }.distinct()
        println("[Block Telemetry] Neutralized ${hookedMethods.size} telemetry & background services across ${targetClasses.size} classes")
    }
}
