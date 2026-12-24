package app.morphe.patches.vivaldi

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.rawResourcePatch
import app.morphe.patches.shared.Constants

private val CLEAN_SPEED_DIAL_JSON = """
    {
      "version": "99",
      "children": [
        {
          "name": "Home",
          "title": "Home",
          "children": [
            {
              "name": "vivaldicom",
              "url": "https://vivaldi.com",
              "title": "Vivaldi Browser",
              "description": ""
            },
            {
              "name": "vivaldi-community",
              "url": "https://vivaldi.com",
              "title": "Vivaldi Community",
              "description": ""
            }
          ]
        }
      ]
    }
""".trimIndent()

private val EMPTY_PARTNERS_JSON = """
    {
      "folders": [
        {
          "name": "Bookmarks",
          "guid": "12c04539-d01e-4fd3-9fbf-aa09a91e91ba"
        },
        {
          "name": "SpeedDial",
          "title": "Speed Dial",
          "speeddial": true,
          "guid": "44641543-f123-438f-bc5c-8da7bb7c6819"
        },
        {
          "name": "Home",
          "title": "Home",
          "speeddial": true,
          "guid": "e5c019f8-c8a4-403c-99c8-d3502d7d09b3"
        }
      ],
      "bookmarks": [
        {
          "name": "vivaldicom",
          "thumbnail": "/resources/sd_thumbnails/sd_vivaldi.png",
          "guid": "b095403c-0348-4d47-b03e-c9b408bfc92b",
          "guid2": "d731d41a-9a6f-4b29-bdc0-124a572b768c",
          "favicon": "/resources/favicons/vivaldi_com.png",
          "favicon_url": "https://vivaldi.com/favicon.ico",
          "display_url": "https://vivaldi.com"
        },
        {
          "name": "vivaldi-community",
          "thumbnail": "/resources/sd_thumbnails/sd_vivaldi_community.png",
          "guid": "cbe202d3-71df-4491-a825-448e4d745e43",
          "guid2": "640b55c5-f578-43cb-b7de-7cfecb238095",
          "favicon": "/resources/favicons/vivaldi_net.png",
          "favicon_url": "https://vivaldi.net/favicon.ico",
          "display_url": "https://vivaldi.net"
        }
      ]
    }
""".trimIndent()

private val vivaldiCleanSpeedDialResourcePatch = rawResourcePatch(
    name = "Clean Speed Dial Resource Layer",
    description = "Removes default commercial affiliate bookmarks JSONs while preserving valid partner database schema.",
    default = false,
) {
    compatibleWith(Constants.COMPATIBILITY_VIVALDI)

    execute {
        val bookmarksDir = get("assets/default-bookmarks")
        var resetFiles = 0

        if (bookmarksDir.exists() && bookmarksDir.isDirectory) {
            val specialFiles = setOf("partners.json", "partners-locale-map.json", "fallback-partner-ids.json")
            bookmarksDir.walkTopDown()
                .filter { it.isFile && it.extension == "json" && it.name !in specialFiles }
                .forEach { jsonFile ->
                    jsonFile.writeText(CLEAN_SPEED_DIAL_JSON)
                    resetFiles++
                }

            val partnersFile = get("assets/default-bookmarks/partners.json")
            if (partnersFile.exists() && partnersFile.isFile) {
                partnersFile.writeText(EMPTY_PARTNERS_JSON)
                resetFiles++
            }

            // Audit 1.0.4: partners-locale-map.json and fallback-partner-ids.json
            // are left byte-identical to stock. Emptying them ({}) fed unknown
            // state to native partner-bookmark seeding on fresh profiles; the
            // trimmed partners.json above is what removes the sponsored entries.
        }

        println("[Clean Speed Dial] Sanitized $resetFiles Speed Dial partner/bookmark JSON configs")
    }
}

@Suppress("unused")
val vivaldiCleanSpeedDialPatch = bytecodePatch(
    name = "Clean Speed Dial Bookmarks",
    description = "Removes sponsored commercial affiliate bookmarks, hides the 3-dot customize button on the Start Page.",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_VIVALDI)
    dependsOn(vivaldiCleanSpeedDialResourcePatch)

    execute {
        // Audit 1.1.1: SpeedDialMainView.onInterceptTouchEvent hook
        // removed as proven dead.
        // Hide 3-dot customize button and add button from the Start Page
        // Locates SpeedDialTopLevelManager via unique SharedPreferences change listener signature
        val speedDialManagerMethod = Fingerprint(
            returnType = "V",
            parameters = listOf("Landroid/content/SharedPreferences;", "Ljava/lang/String;"),
            strings = listOf("show_tab_strip", "show_customize_on_startpage", "show_speeddial_on_startpage"),
        ).method

        // Modifies updateButtonsVisibility on SpeedDialTopLevelManager.
        // Audit 1.0.2: in 8.3.4192.96 fields E/F are TopCropImageView/int (iget-object E/F:View
        // would throw NoSuchFieldError on Start Page); customize/add buttons are G/H:View.
        // Audit 1.0.6: verify G/H are View fields at patch time; a rename
        // or type change must fail here, not as runtime NoSuchFieldError
        // on the Start Page (the 1.0.2 failure mode).
        val managerClassDef = speedDialManagerMethod.let {
            Fingerprint(
                definingClass = it.definingClass,
                returnType = "V",
                parameters = listOf("Landroid/content/SharedPreferences;", "Ljava/lang/String;"),
                strings = listOf("show_tab_strip", "show_customize_on_startpage", "show_speeddial_on_startpage"),
            ).originalClassDef
        }
        for (fieldName in listOf("G", "H")) {
            val field = managerClassDef.fields.firstOrNull { it.name == fieldName }
            if (field == null || field.type != "Landroid/view/View;") {
                throw app.morphe.patcher.patch.PatchException(
                    "SpeedDial manager field $fieldName is ${field?.type}, expected Landroid/view/View;",
                )
            }
        }

        Fingerprint(
            definingClass = speedDialManagerMethod.definingClass,
            returnType = "V",
            parameters = listOf("I"),
            strings = listOf("show_customize_on_startpage", "show_add_on_startpage"),
        ).method.addInstructionsWithLabels(
            0,
            """
                const/16 v0, 0x8
                iget-object v1, p0, ${speedDialManagerMethod.definingClass}->G:Landroid/view/View;
                if-eqz v1, :skip_e
                invoke-virtual {v1, v0}, Landroid/view/View;->setVisibility(I)V
                :skip_e
                iget-object v1, p0, ${speedDialManagerMethod.definingClass}->H:Landroid/view/View;
                if-eqz v1, :skip_f
                invoke-virtual {v1, v0}, Landroid/view/View;->setVisibility(I)V
                :skip_f
                return-void
            """,
        )

        println("[Clean Speed Dial] Hidden Speed Dial customization buttons")
    }
}
