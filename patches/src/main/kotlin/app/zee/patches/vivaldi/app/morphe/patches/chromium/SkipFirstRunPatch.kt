package app.morphe.patches.chromium

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patches.shared.Constants

@Suppress("unused")
val skipFirstRunPatch = bytecodePatch(
    name = "Skip First Run",
    description = "Skips the welcome screen, search engine selection, and onboarding First Run Experience (FRE) on clean installs.",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_VIVALDI) // Vivaldi-only: Brave 1.102.72 has dedicated patches (Remove Extra Locale PAKs / Skip Welcome Screens); this shared variant targeted Brave 1.96.59 and must not show for 1.102.72 (25 Dec)

    execute {
        // 1. Force FirstRunStatus.getFirstRunFlowComplete to return true so all app components (sync, promo, telemetry) know FRE is done
        val fp1 = Fingerprint(
            returnType = "Z",
            parameters = listOf(),
            strings = listOf("first_run_flow"),
        )
        fp1.method.addInstructions(
            0,
            """
                const/4 v0, 0x1
                return v0
            """.trimIndent(),
        )

        // Audit 1.1.1: hook 2 (FirstRunFlowSequencer p75.b) removed as
        // proven dead; hook 1 alone forces FRE complete.
        val class1 = fp1.originalClassDef.type.substringAfterLast('/').removeSuffix(";")
        println("[Skip First Run] Forced complete in $class1")
    }
}
