package app.template.patches.shared

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility

// Trimmed Beeper-only Constants for Zahid Beeper Patches 1.0.0 (manual route B).
// Derived from Heval's Morphe Patches COMPATIBILITY_BEEPER (GPL-3.0, credit Heval/heval99),
// retargeted 2026-12-23 to Beeper 4.70.2. Signer/appIconColor/APKM kept from upstream.
object Constants {
    val COMPATIBILITY_BEEPER = Compatibility(
        name = "Beeper",
        packageName = "com.beeper.android",
        apkFileType = ApkFileType.APKM,
        appIconColor = 0x1F6FEB,
        signatures = setOf("786f42f5e93e8a7c111fde4eab018ab490666dedcda7cce4bc7006f52a6f31f8"), // O=Beeper
        targets = listOf(AppTarget(version = "4.70.2", versionCode = 1744169600))
    )
}
