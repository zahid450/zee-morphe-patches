package app.zee.patches.com.storymatrix.drama

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.patch

/**
 * Diagnostic-only patch for DramaBox 7.4.1.
 *
 * Resolves exact method descriptors from the target APK but does not alter
 * bytecode, subscription state, billing, playback authorization, or DRM.
 * Keep default=false; this is a developer verification aid, not a user feature.
 */
private val dramaBox741AuditCompatibility = Compatibility(
    name = "DramaBox 7.4.1 API Audit",
    packageName = "com.storymatrix.drama",
    apkFileType = ApkFileType.APK,
    appIconColor = 0xE91E63,
    targets = listOf(AppTarget(version = "7.4.1", isExperimental = true)),
)

private data class ApiMethod(
    val owner: String,
    val name: String,
    val returnType: String,
    val parameters: List<String> = emptyList(),
) {
    fun display(): String = "$owner->$name(${parameters.joinToString(",")}):$returnType"
}

@Suppress("unused")
val dramaBox741ApiAuditPatch = patch(
    name = "DramaBox 7.4.1 API Audit",
    description = "Checks exact 7.4.1 method descriptors without changing app behavior.",
    default = false,
) {
    compatibleWith(dramaBox741AuditCompatibility)

    execute {
        val methods = listOf(
            ApiMethod("Lcom/lib/data/Chapter;", "getChapterType", "Ljava/lang/Integer;"),
            ApiMethod("Lcom/lib/data/Chapter;", "getChargeChapter", "Ljava/lang/Boolean;"),
            ApiMethod("Lcom/lib/data/Chapter;", "isCharge", "Ljava/lang/Integer;"),
            ApiMethod("Lcom/lib/data/Chapter;", "isPay", "Ljava/lang/Integer;"),
            ApiMethod("Lcom/lib/data/ChapterInfo;", "getChapterType", "Ljava/lang/Integer;"),
            ApiMethod("Lcom/lib/data/ChapterInfo;", "getPayChapterNum", "Ljava/lang/Integer;"),
            ApiMethod("Lcom/lib/data/ChapterInfo;", "getChargeChapter", "Z"),
            ApiMethod("Lcom/lib/data/ChapterBean;", "isCharge", "I"),
            ApiMethod("Lcom/lib/data/ChapterVo;", "getChapterType", "I"),
            ApiMethod("Lcom/lib/data/ChapterVo;", "getChargeChapter", "Z"),
            ApiMethod("Lcom/lib/data/ChapterList;", "isVip", "Ljava/lang/Integer;"),
            ApiMethod(
                "Lcom/lib/data/ChapterListBeanKt;",
                "isFree",
                "Z",
                listOf("Lcom/lib/data/ChapterBean;"),
            ),
            ApiMethod("Lcom/lib/data/Record;", "isVipType", "Z"),
            ApiMethod("Lcom/lib/data/Section;", "isFree", "Ljava/lang/Integer;"),
            ApiMethod(
                "Lcom/lib/data/SectionKt;",
                "needPay",
                "Z",
                listOf("Lcom/lib/data/Select;"),
            ),
            ApiMethod("Lcom/lib/data/SectionUnlockStatus;", "getValue", "I"),
            ApiMethod("Lcom/lib/data/SubInfoList;", "isVip", "Ljava/lang/Integer;"),
            ApiMethod("Lcom/lib/data/UnlockData;", "isVipTheater", "Ljava/lang/Integer;"),
            ApiMethod("Lcom/lib/data/UnlockStatus;", "getValue", "I"),
            ApiMethod("Lcom/storymatrix/drama/api/login/LoginResult;", "isVip", "Z"),
            ApiMethod("Lcom/storymatrix/drama/api/login/UserInfo;", "isVip", "Z"),
        )

        val missing = mutableListOf<String>()
        for (item in methods) {
            try {
                // Resolve method metadata only; deliberately do not mutate methods.
                Fingerprint(
                    definingClass = item.owner,
                    name = item.name,
                    returnType = item.returnType,
                    parameters = item.parameters,
                ).method
            } catch (error: Exception) {
                missing += "${item.display()} [${error.javaClass.simpleName}]"
            }
        }

        if (missing.isNotEmpty()) {
            throw IllegalStateException(
                "DramaBox 7.4.1 API audit failed. Missing descriptors:\n" +
                    missing.joinToString("\n"),
            )
        }
    }
}
