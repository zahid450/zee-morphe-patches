// Ported for Zahid Brave Patches from kveld9/kveld-morphe-patches (GPL-3.0). Original authors retain copyright.
package zahid.kveld.patches.chromium

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.patch.bytecodePatch
import zahid.kveld.patches.shared.Constants
import zahid.kveld.patches.shared.replaceWithReturnBoolean
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions

@Suppress("unused")
val sensorPrivacyPatch = bytecodePatch(
    name = "Block Motion Sensors",
    description = "Stops sites from reading motion sensors to identify you.",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_BRAVE)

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
            println("[Block Motion Sensors] PlatformSensorProvider.hasSensorType hook note: ${e.message}")
        }

        // 2. Neutralize PlatformSensor.create(PlatformSensorProvider, int, JniRawPtr) -> return null.
        // Brave 1.102.72 changed the third parameter from long to JniRawPtr (jni_zero);
        // the old (…, J) fingerprint silently matched nothing, leaving this hook dead.
        // Stock code returns null for unavailable sensors after releasing the JniRawPtr,
        // so mirror that exact path: release p2, then return null.
        // Note: PlatformSensorProvider.create() must NOT return null as C++ PlatformSensorProviderAndroid
        // binds its JNI receiver to it; returning null triggers SIGSEGV / JNI abort on hasSensorType calls.
        try {
            Fingerprint(
                definingClass = "Lorg/chromium/device/sensors/PlatformSensor;",
                name = "create",
                parameters = listOf("Lorg/chromium/device/sensors/PlatformSensorProvider;", "I", "Lorg/jni_zero/JniRawPtr;"),
            ).method.apply {
                addInstructions(0, """
                    invoke-interface {p2}, Lorg/jni_zero/JniRawPtr;->release()V
                    const/4 v0, 0x0
                    return-object v0
                """)
                hookedMethods.add("PlatformSensor.create")
                patched++
            }
        } catch (e: Exception) {
            println("[Block Motion Sensors] PlatformSensor.create hook note: ${e.message}")
        }

        if (patched == 0) {
            println("[Block Motion Sensors] WARNING: applied 0 hook(s) -> this feature is NOT active on this APK; its targets moved upstream.")
        } else {
            println("[Block Motion Sensors] Neutralized $patched sensor provider hooks (${hookedMethods.joinToString(", ")}) -> motion/ambient sensor fingerprinting disabled.")
        }
    }
}
