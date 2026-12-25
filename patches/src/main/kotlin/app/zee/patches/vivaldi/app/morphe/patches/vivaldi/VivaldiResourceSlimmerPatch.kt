package app.morphe.patches.vivaldi

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.rawResourcePatch
import app.morphe.patches.shared.Constants

private val EMPTY_STUB_BYTES = byteArrayOf()

// Audit 1.1.1: 1x1 transparent PNG/GIF stubs instead of 0-byte files, so
// thumbnail/favicon decoding gets a valid image (same reasoning as the
// 1x1 JPEG wallpaper stub below).
private val TINY_PNG_BYTES = java.util.Base64.getDecoder().decode(
    "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8Xw8AAwMCAO+ip1sAAAAASUVORK5CYII="
)
private val TINY_GIF_BYTES = java.util.Base64.getDecoder().decode(
    "R0lGODlhAQABAIAAAAAAAP///yH5BAEAAAAALAAAAAABAAEAAAIBRAA7"
)

// Audit 1.0.6: retained Speed Dial entries (Clean Speed Dial keeps vivaldi +
// vivaldi-community) reference these images; zeroing them broke their
// thumbnail/favicon. Exempt them (~76 KB).
private val KEEP_FILES = setOf(
    "sd_vivaldi.png", "sd_vivaldi_community.png",
    "vivaldi_com.png", "vivaldi_net.png",
)

// Audit 1.0.6: wallpaper picker decodes wallpaper_1..13.jpg by name; 0-byte
// files give blank cards / possible NPE. Replace with a tiny valid 1x1 JPEG.
private val TINY_JPEG_BYTES = java.util.Base64.getDecoder().decode(
    "/9j/4AAQSkZJRgABAQEASABIAAD/2wBDAP//////////////////////////////////////////////////////////////////////////////////////2wBDAf//////////////////////////////////////////////////////////////////////////////////////wAARCAABAAEDASIAAhEBAxEB/8QAFAABAAAAAAAAAAAAAAAAAAAACf/EABQQAQAAAAAAAAAAAAAAAAAAAAD/xAAUAQEAAAAAAAAAAAAAAAAAAAAA/8QAFBEBAAAAAAAAAAAAAAAAAAAAAP/aAAwDAQACEQMRAD8AvwH/2Q=="
)

@Suppress("unused")
val vivaldiResourceSlimmerPatch = rawResourcePatch(
    name = "Resource Slimmer",
    description = "Strips bundled stock wallpapers, sponsored Speed Dial thumbnails, partner favicons, Privacy Sandbox attestations, and hardens declarative preference defaults.",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_VIVALDI)

    execute {
        val (wallpapers, savedWp) = stripDirectoryFiles(get("assets/wallpapers"), TINY_JPEG_BYTES)
        val (thumbnails, savedTb) = stripDirectoryFiles(get("assets/sd_thumbnails"))
        val (favicons, savedFav) = stripDirectoryFiles(get("assets/favicons"))

        // Strip Google Privacy Sandbox attestations binary
        val attestationsFile = get("assets/privacy_sandbox_attestations/privacy-sandbox-attestations.dat")
        var savedAttestations = 0L
        if (attestationsFile.exists() && attestationsFile.isFile) {
            val origSize = attestationsFile.length()
            if (origSize > 0) {
                attestationsFile.writeBytes(EMPTY_STUB_BYTES)
                savedAttestations = origSize
            }
        }

        // Harden declarative preference defaults in assets/prefs_definitions.json
        val prefsDefFile = get("assets/prefs_definitions.json")
        var updatedPrefs = 0
        if (prefsDefFile.exists() && prefsDefFile.isFile) {
            val content = prefsDefFile.readText()
            val replacements = listOf(
                Regex("""("enable_document_blocking"\s*:\s*\{[^}]*"default"\s*:\s*)false""") to "$1true",
                Regex("""("direct_match_enabled"\s*:\s*\{[^}]*"default"\s*:\s*)true""") to "$1false",
                Regex("""("direct_match_boosted"\s*:\s*\{[^}]*"default"\s*:\s*)true""") to "$1false",
                Regex("""("donation_promo_dismissed"\s*:\s*\{[^}]*"default"\s*:\s*)0\.0""") to "$11.0",
                Regex("""("promote"\s*:\s*\{[^}]*"default"\s*:\s*)true""") to "$1false",
            )
            var newContent = content
            for ((pattern, replacement) in replacements) {
                if (pattern.containsMatchIn(newContent)) {
                    newContent = pattern.replaceFirst(newContent, replacement)
                    updatedPrefs++
                }
            }
            if (newContent != content) {
                prefsDefFile.writeText(newContent)
            }
        }

        // Audit 1.1.1: loud assertion, all 5 preference defaults verified.
        if (updatedPrefs != 5) {
            throw PatchException(
                "Resource Slimmer: expected 5 preference defaults hardened, got $updatedPrefs")
        }
        val totalSavedBytes = savedWp + savedTb + savedFav + savedAttestations
        val totalSavedMb = String.format(java.util.Locale.US, "%.2f", totalSavedBytes.toDouble() / (1024 * 1024))
        println("[Vivaldi Resource Slimmer] Cleaned $wallpapers wallpapers, $thumbnails thumbnails, $favicons favicons, Privacy Sandbox attestations, and hardened $updatedPrefs preference defaults -> Saved $totalSavedMb MB")
    }
}

private fun stripDirectoryFiles(dir: java.io.File, stub: ByteArray = EMPTY_STUB_BYTES): Pair<Int, Long> {
    if (!dir.exists() || !dir.isDirectory) return 0 to 0L
    var count = 0
    var savedBytes = 0L
    dir.walkTopDown().filter { it.isFile && it.name !in KEEP_FILES }.forEach { file ->
        val originalSize = file.length()
        if (originalSize > 0) {
            // Never zero an unknown format: only replace formats with a
            // valid tiny stub; leave anything else untouched.
            val fileStub = when (file.extension.lowercase()) {
                "png" -> TINY_PNG_BYTES
                "gif" -> TINY_GIF_BYTES
                "jpg", "jpeg" -> TINY_JPEG_BYTES
                else -> if (stub.isNotEmpty()) stub else return@forEach
            }
            file.writeBytes(fileStub)
            savedBytes += (originalSize - fileStub.size)
            count++
        }
    }
    return count to savedBytes
}
