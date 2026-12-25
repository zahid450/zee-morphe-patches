package app.morphe.patches.chromium

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patches.shared.Constants
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

@Suppress("unused")
val batteryOptimizationPatch = bytecodePatch(
    name = "Disable Battery Status API & OS Listener",
    description = "Neutralizes the Battery Status API (navigator.getBattery): OS battery broadcasts are answered with the spec default status (charging, level 1.0) instead of real values, so getBattery() resolves without fingerprinting data.",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_VIVALDI) // Brave has its own dedicated patch (dedupe 25 Dec)

    execute {
        val fp = Fingerprint(
            returnType = "V",
            parameters = listOf("Landroid/content/Context;", "Landroid/content/Intent;"),
            strings = listOf("android.intent.action.BATTERY_CHANGED", "cr_BatteryStatusManager"),
        )
        // Audit 1.1.1: bare return-void left getBattery() hanging forever
        // (the status manager is only notified from onReceive). Verified
        // in Vivaldi 8.3.4192.96 dex: receiver vy0 -> yy0 -> iy0.a(ty0),
        // and onReceive's battery-not-present branch synthesizes exactly
        // new ty0(1) and calls iy0.a(ty0); ty0.<init>(I) sets the spec
        // defaults (charging=true, chargingTime=0, dischargingTime=
        // Infinity, level=1.0) and ignores its argument. Replicate that
        // branch unconditionally, deriving every obfuscated name from
        // the dex shape with loud assertions.
        val receiverFields = fp.originalClassDef.fields.toList()
        if (receiverFields.size != 1) {
            throw PatchException(
                "Battery receiver fields != 1: ${receiverFields.map { it.name to it.type }}")
        }
        val holderField = receiverFields.single()
        val insns = fp.method.implementation?.instructions?.toList()
            ?: throw PatchException("Battery onReceive has no implementation")
        val notifyRefs = insns.mapNotNull {
            (it as? ReferenceInstruction)?.reference as? MethodReference
        }.filter {
            it.returnType == "V" && it.parameterTypes.size == 1 &&
                it.parameterTypes[0].toString().startsWith("L") &&
                it.definingClass != fp.originalClassDef.type &&
                !it.definingClass.startsWith("Landroid/") &&
                !it.definingClass.startsWith("Ljava/")
        }.distinctBy { it.definingClass to it.name to it.parameterTypes.toString() }
        if (notifyRefs.size != 1) {
            throw PatchException("Battery notify method not unique: $notifyRefs")
        }
        val notify = notifyRefs.single()
        val statusType = notify.parameterTypes[0].toString()
        val holderClass = classDefByOrNull(holderField.type)
            ?: throw PatchException("Battery holder class ${holderField.type} not found")
        val managerFields = holderClass.fields.filter { it.type == notify.definingClass }
        if (managerFields.size != 1) {
            throw PatchException(
                "Battery manager field not unique: ${managerFields.map { it.name }}")
        }
        val statusClass = classDefByOrNull(statusType)
            ?: throw PatchException("Battery status class $statusType not found")
        val hasCtor = statusClass.methods.any {
            it.name == "<init>" && it.parameterTypes.map(CharSequence::toString) == listOf("I")
        }
        val fieldTypes = statusClass.fields.map { it.type }
        if (!hasCtor || fieldTypes.count { it == "Z" } != 1 ||
            fieldTypes.count { it == "D" } != 3
        ) {
            throw PatchException(
                "Battery status shape unexpected: ctor(I)=$hasCtor fields=$fieldTypes")
        }
        fp.method.addInstructionsWithLabels(
            0,
            """
                iget-object v0, p0, ${fp.originalClassDef.type}->${holderField.name}:${holderField.type}
                if-eqz v0, :zee_done
                iget-object v0, v0, ${holderField.type}->${managerFields.single().name}:${notify.definingClass}
                if-eqz v0, :zee_done
                new-instance v1, $statusType
                const/4 v2, 0x1
                invoke-direct {v1, v2}, $statusType-><init>(I)V
                invoke-virtual {v0, v1}, ${notify.definingClass}->${notify.name}($statusType)V
                :zee_done
                return-void
            """.trimIndent(),
        )

        val targetClass = fp.originalClassDef.type.substringAfterLast('/').removeSuffix(";")
        println("[Disable Battery API] Hooked onReceive in $targetClass to answer BATTERY_CHANGED with default status via ${notify.definingClass}->${notify.name}")
    }
}
