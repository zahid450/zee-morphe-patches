// New patches written for Zahid Brave Patches v1.2.0 (GPL-3.0).
// Goal: fast Brave, hard privacy, anti-online-fingerprinting on Brave 1.102.72.
// Mechanism: on ProfileManager.onProfileAdded(Profile) only SCHEDULE a
// delayed task (extension DelayedPrefTask: Handler(main).postDelayed +6s,
// helpers staggered 1.5s apart, no thread spawn; 1.0.5: once-ever per
// helper id+version via flag file in app files dir, schedule() returns
// immediately on later launches — see DelayedPrefTask.java); the apply helper then writes Chromium profile
// prefs through PrefService (same resolver the Brave Origin patch resolves).
// Pref names verified present in 1.102.72 libchrome.so / classes.dex strings.
package zahid.privacy.patches

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.morphe.patcher.util.proxy.mutableTypes.MutableField.Companion.toMutable
import com.android.tools.smali.dexlib2.immutable.ImmutableField
import zahid.kveld.patches.shared.Constants
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodParameter
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodImplementation

private const val PROFILE = "Lorg/chromium/chrome/browser/profiles/Profile;"
private const val PROFILE_MANAGER = "Lorg/chromium/chrome/browser/profiles/ProfileManager;"
private const val PREF_SERVICE = "Lorg/chromium/components/prefs/PrefService;"

private sealed interface PrefValue {
    val key: String
    data class Bool(override val key: String, val value: Boolean) : PrefValue
    data class IntVal(override val key: String, val value: Int) : PrefValue
    data class Str(override val key: String, val value: String) : PrefValue
}

/**
 * Third resolver anchor (duplicate-Origin fix): PrefService.getBoolean is
 * the (String)Z thin JNI wrapper with the smallest JNI index (38 in
 * Brave 1.102.72; hasValue is 43, the other (String)Z wrappers are
 * 39-42 and 44). Same identification Brave Clean New Tab uses. This
 * anchor survives every Brave Origin variant, because none of them
 * rewrite PrefService itself.
 */
private fun resolveGetBooleanByJniIndex(
    prefClass: com.android.tools.smali.dexlib2.iface.ClassDef,
): String {
    val candidates = prefClass.methods.filter { method ->
        method.accessFlags and AccessFlags.STATIC.value == 0 &&
            !method.name.startsWith("<") &&
            method.returnType == "Z" &&
            method.parameterTypes == listOf("Ljava/lang/String;")
    }
    val indexed = candidates.mapNotNull { method ->
        val instructions = method.implementation?.instructions?.toList() ?: return@mapNotNull null
        val invokes = instructions.filter {
            it is ReferenceInstruction && it.reference is MethodReference
        }
        if (invokes.size != 1) return@mapNotNull null
        val invoke = invokes.single()
        if (invoke.opcode != com.android.tools.smali.dexlib2.Opcode.INVOKE_STATIC &&
            invoke.opcode != com.android.tools.smali.dexlib2.Opcode.INVOKE_STATIC_RANGE
        ) return@mapNotNull null
        val ref = (invoke as ReferenceInstruction).reference as MethodReference
        if (ref.returnType != "Z" ||
            ref.parameterTypes != listOf("I", "J", "Ljava/lang/Object;")
        ) return@mapNotNull null
        val firstArgReg = (invoke as? com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction)?.registerC
        val constInst = instructions.takeWhile { it !== invoke }
            .filterIsInstance<com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction>()
            .firstOrNull { inst ->
                firstArgReg == null ||
                    (inst as? com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction)?.registerA == firstArgReg
            } ?: return@mapNotNull null
        method.name to constInst.narrowLiteral
    }
    return indexed.minByOrNull { it.second }?.first
        ?: throw PatchException("PrefService.getBoolean not resolved")
}

/** Resolves PrefService accessors + resolver, injects a helper into ProfileManager. */
private fun app.morphe.patcher.patch.BytecodePatchContext.injectPrefHelper(
    helperName: String,
    taskId: Int,
    prefs: List<PrefValue>,
) {
    // Resolver: (Profile) -> PrefService, resolved from BraveOriginPreferences
    // onCreatePreferences references (same proven route as Brave Origin patch).
    val initRefs = Fingerprint(
        definingClass = "Lorg/chromium/chrome/browser/settings/BraveOriginPreferences;",
        returnType = "V",
        parameters = listOf("Ljava/lang/String;", "Landroid/os/Bundle;"),
    ).method.implementation?.instructions
        ?.filterIsInstance<ReferenceInstruction>()
        ?.mapNotNull { it.reference as? MethodReference }
        ?: emptyList()
    val resolver = initRefs.firstOrNull {
        it.returnType == PREF_SERVICE && it.parameterTypes.size == 1 &&
            it.parameterTypes[0] in setOf(PROFILE, "Lorg/chromium/content_public/browser/BrowserContextHandle;")
    } ?: throw PatchException("PrefService resolver not found")

    val prefClass = classDefByOrNull(PREF_SERVICE)
        ?: throw PatchException("PrefService class not found")
    fun setter(params: List<String>): String = prefClass.methods
        .firstOrNull { it.parameterTypes == params && it.returnType == "V" }?.name
        ?: throw PatchException("PrefService setter $params not found")
    val setBool = setter(listOf("Ljava/lang/String;", "Z"))
    // Resolve PrefService.getBoolean(String)Z from stock gatekeeper call order
    // (hasValue first, then getBoolean; same (String)Z signature), same route
    // as Brave Origin patch. 1.0.4: hasValue itself is NOT emitted as a gate.
    // Chromium HasPrefPath = pref exists AND value != default, so gating on
    // it skipped enforcement exactly on fresh profiles where the default
    // differs from our target (cookie/https/webrtc/DNT). The get+compare
    // below (inside the per-pref try/catch; an unregistered get throws and
    // is caught) is the only gate, with write-if-different kept.
    // Audit fix: string-only fingerprint became ambiguous once Clean
    // Brave Origin ran first (it rewrites the stock gatekeeper body,
    // removing the string there, and injects the string into
    // BraveOriginPreferences H4(String)V setup + z2(Preference,Object)Z
    // onPreferenceChange); combined --validate failed 9 pref patches,
    // and without validate match() could resolve getBoolean from the
    // wrong method. Two pinned anchors, either patch order:
    // (1) stock gatekeeper (Profile)Z containing the string (sole stock
    //     occurrence, classes2.dex; calls hasValue then getBoolean);
    // (2) Clean-injected H4(String)V restore hook (same call order).
    // Third anchor if both are gone: a duplicate Brave Origin patch from
    // another source (dh6k/D-moniak, default ON) rewrote the gatekeepers
    // AND the setup method without injecting the string into either, so
    // anchors (1) and (2) both miss (device report 23 Dec 2026). Then
    // resolve getBoolean from PrefService itself by JNI index.
    val gatekeeperMethod = Fingerprint(
        returnType = "Z",
        parameters = listOf(PROFILE),
        strings = listOf("brave.rewards.disabled_by_policy"),
    ).matchOrNull()?.method ?: Fingerprint(
        definingClass = "Lorg/chromium/chrome/browser/settings/BraveOriginPreferences;",
        returnType = "V",
        parameters = listOf("Ljava/lang/String;"),
        strings = listOf("brave.rewards.disabled_by_policy"),
    ).matchOrNull()?.method
    val boolGetters = gatekeeperMethod?.implementation?.instructions
        ?.filterIsInstance<ReferenceInstruction>()
        ?.mapNotNull { it.reference as? MethodReference }
        ?.filter { it.definingClass == PREF_SERVICE && it.parameterTypes == listOf("Ljava/lang/String;") && it.returnType == "Z" }
        ?.map { it.name }?.distinct() ?: emptyList()
    // boolGetters[0] is hasValue (resolution anchor only, never called);
    // boolGetters[1] is getBoolean.
    val getBoolName = boolGetters.getOrNull(1)
        ?: resolveGetBooleanByJniIndex(prefClass)
    fun getter(ret: String): String = prefClass.methods
        .firstOrNull { it.parameterTypes == listOf("Ljava/lang/String;") && it.returnType == ret }?.name
        ?: throw PatchException("PrefService getter $ret not found")
    val getIntName = getter("I")
    val getStrName = getter("Ljava/lang/String;")
    val setInt = setter(listOf("I", "Ljava/lang/String;"))
    val setStr = setter(listOf("Ljava/lang/String;", "Ljava/lang/String;"))

    val onAdded = Fingerprint(
        definingClass = PROFILE_MANAGER,
        name = "onProfileAdded",
        returnType = "V",
        parameters = listOf(PROFILE),
    )
    val pmClass = onAdded.classDef
    if (pmClass.methods.any { it.name == helperName }) {
        throw PatchException("Helper $helperName already present")
    }

    // 1.0.6: helper returns boolean success (registers=5: v0 PrefService,
    // v1/v2 scratch, v3 failure count, p0=v4 Profile). Previously void, so
    // DelayedPrefTask flagged the helper done even when every pref write
    // had thrown inside the per-pref catch — once-ever then suppressed a
    // helper that never actually applied. Now any caught pref failure (or
    // null profile/PrefService) returns false and the flag is NOT set, so
    // the helper retries next launch.
    val body = StringBuilder()
    body.appendLine("const/4 v3, 0x0")
    body.appendLine("if-eqz p0, :retfail")
    body.appendLine("invoke-static {p0}, ${resolver.definingClass}->${resolver.name}(${resolver.parameterTypes.joinToString("")})$PREF_SERVICE")
    body.appendLine("move-result-object v0")
    body.appendLine("if-eqz v0, :retfail")
    for ((i, p) in prefs.withIndex()) {
        // Guard every write: an unregistered pref throws RuntimeException
        // (device crash 2026-12-23). Catch per-write so one bad pref
        // can never crash Brave; unregistered writes become no-ops.
        body.appendLine(":try_$i")
        body.appendLine("const-string v1, \"${p.key}\"")
        // No hasValue gate (1.0.4, see resolver note): get+compare directly.
        // Skip the write when the pref already holds the desired value:
        // set* fires pref observers + schedules a pref-file commit on the
        // startup (main) thread. After first run this makes startup a
        // read-only no-op instead of ~17 writes across the 8 patches.
        when (p) {
            is PrefValue.Bool -> {
                body.appendLine("invoke-virtual {v0, v1}, $PREF_SERVICE->$getBoolName(Ljava/lang/String;)Z")
                body.appendLine("move-result v2")
                body.appendLine(if (p.value) "if-nez v2, :next_$i" else "if-eqz v2, :next_$i")
            }
            is PrefValue.IntVal -> {
                body.appendLine("invoke-virtual {v0, v1}, $PREF_SERVICE->$getIntName(Ljava/lang/String;)I")
                body.appendLine("move-result v2")
                body.appendLine("const/4 v1, ${p.value}")
                body.appendLine("if-eq v2, v1, :next_$i")
            }
            is PrefValue.Str -> {
                body.appendLine("invoke-virtual {v0, v1}, $PREF_SERVICE->$getStrName(Ljava/lang/String;)Ljava/lang/String;")
                body.appendLine("move-result-object v2")
                body.appendLine("if-eqz v2, :write_$i")
                body.appendLine("const-string v1, \"${p.value}\"")
                body.appendLine("invoke-virtual {v2, v1}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z")
                body.appendLine("move-result v2")
                body.appendLine("if-nez v2, :next_$i")
                body.appendLine(":write_$i")
            }
        }
        when (p) {
            is PrefValue.Bool -> {
                body.appendLine("const-string v1, \"${p.key}\"")
                body.appendLine("const/4 v2, ${if (p.value) "0x1" else "0x0"}")
                body.appendLine("invoke-virtual {v0, v1, v2}, $PREF_SERVICE->$setBool(Ljava/lang/String;Z)V")
            }
            is PrefValue.IntVal -> {
                body.appendLine("const-string v1, \"${p.key}\"")
                body.appendLine("const/4 v2, ${p.value}")
                body.appendLine("invoke-virtual {v0, v2, v1}, $PREF_SERVICE->$setInt(ILjava/lang/String;)V")
            }
            is PrefValue.Str -> {
                body.appendLine("const-string v1, \"${p.key}\"")
                body.appendLine("const-string v2, \"${p.value}\"")
                body.appendLine("invoke-virtual {v0, v1, v2}, $PREF_SERVICE->$setStr(Ljava/lang/String;Ljava/lang/String;)V")
            }
        }
        body.appendLine(":try_end_$i")
        body.appendLine("goto :next_$i")
        body.appendLine(":catch_$i")
        body.appendLine("move-exception v1")
        body.appendLine("const/4 v1, 0x1")
        body.appendLine("add-int/2addr v3, v1")
        body.appendLine(":next_$i")
        // 1.0.32: NO inline ".catch" directive here. Morphe's inline-smali
        // compiler splices back only the instruction list, so an inline
        // .catch (which lives in the code item's exception table) was
        // silently dropped: audit of the 1.0.31 patched output showed
        // tries=0 in every helper, the move-exception handlers were
        // unreachable, and one throwing pref aborted the whole helper.
        // The try blocks are registered below via
        // MutableMethodImplementation.addCatch() instead (pattern from
        // proteus BypassNativeIntegrityPatch, GPL-3.0, credit).
    }
    body.appendLine("if-nez v3, :retfail")
    body.appendLine("const/4 v0, 0x1")
    body.appendLine("return v0")
    body.appendLine(":retfail")
    body.appendLine("const/4 v0, 0x0")
    body.appendLine("return v0")

    val helper = MutableMethod(
        ImmutableMethod(
            pmClass.type,
            helperName,
            listOf(ImmutableMethodParameter(PROFILE, null, null)),
            "Z",
            // 1.0.32 CRITICAL FIX: PUBLIC, not PRIVATE. The caller is
            // zahid.privacy.runtime.DelayedPrefTask (extension dex), a
            // different class in a different package, so invoke-static to
            // a PRIVATE ProfileManager helper threw IllegalAccessError,
            // which runHelper's catch (Throwable) swallowed as failure:
            // no Exp1 pref ever applied and no once-ever flag was ever
            // created (audit of 1.0.31 output: helpers 0x000a PRIVATE
            // STATIC, caller in classes4.dex). Public matches the
            // compile-time stub DelayedPrefTask was built against.
            AccessFlags.PUBLIC.value or AccessFlags.STATIC.value,
            null,
            null,
            ImmutableMethodImplementation(5, emptyList(), emptyList(), emptyList()),
        ),
    )
    helper.addInstructions(0, body.toString())
    // 1.0.32: register the per-pref try blocks in the exception table
    // (see .catch note above). Labels in the body map to instruction
    // indexes by counting non-label lines (every emitted line is one
    // instruction); assert the count matches the compiled instruction
    // list so a future multi-instruction line fails patching loudly
    // instead of registering wrong try ranges.
    val labelIndex = mutableMapOf<String, Int>()
    var insnCount = 0
    for (line in body.lines()) {
        if (line.startsWith(":")) labelIndex[line] = insnCount
        else if (line.isNotBlank()) insnCount++
    }
    val impl = helper.implementation
        ?: throw PatchException("Helper $helperName has no implementation")
    if (impl.instructions.size != insnCount) {
        throw PatchException(
            "Helper $helperName instruction count ${impl.instructions.size} != $insnCount",
        )
    }
    for (i in prefs.indices) {
        impl.addCatch(
            "Ljava/lang/RuntimeException;",
            impl.newLabelForIndex(labelIndex.getValue(":try_$i")),
            impl.newLabelForIndex(labelIndex.getValue(":try_end_$i")),
            impl.newLabelForIndex(labelIndex.getValue(":catch_$i")),
        )
    }
    pmClass.methods.add(helper)
    // onProfileAdded(Profile) is STATIC in Brave 1.102.72 (registers=3, ins=1),
    // so the Profile argument is p0 (=v2), NOT p1. Using p1 encoded v3, which is
    // out of range and made ART reject the class with VerifyError at startup.
    if (onAdded.method.accessFlags and AccessFlags.STATIC.value == 0) {
        throw PatchException("onProfileAdded is not static; register assumption broken")
    }
    // 1.0.23 CRITICAL FIX: inject at the START of onProfileAdded, not
    // before its return. Audit of the 1.0.22 patched output dex showed
    // the schedule calls were UNREACHABLE: stock onProfileAdded exits
    // only via branches straight to return-void (observers-null check
    // and iterator hasNext check both jump to the return), so code
    // inserted at insns.size-1 sat after the loop's goto and every
    // exit branch jumped over it. The deferred helpers therefore
    // never ran in those builds. At index 0 the call always executes;
    // v0 is a local (uninitialized at entry, stock first writes it),
    // p0=v2 is preserved, and schedule() only records the id + posts
    // one delayed Handler — still no pref writes on the startup path.
    // DelayedPrefTask: Handler(main).postDelayed +4s, helpers
    // staggered 1s apart on the main thread (PrefService is UI-thread
    // only), once-ever via flag files, IO thread for flag work.
    if (onAdded.method.implementation == null) {
        throw PatchException("onProfileAdded has no implementation")
    }
    onAdded.method.addInstructions(
        0,
        // const/16, not const/4: taskId 8 (cookie split) exceeds const/4's
        // signed 4-bit range (-8..7).
        "const/16 v0, $taskId\n" +
            "invoke-static {v0, p0}, Lzahid/privacy/runtime/DelayedPrefTask;->schedule(ILjava/lang/Object;)V",
    )
    println("[Zahid Privacy] $helperName schedules ${prefs.size} prefs (delayed, off startup path)")
}

@Suppress("unused")
val hardPrivacyDefaultsPatch = bytecodePatch(
    name = "Hard Privacy Defaults",
    description = "Reduce language fingerprint, de-AMP, debounce, no search suggestions, Google login prompts off, Do Not Track on, error-page/scout reporting off. Several already Brave defaults; patch enforces them. NOTE: disabling this patch later does NOT revert values already written to the profile (recovery: Brave settings or data clear).",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_BRAVE)
    extendWith("extensions/zahid-exr.mpe")
    execute {
        // 1.0.8: cookie_controls_mode moved OUT of this patch into its own
        // default-OFF patch below. Evidence: Zahid's main Brave ANR'd on
        // every launch even with ONLY the clean bundle, and clearing app
        // data fixed it — the persisted experimental pref VALUES in the
        // profile were the problem, not the writes/scheduling. Cookie mode
        // is the most suspicious value (Chromium CookieSettings observer
        // touches network/cookie services) and the most redundant: Brave
        // Shields already blocks cross-site cookies by default (brave.com/
        // shields). Enforcing it via Chromium pref buys little and risks
        // the persisted-value ANR, so it is now opt-in/bisectable alone.
        injectPrefHelper(
            "zahidHardPrivacy", 0,
            listOf(
                PrefValue.Bool("brave.reduce_language", true),
                PrefValue.Bool("brave.de_amp.enabled", true),
                PrefValue.Bool("brave.debounce.enabled", true),
                PrefValue.Bool("brave.google_login_default", false),
                PrefValue.Bool("search.suggest_enabled", false),
                // 1.1.0 additions (strings verified in 1.102.72 libchrome):
                // Do Not Track signal on; no alternate error page reporting
                // (typed URLs not sent to Google on DNS failure); Safe
                // Browsing scout reporting off (core Safe Browsing stays).
                PrefValue.Bool("enable_do_not_track", true),
                PrefValue.Bool("alternate_error_pages.enabled", false),
                PrefValue.Bool("safebrowsing.scout_reporting_enabled", false),
            ),
        )
    }
}

@Suppress("unused")
val httpsFirstPatch = bytecodePatch(
    name = "HTTPS-First Always",
    description = "Always upgrade connections to HTTPS first, regular and Incognito (https_only_mode_enabled + https_first_mode_incognito_enabled, both registered profile prefs; https_first_mode was unregistered and crashed). Sites without HTTPS show a warning page. NOTE: disabling this patch later does NOT revert values already written to the profile (recovery: Brave settings or data clear).",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_BRAVE)
    extendWith("extensions/zahid-exr.mpe")
    execute {
        // 1.0.15: incognito has its OWN boolean pref (Chromium pref_names
        // kHttpsFirstModeIncognito, profile pref, present in 1.102.72
        // libchrome strings); 1.0.14 and earlier only set the regular
        // pref, so Incognito windows were not HTTPS-upgraded. Helper 1's
        // once-ever flag gets a _1015 suffix in DelayedPrefTask so
        // existing installs re-run ONLY this helper once.
        injectPrefHelper(
            "zahidHttpsFirst", 1,
            listOf(
                PrefValue.Bool("https_only_mode_enabled", true),
                PrefValue.Bool("https_first_mode_incognito_enabled", true),
            ),
        )
    }
}

@Suppress("unused")
val webRtcIpLeakPatch = bytecodePatch(
    name = "WebRTC IP Leak Protection",
    description = "WebRTC reveals only the public interface IP, hiding local/LAN addresses from websites (default_public_interface_only). NOTE: disabling this patch later does NOT revert values already written to the profile (recovery: Brave settings or data clear).",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_BRAVE)
    extendWith("extensions/zahid-exr.mpe")
    execute {
        injectPrefHelper(
            "zahidWebRtcPublic", 2,
            listOf(PrefValue.Str("webrtc.ip_handling_policy", "default_public_interface_only")),
        )
    }
}

@Suppress("unused")
val speedDefaultsPatch = bytecodePatch(
    name = "Speed: No Preload/Prediction",
    description = "Network prediction/preload off (net.network_prediction_options=never): less background traffic, less tracking surface, slightly slower first load on some sites. NOTE: disabling this patch later does NOT revert values already written to the profile (recovery: Brave settings or data clear).",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_BRAVE)
    extendWith("extensions/zahid-exr.mpe")
    execute {
        injectPrefHelper(
            "zahidSpeedDefaults", 4,
            listOf(PrefValue.IntVal("net.network_prediction_options", 2)),
        )
    }
}

@Suppress("unused")
val noTranslateAutofillPatch = bytecodePatch(
    name = "No Translate/Autofill Cloud",
    description = "Page translate and autofill profile/credit-card features off, so page content and form data are not offered to cloud services. NOTE: disabling this patch later does NOT revert values already written to the profile (recovery: Brave settings or data clear).",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_BRAVE)
    extendWith("extensions/zahid-exr.mpe")
    execute {
        injectPrefHelper(
            "zahidNoTranslateAutofill", 5,
            listOf(
                PrefValue.Bool("translate.enabled", false),
                PrefValue.Bool("autofill.profile_enabled", false),
                PrefValue.Bool("autofill.credit_card_enabled", false),
            ),
        )
    }
}

@Suppress("unused")
val backgroundPlayPatch = bytecodePatch(
    name = "Background Video Playback",
    description = "Videos keep playing in background / picture-in-picture friendly (brave.background_video_playback). Pair with Force picture-in-picture patch for PiP on all sites. NOTE: disabling this patch later does NOT revert values already written to the profile (recovery: Brave settings or data clear).",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_BRAVE)
    extendWith("extensions/zahid-exr.mpe")
    execute {
        injectPrefHelper(
            "zahidBackgroundPlay", 6,
            listOf(PrefValue.Bool("brave.background_video_playback", true)),
        )
    }
}

@Suppress("unused")
val socialEmbedsPatch = bytecodePatch(
    name = "Social Embeds Blocked",
    description = "Facebook/Twitter/LinkedIn embeds blocked (brave.fb_embed_default etc. — brave.shields.* names were unregistered and crashed). NOTE: disabling this patch later does NOT revert values already written to the profile (recovery: Brave settings or data clear).",
    default = false,
) {
    compatibleWith(Constants.COMPATIBILITY_BRAVE)
    extendWith("extensions/zahid-exr.mpe")
    execute {
        injectPrefHelper(
            "zahidSocialEmbeds", 7,
            listOf(
                PrefValue.Bool("brave.fb_embed_default", false),
                PrefValue.Bool("brave.twitter_embed_default", false),
                PrefValue.Bool("brave.linkedin_embed_default", false),
            ),
        )
    }
}

@Suppress("unused")
val cookieControlsPatch = bytecodePatch(
    name = "Block Third-Party Cookies (cookie pref)",
    description = "OPT-IN, default OFF (general profile; can break SSO/payment/embedded login): profile.cookie_controls_mode=1 (block third-party cookies) via Chromium pref. Brave Shields already blocks cross-site cookies by default, so this is enforcement only. Most suspicious persisted value in the every-launch ANR (fixed by data clear); enable alone in clone to bisect. Disabling later does NOT revert the written value.",
    default = false, // Zahid 25 Dec: general default OFF, opt-in
) {
    compatibleWith(Constants.COMPATIBILITY_BRAVE)
    extendWith("extensions/zahid-exr.mpe")
    execute {
        // Helper id 8 retained from 1.0.4-1.0.7 (last stagger slot, heaviest
        // write) so the once-ever flag semantics stay stable.
        injectPrefHelper(
            "zahidHardPrivacyCookie", 8,
            listOf(
                // CookieControlsMode: 1 = block third-party cookies.
                PrefValue.IntVal("profile.cookie_controls_mode", 1),
            ),
        )
    }
}
