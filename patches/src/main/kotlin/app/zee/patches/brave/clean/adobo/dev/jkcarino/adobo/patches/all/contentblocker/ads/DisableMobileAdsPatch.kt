// Ported for Zahid Brave Patches from jkennethcarino/adobo (GPL-3.0). Original authors retain copyright.
package zahid.adobo.patches.all.contentblocker.ads

import app.morphe.patcher.patch.patch
import zahid.adobo.patches.all.contentblocker.ads.admob.applyGoogleAdMobPatch
import zahid.adobo.patches.all.contentblocker.ads.admob.disableGoogleAdMobOption
import zahid.adobo.patches.all.contentblocker.ads.applovin.applyAppLovinMaxPatch
import zahid.adobo.patches.all.contentblocker.ads.applovin.disableAppLovinMaxOption
import zahid.adobo.patches.all.contentblocker.ads.bigo.applyBigoPatch
import zahid.adobo.patches.all.contentblocker.ads.bigo.disableBigoOption
import zahid.adobo.patches.all.contentblocker.ads.meta.applyMetaAudienceNetworkPatch
import zahid.adobo.patches.all.contentblocker.ads.meta.disableMetaAudienceNetworkOption
import zahid.adobo.patches.all.contentblocker.ads.mintegral.applyMintegralPatch
import zahid.adobo.patches.all.contentblocker.ads.mintegral.disableMintegralOption
import zahid.adobo.patches.all.contentblocker.ads.mytarget.applyMyTargetPatch
import zahid.adobo.patches.all.contentblocker.ads.mytarget.disableMyTargetOption
import zahid.adobo.patches.all.contentblocker.ads.pangle.applyPanglePatch
import zahid.adobo.patches.all.contentblocker.ads.pangle.disablePangleOption
import zahid.adobo.patches.all.contentblocker.ads.topon.applyTopOnPatch
import zahid.adobo.patches.all.contentblocker.ads.topon.disableTopOnOption
import zahid.adobo.patches.all.contentblocker.ads.unity.applyUnityPatch
import zahid.adobo.patches.all.contentblocker.ads.unity.disableUnityOption
import zahid.adobo.patches.all.contentblocker.ads.vungle.applyVunglePatch
import zahid.adobo.patches.all.contentblocker.ads.vungle.disableVungleOption
import zahid.adobo.patches.all.contentblocker.ads.yandex.applyYandexPatch
import zahid.adobo.patches.all.contentblocker.ads.yandex.disableYandexOption
import java.util.logging.Logger

@Suppress("unused")
val disableMobileAdsPatch = patch(
    name = "Disable mobile ads",
    description = "Disables banner, interstitial, and other ad formats.",
    default = true,
) {
    compatibleWith(zahid.kveld.patches.shared.Constants.COMPATIBILITY_BRAVE)
    val logger = Logger.getLogger(this::class.java.name)

    val appLovinMaxOption = disableAppLovinMaxOption()
    val bigoOption = disableBigoOption()
    val googleAdMobOption = disableGoogleAdMobOption()
    val metaAudienceNetworkOption = disableMetaAudienceNetworkOption()
    val mintegralOption = disableMintegralOption()
    val myTargetOption = disableMyTargetOption()
    val pangleOption = disablePangleOption()
    val topOnOption = disableTopOnOption()
    val unityOption = disableUnityOption()
    val vungleOption = disableVungleOption()
    val yandexOption = disableYandexOption()

    execute {
        val options = mapOf(
            appLovinMaxOption to ::applyAppLovinMaxPatch,
            bigoOption to ::applyBigoPatch,
            googleAdMobOption to ::applyGoogleAdMobPatch,
            metaAudienceNetworkOption to ::applyMetaAudienceNetworkPatch,
            mintegralOption to ::applyMintegralPatch,
            myTargetOption to ::applyMyTargetPatch,
            pangleOption to ::applyPanglePatch,
            topOnOption to ::applyTopOnPatch,
            unityOption to ::applyUnityPatch,
            vungleOption to ::applyVunglePatch,
            yandexOption to ::applyYandexPatch,
        )

        options.forEach { (option, patch) ->
            val isEnabled by option
            if (!isEnabled!!) {
                return@forEach
            }

            val adNetwork = option.title

            val appliedPatch = patch()
            val total = appliedPatch.size
            val foundCount = appliedPatch.count { it.isSuccess }

            val message = when {
                foundCount == total -> "[Found] $adNetwork disabled."
                foundCount > 0 -> "[Found] $adNetwork partially disabled."
                else -> "[Skipped] $adNetwork was not found."
            }

            logger.info(message)
        }
    }
}
