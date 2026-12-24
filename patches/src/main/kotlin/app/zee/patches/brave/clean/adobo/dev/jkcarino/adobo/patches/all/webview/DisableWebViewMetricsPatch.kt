// Ported for Zahid Brave Patches from jkennethcarino/adobo (GPL-3.0). Original authors retain copyright.
package zahid.adobo.patches.all.webview

import app.morphe.patcher.patch.patch
import zahid.adobo.patches.shared.resource.androidManifest
import zahid.adobo.patches.shared.resource.metaData

@Suppress("unused")
val disableWebViewMetricsPatch = patch(
    name = "Disable metrics collection in WebView",
    description = "Disables the collection of diagnostic data or usage statistics " +
        "that are sent to Google.",
    default = true,
) {
    compatibleWith(zahid.kveld.patches.shared.Constants.COMPATIBILITY_BRAVE)
    execute {
        androidManifest {
            metaData("android.webkit.WebView.MetricsOptOut" to "true")
        }
    }
}
