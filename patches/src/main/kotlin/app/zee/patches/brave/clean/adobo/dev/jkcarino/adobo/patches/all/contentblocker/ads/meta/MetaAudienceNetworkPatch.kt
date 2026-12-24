// Ported for Zahid Brave Patches from jkennethcarino/adobo (GPL-3.0). Original authors retain copyright.
package zahid.adobo.patches.all.contentblocker.ads.meta

import app.morphe.patcher.patch.booleanOption
import app.morphe.patcher.patch.mutableClassDefBy
import app.morphe.patcher.util.returnEarly
import app.morphe.util.findMutableMethodOf
import zahid.adobo.util.defaultReturnEarly
import zahid.adobo.util.filterMethods

internal val disableMetaAudienceNetworkOption = booleanOption(
    key = "disableMetaAudienceNetwork",
    default = true,
    title = "Meta Audience Network",
    description = "Disable Banner, Medium rectangle, Interstitial, Native, Native Banner, " +
        "Rewarded Video, and Rewarded Interstitial ad formats."
)

internal fun applyMetaAudienceNetworkPatch() = buildList {
    val adMethods = setOf(
        "loadAd",
        // Only present in interstitial ads
        "isAdLoaded",
        "show",
    )

    setOf(
        "Lcom/facebook/ads/AdView;",
        "Lcom/facebook/ads/NativeAdBase;",
        "Lcom/facebook/ads/RewardedInterstitialAd;",
        "Lcom/facebook/ads/RewardedVideoAd;",
    ).forEach { definingClass ->
        runCatching {
            val mutableClass = mutableClassDefBy(definingClass)

            mutableClass
                .filterMethods { _, method -> method.name in adMethods }
                .forEach { method ->
                    mutableClass
                        .findMutableMethodOf(method)
                        .defaultReturnEarly()
                }
        }.also(::add)
    }

    runCatching {
        InitializeFingerprint.method.returnEarly()
    }.also(::add)
}
