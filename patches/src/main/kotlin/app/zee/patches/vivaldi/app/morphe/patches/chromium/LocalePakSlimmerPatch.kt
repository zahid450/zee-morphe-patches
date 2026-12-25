package app.morphe.patches.chromium

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.rawResourcePatch
import app.morphe.patcher.patch.stringOption
import app.morphe.patches.shared.Constants
import app.morphe.patches.shared.LocaleUtils

// DataPack v5 minimal valid empty header:
// version=5 (4B), tables=1 (1B), encoding=1 (1B), num_aliases=0 (2B), num_resources=0 (2B), alias_count=0 (2B)
// margin index entry: id=0 (2B), offset=18 (4B) -> total 18 bytes
private val EMPTY_DATAPACK_V5 by lazy {
    byteArrayOf(
        0x05, 0x00, 0x00, 0x00,
        0x01, 0x01,
        0x00, 0x00,
        0x00, 0x00,
        0x00, 0x00,
        0x00, 0x00,
        0x12, 0x00, 0x00, 0x00,
    )
}

@Suppress("unused")
val localePakSlimmerPatch = rawResourcePatch(
    name = "Locale PAK Slimmer",
    description = "Replaces unselected language PAKs in assets/locales/ with the English (en-US) PAK, so non-English native UI strings fall back to English.",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_VIVALDI) // Vivaldi-only: Brave 1.102.72 has dedicated patches (Remove Extra Locale PAKs / Skip Welcome Screens); this shared variant targeted Brave 1.96.59 and must not show for 1.102.72 (25 Dec)

    val targetLocales by stringOption(
        key = "locales",
        title = "Locales to keep",
        description = "Comma-separated locale codes to keep (e.g. 'es, es-419, en-US, pt-BR, fr, de'). English (en-US) is always kept as a safe fallback.",
        default = "en-US",
        required = false,
    )

    execute {
        val baseLocales = LocaleUtils.parseTargetLocales(targetLocales, defaultLocales = setOf("en-us", "en"))
        var totalSavedBytes = 0L

        // Strip Chromium PAK locale files in assets/locales/
        val localesDir = get("assets/locales")
        val removedLocales = mutableListOf<String>()

        if (localesDir.exists() && localesDir.isDirectory) {
            val fallbackPak = localesDir.walkTopDown().firstOrNull { it.isFile && it.name.equals("en-US.pak", ignoreCase = true) }
                // Audit 1.1.1: en-US fallback must exist; silently using an
                // empty DataPack for every locale would blank native UI.
                ?: throw PatchException("Locale PAK Slimmer: en-US.pak fallback not found")
            val fallbackBytes = fallbackPak.readBytes()

            localesDir.walkTopDown().filter { it.isFile && it.name.endsWith(".pak", ignoreCase = true) }.forEach { pakFile ->
                val nameWithoutExt = pakFile.nameWithoutExtension.lowercase()
                val baseName = nameWithoutExt.substringBefore("_").substringBefore("-")
                if (nameWithoutExt !in baseLocales && baseName !in baseLocales) {
                    val originalSize = pakFile.length()
                    if (originalSize <= EMPTY_DATAPACK_V5.size) {
                        return@forEach // Already a minimal empty stub (e.g. Vivaldi gender variants)
                    }
                    // Audit 1.1.1: gender-variant branch removed as dead
                    // (gender PAKs are 18-byte stubs, skipped by the size
                    // check above before reaching here).
                    pakFile.writeBytes(fallbackBytes)
                    totalSavedBytes += (originalSize - pakFile.length())
                    removedLocales.add(pakFile.nameWithoutExtension)
                }
            }
        }

        if (removedLocales.isEmpty()) {
            // Monoarm64/split builds may ship only the kept locale(s):
            // genuinely nothing to slim is a no-op, not a failure.
            println("[Locale PAK Slimmer] No non-kept locale PAKs present; nothing to slim")
            return@execute
        }
        val totalSavedMb = String.format(java.util.Locale.US, "%.2f", totalSavedBytes.toDouble() / (1024 * 1024))
        println("[Locale PAK Slimmer] Replaced ${removedLocales.size} PAKs with en-US fallback (kept: ${baseLocales.sorted().joinToString(", ")}) -> Saved $totalSavedMb MB")
    }
}
