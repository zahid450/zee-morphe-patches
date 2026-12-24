// Ported for Zahid Brave Patches from BlazeFTL/FTL-Patches (Codeberg) (GPL-3.0). Original authors retain copyright.
package zahid.blaze.patches.removeadslite.ads.pangle

import zahid.blaze.util.returnEarly
import app.morphe.patcher.patch.BytecodePatchContext

internal fun BytecodePatchContext.applyPanglePatch() = buildList {
    runCatching {
        SdkLoadAdFactoryFingerprint.method.returnEarly()
    }.also(::add)

    setOf(
        LoadAdFingerprint,
        ShowFingerprint,
    ).forEach { fingerprint ->
        runCatching {
            fingerprint.matchAll().forEach { match ->
                match.method.returnEarly()
            }
        }.also(::add)
    }
}
