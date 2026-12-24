// Ported for Zahid Brave Patches from jkennethcarino/adobo (GPL-3.0). Original authors retain copyright.
package zahid.adobo.patches.all.firebase.analytics

import app.morphe.patcher.patch.patch
import zahid.adobo.patches.shared.resource.androidManifest
import zahid.adobo.patches.shared.resource.removeReceiver
import zahid.adobo.patches.shared.resource.removeService

val removeAppMeasurementPatch = patch(
    description = "Removes App Measurement's broadcast receivers and services."
) {
    execute {
        androidManifest {
            removeReceiver("""com\.google\.android\.gms\.measurement\..+Receiver$""")
            removeService("""com\.google\.android\.gms\.measurement\..+Service$""")
        }
    }
}
