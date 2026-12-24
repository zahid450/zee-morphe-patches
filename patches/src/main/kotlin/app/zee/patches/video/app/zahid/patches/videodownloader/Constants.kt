/*
 * Zahid Video Downloader Patches. Derived from BlazeFTL FTL-Patches and
 * WaggBR/Wagg13Patch_Morphe, both GPL-3.0. Credit: BlazeFTL, Wagg13.
 * SPDX-License-Identifier: GPL-3.0-only
 */
package app.zahid.patches.videodownloader

import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.SupportedAbi

internal val COMPATIBILITY_VIDEO_DOWNLOADER = Compatibility(
    packageName = "video.downloader.videodownloader",
    name = "Video Downloader",
    appIconColor = 0xE53935,
    targets = listOf(
        AppTarget(
            version = "2.8.0",
            versionCodes = mapOf(SupportedAbi.ARM64_V8A to 180),
        ),
    ),
)
