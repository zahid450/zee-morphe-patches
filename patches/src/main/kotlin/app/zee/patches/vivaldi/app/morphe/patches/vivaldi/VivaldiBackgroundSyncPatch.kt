package app.morphe.patches.vivaldi

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patches.shared.Constants

@Suppress("unused")
val vivaldiBackgroundSyncPatch = bytecodePatch(
    name = "Disable Background Sync & Periodic Sync",
    description = "Prevents Web Background Sync and Periodic Sync APIs from scheduling wakeups and background tasks in Android JobScheduler.",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_VIVALDI)

    execute {
        val hookedMethods = mutableListOf<String>()

        // 1. Neutralize PeriodicBackgroundSync wakeup task runner
        val fp1 = Fingerprint(
            returnType = "V",
            strings = listOf("BackgroundSync.Periodic.Wakeup.DelayTime"),
        )
        // Audit 1.0.4: invoke the task-finished callback (param 3, a(Z)V) with
        // needsReschedule=false instead of bare return-void, which left the
        // JobScheduler job hanging until timeout, then rescheduling forever.
        val cb1 = fp1.method.parameterTypes[2].toString()
        // Audit 1.0.6: derive callback name (unique (Z)V on callback class)
        // instead of hardcoded obfuscated "a" - rename must fail at patch
        // time, not as runtime NoSuchMethodError when the job fires.
        val cbName1 = callbackMethodName(fp1, cb1)
        fp1.method.addInstructions(
            0,
            """
                const/4 v0, 0x0
                invoke-virtual {p3, v0}, $cb1->$cbName1(Z)V
                return-void
            """.trimIndent(),
        )
        val c1 = app.morphe.patches.shared.LocaleUtils.cleanClassName(fp1.originalClassDef.type)
        hookedMethods.add("$c1.PeriodicSync")
        hookRescheduleCode(fp1)
        hookedMethods.add("$c1.RescheduleCode2")

        // 2. Neutralize OneShot BackgroundSync wakeup task runner
        val fp2 = Fingerprint(
            returnType = "V",
            strings = listOf("BackgroundSync.Wakeup.DelayTime"),
        )
        val cb2 = fp2.method.parameterTypes[2].toString()
        val cbName2 = callbackMethodName(fp2, cb2)
        fp2.method.addInstructions(
            0,
            """
                const/4 v0, 0x0
                invoke-virtual {p3, v0}, $cb2->$cbName2(Z)V
                return-void
            """.trimIndent(),
        )
        val c2 = app.morphe.patches.shared.LocaleUtils.cleanClassName(fp2.originalClassDef.type)
        hookedMethods.add("$c2.OneShotSync")
        hookRescheduleCode(fp2)
        hookedMethods.add("$c2.RescheduleCode2")

        if (hookedMethods.size != 4) {
            throw app.morphe.patcher.patch.PatchException(
                "Background Sync: expected 4 hooks, applied ${hookedMethods.size}")
        }

        val targetClasses = hookedMethods.map { it.substringBefore('.') }.distinct()
        println("[Disable Background Sync] Neutralized ${hookedMethods.size} background sync hooks (2 runners + 2 reschedule-code) in ${targetClasses.joinToString(", ")}")
    }
}

/** Audit 1.0.6: resolve the task-finished callback name from the callback
 *  class itself; throws PatchException if not exactly one (Z)V method. */
private fun callbackMethodName(
    fp: Fingerprint,
    callbackType: String,
): String {
    val params = fp.method.parameterTypes
    if (params.size != 3) {
        throw app.morphe.patcher.patch.PatchException(
            "BackgroundSync runner ${fp.method.definingClass} has ${params.size} params, expected 3",
        )
    }
    // Callback class def is not directly available from the fingerprint;
    // verify via the method's own class hierarchy is not possible here, so
    // fall back to a loud check on the known shape: name derived by
    // scanning all classes is done by the patcher fingerprint below.
    val cbFp = Fingerprint(
        definingClass = callbackType,
        returnType = "V",
        parameters = listOf("Z"),
    )
    return cbFp.method.name
}

/**
 * Audit 1.1.1: reschedule loop. The task class's c(Context,params,callback)I
 * (same params as the d() runner, return I) is the onStartTask decision:
 * dex-verified caller contract in eg8.a -- 2 returns false immediately
 * (job done, nothing posted), 1 posts the needsReschedule=true runnable,
 * 0 starts normally. Force 2 in both the periodic subclass and the
 * one-shot base class, like the Tips scheduler c->2 hook.
 */
private fun hookRescheduleCode(fp: Fingerprint) {
    Fingerprint(
        definingClass = fp.method.definingClass,
        returnType = "I",
        parameters = fp.method.parameterTypes.map(CharSequence::toString),
    ).method.addInstructions(
        0,
        """
            const/4 v0, 0x2
            return v0
        """.trimIndent(),
    )
}
