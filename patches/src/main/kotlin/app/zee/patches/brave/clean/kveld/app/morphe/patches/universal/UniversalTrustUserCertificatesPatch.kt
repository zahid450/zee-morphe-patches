// Ported for Zahid Brave Patches from kveld9/kveld-morphe-patches (GPL-3.0). Original authors retain copyright.
package zahid.kveld.patches.universal

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.resourcePatch
import zahid.kveld.patches.shared.ANDROID_XML_NAMESPACE
import org.w3c.dom.Document
import org.w3c.dom.Element

private const val NETWORK_SECURITY_CONFIG_ATTR = "networkSecurityConfig"
private const val NETWORK_SECURITY_CONFIG_TAG = "network-security-config"
private const val BASE_CONFIG_TAG = "base-config"
private const val DOMAIN_CONFIG_TAG = "domain-config"
private const val TRUST_ANCHORS_TAG = "trust-anchors"
private const val CERTIFICATES_TAG = "certificates"
private const val CERTIFICATES_SOURCE_ATTR = "src"
private const val OVERRIDE_PINS_ATTR = "overridePins"
private const val SOURCE_SYSTEM = "system"
private const val SOURCE_USER = "user"

/**
 * Lets an app trust certificate authorities the user installed in Android's settings.
 *
 * An app's network security config is a resource XML named by the manifest's
 * `android:networkSecurityConfig`; by default only system CAs are trusted there. This patch adds
 * `<certificates src="user" overridePins="true"/>` to every set of trust anchors, so tools like
 * mitmproxy can read the app's traffic.
 *
 * Universal because the anchor is the resource structure, not obfuscated bytecode: any app with a
 * network security config is reached the same way. It fails loud when the app has none.
 */
@Suppress("unused")
val universalTrustUserCertificatesPatch = resourcePatch(
    name = "Trust User Certificates (Universal)",
    description = "Makes the app trust certificate authorities you install, so a proxy can read " +
        "its traffic. Anyone who can add a certificate to your phone can too. Use it only on a " +
        "test phone.",
    default = false,
) {
    // Universal patch: applies to any target APK in Morphe Manager / CLI (no compatibleWith)

    execute {
        val manifest = get("AndroidManifest.xml")
        if (!manifest.exists()) {
            throw PatchException("[Trust User Certificates] This APK has no AndroidManifest.xml. Nothing was changed.")
        }
        val reference = document(manifest.absolutePath).use { manifestDoc ->
            val application = manifestDoc.getElementsByTagName("application").item(0) as? Element
                ?: throw PatchException("[Trust User Certificates] The manifest has no application element. Nothing was changed.")
            (
                application.getAttributeNS(ANDROID_XML_NAMESPACE, NETWORK_SECURITY_CONFIG_ATTR)
                    .ifEmpty { application.getAttribute("android:$NETWORK_SECURITY_CONFIG_ATTR") }
                ).trim()
        }

        if (reference.isEmpty()) {
            throw PatchException(
                "[Trust User Certificates] The manifest names no network security config, so there are no " +
                    "trust anchors to extend. Nothing was changed.",
            )
        }

        val resourcePath = resourcePathFor(reference)
        decode("res/xml*")
        val configFile = get(resourcePath)
        if (!configFile.exists()) {
            throw PatchException(
                "[Trust User Certificates] The network security config $reference ($resourcePath) isn't in the " +
                    "APK. Nothing was changed.",
            )
        }

        val anchorSets = document(configFile.absolutePath).use { configDoc ->
            val count = userTrustedAnchorSets(configDoc)
            if (count == 0) {
                throw PatchException(
                    "[Trust User Certificates] The network security config has no trust anchors to extend. " +
                        "Nothing was changed.",
                )
            }
            count
        }

        println(
            "[Trust User Certificates] Added the user's certificates to $anchorSets set(s) of trust " +
                "anchors in $resourcePath. Install a CA in Android settings for it to be trusted.",
        )
    }
}

/**
 * Turns a manifest reference such as `@xml/u` into the decoded resource path `res/xml/u.xml`.
 * Throws when the reference isn't a plain XML resource reference.
 */
private fun resourcePathFor(reference: String): String {
    if (!reference.startsWith("@xml/")) {
        // A raw resource id can't be resolved to its file name from the manifest alone; refuse loudly.
        throw PatchException(
            "[Trust User Certificates] The manifest's network security config $reference isn't an @xml/ " +
                "reference this patch can resolve. Nothing was changed.",
        )
    }
    return "res/xml/${reference.removePrefix("@xml/")}.xml"
}

/**
 * Adds the user's certificates, with pins overridden, to every set of trust anchors in [config],
 * and returns how many anchor sets now include them. A base config without anchors gets the
 * system's first, the platform default, so the user's certificates sit beside them.
 */
private fun userTrustedAnchorSets(config: Document): Int {
    val root = config.documentElement
        ?: throw PatchException("[Trust User Certificates] The network security config has no root element. Nothing was changed.")
    if (root.tagName != NETWORK_SECURITY_CONFIG_TAG) {
        throw PatchException(
            "[Trust User Certificates] $NETWORK_SECURITY_CONFIG_TAG expected, found <${root.tagName}>. Nothing was changed.",
        )
    }

    val base = root.child(BASE_CONFIG_TAG)
        ?: config.createElement(BASE_CONFIG_TAG).also { root.insertBefore(it, root.firstChild) }
    if (base.child(TRUST_ANCHORS_TAG) == null) {
        base.appendChild(
            config.createElement(TRUST_ANCHORS_TAG).apply {
                appendChild(config.certificates(SOURCE_SYSTEM))
            },
        )
    }

    val scopes = listOf(base) + root.elements(DOMAIN_CONFIG_TAG)
    val anchorSets = scopes.flatMap { scope -> scope.elements(TRUST_ANCHORS_TAG) }

    for (anchors in anchorSets) {
        val user = anchors.elements(CERTIFICATES_TAG)
            .firstOrNull { it.getAttribute(CERTIFICATES_SOURCE_ATTR) == SOURCE_USER }
            ?: config.certificates(SOURCE_USER).also { anchors.appendChild(it) }
        user.setAttribute(OVERRIDE_PINS_ATTR, "true")
    }
    return anchorSets.size
}

private fun Document.certificates(source: String): Element =
    createElement(CERTIFICATES_TAG).apply { setAttribute(CERTIFICATES_SOURCE_ATTR, source) }

private fun Element.child(tag: String): Element? =
    childNodes.elements().firstOrNull { it.tagName == tag }

private fun Element.elements(tag: String): List<Element> =
    getElementsByTagName(tag).elements()

private fun org.w3c.dom.NodeList.elements(): List<Element> =
    (0 until length).mapNotNull { item(it) as? Element }
