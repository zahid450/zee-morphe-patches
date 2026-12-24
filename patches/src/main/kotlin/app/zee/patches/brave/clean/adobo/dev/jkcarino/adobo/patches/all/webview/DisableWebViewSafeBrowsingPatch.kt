// Ported for Zahid Brave Patches from jkennethcarino/adobo (GPL-3.0). Original authors retain copyright.
package zahid.adobo.patches.all.webview

import app.morphe.patcher.patch.patch
import zahid.adobo.patches.shared.resource.androidManifest
import zahid.adobo.patches.shared.resource.metaData

@Suppress("unused")
val disableWebViewSafeBrowsingPatch = patch(
    name = "Disable Google Safe Browsing in WebView",
    description = "Disables the Google Safe Browsing checks in WebView. " +
        "This doesn't apply to WebView within the SDK Runtime.",
    default = true,
) {
    compatibleWith(zahid.kveld.patches.shared.Constants.COMPATIBILITY_BRAVE)
    execute {
        androidManifest {
            metaData("android.webkit.WebView.EnableSafeBrowsing" to "false")
        }
    }
}
