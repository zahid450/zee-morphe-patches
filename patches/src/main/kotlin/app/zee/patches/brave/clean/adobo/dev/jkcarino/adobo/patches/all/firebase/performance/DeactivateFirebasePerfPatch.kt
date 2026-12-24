// Ported for Zahid Brave Patches from jkennethcarino/adobo (GPL-3.0). Original authors retain copyright.
package zahid.adobo.patches.all.firebase.performance

import app.morphe.patcher.patch.patch
import zahid.adobo.patches.shared.resource.androidManifest
import zahid.adobo.patches.shared.resource.metaData

@Suppress("unused")
val deactivateFirebasePerfPatch = patch(
    name = "Deactivate Firebase Performance Monitoring",
    description = "Deactivates the collection of performance data on app start up time, " +
        "network requests, and other related metrics.",
    default = true,
) {
    compatibleWith(zahid.kveld.patches.shared.Constants.COMPATIBILITY_BRAVE)
    execute {
        androidManifest {
            metaData("firebase_performance_collection_deactivated" to "true")
        }
    }
}
