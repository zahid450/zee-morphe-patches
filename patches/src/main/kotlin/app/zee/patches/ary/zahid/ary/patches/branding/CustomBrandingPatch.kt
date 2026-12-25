package zahid.ary.patches.branding

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.resourcePatch
import app.morphe.patcher.patch.stringOption
import org.w3c.dom.Element
import zahid.ary.patches.shared.Constants.COMPATIBILITY_ARY_PLUS
import java.util.Base64

// ARY PLUS 3.8.3 branding resources:
//  - Manifest label @string/app_name ("ARY PLUS"), icon
//    @mipmap/ic_launcher, roundIcon @mipmap/ic_launcher_round.
//  - Adaptive icons in res/mipmap-anydpi-v26 reference
//    ic_launcher_background/ic_launcher_foreground; legacy and round
//    icons are WebP files in mdpi..xxxhdpi mipmap folders.
// Original (default) changes nothing. Custom replaces only those existing
// mipmap files, at their exact stock pixel sizes, with a Morphe-style blue
// plus, and sets app_name in every decoded values folder that defines it.

@Suppress("unused")
val customBrandingPatch = resourcePatch(
    name = "Custom branding",
    description = "Adds options to change the app icon and app name. " +
        "Select Original for the real ARY PLUS logo, or Custom for the " +
        "Morphe-style blue plus.",
    default = true
) {
    compatibleWith(COMPATIBILITY_ARY_PLUS)

    val branding by stringOption(
        key = "branding",
        default = "original",
        values = mapOf(
            "Original" to "original",
            "Custom" to "custom"
        ),
        title = "Branding",
        description = "Original keeps the real ARY PLUS icon and name. " +
            "Custom uses the Morphe-style blue plus icon and the custom app name.",
        required = true
    )

    val customName by stringOption(
        key = "customName",
        default = "ARY PLUS +",
        title = "Custom app name",
        description = "App name used only when Branding is set to Custom.",
        required = true
    ) { value ->
        // Reject blank/overlong names, control characters, and a leading
        // @ or ? (aapt would read those as a resource reference, not text).
        val trimmed = value?.trim().orEmpty()
        trimmed.isNotEmpty() && trimmed.length <= 30 &&
            trimmed.none { it.isISOControl() } &&
            !trimmed.startsWith("@") && !trimmed.startsWith("?")
    }

    execute {
        when (branding) {
            "original" -> return@execute
            "custom" -> Unit
            else -> throw PatchException("Custom branding: unknown branding option $branding")
        }
        val name = customName?.trim().orEmpty()
        if (name.isEmpty() || name.length > 30 || name.any { it.isISOControl() } ||
            name.startsWith("@") || name.startsWith("?")
        ) {
            throw PatchException(
                "Custom branding: custom app name must be 1-30 characters, " +
                    "no control characters, and not start with @ or ?"
            )
        }

        // Replace existing icon files only; no new resource IDs are added.
        for ((path, base64) in CUSTOM_ICON_WEBP_BASE64) {
            val file = get(path)
            if (!file.isFile) {
                throw PatchException("Custom branding: stock icon file missing: $path")
            }
            file.writeBytes(Base64.getDecoder().decode(base64))
        }

        // Rename in default and localized values folders. document() is
        // what triggers decoding, so ask for each folder's strings.xml.
        val folders = get("res").listFiles { file ->
            file.isDirectory && file.name.startsWith("values")
        }.orEmpty().sortedBy { it.name }
        var renamed = 0
        val updatedFolders = mutableListOf<String>()
        var skippedFolders = 0
        for (folder in folders) {
            val doc = runCatching { document("res/${folder.name}/strings.xml") }.getOrNull()
            if (doc == null) {
                skippedFolders++
                continue
            }
            var renamedInFolder = 0
            doc.use { document ->
                val strings = document.getElementsByTagName("string")
                for (i in 0 until strings.length) {
                    val element = strings.item(i) as Element
                    if (element.getAttribute("name") == "app_name") {
                        element.textContent = name
                        renamedInFolder++
                    }
                }
            }
            if (renamedInFolder > 0) {
                renamed += renamedInFolder
                updatedFolders += folder.name
            }
        }
        if (renamed == 0) {
            throw PatchException(
                "Custom branding: string/app_name not found in any of " +
                    "${folders.size} values* folder(s) " +
                    "(${folders.joinToString(", ") { it.name }}; " +
                    "$skippedFolders without readable strings.xml)"
            )
        }
        println(
            "[Custom branding] renamed app_name in ${updatedFolders.size} " +
                "values* folder(s) ($renamed string(s) total): " +
                updatedFolders.joinToString(", ") +
                " [scanned ${folders.size}, " +
                "$skippedFolders without readable strings.xml]"
        )
    }
}
