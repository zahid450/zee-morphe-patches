package zahid.adm.patches.shared

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.SupportedAbi

// ADM 14.0.44 (versionCode 140044), com.dv.adm. Stock distribution is a split
// set (base + config.arm64_v8a + config.xxhdpi + config.en), so APKS.
// Signer cert SHA-256 verified 2026-12-23 with apksigner on the base APK
// (CN=Albert Gazetdinov; MD5 655368aa01d0b96ca4113e7cfdc92e03 matches Uptodown).
object Constants {
    val COMPATIBILITY_ADM = Compatibility(
        name = "ADM",
        packageName = "com.dv.adm",
        apkFileType = ApkFileType.APKS,
        appIconColor = 0x2E7D32,
        signatures = setOf(
            "6d2d2d6328c597f9a7cd7b42c5fe429d7c6a62a5af427be26db8140a18164ce9"
        ),
        targets = listOf(
            AppTarget(
                version = "14.0.44",
                // Audited stock is the arm64-v8a split set only; a single
                // versionCode claimed every ABI without evidence.
                versionCodes = mapOf(SupportedAbi.ARM64_V8A to 140044)
            )
        )
    )
}
