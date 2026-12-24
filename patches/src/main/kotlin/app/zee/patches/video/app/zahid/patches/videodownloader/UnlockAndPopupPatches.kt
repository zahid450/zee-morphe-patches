/*
 * Zahid Video Downloader Patches for 2.8.0 (180).
 * Unlock/Remove Ads mechanism derived from WaggBR/Wagg13Patch_Morphe
 * (GPL-3.0, credit Wagg13), re-anchored for 2.8.0: state class
 * Luw0; in 2.7.9 is Lew0; here, banner Llr4;->E/F is Lep4;->F/G.
 * Popup blocker derived from BlazeFTL FTL-Patches (GPL-3.0, credit
 * BlazeFTL) + Wagg hooks, re-anchored: BrowserActivity no longer exists;
 * menu is MainTabsActivity, tab bridge goes on its superclass Lbc0;,
 * shouldOverrideUrlLoading is Lnw3;, onCreateWindow is Lwv3; (8 regs).
 * Searches below are shape-based and throw unless exactly one match,
 * so a future rename fails loudly instead of silently doing nothing.
 * SPDX-License-Identifier: GPL-3.0-only
 */
package app.zahid.patches.videodownloader

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod.Companion.toMutable
import app.zahid.patches.spoofsignature.spoofSignaturePatch
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.MutableMethodImplementation
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodParameter

private fun Method.refs(): List<Any> =
    implementation?.instructions?.mapNotNull {
        (it as? ReferenceInstruction)?.reference
    } ?: emptyList()

private fun Method.callsTo(definingClass: String, name: String): Boolean =
    refs().filterIsInstance<MethodReference>().any {
        it.definingClass == definingClass && it.name == name
    }

@Suppress("unused")
val unlockPremiumPatch = bytecodePatch(
    name = "Unlock Premium",
    description = "Marks the app as having the Remove Ads purchase: no ads, " +
        "no \"Remove Ads\" menu items and no watch-a-video-to-unlock prompts.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_VIDEO_DOWNLOADER)
    dependsOn(spoofSignaturePatch)

    execute {
        // State singleton: static T:self, int A, static (Context)self that
        // sput-objects T and reads MMKV + JSONObject (Lew0; in 2.8.0).
        val candidates = mutableListOf<Pair<String, Method>>()
        classDefForEach { cd ->
            val hasT = cd.fields.any {
                it.name == "T" && it.type == cd.type &&
                    AccessFlags.STATIC.isSet(it.accessFlags)
            }
            val hasA = cd.fields.any { it.name == "A" && it.type == "I" }
            if (!hasT || !hasA) return@classDefForEach
            cd.methods.filter {
                AccessFlags.STATIC.isSet(it.accessFlags) &&
                    it.returnType == cd.type &&
                    it.parameterTypes == listOf("Landroid/content/Context;") &&
                    it.refs().filterIsInstance<FieldReference>().any { f ->
                        f.definingClass == cd.type && f.name == "T"
                    } && it.callsTo("Lcom/tencent/mmkv/MMKV;", "e")
            }.forEach { candidates.add(cd.type to it) }
        }
        if (candidates.size != 1) {
            throw PatchException(
                "Video Downloader 2.8.0: expected 1 app-state singleton, found ${candidates.size}",
            )
        }
        val (type, found) = candidates.single()
        val method = mutableClassDefBy(type).methods.single {
            it.name == found.name && it.parameterTypes == found.parameterTypes &&
                it.returnType == found.returnType
        }
        val sputIndex = method.instructions.indexOfFirst {
            it.opcode == Opcode.SPUT_OBJECT &&
                ((it as? ReferenceInstruction)?.reference as? FieldReference)
                    ?.let { f -> f.definingClass == type && f.name == "T" } == true
        }
        if (sputIndex < 0) throw PatchException("Video Downloader: singleton sput-object not found")
        val instanceReg = (method.instructions[sputIndex] as OneRegisterInstruction).registerA
        val valueReg = if (instanceReg == 1) 2 else 1
        // A: 0=free, 2=removeads purchase (never revoked by billing check).
        method.addInstructions(
            sputIndex + 1,
            """
                const/4 v$valueReg, 0x2
                iput v$valueReg, v$instanceReg, $type->A:I
            """,
        )
    }
}

@Suppress("unused")
val removeAdsPatch = bytecodePatch(
    name = "Remove Ads",
    description = "Stops the app from requesting and showing banner ads.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_VIDEO_DOWNLOADER)
    dependsOn(unlockPremiumPatch)
    dependsOn(spoofSignaturePatch)

    execute {
        // Banner class: (Activity)Z + (Activity,ViewGroup)Z, both reading
        // the app-state purchase field A (Lep4;->F/G in 2.8.0; its subclass
        // delegates to these via invoke-super, so patching here covers it).
        val candidates = mutableListOf<String>()
        classDefForEach { cd ->
            fun readsPurchase(m: Method) = m.refs().filterIsInstance<FieldReference>()
                .any { it.name == "A" && it.type == "I" }
            val load = cd.methods.singleOrNull {
                it.returnType == "Z" &&
                    it.parameterTypes == listOf("Landroid/app/Activity;") && readsPurchase(it)
            }
            val show = cd.methods.singleOrNull {
                it.returnType == "Z" && it.parameterTypes == listOf(
                    "Landroid/app/Activity;", "Landroid/view/ViewGroup;",
                ) && readsPurchase(it)
            }
            if (load != null && show != null) candidates.add(cd.type)
        }
        if (candidates.size != 1) {
            throw PatchException(
                "Video Downloader 2.8.0: expected 1 banner class, found ${candidates.size}",
            )
        }
        val cls = mutableClassDefBy(candidates.single())
        listOf(
            listOf("Landroid/app/Activity;"),
            listOf("Landroid/app/Activity;", "Landroid/view/ViewGroup;"),
        ).forEach { params ->
            val m = cls.methods.single { it.returnType == "Z" && it.parameterTypes == params }
            if ((m.implementation?.registerCount ?: 0) < 1) {
                throw PatchException("Video Downloader: banner method has no local register")
            }
            m.addInstructions(0, "const/4 v0, 0x0\nreturn v0")
        }
    }
}

private const val EXT = "Lapp/ftl/extension/videodownloader"
private const val MAIN_TABS = "Lvideo/downloader/videodownloader/activity/MainTabsActivity;"

@Suppress("unused")
val popupBlockerPatch = bytecodePatch(
    name = "Popup blocker",
    description = "Blocks popups and popunder redirects with Allow / Block / " +
        "Always Block prompts. Adds \"Manage popup rules\" as the last item " +
        "of the 3-dot menu.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_VIDEO_DOWNLOADER)
    dependsOn(spoofSignaturePatch)
    extendWith("extensions/videodownloader.mpe")

    execute {
        // 1) shouldOverrideUrlLoading(WebView, WebResourceRequest)Z
        val overrideCandidates = mutableListOf<Pair<String, String>>()
        classDefForEach { cd ->
            cd.methods.filter { m ->
                m.name == "shouldOverrideUrlLoading" && m.returnType == "Z" &&
                    m.parameterTypes == listOf(
                        "Landroid/webkit/WebView;", "Landroid/webkit/WebResourceRequest;",
                    ) &&
                    m.callsTo("Landroid/webkit/WebResourceRequest;", "getUrl") &&
                    m.refs().filterIsInstance<MethodReference>().any {
                        it.definingClass == cd.type && it.returnType == "Z" &&
                            it.parameterTypes == listOf(
                                "Landroid/webkit/WebView;", "Ljava/lang/String;",
                            )
                    } &&
                    m.callsTo("Landroid/webkit/WebViewClient;", "shouldOverrideUrlLoading")
            }.forEach { overrideCandidates.add(cd.type to it.name) }
        }
        if (overrideCandidates.size != 1) {
            throw PatchException(
                "Video Downloader 2.8.0: expected 1 shouldOverrideUrlLoading, " +
                    "found ${overrideCandidates.size}",
            )
        }
        mutableClassDefBy(overrideCandidates.single().first).methods.single {
            it.name == "shouldOverrideUrlLoading" &&
                it.parameterTypes.size == 2 && it.parameterTypes[1].contains("WebResourceRequest")
        }.addInstructions(
            0,
            """
                invoke-static { p1, p2 }, $EXT/PopupGate;->intercept(Landroid/webkit/WebView;Landroid/webkit/WebResourceRequest;)Z
                move-result v0
                if-eqz v0, :zahid_continue
                return v0
                :zahid_continue
            """,
        )

        // 2) onCreateWindow(WebView, Z, Z, Message)Z in a WebChromeClient
        val windowCandidates = mutableListOf<String>()
        classDefForEach { cd ->
            if (cd.superclass != "Landroid/webkit/WebChromeClient;") return@classDefForEach
            cd.methods.filter { m ->
                m.name == "onCreateWindow" && m.returnType == "Z" &&
                    m.parameterTypes == listOf(
                        "Landroid/webkit/WebView;", "Z", "Z", "Landroid/os/Message;",
                    ) &&
                    m.callsTo("Landroid/webkit/WebView\$WebViewTransport;", "setWebView") &&
                    // App's own client opens a tab via h(String,Z)Z; the other
                    // onCreateWindow in the dex is Google ads (zzclx).
                    m.refs().filterIsInstance<MethodReference>().any {
                        it.name == "h" && it.returnType == "Z" &&
                            it.parameterTypes == listOf("Ljava/lang/String;", "Z")
                    }
            }.forEach { windowCandidates.add(cd.type) }
        }
        if (windowCandidates.size != 1) {
            throw PatchException(
                "Video Downloader 2.8.0: expected 1 onCreateWindow, found ${windowCandidates.size}",
            )
        }
        mutableClassDefBy(windowCandidates.single()).methods.single {
            it.name == "onCreateWindow"
        }.addInstructions(
            0,
            """
                invoke-static { p1 }, $EXT/PopupWindowGate;->captureOpener(Landroid/webkit/WebView;)V
                invoke-static { p4 }, $EXT/PopupWindowGate;->shouldBlock(Landroid/os/Message;)Z
                move-result v0
                if-eqz v0, :zahid_continue
                const/4 v0, 0x0
                return v0
                :zahid_continue
            """,
        )

        // 3) Manage popup rules menu item on MainTabsActivity
        mutableClassDefBy(MAIN_TABS).methods.single {
            it.name == "onCreateOptionsMenu" &&
                it.parameterTypes == listOf("Landroid/view/Menu;")
        }.addInstructions(
            0,
            "invoke-static { p0, p1 }, $EXT/PopupMenuHook;->addPopupRulesItem(Landroid/app/Activity;Landroid/view/Menu;)V",
        )

        // 4) openPopupTab bridge on MainTabsActivity's superclass (Lbc0;),
        //    using its tab-manager field k0:Ltd0; and Ltd0;->h(String,Z)Z,
        //    both verified present in 2.8.0 before writing the bridge.
        var superType: String? = null
        classDefForEach { cd -> if (cd.type == MAIN_TABS) superType = cd.superclass }
        val activityBase = superType
            ?: throw PatchException("Video Downloader: MainTabsActivity superclass not found")
        val base = mutableClassDefBy(activityBase)
        val tabsField = base.fields.singleOrNull { it.name == "k0" }
            ?: throw PatchException("Video Downloader 2.8.0: tab-manager field k0 not found")
        var openTabClass: String? = null
        classDefForEach { cd ->
            if (cd.type != tabsField.type) return@classDefForEach
            if (cd.methods.any {
                    it.name == "h" && it.returnType == "Z" &&
                        it.parameterTypes == listOf("Ljava/lang/String;", "Z")
                }
            ) openTabClass = cd.type
        }
        val tabClass = openTabClass
            ?: throw PatchException("Video Downloader 2.8.0: tab opener h(String,Z)Z not found")
        if (base.methods.any { it.name == "openPopupTab" }) {
            throw PatchException("Video Downloader: openPopupTab already exists")
        }
        val bridge = ImmutableMethod(
            base.type,
            "openPopupTab",
            listOf(ImmutableMethodParameter("Ljava/lang/String;", null, null)),
            "V",
            AccessFlags.PUBLIC.value,
            null,
            null,
            MutableMethodImplementation(4),
        ).toMutable()
        base.methods.add(bridge)
        bridge.addInstructions(
            0,
            """
                iget-object v0, p0, ${tabsField.definingClass}->${tabsField.name}:${tabsField.type}
                if-eqz v0, :zahid_done
                const/4 v1, 0x1
                invoke-virtual { v0, p1, v1 }, $tabClass->h(Ljava/lang/String;Z)Z
                :zahid_done
                return-void
            """,
        )
        if ("$EXT/PopupTabOpener;" !in base.interfaces) {
            base.interfaces.add("$EXT/PopupTabOpener;")
        }
    }
}
