// Ported for Zahid Brave Patches from jkennethcarino/adobo (GPL-3.0). Original authors retain copyright.
package zahid.adobo.patches.all.firebase.analytics

import app.morphe.patcher.patch.patch
import zahid.adobo.patches.shared.resource.androidManifest
import zahid.adobo.patches.shared.resource.removeProperty
import zahid.adobo.patches.shared.resource.removeUsesPermission

val removeAdsServicesPatch = patch(
    description = "Removes AdServices config and permissions."
) {
    execute {
        androidManifest {
            removeUsesPermission(
                """android\.permission\.ACCESS_ADSERVICES_ATTRIBUTION""",
                """android\.permission\.ACCESS_ADSERVICES_AD_ID""",
            )
            removeProperty(
                """android\.adservices\.AD_SERVICES_CONFIG""",
            )
        }
    }
}
