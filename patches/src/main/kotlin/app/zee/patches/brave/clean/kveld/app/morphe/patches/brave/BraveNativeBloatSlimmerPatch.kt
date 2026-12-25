// Ported for Zahid Brave Patches from kveld9/kveld-morphe-patches (GPL-3.0). Original authors retain copyright.
package zahid.kveld.patches.brave

import app.morphe.patcher.patch.booleanOption
import app.morphe.patcher.patch.rawResourcePatch
import zahid.kveld.patches.shared.Constants

private val EMPTY_STUB_BYTES = byteArrayOf()

// Unused companion native libraries in Brave (Android XR Impress renderer, Android XR, ARCore)
private val BLOAT_NATIVE_LIBS = listOf(
    "libimpress_api_jni.so",
    "libandroidx.xr.arcore.openxr.so",
    "libandroidx.xr.runtime.openxr.so",
    "libarcore_sdk_c.so",
    "libarcore_sdk_jni.so",
)

// WireGuard backend used by Brave VPN
private val VPN_NATIVE_LIBS = listOf("libwg-go.so")

@Suppress("unused")
val braveNativeBloatSlimmerPatch = rawResourcePatch(
    name = "Remove Unused AI & VPN",
    description = "Zeroes unused AR and XR native libraries in place to shrink the app. The WireGuard VPN library is removed by default (Brave VPN does not work without Origin; use an external VPN instead).",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_BRAVE)

    val removeVpnLibrary by booleanOption(
        key = "removeVpnLibrary",
        default = true,
        title = "Remove VPN library",
        description = "Also zeroes the WireGuard library. Brave VPN stops working while this option is enabled (default ON: Brave VPN needs Origin).",
        required = false,
    )

    execute {
        var savedBytes = 0L
        val strippedLibs = mutableListOf<String>()

        val targetLibs = if (removeVpnLibrary == true) BLOAT_NATIVE_LIBS + VPN_NATIVE_LIBS else BLOAT_NATIVE_LIBS

        val abis = listOf("lib/arm64-v8a", "lib/armeabi-v7a")

        abis.forEach { abi ->
            val libDir = get(abi)
            if (!libDir.exists() || !libDir.isDirectory) return@forEach

            targetLibs.forEach { libName ->
                val libFile = get("$abi/$libName")
                if (libFile.exists() && libFile.isFile) {
                    val originalSize = libFile.length()
                    if (originalSize > 0) {
                        libFile.writeBytes(EMPTY_STUB_BYTES)
                        savedBytes += (originalSize - libFile.length())
                        strippedLibs.add("$abi/$libName")
                    }
                }
            }
        }

        val totalSavedMb = String.format(java.util.Locale.US, "%.2f", savedBytes.toDouble() / (1024 * 1024))
        println("[Remove Unused AI & VPN] Zeroed ${strippedLibs.size} native libraries in place (${strippedLibs.joinToString(", ")}) -> Saved $totalSavedMb MB")
    }
}
