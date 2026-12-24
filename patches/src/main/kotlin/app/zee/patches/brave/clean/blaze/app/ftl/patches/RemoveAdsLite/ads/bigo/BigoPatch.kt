// Ported for Zahid Brave Patches from BlazeFTL/FTL-Patches (Codeberg) (GPL-3.0). Original authors retain copyright.
package zahid.blaze.patches.removeadslite.ads.bigo

import zahid.blaze.patches.removeadslite.util.filterMethods
import zahid.blaze.patches.removeadslite.util.findMutableMethodOf
import zahid.blaze.util.returnEarly
import app.morphe.patcher.patch.BytecodePatchContext

internal fun BytecodePatchContext.applyBigoPatch() = buildList {
    val adMethods = setOf(
        "show",
        "showInAdContainer",
    )
    runCatching {
        val mutableClass = SplashAdFingerprint.classDef

        mutableClass
            .filterMethods { _, method -> method.name in adMethods }
            .forEach { method ->
                mutableClass
                    .findMutableMethodOf(method)
                    .returnEarly()
            }
    }.also(::add)

    setOf(
        BigoAdSdkInitializeFingerprint,
        AbstractAdLoaderLoadAdFingerprint,
    ).forEach { fingerprint ->
        runCatching {
            fingerprint.method.returnEarly()
        }.also(::add)
    }
}
