// Adapted from kveld9/kveld-morphe-patches BraveBlockTelemetryPatch
// "Block Tracking Servers" (GPL-3.0). Original authors retain copyright.
// Upstream hard-codes libchrome.so offsets pinned to older Brave builds;
// those offsets fail fingerprint validation on 1.102.72. This revival keeps
// upstream's host list and sink (0.0.0.0 + '/' padding, so enclosing URL
// literals stay valid and no embedded NULs are introduced) but locates hosts
// by string scan with enclosing-literal validation instead of offsets.
//
// 1.3.10 performance fix: the first revival ran a naive indexOf scan of the
// whole 234 MB libchrome.so once per host, plus once per host again to
// verify (48 full scans; 60s+ at 91-99% CPU on Zahid's phone). Hosts are now
// located in ONE Aho-Corasick pass over the bytes. Semantics are unchanged:
// matches are resolved longest-host-first (ties in upstream list order, then
// by offset) with non-overlapping consumption, exactly as the per-host
// longest-first loop consumed them, and every accepted match still passes
// enclosing-literal validation before replacement. No verify rescan is
// needed: the single pass finds every occurrence, accepted matches are
// overwritten, rejected matches overlap an accepted (longer or earlier)
// match and are destroyed by its replacement, and a replacement
// ("0.0.0.0" + '/' padding) contains no letters, so no host literal can
// survive inside or across a replaced region.
package zahid.native.patches

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.rawResourcePatch

private val PREFIX_HOSTS = setOf(
    "collector.bsg", "star-randsrv.bsg",
    "collector.wdp", "quorum.wdp", "patterns.wdp",
)

// kveld9 upstream host list (Brave telemetry / Ads / variations endpoints).
private val HOSTS = listOf(
    "search.anonymous.ads.bravesoftware.com",
    "anonymous.ads.bravesoftware.com",
    "mywallet.ads.bravesoftware.com",
    "static.ads.bravesoftware.com",
    "ohttp.ads.bravesoftware.com",
    "geo.ads.bravesoftware.com",
    "search.anonymous.ads.brave.com",
    "anonymous.ads.brave.com",
    "mywallet.ads.brave.com",
    "static.ads.brave.com",
    "ohttp.ads.brave.com",
    "geo.ads.brave.com",
    "pcdn.bravesoftware.com",
    "crashpad.chromium.org",
    "usage-ping.brave.com",
    "variations.brave.com",
    "pcdn.brave.software",
    "star-randsrv.bsg",
    "pcdn.brave.com",
    "collector.bsg",
    "collector.wdp",
    "patterns.wdp",
    "quorum.wdp",
    "cr.brave.com",
)

@Suppress("unused")
val blockTrackingServersNativePatch = rawResourcePatch(
    name = "Block Tracking Servers (native)",
    description = "Redirects Brave telemetry/ads/variations hosts inside libchrome.so to 0.0.0.0 (kveld9 host list, string-scan revival for 1.102.72). Test in clone first.",
    default = true // 2.0.5 default flip back-ported,
) {
    compatibleWith(
        Compatibility(
            name = "Brave Browser",
            packageName = "com.brave.browser",
            apkFileType = ApkFileType.APK,
            targets = listOf(AppTarget(version = "1.102.72")),
        ),
    )
    execute {
        val so = get("lib/arm64-v8a/libchrome.so")
        if (!so.isFile) throw PatchException("lib/arm64-v8a/libchrome.so not found")
        // 1.3.11: pinned-version fast path. 1.102.72 host offsets are fixed
        // (all 43 literals sit in the first 17.5 MB of .rodata), so validate
        // and rewrite only those bytes via RandomAccessFile instead of
        // reading, scanning and rewriting the whole 234 MB libchrome.so
        // (234 MB allocation + full write on the phone). Any mismatch falls
        // back to the full Aho-Corasick scan below.
        val fast = tryOffsetPatch(so)
        if (fast >= 0) {
            println("[Block Tracking Servers (native)] Redirected $fast host literals to 0.0.0.0 in libchrome.so (offset fast path)")
            return@execute
        }
        val bytes = so.readBytes()
        val matches = findHostMatches(bytes)
        if (matches.isEmpty()) throw PatchException("No tracking hosts found in libchrome.so")
        var replaced = 0
        for (match in matches) {
            val host = HOSTS[match.hostIndex]
            validateLiteral(bytes, match.start, host.length, host)
            val sink = if (host in PREFIX_HOSTS) "0.0.0.0/" else "0.0.0.0"
            for (i in match.start until match.start + host.length) {
                bytes[i] = '/'.code.toByte()
            }
            sink.toByteArray(Charsets.US_ASCII).copyInto(bytes, match.start)
            replaced++
        }
        so.writeBytes(bytes)
        println("[Block Tracking Servers (native)] Redirected $replaced host literals to 0.0.0.0 in libchrome.so (scan fallback)")
    }
}

// Host literal offsets in BraveMonoarm64 1.102.72 libchrome.so
// (offset to HOSTS index), verified against the official APK.
private val PINNED_OFFSETS = listOf(
    521911 to 10, 521956 to 4, 582480 to 13, 2160416 to 15, 2160570 to 8, 2160593 to 7, 2160617 to 10, 2160637 to 11, 2160655 to 9, 2160780 to 23, 2160793 to 21, 2160816 to 20, 2160859 to 22, 2160914 to 18, 2161166 to 17, 2161215 to 19, 2161270 to 14, 2161994 to 2, 2162025 to 1, 2162057 to 4, 2162085 to 5, 2162111 to 3, 2162170 to 12, 2565956 to 9, 2566008 to 3, 2792898 to 16, 3489724 to 15, 4823880 to 13, 12482007 to 20, 12482021 to 22, 12482049 to 21, 17462523 to 6, 17462562 to 0, 17462609 to 7, 17462641 to 1, 17462681 to 11, 17462707 to 5, 17462741 to 8, 17462772 to 2, 17462811 to 9, 17462840 to 3, 17466121 to 19, 17466135 to 17
)

private fun tryOffsetPatch(so: java.io.File): Int {
    java.io.RandomAccessFile(so, "rw").use { raf ->
        if (raf.length() != 234031688L) return -1
        // Validate every offset first; write nothing on any mismatch.
        val window = ByteArray(4096)
        for ((offset, hostIndex) in PINNED_OFFSETS) {
            val host = HOSTS[hostIndex]
            val start = maxOf(0, offset - 2048)
            raf.seek(start.toLong())
            val read = raf.read(window)
            if (read <= 0) return -1
            val rel = offset - start
            if (rel + host.length > read) return -1
            for (i in host.indices) {
                if (window[rel + i] != host[i].code.toByte()) return -1
            }
            try {
                validateLiteral(window.copyOf(read), rel, host.length, host)
            } catch (e: PatchException) {
                return -1
            }
        }
        for ((offset, hostIndex) in PINNED_OFFSETS) {
            val host = HOSTS[hostIndex]
            val sink = if (host in PREFIX_HOSTS) "0.0.0.0/" else "0.0.0.0"
            val replacement = ByteArray(host.length) { '/'.code.toByte() }
            sink.toByteArray(Charsets.US_ASCII).copyInto(replacement)
            raf.seek(offset.toLong())
            raf.write(replacement)
        }
        return PINNED_OFFSETS.size
    }
}

internal class HostMatch(val start: Int, val hostIndex: Int)

/**
 * Single-pass Aho-Corasick search for every host occurrence, resolved to the
 * non-overlapping set the old per-host longest-first loop would have
 * consumed: longest host first, ties in upstream list order, then by offset.
 * The automaton uses a dense goto table over the 28 symbols hosts contain
 * (a-z, '.', '-'); any other byte resets to the root state, so most of
 * libchrome's machine code is skipped one table lookup per byte.
 */
internal fun findHostMatches(bytes: ByteArray): List<HostMatch> {
    // Symbol index per byte value, -1 = byte cannot appear in a host.
    val symbol = IntArray(256) { -1 }
    for (c in 'a'..'z') symbol[c.code] = c - 'a'
    symbol['.'.code] = 26
    symbol['-'.code] = 27
    val alphabet = 28

    // Trie nodes: goto transitions (-1 = none yet), failure link, and the
    // host indices ending at this node (including via failure suffixes).
    val goto = ArrayList<IntArray>()
    val fail = ArrayList<Int>()
    val output = ArrayList<MutableList<Int>>()
    goto.add(IntArray(alphabet) { -1 })
    fail.add(0)
    output.add(mutableListOf())
    HOSTS.forEachIndexed { hostIndex, host ->
        var node = 0
        for (ch in host) {
            val s = symbol[ch.code]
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

    // Breadth-first failure links; missing transitions are filled with the
    // failure state's transition so the scan never walks failure chains.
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

    // Flatten the automaton for the scan: one IntArray of transitions and
    // one IntArray of outputs per state, so the per-byte loop does no
    // iterator allocation or nested-array bounds checks beyond the tables.
    val nodeCount = goto.size
    val flatGoto = IntArray(nodeCount * alphabet)
    val flatOutput = Array(nodeCount) { node -> output[node].toIntArray() }
    for (node in 0 until nodeCount) {
        goto[node].copyInto(flatGoto, node * alphabet)
    }
    val hostLengths = IntArray(HOSTS.size) { HOSTS[it].length }

    val found = ArrayList<HostMatch>()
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
                found.add(HostMatch(i - hostLengths[hostIndex] + 1, hostIndex))
            }
        }
    }

    // Resolve overlaps exactly as longest-first consumption did.
    found.sortWith(
        compareByDescending<HostMatch> { HOSTS[it.hostIndex].length }
            .thenBy { it.hostIndex }
            .thenBy { it.start },
    )
    val accepted = ArrayList<HostMatch>()
    for (match in found) {
        val end = match.start + HOSTS[match.hostIndex].length
        val overlaps = accepted.any { other ->
            match.start < other.start + HOSTS[other.hostIndex].length && other.start < end
        }
        if (!overlaps) accepted.add(match)
    }
    accepted.sortBy { it.start }
    return accepted
}

// Enclosing NUL-delimited literal must be the bare host, a prefix-host
// concatenation base (collector.bsg.brave.com), or an http(s) URL whose
// host is followed by end-of-literal or '/'. Anything else: refuse.
private fun validateLiteral(bytes: ByteArray, idx: Int, len: Int, host: String) {
    var start = idx
    while (start > 0 && bytes[start - 1] != 0.toByte()) {
        start--
        if (idx - start > 512) throw PatchException("No literal boundary before $host")
    }
    var end = idx + len
    while (end < bytes.size && bytes[end] != 0.toByte()) {
        end++
        if (end - (idx + len) > 512) throw PatchException("No literal boundary after $host")
    }
    val literal = String(bytes, start, end - start, Charsets.US_ASCII)
    val hostIndex = idx - start
    val tail = literal.substring(hostIndex + len)
    val ok = when {
        hostIndex == 0 && (tail.isEmpty() || tail.startsWith("/") || tail.startsWith(".")) -> true
        literal.startsWith("https://") || literal.startsWith("http://") ->
            hostIndex == literal.indexOf("://") + 3 && (tail.isEmpty() || tail.startsWith("/"))
        else -> false
    }
    if (!ok) throw PatchException("Host $host in unexpected literal '$literal'; refusing")
}
