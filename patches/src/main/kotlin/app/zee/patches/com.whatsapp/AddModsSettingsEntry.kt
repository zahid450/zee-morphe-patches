package app.zee.patches.com.whatsapp

import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch

/**
 * In-app English strings aligned with WhatsApp Settings tone
 * (short titles + one-line summaries, like Privacy / Chats rows).
 */
@Suppress("unused")
val addModsSettingsResourcesPatch = resourcePatch(
    name = "Mods settings resources",
    description = "Adds English strings for the Zee section in WhatsApp Settings.",
    default = true,
) {
    compatibleWith(WhatsAppCompatibility.WHATSAPP)

    execute {
        val file = get("res/values/strings.xml")
        if (!file.exists()) return@execute
        var xml = file.readText()
        if (xml.contains("zee_mods_title")) return@execute

        // WhatsApp-style: Title case row labels, sentence-case summaries.
        val extras = """
    <string name="zee_mods_title">Zee</string>
    <string name="zee_mods_summary">Extra privacy and media tools</string>
    <string name="zee_keep_deleted">Keep deleted messages</string>
    <string name="zee_keep_deleted_summary">Show messages that were deleted for everyone</string>
    <string name="zee_highlight_deleted">Highlight deleted messages</string>
    <string name="zee_highlight_deleted_summary">Mark deleted messages so they are easier to spot</string>
    <string name="zee_view_once">View once media</string>
    <string name="zee_view_once_summary">Allow reopening and saving view once photos and videos</string>
    <string name="zee_no_receipts">Read receipts</string>
    <string name="zee_no_receipts_summary">If turned off, you won\'t send read receipts</string>
    <string name="zee_hide_typing">Hide typing indicator</string>
    <string name="zee_hide_typing_summary">When on, others won\'t see when you are typing. Off keeps normal behavior</string>
    <string name="zee_no_telemetry">Usage data</string>
    <string name="zee_no_telemetry_summary">Limit diagnostic and analytics data this app sends</string>
    <string name="zee_change_icon">App icon</string>
    <string name="zee_change_icon_summary">Choose a classic or premium-style launcher icon</string>
    <string name="zee_icon_blue">Blue</string>
    <string name="zee_icon_red">Red</string>
    <string name="zee_icon_gold">Gold premium</string>
    <string name="zee_mods_dialog_title">Zee</string>
    <string name="zee_mods_dialog_ok">OK</string>
    <string name="zee_mods_dialog_cancel">Cancel</string>
"""
        xml = xml.replace("</resources>", extras + "</resources>")
        file.writeText(xml)
    }
}

@Suppress("unused")
val addModsSettingsEntryPatch = bytecodePatch(
    name = "Mods settings entry",
    description = "Reserves a Zee row in Settings. Full dialog wiring needs the " +
        "settings-list fingerprint for this WhatsApp build. Off by default to avoid install issues.",
    default = false,
) {
    compatibleWith(WhatsAppCompatibility.WHATSAPP)
    dependsOn(addModsSettingsResourcesPatch)

    execute {
        // Settings list injection is version-specific (requires APK on disk).
        // Soft no-op until a stable fingerprint for 2.26.43.x is locked in.
    }
}
