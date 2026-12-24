package zahid.idm.patches.ads

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.classDefForEach
import app.morphe.patcher.patch.mutableClassDefBy
import app.morphe.patcher.patch.patch
import app.template.patches.shared.addInstructionsChecked
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference
import zahid.idm.patches.shared.Constants.COMPATIBILITY_IDM
import zahid.idm.patches.shared.argumentRegister
import zahid.idm.patches.shared.builderInstructions
import zahid.idm.patches.shared.constLiteral
import zahid.idm.patches.shared.hasMethodRef
import zahid.idm.patches.shared.methodRefs
import zahid.idm.patches.shared.registerCountOrFail
import zahid.idm.patches.shared.replaceConst
import zahid.idm.patches.shared.requireRegisterFits4Bit
import zahid.idm.patches.shared.scratchRegister
import zahid.idm.patches.shared.sig
import zahid.idm.patches.shared.singleOrFail
import zahid.idm.patches.shared.strings
import zahid.idm.patches.shared.thisRegister

// 1DM 20.0/21.0 ad surfaces (dex audit 2026-12-23, AUDIT.md; 1.0.2
// register counts computed dynamically, see Helpers.kt):
//  - MyAppCompatActivity.initializeConsentAndAds(Runnable)Z: returns true
//    only when it starts the async Appodeal consent request; the Runnable
//    then runs later via initializeAdsAndRun's tail. On the false path the
//    caller runs the Runnable itself (MainActivity) or loadBannerAd()
//    (BrowserActivity/onPostCreate). So the safe hook is an immediate
//    `return false` WITHOUT running the Runnable and without
//    startBannerManager() -- exactly the stock false path minus banner.
//  - MyAppCompatActivity.initializeAdsAndRun(Runnable)V: Appodeal/Smaato/
//    Amazon init; its tail runs the Runnable if non-null, so the hook
//    preserves that: run Runnable, return.
//  - showBannerAd()/showBannerAdIfNecessary() both delegate to the banner
//    poster in Lidm/.../t;; no-op both. isShowBanner() const-true
//    overrides in MainActivity/TorrentDetails/BrowserActivity -> false
//    (base class is already false), which also stops startBannerManager.
//  - Interstitial: the Lidm/.../t; method calling Appodeal.show +
//    DTBAdInterstitial.show takes a continuation object whose run() is
//    called on every no-ad path and via ad-close callbacks otherwise;
//    the hook runs it and returns.
//  - Duplicate init managers: the Appodeal manager (Appodeal.initialize +
//    setBannerCallbacks, params (MyAppCompatActivity, manager)) and the
//    Smaato manager (SmaatoSdk.init, same params). The Appodeal one first
//    stores its manager field (used by its callbacks), so return is
//    inserted after that store; the Smaato one returns immediately.
//  - House promo: Lidm/.../BannerView.onFinishInflate only sets up the
//    "1DM+: Fastest download manager" promo (views/text/timer), so hide
//    the view (GONE) and return; the t; BannerInfo builder for the
//    "Install 1DM+" card returns null (every caller null-checks it).
//  - Remote banner (1.0.1 re-audit, missed in 1.0.0): the remote-config
//    flag-false branch bypasses every hook above. BrowserApp init and
//    the remote-sync path in t; call BannerManager.load(Z) (fills the
//    banner list from the synced banner_details DB), MyAppCompatActivity
//    .onResume calls BannerManager.resume() (timer -> postAd), and
//    Lacr/.../BannerView.onFinishInflate -> setupAdView() ->
//    setAd(null, getCurrentAd()) displays it (plus Amazon backfill).
//    load alone is not enough (a preserved-data install already has
//    banner_details rows and resume() would still post), so load(Z),
//    resume() and setAd(Integer, BannerInfo) are all hooked; setAd
//    also hides the view so no empty strip is left.
//  - Tab-switch banner (1.0.1): TabsManager.switchToTab calls the t;
//    banner poster (Activity, View)V directly at 3 sites, bypassing
//    showBannerAd/isShowBanner. The poster gates on the config flag +
//    "AppodealNetwork" and posts Li/a5; (Appodeal.show). showBannerAd
//    delegates to the same poster; it is void with no callback, so
//    no-oping the poster breaks no continuation.
//  - AmazonService.start(Z) (1.0.1 hardening): also called from
//    ActivityLifecycleListener.onStateChanged, not only from the hooked
//    initializeAdsAndRun, so it is no-oped directly. Li/sa2; was
//    checked and deliberately not hooked: no Appodeal/Smaato/Amazon/
//    BannerManager references, several stub methods.

private const val MY_APP = "Lacr/browser/lightning/activity/MyAppCompatActivity;"
// The shared utility class holding the banner poster, interstitial show,
// house-promo builder and limits builder is obfuscated differently per
// version (21.0: Lidm/internet/download/manager/t;; 20.0: Li/x73;), so it
// is discovered from showBannerAd's delegate below, never hardcoded.

@Suppress("unused")
val disableAdsPatch = patch(
    name = "Disable ads",
    description = "Skip 1DM's consent/Appodeal/Smaato/Amazon ad init, banner " +
        "(including the remote-config banner and browser tab-switch banner) " +
        "and interstitial display, and the 1DM+ house promo banner/card.",
    default = true
) {
    compatibleWith(COMPATIBILITY_IDM)

    execute {
        // ---- 1. MyAppCompatActivity consent/init/banner entry points ----
        val myApp = mutableClassDefBy(MY_APP)
        fun myAppMethod(name: String, params: List<String>, returnType: String) =
            myApp.methods.filter {
                it.name == name &&
                    it.parameterTypes.map { p -> p.toString() } == params &&
                    it.returnType == returnType
            }.singleOrFail("Disable ads: $MY_APP->$name")

        run {
            val method = myAppMethod(
                "initializeConsentAndAds", listOf("Ljava/lang/Runnable;"), "Z"
            )
            if (!method.hasMethodRef(
                    "Lcom/appodeal/consent/ConsentManager;", "requestConsentInfoUpdate"
                ) || !method.hasMethodRef(MY_APP, "startBannerManager")
            ) {
                throw PatchException("Disable ads: unexpected body in ${method.sig()}")
            }
            // Verified dead local (below the parameter block). Return
            // false; caller runs the Runnable / loadBannerAd fallback
            // itself (stock contract).
            val scratch = method.scratchRegister("Disable ads: initializeConsentAndAds")
            method.addInstructionsChecked(
                0,
                """
                    const/4 v$scratch, 0x0
                    return v$scratch
                """.trimIndent()
            )
        }

        run {
            val method = myAppMethod(
                "initializeAdsAndRun", listOf("Ljava/lang/Runnable;"), "V"
            )
            if (!method.hasMethodRef("Lcom/appodeal/ads/Appodeal;", "initialize") ||
                !method.hasMethodRef("Lcom/appodeal/ads/Appodeal;", "cache")
            ) {
                throw PatchException("Disable ads: unexpected body in ${method.sig()}")
            }
            // Runnable register computed from the actual register count
            // (21.0: v10 of 11; 20.0: v9 of 10). /range form so the
            // register number is never limited to a 4-bit operand.
            val runnable = method.argumentRegister(0, "Disable ads: initializeAdsAndRun")
            // Preserve the stock tail contract: run the Runnable if present.
            method.addInstructionsChecked(
                0,
                """
                    if-eqz v$runnable, :zee_skip
                    invoke-interface/range {v$runnable .. v$runnable}, Ljava/lang/Runnable;->run()V
                    :zee_skip
                    return-void
                """.trimIndent()
            )
        }

        // Discover the banner poster (and its utility class) from the
        // showBannerAd/showBannerAdIfNecessary delegates; both must agree.
        var posterClass: String? = null
        var posterName: String? = null
        for (name in listOf("showBannerAd", "showBannerAdIfNecessary")) {
            val method = myAppMethod(name, emptyList(), "V")
            val delegate = method.methodRefs().filter {
                it.parameterTypes.map { p -> p.toString() } ==
                    listOf("Landroid/app/Activity;", "Landroid/view/View;") &&
                    it.returnType == "V"
            }.singleOrFail("Disable ads: $name banner-poster delegate")
            if (posterClass == null) {
                posterClass = delegate.definingClass
                posterName = delegate.name
            } else if (posterClass != delegate.definingClass || posterName != delegate.name) {
                throw PatchException(
                    "Disable ads: $name delegates to ${delegate.definingClass}->${delegate.name}, " +
                        "expected $posterClass->$posterName"
                )
            }
            method.addInstructionsChecked(0, "return-void")
        }
        val utilityClass = posterClass
            ?: throw PatchException("Disable ads: banner poster class not discovered")
        val bannerPosterName = posterName
            ?: throw PatchException("Disable ads: banner poster name not discovered")

        // ---- 2. isShowBanner() const-true overrides -> false ----
        for (classType in listOf(
            "Lidm/internet/download/manager/MainActivity;",
            "Lidm/internet/download/manager/TorrentDetails;",
            "Lacr/browser/lightning/activity/BrowserActivity;"
        )) {
            val method = mutableClassDefBy(classType).methods.filter {
                it.name == "isShowBanner" && it.parameterTypes.isEmpty() &&
                    it.returnType == "Z"
            }.singleOrFail("Disable ads: $classType isShowBanner")
            val insns = method.builderInstructions()
            if (insns.size != 2 || insns[0].constLiteral() != 1L ||
                insns[1].opcode != Opcode.RETURN
            ) {
                throw PatchException(
                    "Disable ads: ${method.sig()} is not the expected const-true body " +
                        "(${insns.size} insns)"
                )
            }
            method.replaceConst(0, 1, 0, "Disable ads: $classType isShowBanner true->false")
        }

        // ---- 3. t; interstitial show + house-promo BannerInfo builder ----
        val tClass = mutableClassDefBy(utilityClass)
        run {
            val candidates = tClass.methods.filter { method ->
                method.parameterTypes.size == 3 && method.returnType == "V" &&
                    method.hasMethodRef("Lcom/appodeal/ads/Appodeal;", "show") &&
                    method.hasMethodRef("Lcom/amazon/device/ads/DTBAdInterstitial;", "show")
            }
            val method = candidates.singleOrFail("Disable ads: $utilityClass interstitial show method")
            val params = method.parameterTypes.map { it.toString() }
            if (params[0] != MY_APP) {
                throw PatchException("Disable ads: unexpected interstitial params $params")
            }
            // Continuation: third param type, whose run()V the stock body
            // calls on every no-ad path.
            val continuation = params[2]
            // Explicit proto check (1.0.1 hardening): run()V, not any run.
            val runsContinuation = method.methodRefs().any {
                it.definingClass == continuation && it.name == "run" &&
                    it.parameterTypes.isEmpty() && it.returnType == "V"
            }
            if (!runsContinuation) {
                throw PatchException(
                    "Disable ads: interstitial continuation $continuation has no run()V call in ${method.sig()}"
                )
            }
            val continuationReg =
                method.argumentRegister(2, "Disable ads: interstitial continuation")
            method.addInstructionsChecked(
                0,
                """
                    if-eqz v$continuationReg, :zee_skip
                    invoke-virtual/range {v$continuationReg .. v$continuationReg}, $continuation->run()V
                    :zee_skip
                    return-void
                """.trimIndent()
            )
        }
        run {
            val promoTitle = "Install <b>1DM+</b> for an Ad free experience " +
                "and support developement of the app"
            val candidates = tClass.methods.filter { method ->
                method.parameterTypes.isEmpty() &&
                    method.returnType == "Lcom/aspsine/multithreaddownload/core/BannerInfo;" &&
                    promoTitle in method.strings()
            }
            val method = candidates.singleOrFail("Disable ads: $utilityClass house-promo BannerInfo builder")
            val scratch = method.scratchRegister("Disable ads: house-promo BannerInfo builder")
            // All callers null-check the result (verified in audit).
            method.addInstructionsChecked(
                0,
                """
                    const/4 v$scratch, 0x0
                    return-object v$scratch
                """.trimIndent()
            )
        }

        // ---- 4. House promo BannerView.onFinishInflate -> GONE + return ----
        run {
            val classType = "Lidm/internet/download/manager/BannerView;"
            val method = mutableClassDefBy(classType).methods.filter {
                it.name == "onFinishInflate" && it.parameterTypes.isEmpty() &&
                    it.returnType == "V"
            }.singleOrFail("Disable ads: $classType onFinishInflate")
            if ("1DM+: Fastest download manager (<b>\$1.99</b>)" !in method.strings()) {
                throw PatchException("Disable ads: promo string not in ${method.sig()}")
            }
            val insns = method.builderInstructions()
            val firstRef = (insns.firstOrNull() as? ReferenceInstruction)?.reference
                as? MethodReference
            if (insns.firstOrNull()?.opcode != Opcode.INVOKE_SUPER ||
                firstRef?.definingClass != "Landroid/view/View;" ||
                firstRef.name != "onFinishInflate"
            ) {
                throw PatchException("Disable ads: unexpected prologue in ${method.sig()}")
            }
            val self = method.requireRegisterFits4Bit(
                method.thisRegister("Disable ads: BannerView.onFinishInflate"),
                "Disable ads: BannerView.onFinishInflate this"
            )
            val scratch = method.scratchRegister("Disable ads: BannerView.onFinishInflate")
            // Body is promo-only (find promo views, set text, start timer);
            // hide the whole view instead of letting layout defaults show.
            method.addInstructionsChecked(
                0,
                """
                    const/16 v$scratch, 0x8
                    invoke-virtual {v$self, v$scratch}, Landroid/view/View;->setVisibility(I)V
                    return-void
                """.trimIndent()
            )
        }

        // ---- 5. Duplicate Appodeal / Smaato init managers ----
        data class InitSite(val classType: String, val methodName: String, val params: List<String>)
        val appodealSites = mutableListOf<InitSite>()
        val smaatoSites = mutableListOf<InitSite>()
        classDefForEach { classDef ->
            if (!classDef.type.startsWith("Li/")) return@classDefForEach
            for (method in classDef.methods) {
                val params = method.parameterTypes.map { it.toString() }
                if (params.size != 2 || params[0] != MY_APP || method.returnType != "V") continue
                when {
                    method.hasMethodRef("Lcom/appodeal/ads/Appodeal;", "initialize") &&
                        method.hasMethodRef("Lcom/appodeal/ads/Appodeal;", "setBannerCallbacks") ->
                        appodealSites += InitSite(classDef.type, method.name, params)
                    method.hasMethodRef("Lcom/smaato/sdk/core/SmaatoSdk;", "init") ->
                        smaatoSites += InitSite(classDef.type, method.name, params)
                }
            }
        }
        run {
            val site = appodealSites.singleOrFail("Disable ads: Appodeal manager init method")
            val method = mutableClassDefBy(site.classType).methods.filter {
                it.name == site.methodName &&
                    it.parameterTypes.map { p -> p.toString() } == site.params &&
                    it.returnType == "V"
            }.singleOrFail("Disable ads: Appodeal manager init lookup")
            val insns = method.builderInstructions()
            // Expected prologue: const-string "AppodealNetwork";
            // iput-object <manager param>, this, <own field of param type>.
            val firstString = ((insns.getOrNull(0) as? ReferenceInstruction)?.reference
                as? StringReference)?.string
            val storeField = (insns.getOrNull(1) as? ReferenceInstruction)?.reference
                as? FieldReference
            if (insns.getOrNull(0)?.opcode != Opcode.CONST_STRING ||
                firstString != "AppodealNetwork" ||
                insns.getOrNull(1)?.opcode != Opcode.IPUT_OBJECT ||
                storeField?.definingClass != site.classType ||
                storeField.type != site.params[1]
            ) {
                throw PatchException("Disable ads: unexpected prologue in ${method.sig()}")
            }
            // Keep the manager-field store (callbacks read it), skip init.
            method.addInstructionsChecked(2, "return-void")
        }
        run {
            val site = smaatoSites.singleOrFail("Disable ads: Smaato manager init method")
            val method = mutableClassDefBy(site.classType).methods.filter {
                it.name == site.methodName &&
                    it.parameterTypes.map { p -> p.toString() } == site.params &&
                    it.returnType == "V"
            }.singleOrFail("Disable ads: Smaato manager init lookup")
            method.addInstructionsChecked(0, "return-void")
        }

        // ---- 6. Remote banner + tab-switch poster + Amazon start (1.0.1) ----
        run {
            val bannerManager = "Lacr/browser/lightning/view/BannerManager;"
            val clazz = mutableClassDefBy(bannerManager)
            // return-void hooks use no registers, so no register count
            // is checked (20.0 load has 3, 21.0 has 4); the body-shape
            // checks below are what keep a different build failing loudly.
            fun managerMethod(name: String, params: List<String>) =
                clazz.methods.filter {
                    it.name == name &&
                        it.parameterTypes.map { p -> p.toString() } == params &&
                        it.returnType == "V"
                }.singleOrFail("Disable ads: $bannerManager->$name").also { method ->
                    method.registerCountOrFail("Disable ads: $bannerManager->$name")
                }
            // load(Z): fills bannerInfoList from t; (synced banner_details
            // + house promo builder). Callers: BrowserApp lambda$initApp$3
            // and the t; remote-sync method. Void, no continuation.
            val load = managerMethod("load", listOf("Z"))
            if (load.methodRefs().none {
                    it.definingClass == utilityClass &&
                        it.returnType == "Ljava/util/ArrayList;"
                }
            ) {
                throw PatchException("Disable ads: unexpected body in ${load.sig()}")
            }
            load.addInstructionsChecked(0, "return-void")
            // resume(): schedules the postAd timer. Callers:
            // MyAppCompatActivity.onResume (remote-config flag-false
            // branch) and BrowserApp lambda$initApp$2. Void.
            val resume = managerMethod("resume", emptyList())
            if (!resume.hasMethodRef("Ljava/util/Timer;", "schedule")) {
                throw PatchException("Disable ads: unexpected body in ${resume.sig()}")
            }
            resume.addInstructionsChecked(0, "return-void")
        }
        run {
            // Lacr BannerView.setAd(Integer, BannerInfo): private.
            // Displays the remote banner and does the Amazon
            // backfill (getBannerBackfillAd). Callers: setupAdView()
            // (from onFinishInflate, setAd(null, getCurrentAd())) and
            // onAdReceived. Hide GONE + return so no empty strip remains.
            val classType = "Lacr/browser/lightning/view/BannerView;"
            val method = mutableClassDefBy(classType).methods.filter {
                it.name == "setAd" &&
                    it.parameterTypes.map { p -> p.toString() } == listOf(
                        "Ljava/lang/Integer;",
                        "Lcom/aspsine/multithreaddownload/core/BannerInfo;"
                    ) &&
                    it.returnType == "V"
            }.singleOrFail("Disable ads: $classType setAd")
            if (!method.hasMethodRef(
                    "Lidm/internet/download/manager/amazon/AmazonService;",
                    "getBannerBackfillAd"
                )
            ) {
                throw PatchException("Disable ads: unexpected body in ${method.sig()}")
            }
            val self = method.requireRegisterFits4Bit(
                method.thisRegister("Disable ads: BannerView.setAd"),
                "Disable ads: BannerView.setAd this"
            )
            val scratch = method.scratchRegister("Disable ads: BannerView.setAd")
            method.addInstructionsChecked(
                0,
                """
                    const/16 v$scratch, 0x8
                    invoke-virtual {v$self, v$scratch}, Landroid/view/View;->setVisibility(I)V
                    return-void
                """.trimIndent()
            )
        }
        run {
            // Banner poster (static (Activity, View)V, discovered from
            // showBannerAd above): gates on the config flag +
            // "AppodealNetwork", posts a Runnable (Appodeal.show; the
            // runnable class is obfuscated per version, so it is not
            // named here). Direct callers: TabsManager.switchToTab
            // (3 sites) plus showBannerAd/showBannerAdIfNecessary.
            // Void, no callback/continuation expected by any caller.
            val candidates = tClass.methods.filter { method ->
                method.name == bannerPosterName &&
                    method.parameterTypes.map { it.toString() } == listOf(
                        "Landroid/app/Activity;", "Landroid/view/View;"
                    ) &&
                    method.returnType == "V" &&
                    "AppodealNetwork" in method.strings() &&
                    (method.hasMethodRef("Landroid/view/View;", "post") ||
                        method.hasMethodRef("Landroid/app/Activity;", "runOnUiThread"))
            }
            val method = candidates.singleOrFail("Disable ads: $utilityClass banner poster")
            if (!AccessFlags.STATIC.isSet(method.accessFlags)) {
                throw PatchException("Disable ads: banner poster ${method.sig()} is not static")
            }
            method.registerCountOrFail("Disable ads: banner poster")
            method.addInstructionsChecked(0, "return-void")
        }
        run {
            // AmazonService.start(Z): callers are the hooked
            // initializeAdsAndRun and ActivityLifecycleListener
            // .onStateChanged (unhooked), so no-op it directly. Void.
            val classType = "Lidm/internet/download/manager/amazon/AmazonService;"
            val method = mutableClassDefBy(classType).methods.filter {
                it.name == "start" &&
                    it.parameterTypes.map { p -> p.toString() } == listOf("Z") &&
                    it.returnType == "V"
            }.singleOrFail("Disable ads: $classType start")
            if (!method.hasMethodRef(classType, "stop")) {
                throw PatchException("Disable ads: unexpected body in ${method.sig()}")
            }
            method.registerCountOrFail("Disable ads: AmazonService.start")
            method.addInstructionsChecked(0, "return-void")
        }
    }
}
