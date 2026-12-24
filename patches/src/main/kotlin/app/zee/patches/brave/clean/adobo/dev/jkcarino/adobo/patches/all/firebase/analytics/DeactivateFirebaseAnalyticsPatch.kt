// Ported for Zahid Brave Patches from jkennethcarino/adobo (GPL-3.0). Original authors retain copyright.
package zahid.adobo.patches.all.firebase.analytics

import app.morphe.patcher.patch.patch
import zahid.adobo.patches.shared.resource.androidManifest
import zahid.adobo.patches.shared.resource.metaData

@Suppress("unused")
val deactivateFirebaseAnalyticsPatch = patch(
    name = "Deactivate Firebase Analytics",
    description = "Deactivates Firebase Analytics and removes its associated " +
        "broadcast receivers and services.",
    default = true,
) {
    compatibleWith(zahid.kveld.patches.shared.Constants.COMPATIBILITY_BRAVE)
    dependsOn(
        removeAdsServicesPatch,
        removeAdvertisingIdPatch,
        removeAppMeasurementPatch,
        removeGoogleAnalyticsPatch,
    )

    execute {
        androidManifest {
            metaData("firebase_analytics_collection_deactivated" to "true")
        }
    }
}
