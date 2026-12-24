// Adapted from kveld9/kveld-morphe-patches LocalePakSlimmerPatch (GPL-3.0)
// and Proteus BraveLocalePatch (GPL-3.0). Original authors retain copyright.
// Fix for Brave 1.102.72: locale PAKs live in split dirs
// assets/locales#lang_XX/xx.pak (not assets/locales/), so the upstream
// patch silently replaced 0 PAKs. Non-English PAKs are replaced with the
// English (en-GB) pack content, so any pack Brave loads stays valid.
package zahid.locale.patches

import app.morphe.patcher.patch.rawResourcePatch
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility

@Suppress("unused")
val removeExtraLocalePaksPatch = rawResourcePatch(
    name = "Remove Extra Locale PAKs",
    description = "Replaces non-English Chromium locale packs with the English pack (English UI kept). Saves ~15 MB.",
    default = true,
) {
    compatibleWith(Compatibility(name="Brave Browser", packageName="com.brave.browser", apkFileType=ApkFileType.APK, targets=listOf(AppTarget(version="1.102.72"))))
    execute {
        val assets = get("assets")
        val enPak = get("assets/locales#lang_en/en-GB.pak")
        if (!enPak.isFile) {
            println("[Remove Extra Locale PAKs] en-GB.pak not found; skipped")
            return@execute
        }
        val enBytes = enPak.readBytes()
        var replaced = 0
        var saved = 0L
        assets.listFiles()?.filter { it.isDirectory && it.name.startsWith("locales#lang_") && it.name != "locales#lang_en" }
            ?.forEach { dir ->
                dir.listFiles()?.filter { it.isFile && it.name.endsWith(".pak") }?.forEach { pak ->
                    if (pak.length() > enBytes.size) {
                        saved += pak.length() - enBytes.size
                        pak.writeBytes(enBytes)
                        replaced++
                    }
                }
            }
        println("[Remove Extra Locale PAKs] Replaced $replaced locale packs with English pack -> Saved ${saved / 1048576} MB")
    }
}
