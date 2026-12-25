package app.zee.patches.com.duolingo

import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch

/**
 * Zee strings for Duolingo Settings (our branding, not hxreborn).
 */
@Suppress("unused")
val addModsSettingsResourcesPatch = resourcePatch(
    name = "Zee settings resources",
    description = "Adds English strings for the Zee section in Duolingo.",
    default = true,
) {
    compatibleWith(DuolingoCompatibility.DUOLINGO)

    execute {
        val file = get("res/values/strings.xml")
        if (!file.exists()) return@execute
        var xml = file.readText()
        if (xml.contains("zee_duo_title")) return@execute

        val extras = """
    <string name=\"zee_duo_title\">Zee</string>
    <string name=\"zee_duo_summary\">Patch options for Super, Max and energy</string>
    <string name=\"zee_duo_super\">Unlock Super</string>
    <string name=\"zee_duo_super_summary\">Treat the account as Duolingo Super</string>
    <string name=\"zee_duo_max\">Unlock Max</string>
    <string name=\"zee_duo_max_summary\">Enable Max-tier flags (video call may still fail)</string>
    <string name=\"zee_duo_energy\">Full energy</string>
    <string name=\"zee_duo_energy_summary\">Keep local energy at maximum</string>
    <string name=\"zee_duo_integrity\">Skip login integrity</string>
    <string name=\"zee_duo_integrity_summary\">Soft-bypass Play Integrity checks at login</string>
"""
        xml = xml.replace("</resources>", extras + "</resources>")
        file.writeText(xml)
    }
}

/**
 * Soft entry for an in-app Zee row. Full Compose injection needs
 * version-specific fingerprints; this patch only ensures resources exist.
 * Prefer Morphe Manager options on Unlock Premium for reliable control.
 */
@Suppress("unused")
val addModsSettingsEntryPatch = bytecodePatch(
    name = "Zee settings entry",
    description = "Prepares Zee strings. Use Unlock Premium options in Morphe " +
        "Manager for Super / Max / energy. In-app row is soft.",
    default = true,
) {
    compatibleWith(DuolingoCompatibility.DUOLINGO)
    dependsOn(addModsSettingsResourcesPatch)

    execute {
        // Intentionally soft: stable Compose Support-section injection is
        // build-specific. Runtime gates are controlled by Unlock Premium options.
    }
}
