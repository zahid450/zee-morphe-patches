// Ported for Zahid Brave Patches from BlazeFTL/FTL-Patches (Codeberg) (GPL-3.0). Original authors retain copyright.
package zahid.blaze.patches.removeadslite.ads.admob

import zahid.blaze.util.returnEarly
import app.morphe.patcher.patch.BytecodePatchContext

internal fun BytecodePatchContext.applyGoogleAdMobPatch() = buildList {
    setOf(
        abstractAdViewAdapterFingerprints,
        mediationFingerprints,
    ).flatten().forEach { fingerprint ->
        runCatching {
            fingerprint.method.returnEarly()
        }.also(::add)
    }

    setOf(
        AdLoadFingerprint,
        AdLoaderLoadAdFingerprint,
        ShowFingerprint,
    ).forEach { fingerprint ->
        runCatching {
            fingerprint.matchAll().forEach { match ->
                match.method.returnEarly()
            }
        }.also(::add)
    }

    setOf(
        AppOpenAdLoadFingerprint,
        BaseAdViewFingerprint,
        BannerAdFingerprint,
    ).forEach { fingerprint ->
        runCatching {
            fingerprint.method.returnEarly()
        }.also(::add)
    }
}
