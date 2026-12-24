package zahid.idm.patches.shared

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.SupportedAbi

// 1DM 20.0 (versionCode 30257) and 21.0 (versionCode 30271),
// idm.internet.download.manager. Stock distributions audited here are
// the arm64-v8a split sets (base + config.arm64_v8a + config.xxhdpi),
// minSdk 32, so APKS with ARM64_V8A-only versionCodes and minSdk = 32
// (1.0.1 narrowing: the 1.0.0 single-int versionCode claimed every ABI).
// Signer cert SHA-256 verified with apksigner on all splits of both
// versions (21.0 on 2026-12-23, 20.0 on 2026-12-24; CN=Vicky Bonick;
// MD5 5cbeb7e13ef520d5d2c12b1ca54afe50 matches Uptodown's published
// certificate signature for 1DM). 20.0 added in 1.0.2 after test-patching
// against genuine 20.0 stock passed; register counts are computed
// dynamically because they differ between the two versions.
object Constants {
    val COMPATIBILITY_IDM = Compatibility(
        name = "1DM",
        packageName = "idm.internet.download.manager",
        apkFileType = ApkFileType.APKS,
        appIconColor = 0x1565C0,
        signatures = setOf(
            "9f48b6b2741fe7e4f78ea7375f469e99086c07f45a6c7f38407f0483d2451ce7"
        ),
        targets = listOf(
            AppTarget(
                version = "20.0",
                versionCodes = mapOf(SupportedAbi.ARM64_V8A to 30257),
                minSdk = 32
            ),
            AppTarget(
                version = "21.0",
                versionCodes = mapOf(SupportedAbi.ARM64_V8A to 30271),
                minSdk = 32
            )
        )
    )
}
