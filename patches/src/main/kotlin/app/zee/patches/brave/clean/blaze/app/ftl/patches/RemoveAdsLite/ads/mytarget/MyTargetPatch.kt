// Ported for Zahid Brave Patches from BlazeFTL/FTL-Patches (Codeberg) (GPL-3.0). Original authors retain copyright.
package zahid.blaze.patches.removeadslite.ads.mytarget

import zahid.blaze.patches.removeadslite.util.filterMethods
import zahid.blaze.patches.removeadslite.util.findMutableMethodOf
import zahid.blaze.util.returnEarly
import app.morphe.patcher.patch.BytecodePatchContext

internal fun BytecodePatchContext.applyMyTargetPatch() = buildList {
    val adLoaderAdMethods = setOf(
        "handleResult",
        "load",
        "loadFromBid",
        "show",
    )
    adLoaderFingerprints.forEach { fingerprint ->
        runCatching {
            val mutableClass = fingerprint.classDef

            mutableClass
                .filterMethods { _, method -> method.name in adLoaderAdMethods }
                .forEach { method ->
                    mutableClass
                        .findMutableMethodOf(method)
                        .returnEarly()
                }
        }.also(::add)
    }

    val promoCardRecyclerViewAdMethods = setOf(
        "renderCard",
        "setAdapter",
        "setPromoCardAdapter",
    )
    runCatching {
        val mutableClass = PromoCardRecyclerViewSetAdapterFingerprint.classDef

        mutableClass
            .filterMethods { _, method -> method.name in promoCardRecyclerViewAdMethods }
            .forEach { method ->
                mutableClass
                    .findMutableMethodOf(method)
                    .returnEarly()
            }
    }.also(::add)

    setOf(
        OnAdLoadExecutorFingerprint,
        MyTargetManagerInitSdkFingerprint,
    ).forEach { fingerprint ->
        runCatching {
            fingerprint.method.returnEarly()
        }.also(::add)
    }
}
