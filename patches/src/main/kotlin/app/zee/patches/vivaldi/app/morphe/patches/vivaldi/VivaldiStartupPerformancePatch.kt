package app.morphe.patches.vivaldi

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patches.shared.Constants

@Suppress("unused")
val vivaldiStartupPerformancePatch = bytecodePatch(
    name = "Vivaldi Startup Performance Optimization",
    description = "Bypasses carrier partner customizations and Automotive OEM reflection on cold startup.",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_VIVALDI)
    // 1.0.7: Split Bundle Compatibility patch deleted entirely (1.0.6 audit: no-op on .96).

    execute {
        // 1. Neutralize PartnerBrowserCustomizations.initializeAsync(Context).
        // Immediately marks the component as initialized (Boolean.TRUE in field 'd') and returns,
        // avoiding main-thread SharedPreferences reads, background ThreadPool tasks,
        // ContentResolver queries, and 10-second timeout task scheduling.
        val fp1 = Fingerprint(
            definingClass = "Lorg/chromium/chrome/browser/partnercustomizations/PartnerBrowserCustomizations;",
            returnType = "V",
            parameters = listOf("Landroid/content/Context;"),
            strings = listOf(
                "Chrome.Homepage.PartnerCustomizedDefaultGurl",
                "Chrome.Homepage.PartnerCustomizedDefaultUri",
            ),
        )
        // Exactly one Boolean initialized-flag field must exist; never guess
        // the first Boolean or a hardcoded fallback (audit 25 Dec 2026).
        val boolCandidates = fp1.originalClassDef.fields.filter { it.type == "Ljava/lang/Boolean;" }
        val boolField = boolCandidates.singleOrNull()?.name
            ?: throw PatchException(
                "Vivaldi Startup Performance: expected exactly one Boolean initialized flag field, " +
                    "found ${boolCandidates.size}: ${boolCandidates.joinToString { it.name }}",
            )
        fp1.method.addInstructions(
            0,
            """
                sget-object v0, Ljava/lang/Boolean;->TRUE:Ljava/lang/Boolean;
                iput-object v0, p0, Lorg/chromium/chrome/browser/partnercustomizations/PartnerBrowserCustomizations;->$boolField:Ljava/lang/Boolean;
                return-void
            """,
        )
        val c1 = app.morphe.patches.shared.LocaleUtils.cleanClassName(fp1.originalClassDef.type)

        // 2. (Removed in audit 1.0.2) The old CompositorView guard fingerprint
        // (return V, param I, opcode subsequence only, no class/name/strings) matched
        // a32.c(I) -- an ApplicationStatus state listener, not CompositorView -- on
        // 8.3.4192.96, and its injected check tested the int parameter, not a field.
        // It was dead code there (branch already required param==3), but on another
        // build the same loose fingerprint could early-return a real method. Removed
        // rather than kept as a false claim; re-add only with a class-anchored fingerprint.

        // 3. Android Automotive OEM Reflection Guard:
        // CarDataProvider.isModel(String) attempts Class.forName reflection on car OEM classes,
        // throwing ClassNotFoundException and logging error spam on non-automotive Android devices.
        var automotivePatched = false
        try {
            Fingerprint(
                definingClass = "Lorg/vivaldi/browser/oem_extensions/CarDataProvider;",
                name = "isModel",
                parameters = listOf("Ljava/lang/String;"),
                returnType = "Z",
            ).method.apply {
                addInstructions(0, "const/4 v0, 0x0\nreturn v0")
                automotivePatched = true
            }
        } catch (e: Exception) {
            println("[Startup Performance] CarDataProvider hook note: ${e.message}")
        }

        // Audit 1.1.1: loud count assertion, both hooks verified present.
        val hooked = 1 + if (automotivePatched) 1 else 0
        if (hooked != 2) {
            throw PatchException("Startup Performance: expected 2 hooks, applied $hooked")
        }
        println("[Startup Performance] Neutralized $c1 async OEM init & suppressed Automotive reflection")
    }
}
