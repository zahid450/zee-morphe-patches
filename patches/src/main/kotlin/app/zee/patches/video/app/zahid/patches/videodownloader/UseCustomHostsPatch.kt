/* Derived from BlazeFTL FTL-Patches (GPL-3.0). Credit: BlazeFTL. */
package app.zahid.patches.videodownloader

import app.zahid.patches.apkcleanup.resourcePackageDirs
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.filePathOption
import app.morphe.patcher.patch.resourcePatch

val useCustomHostsPatch = resourcePatch(
    name = "Use Your Own Host File For Stronger AdBlock",
    description = "Replaces res/raw/hosts.txt with a text/host file you select.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_VIDEO_DOWNLOADER)

    val hostsFileOption = filePathOption(
        key = "hostsFile",
        title = "Host file",
        description = "Text/host file that replaces the built-in res/raw/hosts.txt.",
        required = false,
    )

    execute {
        val source = hostsFileOption.file
            ?: throw PatchException("No host file selected")
        if (!source.isFile) throw PatchException("Host file not found: ${source.path}")
        if (source.length() == 0L) throw PatchException("Host file is empty: ${source.path}")
        if (source.length() > 50L * 1024 * 1024) {
            throw PatchException("Host file too large (>50 MB): ${source.path}")
        }
        // Validate content: text only, at least one plausible hosts/domain
        // entry; reject binary files picked by mistake.
        val bytes = source.readBytes()
        if (bytes.any { it == 0.toByte() }) {
            throw PatchException("Host file looks binary (NUL bytes): ${source.path}")
        }
        val domainRe = Regex(
            "^(?=.{1,253}$)([a-zA-Z0-9]([a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?\\.)+[a-zA-Z]{2,}$")
        val validEntries = bytes.decodeToString().lineSequence().count { raw ->
            val line = raw.substringBefore('#').trim()
            if (line.isEmpty()) false else line.split(Regex("\\s+")).any {
                domainRe.matches(it.removePrefix("*.").removePrefix("||").removeSuffix("^"))
            }
        }
        if (validEntries == 0) {
            throw PatchException(
                "Host file has no valid domain entries: ${source.path}")
        }
        println("[Use Custom Hosts] validated $validEntries domain entries")

        val targets = resourcePackageDirs()
            .flatMap { (pkgName, pkgDir) ->
                decode("res/raw/hosts.txt", packageName = pkgName).map { pkgDir.resolve(it) }
            }
            .filter { it.isFile }

        if (targets.isEmpty()) throw PatchException("res/raw/hosts.txt not found in this APK")

        targets.forEach { source.copyTo(it, overwrite = true) }
    }
}
