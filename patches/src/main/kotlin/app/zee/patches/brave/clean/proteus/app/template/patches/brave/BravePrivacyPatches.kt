// Ported for Zahid Brave Patches from ineednotitle/Proteus-Patches (GPL-3.0). Original authors retain copyright.
// SPDX-License-Identifier: GPL-3.0-only
package zahid.proteus.patches.brave

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import zahid.proteus.patches.shared.Constants.BRAVE_COMPATIBILITY

// Target ideas adapted from kveld9/kveld-morphe-patches, GPL-3.0,
// revision 8afd78f0b57964b9ae9a0a387bdd4ae157345707 (Brave 1.98.63).
// These patches are opt-in pending testing on the actual Brave APK and device.

internal fun MutableMethod.braveReturnBoolean(value: Boolean) {
    if (returnType != "Z") throw PatchException("Brave: expected boolean return in $definingClass->$name")
    val body = implementation ?: throw PatchException("Brave: $definingClass->$name has no bytecode")
    if (body.registerCount < 1) throw PatchException("Brave: $definingClass->$name has no usable register")
    addInstructions(0, "const/4 v0, ${if (value) "0x1" else "0x0"}\nreturn v0")
}

internal fun MutableMethod.braveReturnNull() {
    if (!(returnType.startsWith("L") || returnType.startsWith("[")))
        throw PatchException("Brave: expected reference return in $definingClass->$name")
    val body = implementation ?: throw PatchException("Brave: $definingClass->$name has no bytecode")
    if (body.registerCount < 1) throw PatchException("Brave: $definingClass->$name has no usable register")
    addInstructions(0, "const/4 v0, 0x0\nreturn-object v0")
}

internal fun MutableMethod.braveReturnVoid() {
    if (returnType != "V" || implementation == null)
        throw PatchException("Brave: expected implemented void method in $definingClass->$name")
    addInstructions(0, "return-void")
}

@Suppress("unused")
val bravePreserveLastTabPatch = bytecodePatch(
    name = "Preserve last active tab",
    description = "Disables the identified new-tab opening-screen override after inactivity. Does not prevent tab unloading under memory pressure.",
    default = true,
) {
    compatibleWith(BRAVE_COMPATIBILITY)
    dependsOn(braveNativeExtractionDependency())
    execute {
        Fingerprint(
            definingClass = "Lorg/chromium/chrome/browser/ChromeTabbedActivity;", returnType = "Z",
            parameters = emptyList(), strings = listOf("brave_new_tab_page_opening_screen", "brave_show_recent_tabs_snackbar"),
        ).method.braveReturnBoolean(false)
    }
}
