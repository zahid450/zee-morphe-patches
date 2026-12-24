package zahid.ary.patches.shared

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility

// ARY PLUS 3.8.3, com.release.arylive, versionCode 183, minSdk 24.
// The audited stock is one universal APK (arm64-v8a, armeabi-v7a, x86 and
// x86_64 native libraries in the same file), not an APKS/APKM split set, so
// this declares ApkFileType.APK and the single versionCode for every ABI.
// Signer certificate SHA-256 below was verified with apksigner on the
// genuine stock file; see BUILD-REPORT.md for the cross-checks.
object Constants {
    val COMPATIBILITY_ARY_PLUS = Compatibility(
        name = "ARY PLUS",
        packageName = "com.release.arylive",
        apkFileType = ApkFileType.APK,
        appIconColor = 0x1565C0,
        signatures = setOf(
            "9e913ca5220483a205abc18bf8b6ccfe60b8efd3ddeee3b99de3b649ef0a7bb7"
        ),
        targets = listOf(
            AppTarget(
                version = "3.8.3",
                versionCode = 183,
                minSdk = 24
            )
        )
    )
}
