package app.morphe.patches.chromium

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patches.shared.Constants
import app.morphe.patches.shared.replaceWithReturnBoolean

@Suppress("unused")
val sensorPrivacyPatch = bytecodePatch(
    name = "Sensor Privacy Guard",
    description = "Neutralizes motion, ambient, and orientation sensor providers to prevent hardware fingerprinting and tracking via Generic Sensor APIs.",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_VIVALDI) // Brave has its own dedicated patch (dedupe 25 Dec)

    execute {
        var patched = 0
        val hookedMethods = mutableListOf<String>()

        // 1. Neutralize PlatformSensorProvider.hasSensorType(int) -> return false
        try {
            Fingerprint(
                definingClass = "Lorg/chromium/device/sensors/PlatformSensorProvider;",
                name = "hasSensorType",
                returnType = "Z",
                parameters = listOf("I"),
            ).method.apply {
                replaceWithReturnBoolean(false)
                hookedMethods.add("PlatformSensorProvider.hasSensorType")
                patched++
            }
        } catch (e: Exception) {
            println("[Sensor Privacy Guard] PlatformSensorProvider.hasSensorType hook note: ${e.message}")
        }

        // Audit 1.0.4: PlatformSensor.create return-null hook removed. hasSensorType=false
        // already gates creation; a null sensor returned to a native caller risks a
        // JNI CHECK/abort if create is ever called directly.


        if (patched != 1) {
            throw PatchException("Sensor Privacy Guard: expected 1 hook, applied $patched")
        }
        println("[Sensor Privacy Guard] Neutralized $patched sensor provider hooks (${hookedMethods.joinToString(", ")}) -> motion/ambient sensor fingerprinting disabled.")
    }
}
