package zahid.ary.patches.ads

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.classDefForEach
import app.morphe.patcher.patch.mutableClassDefBy
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.template.patches.shared.addInstructionsChecked
import com.android.tools.smali.dexlib2.AccessFlags
import zahid.ary.patches.shared.Constants.COMPATIBILITY_ARY_PLUS
import zahid.ary.patches.shared.argumentRegister
import zahid.ary.patches.shared.fieldRefs
import zahid.ary.patches.shared.hasMethodRef
import zahid.ary.patches.shared.methodRefs
import zahid.ary.patches.shared.scratchRegisters
import zahid.ary.patches.shared.sig
import zahid.ary.patches.shared.singleOrFail
import zahid.ary.patches.shared.strings
import zahid.ary.patches.shared.thisRegister

// ARY PLUS 3.8.3 ad audit (independent implementation; original ARY patch
// source was not found publicly, see BUILD-REPORT.md):
//
// 1. Central banner/native utility (obfuscated in 3.8.3, discovered by
//    strings/SDK refs, never hardcoded):
//    - banner/Revive method: (View, FrameLayout, String, String, boolean)
//      with "revive", "banner_ad" and https://ads.aryzap.com, calling
//      ReviveAdView.loadAd$default and AdMob AdView.setAdUnitId. Its 22
//      callers cover home/feed adapters, DramasList, VideoProfile and the
//      three player activities' vertical/on-pause slots.
//    - native feed method: (View, FrameLayout, String, int, boolean) with
//      "native_feed"/"native_view"; native grid method:
//      (View, FrameLayout, String) with "native_grid"/"native"; and the
//      small delegate with the grid signature that forwards to the feed
//      method. All four are stopped at entry after clearing/hiding the
//      ad container and placeholder view, so no Revive, AdMob banner or
//      native request is created and no empty ad slot is left visible.
// 2. Revive SDK defence in depth: ReviveAdView.loadAd(...) hides itself and
//    completes its callback with AdResult.Error(NO_FILL, ...), the same
//    result type its own loadAd$1 handler treats as no-fill. This covers
//    any direct Revive caller that bypasses the utility above.
// 3. Interstitial: Helpers/a is readable. Its homepage selector b() checks
//    AdExperience Interstitial.isEnabled(); c(Context) is the loader and
//    e(Lwm;) loads AdExperiencePrefs/adExperienceData. c(Context) is
//    no-oped (void, no continuation) and Interstitial.isEnabled() returns
//    false, so cached/remote config cannot re-enable loading.
// 4. AdExperience config: getBannerAds()/getNativeAds() return an empty
//    list (callers iterate/isEmpty-check; empty is their no-ad shape) and
//    Interstitial.isEnabled() returns false. 1.0.1 audit correction: the
//    1.0.0 StickyAds.isValid()/OnPauseConfig.isEnabled() hooks were dead
//    (no callers in 3.8.3) and the sticky HTML ad was NOT disabled: the
//    only gate in MainPage.onCreate is getStickyAds() != null &&
//    getHtmlFileUrl() != null, after which a WebView loadUrl runs. All
//    five getStickyAds() callers (MainPage.onCreate only) null-check
//    first, so getStickyAds() now returns null; MainPage then also hides
//    the sticky container. Player on-pause/vertical slots go through the
//    banner utility in (1). PlayerConfig is not nulled because its
//    callers' null-safety was not proven.
// 5. IMA video ads: the Media3 ImaAdsLoader class is discovered by its
//    <clinit> string "media3.exoplayer.ima". Exactly three app provider
//    classes return that loader from a no-arg method while holding a
//    PlayerActivity/CdnPlayer/PlayerLiveChannel field and reading an
//    ImaAdsLoader field from it. Those providers now return null.
//    Media3's own DefaultMediaSourceFactory path then logs "Playing media
//    without ads, as no AdsLoader was provided." and returns the content
//    source, preserving playback continuation instead of pausing for an
//    ad break. No toast is added: the providers have no safe spare
//    register/context contract for one, and a toast on every player open
//    would claim an ad was skipped even when no ad was configured.
//
// 6. UMP consent (1.0.1): MainPage.onCreate fire-and-forget calls
//    ConsentInformation.requestConsentInfoUpdate (obfuscated h) and
//    ConsentForm.load (obfuscated g, loads consentform.html); a second
//    request site exists in an obfuscated coroutine. Content loading does
//    not wait on either callback, so both entry methods are no-oped after
//    verifying the MainPage anchors (privacy-policy URL string + refs)
//    and the SDK bodies (ConsentInfoUpdateTask / consentform.html).
//    Without this, a consent dialog could still appear (e.g. EEA/VPN)
//    and the consent network fetch ran on every MainPage create.
//
// Legacy Models/AdsManager getters have no invoke sites in classes.dex in
// 3.8.3, and Facebook Audience Network is only reached through AdMob
// mediation, so neither gets a speculative hook. No rewarded/app-open ad
// code exists in app code (splash "app_open" is an analytics event).
// Residual, deliberately untouched: MobileAds.initialize in
// ThisApplication.onCreate and the AdExperience config fetch/cache still
// run (no ad requests result; no-oping obfuscated init/coroutine code
// was judged riskier than the waste).

private const val VIEW = "Landroid/view/View;"
private const val FRAME_LAYOUT = "Landroid/widget/FrameLayout;"
private const val STRING = "Ljava/lang/String;"
private const val CONTEXT = "Landroid/content/Context;"
private const val LIST = "Ljava/util/List;"
private const val ITEM =
    "Lcom/material/components/aryzap/Models/AdExperience\$AdExperienceItem;"
private const val INTERSTITIAL =
    "Lcom/material/components/aryzap/Models/AdExperience\$Interstitial;"
private const val STICKY =
    "Lcom/material/components/aryzap/Models/AdExperience\$StickyAds;"
private const val MAIN_PAGE =
    "Lcom/material/components/aryzap/Activities/MainPage;"
private const val CONSENT_INFORMATION =
    "Lcom/google/ads/consent/ConsentInformation;"
private const val CONSENT_FORM = "Lcom/google/ads/consent/ConsentForm;"
private const val CONSENT_LISTENER =
    "Lcom/google/ads/consent/ConsentInfoUpdateListener;"
private const val HELPER = "Lcom/material/components/aryzap/Helpers/a;"
private const val REVIVE_AD_VIEW = "Lcom/reviveadserver/sdk/ReviveAdView;"
private const val REVIVE_SDK = "Lcom/reviveadserver/sdk/ReviveSdk;"

private data class Discovered(
    val classType: String,
    val name: String,
    val params: List<String>,
    val returnType: String
)

private fun MutableMethod.returnFalse(label: String) {
    // Model getters in 3.8.3 have one register (this). Reusing it after
    // entry is safe: the stock body only reads a field through it.
    val reg = thisRegister(label)
    addInstructionsChecked(
        0,
        """
            const/4 v$reg, 0x0
            return v$reg
        """.trimIndent()
    )
}

private fun MutableMethod.returnEmptyList(label: String) {
    val reg = thisRegister(label)
    addInstructionsChecked(
        0,
        """
            invoke-static {}, Ljava/util/Collections;->emptyList()Ljava/util/List;
            move-result-object v$reg
            return-object v$reg
        """.trimIndent()
    )
}

private fun MutableMethod.returnNull(label: String) {
    val reg = thisRegister(label)
    addInstructionsChecked(
        0,
        """
            const/4 v$reg, 0x0
            return-object v$reg
        """.trimIndent()
    )
}

private fun MutableMethod.hideAdContainer(label: String) {
    val view = argumentRegister(0, label)
    val container = argumentRegister(1, label)
    val scratch = scratchRegisters(2, label)
    val gone = scratch[0]
    val copy = scratch[1]
    // move-object/from16 copies a possibly high parameter register into a
    // low scratch register so the following invokes fit 4-bit operands.
    addInstructionsChecked(
        0,
        """
            const/16 v$gone, 0x8
            move-object/from16 v$copy, v$container
            if-eqz v$copy, :zee_container_done
            invoke-virtual {v$copy}, Landroid/widget/FrameLayout;->removeAllViews()V
            invoke-virtual {v$copy, v$gone}, Landroid/view/View;->setVisibility(I)V
            :zee_container_done
            move-object/from16 v$copy, v$view
            if-eqz v$copy, :zee_view_done
            invoke-virtual {v$copy, v$gone}, Landroid/view/View;->setVisibility(I)V
            :zee_view_done
            return-void
        """.trimIndent()
    )
}

@Suppress("unused")
val hideAdsPatch = bytecodePatch(
    name = "Hide ads",
    description = "Disables interstitials, banners, native ads, Revive ads, " +
        "home feed ad injectors, sticky HTML ads, player on-pause/vertical " +
        "slots, IMA video ads and the UMP consent form. " +
        "Video content keeps playing without an AdsLoader.",
    default = true
) {
    compatibleWith(COMPATIBILITY_ARY_PLUS)

    execute {
        fun methodIn(classType: String, discovered: Discovered, label: String): MutableMethod =
            mutableClassDefBy(classType).methods.filter {
                it.name == discovered.name &&
                    it.parameterTypes.map { p -> p.toString() } == discovered.params &&
                    it.returnType == discovered.returnType
            }.singleOrFail(label)

        fun namedMethod(
            classType: String,
            name: String,
            params: List<String>,
            returnType: String,
            label: String
        ): MutableMethod = mutableClassDefBy(classType).methods.filter {
            it.name == name &&
                it.parameterTypes.map { p -> p.toString() } == params &&
                it.returnType == returnType
        }.singleOrFail(label)

        // ---- Discover obfuscated utility, IMA loader and providers ----
        val bannerCandidates = mutableListOf<Discovered>()
        val nativeFeedCandidates = mutableListOf<Discovered>()
        val nativeGridCandidates = mutableListOf<Discovered>()
        val nativeDelegateCandidates = mutableListOf<Discovered>()
        val imaLoaderCandidates = mutableListOf<String>()
        val providerCandidates = mutableListOf<Discovered>()

        classDefForEach { classDef ->
            for (method in classDef.methods) {
                val params = method.parameterTypes.map { it.toString() }
                val strings = method.strings()
                val discovered = Discovered(classDef.type, method.name, params, method.returnType)

                if (params == listOf(VIEW, FRAME_LAYOUT, STRING, STRING, "Z") &&
                    method.returnType == "V" &&
                    strings.containsAll(setOf("revive", "banner_ad", "https://ads.aryzap.com")) &&
                    method.hasMethodRef(REVIVE_AD_VIEW, "loadAd\$default") &&
                    method.hasMethodRef(null, "setAdUnitId")
                ) {
                    bannerCandidates += discovered
                }
                if (params == listOf(VIEW, FRAME_LAYOUT, STRING, "I", "Z") &&
                    method.returnType == "V" &&
                    strings.containsAll(setOf("native_feed", "native_view", "native"))
                ) {
                    nativeFeedCandidates += discovered
                }
                if (params == listOf(VIEW, FRAME_LAYOUT, STRING) &&
                    method.returnType == "V" &&
                    strings.containsAll(setOf("native_grid", "native"))
                ) {
                    nativeGridCandidates += discovered
                }
                if (params == listOf(VIEW, FRAME_LAYOUT, STRING) &&
                    method.returnType == "V" &&
                    method.methodRefs().any {
                        it.definingClass == classDef.type &&
                            it.parameterTypes.map { p -> p.toString() } ==
                            listOf(VIEW, FRAME_LAYOUT, STRING, "I", "Z") &&
                            it.returnType == "V"
                    }
                ) {
                    nativeDelegateCandidates += discovered
                }
                if (method.name == "<clinit>" && "media3.exoplayer.ima" in strings) {
                    imaLoaderCandidates += classDef.type
                }
            }
        }

        val banner = bannerCandidates.singleOrFail("Hide ads: banner/Revive utility method")
        val nativeFeed = nativeFeedCandidates.singleOrFail("Hide ads: native feed utility method")
        val nativeGrid = nativeGridCandidates.singleOrFail("Hide ads: native grid utility method")
        val nativeDelegate =
            nativeDelegateCandidates.singleOrFail("Hide ads: native delegate utility method")
        val utilityTypes = setOf(
            banner.classType, nativeFeed.classType, nativeGrid.classType, nativeDelegate.classType
        )
        if (utilityTypes.size != 1) {
            throw PatchException("Hide ads: ad utility methods split across classes $utilityTypes")
        }
        val imaLoader = imaLoaderCandidates.singleOrFail("Hide ads: ImaAdsLoader class")

        val playerActivities = setOf(
            "Lcom/material/components/aryzap/Activities/PlayerActivity;",
            "Lcom/material/components/aryzap/Activities/CdnPlayer;",
            "Lcom/material/components/aryzap/Activities/PlayerLiveChannel;"
        )
        classDefForEach { classDef ->
            val holdsPlayer = classDef.fields.any { it.type in playerActivities }
            if (!holdsPlayer) return@classDefForEach
            for (method in classDef.methods) {
                if (method.parameterTypes.isEmpty() && method.returnType == imaLoader &&
                    method.fieldRefs().any {
                        it.type == imaLoader && it.definingClass in playerActivities
                    }
                ) {
                    providerCandidates += Discovered(
                        classDef.type, method.name, emptyList(), method.returnType
                    )
                }
            }
        }
        if (providerCandidates.size != 3) {
            throw PatchException(
                "Hide ads: expected exactly 3 IMA AdsLoader providers, " +
                    "found ${providerCandidates.size}: $providerCandidates"
            )
        }

        // ---- 1. Central banner/native utility ----
        methodIn(banner.classType, banner, "Hide ads: banner utility")
            .hideAdContainer("Hide ads: banner utility")
        methodIn(nativeFeed.classType, nativeFeed, "Hide ads: native feed utility")
            .hideAdContainer("Hide ads: native feed utility")
        methodIn(nativeGrid.classType, nativeGrid, "Hide ads: native grid utility")
            .hideAdContainer("Hide ads: native grid utility")
        methodIn(nativeDelegate.classType, nativeDelegate, "Hide ads: native delegate utility")
            .hideAdContainer("Hide ads: native delegate utility")

        // ---- 2. Revive SDK direct-load defence ----
        run {
            val loadAd = mutableClassDefBy(REVIVE_AD_VIEW).methods.filter {
                it.name == "loadAd" && it.returnType == "V" &&
                    it.parameterTypes.size == 5 &&
                    it.parameterTypes[0].toString() == "I" &&
                    it.parameterTypes[1].toString() ==
                    "Lcom/reviveadserver/sdk/ReviveAdSize;" &&
                    it.parameterTypes[2].toString() ==
                    "Lcom/reviveadserver/sdk/AdTagType;" &&
                    it.parameterTypes[3].toString() == "Z"
            }.singleOrFail("Hide ads: ReviveAdView.loadAd")
            if (!loadAd.hasMethodRef(REVIVE_SDK, "getConfig") ||
                "ReviveSdk is not initialized" !in loadAd.strings()
            ) {
                throw PatchException("Hide ads: unexpected body in ${loadAd.sig()}")
            }
            val callbackType = loadAd.parameterTypes[4].toString()
            val thisReg = loadAd.thisRegister("Hide ads: ReviveAdView.loadAd")
            val callbackReg = loadAd.argumentRegister(4, "Hide ads: Revive callback")
            val scratch = loadAd.scratchRegisters(4, "Hide ads: ReviveAdView.loadAd")
            val gone = scratch[0]
            val viewCopy = scratch[1]
            val result = scratch[2]
            val code = scratch[3]
            // Complete the callback with the SDK's own NO_FILL error result
            // so any placeholder cleanup waiting on it still runs.
            loadAd.addInstructionsChecked(
                0,
                """
                    const/16 v$gone, 0x8
                    move-object/from16 v$viewCopy, v$thisReg
                    invoke-virtual {v$viewCopy, v$gone}, Landroid/view/View;->setVisibility(I)V
                    move-object/from16 v$viewCopy, v$callbackReg
                    if-eqz v$viewCopy, :zee_revive_done
                    new-instance v$result, Lcom/reviveadserver/sdk/AdResult${'$'}Error;
                    sget-object v$code, Lcom/reviveadserver/sdk/ErrorCode;->NO_FILL:Lcom/reviveadserver/sdk/ErrorCode;
                    const-string v$gone, "Ads hidden"
                    const/4 v$thisReg, 0x0
                    invoke-direct {v$result, v$code, v$gone, v$thisReg}, Lcom/reviveadserver/sdk/AdResult${'$'}Error;-><init>(Lcom/reviveadserver/sdk/ErrorCode;Ljava/lang/String;Ljava/lang/Throwable;)V
                    invoke-interface {v$viewCopy, v$result}, $callbackType->invoke(Ljava/lang/Object;)Ljava/lang/Object;
                    :zee_revive_done
                    return-void
                """.trimIndent()
            )
        }

        // ---- 3. Interstitial helper + AdExperience config ----
        run {
            val selector = namedMethod(
                HELPER, "b", emptyList(), ITEM, "Hide ads: interstitial selector"
            )
            if ("homepage" !in selector.strings() ||
                !selector.hasMethodRef(INTERSTITIAL, "isEnabled")
            ) {
                throw PatchException("Hide ads: unexpected body in ${selector.sig()}")
            }
            val loader = namedMethod(
                HELPER, "c", listOf(CONTEXT), "V", "Hide ads: interstitial loader"
            )
            if (!loader.hasMethodRef(ITEM, "getInterstitial") ||
                !loader.hasMethodRef(INTERSTITIAL, "getAdUnit")
            ) {
                throw PatchException("Hide ads: unexpected body in ${loader.sig()}")
            }
            if (!AccessFlags.STATIC.isSet(loader.accessFlags)) {
                throw PatchException("Hide ads: ${loader.sig()} is not static")
            }
            loader.addInstructionsChecked(0, "return-void")
        }

        namedMethod(ITEM, "getBannerAds", emptyList(), LIST, "Hide ads: getBannerAds")
            .returnEmptyList("Hide ads: getBannerAds")
        namedMethod(ITEM, "getNativeAds", emptyList(), LIST, "Hide ads: getNativeAds")
            .returnEmptyList("Hide ads: getNativeAds")
        namedMethod(INTERSTITIAL, "isEnabled", emptyList(), "Z", "Hide ads: interstitial enabled")
            .returnFalse("Hide ads: interstitial enabled")
        // Sticky HTML ad: every getStickyAds() caller null-checks first
        // (MainPage.onCreate only in 3.8.3), so null is its no-ad shape.
        namedMethod(ITEM, "getStickyAds", emptyList(), STICKY, "Hide ads: getStickyAds")
            .returnNull("Hide ads: getStickyAds")

        // ---- 3b. UMP consent form ----
        run {
            val onCreate = namedMethod(
                MAIN_PAGE, "onCreate", listOf("Landroid/os/Bundle;"), "V",
                "Hide ads: MainPage.onCreate"
            )
            if ("https://aryplus.tv/privacyPolicy" !in onCreate.strings() ||
                !onCreate.hasMethodRef(CONSENT_INFORMATION, "h") ||
                !onCreate.hasMethodRef(CONSENT_FORM, "g")
            ) {
                throw PatchException("Hide ads: unexpected consent anchors in ${onCreate.sig()}")
            }
            val request = namedMethod(
                CONSENT_INFORMATION, "h",
                listOf("[Ljava/lang/String;", CONSENT_LISTENER), "V",
                "Hide ads: ConsentInformation.requestConsentInfoUpdate"
            )
            if ("ConsentInformation" !in request.strings() ||
                !request.hasMethodRef(
                    "Lcom/google/ads/consent/ConsentInformation\$ConsentInfoUpdateTask;",
                    "<init>"
                )
            ) {
                throw PatchException("Hide ads: unexpected body in ${request.sig()}")
            }
            request.addInstructionsChecked(0, "return-void")
            val load = namedMethod(
                CONSENT_FORM, "g", emptyList(), "V", "Hide ads: ConsentForm.load"
            )
            if ("file:///android_asset/consentform.html" !in load.strings()) {
                throw PatchException("Hide ads: unexpected body in ${load.sig()}")
            }
            load.addInstructionsChecked(0, "return-void")
        }

        // ---- 4. IMA providers return null -> content-only playback ----
        for (provider in providerCandidates) {
            val method = methodIn(provider.classType, provider, "Hide ads: IMA provider")
            val reg = method.thisRegister("Hide ads: IMA provider ${provider.classType}")
            method.addInstructionsChecked(
                0,
                """
                    const/4 v$reg, 0x0
                    return-object v$reg
                """.trimIndent()
            )
        }
    }
}
