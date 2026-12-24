package zahid.ary.patches.pairip

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.mutableClassDefBy
import app.template.patches.shared.addInstructionsChecked
import zahid.ary.patches.shared.Constants.COMPATIBILITY_ARY_PLUS
import zahid.ary.patches.shared.hasMethodRef
import zahid.ary.patches.shared.sig
import zahid.ary.patches.shared.singleOrFail

// ARY PLUS 3.8.3 PairIP audit:
//  - Manifest application class is com.pairip.application.Application and
//    LicenseActivity is declared; there is no libpairipcore.so in the APK.
//  - com.pairip.application.Application.attachBaseContext(Context) calls
//    LicenseClient.checkLicense(Context) before super.attachBaseContext.
//  - LicenseContentProvider.onCreate() also calls the same central method.
// Returning immediately from checkLicense therefore skips the Play license
// dialog path for a re-signed sideload build without touching app startup
// code. The caller anchors are verified before the hook is inserted; a
// different PairIP shape fails loudly instead of silently doing nothing.

private const val PAIRIP_APPLICATION = "Lcom/pairip/application/Application;"
private const val LICENSE_CLIENT = "Lcom/pairip/licensecheck/LicenseClient;"
private const val LICENSE_PROVIDER = "Lcom/pairip/licensecheck/LicenseContentProvider;"
private const val CONTEXT = "Landroid/content/Context;"

@Suppress("unused")
val bypassPairIpPatch = bytecodePatch(
    name = "Bypass PairIP license check",
    description = "Skips PairIP / Play license dialog so resigned sideload builds can open.",
    default = true
) {
    compatibleWith(COMPATIBILITY_ARY_PLUS)

    execute {
        val application = mutableClassDefBy(PAIRIP_APPLICATION)
        val attach = application.methods.filter {
            it.name == "attachBaseContext" &&
                it.parameterTypes.map { p -> p.toString() } == listOf(CONTEXT) &&
                it.returnType == "V"
        }.singleOrFail("Bypass PairIP: Application.attachBaseContext")
        if (!attach.hasMethodRef(LICENSE_CLIENT, "checkLicense")) {
            throw PatchException(
                "Bypass PairIP: ${attach.sig()} does not call LicenseClient.checkLicense"
            )
        }

        val provider = mutableClassDefBy(LICENSE_PROVIDER)
        val onCreate = provider.methods.filter {
            it.name == "onCreate" && it.parameterTypes.isEmpty() && it.returnType == "Z"
        }.singleOrFail("Bypass PairIP: LicenseContentProvider.onCreate")
        if (!onCreate.hasMethodRef(LICENSE_CLIENT, "checkLicense")) {
            throw PatchException(
                "Bypass PairIP: ${onCreate.sig()} does not call LicenseClient.checkLicense"
            )
        }

        val checkLicense = mutableClassDefBy(LICENSE_CLIENT).methods.filter {
            it.name == "checkLicense" &&
                it.parameterTypes.map { p -> p.toString() } == listOf(CONTEXT) &&
                it.returnType == "V"
        }.singleOrFail("Bypass PairIP: LicenseClient.checkLicense(Context)V")

        checkLicense.addInstructionsChecked(0, "return-void")
    }
}
