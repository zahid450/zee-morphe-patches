// Ported for Zahid Brave Patches from jkennethcarino/adobo (GPL-3.0). Original authors retain copyright.
package zahid.adobo.patches.all.contentblocker.ads.bigo

import app.morphe.patcher.patch.booleanOption
import app.morphe.patcher.util.returnEarly
import app.morphe.util.findMutableMethodOf
import zahid.adobo.util.defaultReturnEarly
import zahid.adobo.util.filterMethods

internal val disableBigoOption = booleanOption(
    key = "disableBigo",
    default = true,
    title = "BIGO",
    description = "Disable Banner, Native, Interstitial, Pop-up, Rewarded, and Splash ad formats."
)

internal fun applyBigoPatch() = buildList {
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
                    .defaultReturnEarly()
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
