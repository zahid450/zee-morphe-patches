// Zee-Brave: ported from Zee-Vivaldi BatteryOptimizationPatch (24 Dec 2026, Zahid approved).
// Brave 1.102.72 only. Hook verified in genuine BraveMonoarm64-1.102.72.apk:
// Lji1; extends Landroid/content/BroadcastReceiver;, public final
// onReceive(Landroid/content/Context;Landroid/content/Intent;)V containing both
// "android.intent.action.BATTERY_CHANGED" and "cr_BatteryStatusManager"
// (dexdump classes2.dex). Exactly one such method; enforced below.
package zahid.battery.patches

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch

@Suppress("unused")
val batteryStatusPatch = bytecodePatch(
    name = "Disable Battery Status API",
    description = "Drops BATTERY_CHANGED broadcasts in Chromium's BatteryStatusManager receiver so sites cannot fingerprint battery level/charging state via navigator.getBattery().",
    default = true,
) {
    compatibleWith(
        Compatibility(
            name = "Brave Private Web Browser, VPN",
            packageName = "com.brave.browser",
            apkFileType = ApkFileType.APK,
            appIconColor = 0xFF4500,
            targets = listOf(
                AppTarget(
                    version = "1.102.72",
                    minSdk = 29,
                    description = "Download Bravemonoarm64.apk (arm64) v1.102.72 from github.com/brave/brave-browser/releases; Universal builds unsupported",
                )
            ),
        )
    )

    execute {
        val fp = Fingerprint(
            name = "onReceive",
            returnType = "V",
            parameters = listOf("Landroid/content/Context;", "Landroid/content/Intent;"),
            strings = listOf("android.intent.action.BATTERY_CHANGED", "cr_BatteryStatusManager"),
        )
        // Uniqueness: Fingerprint.method alone would silently take a match;
        // require exactly one match in the whole APK, fail loudly otherwise.
        val matches = fp.matchAllOrNull()
            ?: throw PatchException(
                "[Disable Battery Status API] No BatteryStatusManager onReceive match " +
                    "(BATTERY_CHANGED + cr_BatteryStatusManager) in this APK; refusing to patch."
            )
        if (matches.size != 1) {
            throw PatchException(
                "[Disable Battery Status API] Expected exactly 1 BatteryStatusManager " +
                    "onReceive match, found ${matches.size}: " +
                    matches.joinToString { "${it.originalClassDef.type}->${it.originalMethod.name}" } +
                    "; refusing to patch ambiguous hook."
            )
        }
        val match = matches.single()
        val origClass = match.originalClassDef
        val origMethod = match.originalMethod
        if (origMethod.name != "onReceive" ||
            origMethod.returnType != "V" ||
            origMethod.parameterTypes.map { it.toString() } !=
                listOf("Landroid/content/Context;", "Landroid/content/Intent;") ||
            origClass.superclass != "Landroid/content/BroadcastReceiver;"
        ) {
            throw PatchException(
                "[Disable Battery Status API] Hook shape mismatch: " +
                    "${origClass.type} (super=${origClass.superclass})->" +
                    "${origMethod.name}${origMethod.parameterTypes}${origMethod.returnType}; " +
                    "expected BroadcastReceiver.onReceive(Context,Intent)V; refusing to patch."
            )
        }
        // Return-void at entry: no registers read/written, so no dynamic
        // register allocation is needed. No callback contract to honour:
        // dropping the broadcast is the whole point. Verified 25 Dec 2026 in
        // stock classes2.dex Lji1;: onReceive itself only handles
        // BATTERY_CHANGED, other actions just log 'Unexpected intent.' and
        // return, so entry return-void loses no other broadcast handling.
        match.method.addInstructions(0, "return-void")
        println(
            "[Disable Battery Status API] Hooked ${origClass.type}->onReceive " +
                "to drop BATTERY_CHANGED broadcasts (unique match verified)."
        )
    }
}
