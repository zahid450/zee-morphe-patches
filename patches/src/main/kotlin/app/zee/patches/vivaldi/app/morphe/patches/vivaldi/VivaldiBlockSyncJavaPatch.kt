package app.morphe.patches.vivaldi

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patches.shared.Constants
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

/**
 * Audit 1.0.6: safe Java-level Sync block (no native host replacement --
 * the old whole-URL 0.0.0.0 libchrome route SIGTRAP-crashed startup, see
 * BUILD-REPORT v1.0.5; 1.0.7 Brave-method native layer is separate,
 * experimental, default OFF, clone-test pending). The sync engine is native; Java is thin UI. All login entry
 * points funnel to VivaldiSyncActivity / VivaldiSyncSignUpActivity, so
 * finishing both in onCreate (after super) makes login/registration
 * unreachable: no account/token can be created, native has no
 * credentials to sync with. Caveat: an already-logged-in profile would
 * keep syncing natively -- logout/clear data first if that ever applies.
 */
@Suppress("unused")
val vivaldiBlockSyncJavaPatch = bytecodePatch(
    name = "Block Vivaldi Sync (Java UI)",
    description = "Makes Vivaldi Sync login/registration unreachable: sync activities finish immediately and the Settings sync row is hidden. Native host replacement is a separate experimental default-OFF patch (old whole-URL method crashed startup; 1.0.7 Brave-method rewrite clone-test pending). Does not stop native sync for an already-logged-in profile.",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_VIVALDI)

    execute {
        // 1. VivaldiSyncActivity.onCreate: finish right after super.onCreate,
        // before VivaldiSyncService.a()/setContentView/observer registration.
        val fpSync = Fingerprint(
            definingClass = "Lorg/vivaldi/browser/sync/VivaldiSyncActivity;",
            name = "onCreate",
            returnType = "V",
            parameters = listOf("Landroid/os/Bundle;"),
        )
        val syncInsns = fpSync.method.implementation?.instructions?.toList().orEmpty()
        val superIdx = syncInsns.indexOfFirst {
            it.opcode == Opcode.INVOKE_SUPER &&
                ((it as? ReferenceInstruction)?.reference as? MethodReference)?.name == "onCreate"
        }
        if (superIdx < 0) {
            throw PatchException("VivaldiSyncActivity.onCreate: super.onCreate call not found")
        }
        fpSync.method.addInstructions(
            superIdx + 1,
            """
                invoke-virtual {p0}, Landroid/app/Activity;->finish()V
                return-void
            """.trimIndent(),
        )

        // 2. Companion onDestroy guard: stock body dereferences static l0
        // (AccountManager) with no null check; l0 is assigned later in
        // onCreate, so early finish() without this NPEs on first open.
        // Observer was never registered, so nothing to unregister.
        val fpDestroy = Fingerprint(
            definingClass = "Lorg/vivaldi/browser/sync/VivaldiSyncActivity;",
            name = "onDestroy",
            returnType = "V",
            parameters = emptyList(),
        )
        val superclass = fpDestroy.originalClassDef.superclass
            ?: throw PatchException("VivaldiSyncActivity has no superclass")
        fpDestroy.method.addInstructions(
            0,
            """
                invoke-super {p0}, $superclass->onDestroy()V
                return-void
            """.trimIndent(),
        )

        // 3. VivaldiSyncSignUpActivity.onCreate: same finish after super.
        // No onDestroy override; nothing registered yet.
        val fpSignUp = Fingerprint(
            definingClass = "Lorg/vivaldi/browser/sync/VivaldiSyncSignUpActivity;",
            name = "onCreate",
            returnType = "V",
            parameters = listOf("Landroid/os/Bundle;"),
        )
        val signUpInsns = fpSignUp.method.implementation?.instructions?.toList().orEmpty()
        val signUpSuperIdx = signUpInsns.indexOfFirst {
            it.opcode == Opcode.INVOKE_SUPER &&
                ((it as? ReferenceInstruction)?.reference as? MethodReference)?.name == "onCreate"
        }
        if (signUpSuperIdx < 0) {
            throw PatchException("VivaldiSyncSignUpActivity.onCreate: super.onCreate call not found")
        }
        fpSignUp.method.addInstructions(
            signUpSuperIdx + 1,
            """
                invoke-virtual {p0}, Landroid/app/Activity;->finish()V
                return-void
            """.trimIndent(),
        )

        // 4. Hide Settings sync row (same proven pattern as Disable Prompts:
        // unique (String)V remove-preference method, insert after
        // super.onStart so PreferenceScreen exists; null-safe if absent).
        val fpMain = Fingerprint(
            definingClass = "Lorg/chromium/chrome/browser/settings/MainSettings;",
            strings = listOf("rate_vivaldi", "default_browser_promo"),
        )
        val removePrefCandidates = fpMain.originalClassDef.methods.filter {
            it.parameterTypes == listOf("Ljava/lang/String;") && it.returnType == "V"
        }
        // VIV-03: exactly one remove-preference candidate required
        // (stock 8.3.4192.96: exactly one, Q0). Zero or >1 is an unknown
        // shape: fail loudly, never pick first / skip silently.
        if (removePrefCandidates.size != 1) {
            throw PatchException(
                "MainSettings remove-preference: expected exactly one (String)V method, " +
                    "found ${removePrefCandidates.size}: ${removePrefCandidates.map { it.name }}",
            )
        }
        val removePrefMethod = removePrefCandidates.single().name
        val fpOnStart = Fingerprint(
            definingClass = "Lorg/chromium/chrome/browser/settings/MainSettings;",
            name = "onStart",
            parameters = emptyList(),
            returnType = "V",
        )
        val onStartInsns = fpOnStart.method.implementation?.instructions?.toList().orEmpty()
        val onStartSuperIdx = onStartInsns.indexOfFirst {
            it.opcode == Opcode.INVOKE_SUPER &&
                ((it as? ReferenceInstruction)?.reference as? MethodReference)?.name == "onStart"
        }
        // VIV-03: super.onStart anchor required; NO index-0 fallback
        // (inserting at 0 would run before super / PreferenceScreen setup).
        if (onStartSuperIdx < 0) {
            throw PatchException("MainSettings.onStart: super.onStart call not found")
        }
        // onStart regs=3, p0=v2, locals v0/v1 -- v0 is a safe scratch.
        fpOnStart.method.addInstructions(
            onStartSuperIdx + 1,
            """
                const-string v0, "vivaldi_sync"
                invoke-virtual {p0, v0}, Lorg/chromium/chrome/browser/settings/MainSettings;->$removePrefMethod(Ljava/lang/String;)V
            """.trimIndent(),
        )

        println("[Block Sync Java] Sync activities finish on open; Settings sync row hidden")
    }
}
