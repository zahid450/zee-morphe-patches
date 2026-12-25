// Ported for Zahid Brave Patches from kveld9/kveld-morphe-patches (GPL-3.0). Original authors retain copyright.
package zahid.kveld.patches.brave

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.extensions.InstructionExtensions.removeInstructions
import app.morphe.patcher.methodCall
import app.morphe.patcher.opcode
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch
import app.morphe.patcher.string
import zahid.kveld.patches.shared.Constants
import zahid.kveld.patches.shared.clearTryBlocks
import zahid.kveld.patches.shared.findXmlContaining
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import org.w3c.dom.Element

// ════════════════════════════════════════════════════════════════════════════════
// 1. CONFIGURATION & DECLARATIVE POLICY MODEL
// ════════════════════════════════════════════════════════════════════════════════

/**
 * Switch preference keys present in the Brave Origin settings UI.
 * Telemetry-owned keys (P3A, Stats, WDP) are excluded: Block Telemetry owns
 * their defaults (false). Single owner per key, no order dependence.
 */
private val ORIGIN_SWITCH_KEYS = listOf(
    "rewards_switch",
    "leo_ai_switch",
    "news_switch",
    // vpn_switch removed (Zahid, 25 Dec 2026): Brave VPN does not work
    // without Origin, switch and library both removed.
    "wallet_switch",
)

// ════════════════════════════════════════════════════════════════════════════════
// 2. SHARED SMALI HOOK BUILDERS
// ════════════════════════════════════════════════════════════════════════════════

/**
 * One Brave Origin switch: UI suffix -> native pref, with the two polarities
 * kept apart because they are not the same fact.
 *
 * - [prefInverted]: the native pref is negative ("disabled_by_policy") while
 *   the switch reads positive. Governs the direct PrefService write on toggle
 *   and the pref read in the restore hook.
 * - [gatekeeperInverted]: the stock `(Profile)Z` policy reader returns the
 *   disabled state (1 removes the feature from Settings). Rewards, News,
 *   Wallet, and VPN return the pref value itself; Leo returns its negation,
 *   because its pref is affirmative ("enabled_by_policy") while its reader
 *   still answers "disabled". The mirror must therefore be inverted for
 *   every gatekeeper, Leo included [observed: Brave 1.101.63 reader bodies
 *   and BraveMainPreferencesBase preference removal].
 *
 * Telemetry switches (P3A, Stats, WDP) have no `(Profile)Z` gatekeeper: their
 * native prefs are regular prefs, so the toggle writes them directly and the
 * switch restores from the mirror like the feature switches. Block Telemetry
 * still owns their XML defaults (false) and sinks their hosts.
 */
private data class OriginPolicyPref(
    val suffix: String,
    val nativePref: String,
    val prefInverted: Boolean,
    val gatekeeperInverted: Boolean,
    val hasGatekeeper: Boolean,
)

private val ORIGIN_POLICY_PREFS = listOf(
    OriginPolicyPref("BraveRewardsDisabled", "brave.rewards.disabled_by_policy", true, true, true),
    OriginPolicyPref("BraveNewsDisabled", "brave.news.disabled_by_policy", true, true, true),
    OriginPolicyPref("BraveWalletDisabled", "brave.wallet.disabled_by_policy", true, true, true),
    OriginPolicyPref("BraveVPNDisabled", "brave.brave_vpn.disabled_by_policy", true, true, true),
    OriginPolicyPref("BraveAIChatEnabled", "brave.ai_chat.enabled_by_policy", false, true, true),
    OriginPolicyPref("BraveP3AEnabled", "brave.p3a.enabled", false, false, false),
    OriginPolicyPref("BraveStatsPingEnabled", "brave.stats.reporting_enabled", false, false, false),
    OriginPolicyPref("BraveWebDiscoveryEnabled", "brave.web_discovery_enabled", false, false, false),
)

/**
 * Local mirror of the raw switch value, keyed by the native preference name.
 *
 * Needed because `enabled_by_policy`-style prefs default to false, so an
 * explicit "off" is indistinguishable from "never set" once written: the
 * native store alone cannot round-trip the switch. This store is written and
 * read from inside the app process through `Preference.getContext()`, so it
 * needs no root and no application-context hack.
 */
private const val STATE_PREFIX = "brave_origin_state_"

/**
 * Builds the smali hook that writes the real Chromium pref for a switch.
 *
 * The stock body only forwards the toggle to the Origin mojo service, which
 * refuses the write when no subscription is active, so `brave.<feature>.
 * disabled_by_policy` never changed and the native feature kept running
 * [observed: Brave 1.101.63].
 *
 * Two writes: the native pref (what actually gates the feature, and what the
 * stock gatekeepers read) and the local mirror (what the screen restores from).
 */
private fun buildNativePrefWriteHook(
    lockFieldName: String,
    prefKeyFieldName: String,
    prefServiceResolver: MethodReference,
    profileField: FieldReference,
    setBooleanName: String,
    keyMappingMethod: String,
    appContextClass: String,
    appContextMethod: String,
): String {
    val dispatch = ORIGIN_POLICY_PREFS.mapIndexed { index, entry ->
        """
                const-string t3, "${entry.suffix}"
                invoke-virtual {t0, t3}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
                move-result t3
                if-nez t3, :np_$index
        """
    }.joinToString("")

    val handlers = ORIGIN_POLICY_PREFS.mapIndexed { index, entry ->
        val valueExpr = if (entry.prefInverted) "xor-int/lit8 t4, t1, 0x1" else "move t4, t1"
        """
                :np_$index
                const-string t3, "${entry.nativePref}"
                $valueExpr
                goto :np_write
        """
    }.joinToString("")

    return """
    iget-boolean t0, p0, Lorg/chromium/chrome/browser/settings/BraveOriginPreferences;->$lockFieldName:Z
    if-nez t0, :np_done
    instance-of t0, p2, Ljava/lang/Boolean;
    if-eqz t0, :np_done
    iget-object t0, p1, Landroidx/preference/Preference;->$prefKeyFieldName:Ljava/lang/String;
    invoke-static {t0}, Lorg/chromium/chrome/browser/settings/BraveOriginPreferences;->$keyMappingMethod(Ljava/lang/String;)Ljava/lang/String;
    move-result-object t0
    if-eqz t0, :np_done
    check-cast p2, Ljava/lang/Boolean;
    invoke-virtual {p2}, Ljava/lang/Boolean;->booleanValue()Z
    move-result t1
    invoke-static {}, $appContextClass->$appContextMethod()Landroid/content/Context;
    move-result-object t2
    if-eqz t2, :np_native
    invoke-static {t2}, Landroid/preference/PreferenceManager;->getDefaultSharedPreferences(Landroid/content/Context;)Landroid/content/SharedPreferences;
    move-result-object t2
    const-string t3, "$STATE_PREFIX"
    invoke-virtual {t3, t0}, Ljava/lang/String;->concat(Ljava/lang/String;)Ljava/lang/String;
    move-result-object t3
    invoke-interface {t2}, Landroid/content/SharedPreferences;->edit()Landroid/content/SharedPreferences${'$'}Editor;
    move-result-object t2
    invoke-interface {t2, t3, t1}, Landroid/content/SharedPreferences${'$'}Editor;->putBoolean(Ljava/lang/String;Z)Landroid/content/SharedPreferences${'$'}Editor;
    move-result-object t2
    invoke-interface {t2}, Landroid/content/SharedPreferences${'$'}Editor;->apply()V
    :np_native
    iget-object t2, p0, ${profileField.definingClass}->${profileField.name}:${profileField.type}
    if-eqz t2, :np_done
    invoke-static {t2}, ${prefServiceResolver.definingClass}->${prefServiceResolver.name}(${prefServiceResolver.parameterTypes.joinToString("")})${prefServiceResolver.returnType}
    move-result-object t2
    if-eqz t2, :np_done
    $dispatch
    goto :np_done
    $handlers
    :np_write
    invoke-virtual {t2, t3, t4}, Lorg/chromium/components/prefs/PrefService;->$setBooleanName(Ljava/lang/String;Z)V
    :np_done
    """.trimIndent()
}

/**
 * Builds the smali hook that answers a feature-policy gatekeeper from the local
 * switch mirror.
 *
 * The `brave.*.disabled_by_policy` prefs are managed prefs: the Origin service
 * owns them through mojo and `PrefService.setBoolean` is silently ignored for
 * them, so the pref itself can never be changed without a subscription
 * [observed: Brave 1.101.63, `cr_BraveOriginPrefs: Failed to set policy value`].
 * The gatekeepers are the only Java readers of those prefs, so answering them
 * from the mirror is what makes the switches take effect on the Java side.
 *
 * The stock body is replaced, not prepended: its fallback when the pref is
 * absent is "not disabled" for every reader (Leo included, because its
 * affirmative pref already reads back negated), which is exactly the value
 * returned here when the mirror has no entry.
 */
private fun buildGatekeeperHook(
    switchSuffix: String,
    gatekeeperInverted: Boolean,
    appContextClass: String,
    appContextMethod: String,
): String {
    val invert = if (gatekeeperInverted) "\n    xor-int/lit8 v2, v2, 0x1" else ""
    return """
    invoke-static {}, $appContextClass->$appContextMethod()Landroid/content/Context;
    move-result-object v0
    if-eqz v0, :gk_none
    invoke-static {v0}, Landroid/preference/PreferenceManager;->getDefaultSharedPreferences(Landroid/content/Context;)Landroid/content/SharedPreferences;
    move-result-object v0
    const-string v1, "$STATE_PREFIX$switchSuffix"
    invoke-interface {v0, v1}, Landroid/content/SharedPreferences;->contains(Ljava/lang/String;)Z
    move-result v2
    if-eqz v2, :gk_none
    const/4 v2, 0x0
    invoke-interface {v0, v1, v2}, Landroid/content/SharedPreferences;->getBoolean(Ljava/lang/String;Z)Z
    move-result v2$invert
    return v2
    :gk_none
    const/4 v0, 0x0
    return v0
    """.trimIndent()
}

/**
 * Builds the prepended hook for Leo's second reader: the no-arg method in the
 * same class as the `(Profile)Z` gatekeeper that answers from the "AIChat"
 * feature flag. Settings ordering removes the Leo preference when it returns
 * false, independently of the gatekeeper path, so answering only the
 * gatekeeper left Leo visible with the switch off [observed: Brave 1.101.63,
 * BraveMainPreferencesBase ordering pass]. When the mirror holds the switch
 * value it is returned directly; with no entry or no context the stock body
 * runs unchanged (label at snippet end binds to its first instruction).
 */
private fun buildLeoFlagHook(
    switchSuffix: String,
    appContextClass: String,
    appContextMethod: String,
): String = """
    invoke-static {}, $appContextClass->$appContextMethod()Landroid/content/Context;
    move-result-object t0
    if-eqz t0, :leo_flag_stock
    invoke-static {t0}, Landroid/preference/PreferenceManager;->getDefaultSharedPreferences(Landroid/content/Context;)Landroid/content/SharedPreferences;
    move-result-object t0
    const-string t1, "$STATE_PREFIX$switchSuffix"
    invoke-interface {t0, t1}, Landroid/content/SharedPreferences;->contains(Ljava/lang/String;)Z
    move-result t2
    if-eqz t2, :leo_flag_stock
    const/4 t2, 0x0
    invoke-interface {t0, t1, t2}, Landroid/content/SharedPreferences;->getBoolean(Ljava/lang/String;Z)Z
    move-result t2
    return t2
    :leo_flag_stock
    """.trimIndent()

/**
 * Builds the smali hook that restores a switch from the local mirror.
 *
 * The stock restore path only runs when the Origin mojo remote is non-null,
 * which never happens without a subscription, so the switch fell back to its
 * XML default on every screen recreation [observed: Brave 1.101.63].
 */
private fun buildNativePrefRestoreHook(
    setCheckedName: String,
    switchSuper: String,
    switchClass: String,
    keyMappingMethod: String,
    findPreferenceCall: MethodReference,
    appContextClass: String,
    appContextMethod: String,
    prefServiceResolver: MethodReference,
    profileField: FieldReference,
    hasPrefName: String,
    getBooleanName: String,
): String {
    // Register discipline: v1 holds the switch object on every path, v0 the
    // boolean result, v2 the pref name, v3 the PrefService and v4 the mapped
    // key. The invert decision is encoded in the label (not a flag register),
    // because a register that is an int on one path and an object on the other
    // fails verification at the merge point [observed: VerifyError in G4].
    // Only gatekeeper-backed prefs take the native-read branch; telemetry
    // suffixes fall through to the mirror below, which the toggle writes.
    val restorePrefs = ORIGIN_POLICY_PREFS.filter { it.hasGatekeeper }
    val dispatch = restorePrefs.mapIndexed { index, entry ->
        """
                const-string v2, "${entry.suffix}"
                invoke-virtual {v4, v2}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
                move-result v2
                if-nez v2, :nr_$index
        """
    }.joinToString("")

    val handlers = restorePrefs.mapIndexed { index, entry ->
        val readLabel = if (entry.prefInverted) ":nr_read_inv" else ":nr_read"
        """
                :nr_$index
                const-string v2, "${entry.nativePref}"
                goto $readLabel
        """
    }.joinToString("")

    return """
    invoke-static {p1}, Lorg/chromium/chrome/browser/settings/BraveOriginPreferences;->$keyMappingMethod(Ljava/lang/String;)Ljava/lang/String;
    move-result-object v4
    if-eqz v4, :restore_done
    invoke-virtual {p0, p1}, ${findPreferenceCall.definingClass}->${findPreferenceCall.name}(Ljava/lang/CharSequence;)Landroidx/preference/Preference;
    move-result-object v1
    if-eqz v1, :restore_done
    instance-of v0, v1, $switchClass
    if-eqz v0, :restore_done
    check-cast v1, $switchClass
    iget-object v3, p0, ${profileField.definingClass}->${profileField.name}:${profileField.type}
    if-eqz v3, :restore_mirror
    invoke-static {v3}, ${prefServiceResolver.definingClass}->${prefServiceResolver.name}(${prefServiceResolver.parameterTypes.joinToString("")})${prefServiceResolver.returnType}
    move-result-object v3
    if-eqz v3, :restore_mirror
    $dispatch
    goto :restore_mirror
    $handlers
    :nr_read
    invoke-virtual {v3, v2}, Lorg/chromium/components/prefs/PrefService;->$hasPrefName(Ljava/lang/String;)Z
    move-result v0
    if-eqz v0, :restore_mirror
    invoke-virtual {v3, v2}, Lorg/chromium/components/prefs/PrefService;->$getBooleanName(Ljava/lang/String;)Z
    move-result v0
    goto :restore_apply
    :nr_read_inv
    invoke-virtual {v3, v2}, Lorg/chromium/components/prefs/PrefService;->$hasPrefName(Ljava/lang/String;)Z
    move-result v0
    if-eqz v0, :restore_mirror
    invoke-virtual {v3, v2}, Lorg/chromium/components/prefs/PrefService;->$getBooleanName(Ljava/lang/String;)Z
    move-result v0
    xor-int/lit8 v0, v0, 0x1
    goto :restore_apply
    :restore_mirror
    invoke-static {}, $appContextClass->$appContextMethod()Landroid/content/Context;
    move-result-object v3
    if-eqz v3, :restore_done
    invoke-static {v3}, Landroid/preference/PreferenceManager;->getDefaultSharedPreferences(Landroid/content/Context;)Landroid/content/SharedPreferences;
    move-result-object v3
    const-string v2, "$STATE_PREFIX"
    invoke-virtual {v2, v4}, Ljava/lang/String;->concat(Ljava/lang/String;)Ljava/lang/String;
    move-result-object v2
    invoke-interface {v3, v2}, Landroid/content/SharedPreferences;->contains(Ljava/lang/String;)Z
    move-result v0
    if-eqz v0, :restore_done
    const/4 v0, 0x0
    invoke-interface {v3, v2, v0}, Landroid/content/SharedPreferences;->getBoolean(Ljava/lang/String;Z)Z
    move-result v0
    :restore_apply
    invoke-virtual {v1, v0}, $switchSuper->$setCheckedName(Z)V
    :restore_done
    """.trimIndent()
}

// ════════════════════════════════════════════════════════════════════════════════
// 3. RESOURCE PATCH (XML DEFAULTS)
// ════════════════════════════════════════════════════════════════════════════════

private val braveOriginResourcePatch = resourcePatch(
    name = "Brave Origin (Setup) (kveld9)",
    description = "Turns on Origin preference switches by default.",
    default = false,
) {
    compatibleWith(Constants.COMPATIBILITY_BRAVE)

    execute {
        val targetFile = findXmlContaining(listOf("rewards_switch")).firstOrNull() ?: run {
                println("[Brave Origin] Skipped: rewards_switch XML preference not found.")
                return@execute
            }

        var modifiedAttrs = 0
        document(targetFile.absolutePath).use { doc ->
            val elements = doc.getElementsByTagName("*")
            for (i in 0 until elements.length) {
                val node = elements.item(i) as? Element ?: continue
                val key = node.getAttribute("android:key").takeIf { it.isNotEmpty() }
                    ?: node.getAttribute("key")
                if (key == "vpn_switch") {
                    // Remove the VPN switch from Origin settings entirely.
                    node.parentNode?.removeChild(node)
                    modifiedAttrs++
                } else if (key in ORIGIN_SWITCH_KEYS) {
                    when {
                        node.hasAttribute("android:defaultValue") -> {
                            node.setAttribute("android:defaultValue", "true")
                            modifiedAttrs++
                        }
                        node.hasAttribute("defaultValue") -> {
                            node.setAttribute("defaultValue", "true")
                            modifiedAttrs++
                        }
                    }
                }
            }
        }

        println("[Brave Origin] Set $modifiedAttrs Origin preference defaults to true across 1 XML layout files")
    }
}

// ════════════════════════════════════════════════════════════════════════════════
// 4. BYTECODE PATCH (ORIGIN UNLOCK & FEATURE TOGGLES)
// ════════════════════════════════════════════════════════════════════════════════

@Suppress("unused")
val braveOriginPatch = bytecodePatch(
    name = "Brave Origin",
    description = "Unlocks Brave Origin feature switches across Rewards, News, and Wallet. VPN switch removed (Brave VPN needs Origin).",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_BRAVE)

    dependsOn(
        braveOriginResourcePatch,
        braveNativeExtractionPatch,
    )

    execute {
        val hookedMethods = mutableListOf<String>()

        // Application-context getter for the local switch mirror. The class and
        // method are kept by R8 (native-referenced), so resolve them by
        // fingerprint and fail loud if upstream ever moves them.
        val appContextFingerprint = Fingerprint(
            definingClass = "Lorg/chromium/components/webxr/XrSessionCoordinator;",
            name = "getApplicationContext",
            returnType = "Landroid/content/Context;",
            parameters = emptyList(),
        )
        val appContextClass = appContextFingerprint.originalClassDef.type
        val appContextMethod = appContextFingerprint.originalMethod?.name
            ?: error("Failed to resolve the application-context getter")

        // ── Phase A: Subscription Helper Mocking ───────────────────────────────────────

        // 1. isSubscriptionActive(Profile) -> true
        Fingerprint(
            returnType = "Z",
            parameters = listOf("Lorg/chromium/chrome/browser/profiles/Profile;"),
            strings = listOf(
                "getIsSubscriptionActive prefs are unavailable",
                "brave.origin.subscription_active_android",
            ),
        ).method.addInstructions(0, "const/4 v0, 0x1\nreturn v0")
        hookedMethods.add("SubscriptionHelper.isSubscriptionActive")

        // 2. hasValidSubscriptionTokens(Profile) -> true
        val validSubscriptionFingerprint = Fingerprint(
            returnType = "Z",
            parameters = listOf("Lorg/chromium/chrome/browser/profiles/Profile;"),
            strings = listOf(
                "brave.origin.order_id_android",
                "brave.origin.purchase_token_android",
            ),
        )
        validSubscriptionFingerprint.method.addInstructions(0, "const/4 v0, 0x1\nreturn v0")
        hookedMethods.add("SubscriptionHelper.hasValidSubscriptionTokens")

        // 3. isCredentialSummaryCached() -> true
        Fingerprint(
            returnType = "Z",
            parameters = emptyList(),
            strings = listOf("brave_origin_credential_summary_cached"),
        ).method.addInstructions(0, "const/4 v0, 0x1\nreturn v0")
        hookedMethods.add("SubscriptionHelper.isCredentialSummaryCached")

        // 4. syncOriginPackageProduct(String, Profile) -> no-op
        Fingerprint(
            returnType = "V",
            parameters = listOf(
                "Ljava/lang/String;",
                "Lorg/chromium/chrome/browser/profiles/Profile;",
            ),
            strings = listOf(
                "brave.origin.package_name_android",
                "brave.origin.product_id_android",
            ),
        ).method.addInstructions(0, "return-void")
        hookedMethods.add("SubscriptionHelper.syncOriginPackageProduct")

        // 5. showOriginSettingsForRestart() -> no-op
        Fingerprint(
            definingClass = "Lorg/chromium/chrome/browser/brave_origin/BraveOriginSettingsLauncherHelper;",
            name = "showOriginSettingsForRestart",
            returnType = "V",
            parameters = emptyList(),
        ).method.addInstructions(0, "return-void")
        hookedMethods.add("BraveOriginSettingsLauncherHelper.showOriginSettingsForRestart")

        // 6. requestCredentialSummary(Profile, Callback) -> fire Boolean.TRUE callback
        Fingerprint(
            returnType = "V",
            parameters = listOf(
                "Lorg/chromium/chrome/browser/profiles/Profile;",
                "Lorg/chromium/base/Callback;",
            ),
            strings = listOf(
                "SkusService is null, cannot request credential summary",
                "requestCredentialSummary profile is null or destroyed",
            ),
        ).method.addInstructions(
            0,
            """
                sget-object p0, Ljava/lang/Boolean;->TRUE:Ljava/lang/Boolean;
                invoke-interface {p1, p0}, Lorg/chromium/base/Callback;->onResult(Ljava/lang/Object;)V
                return-void
            """,
        )
        hookedMethods.add("SubscriptionHelper.requestCredentialSummary")

        // ── Phase B: BraveOriginPreferences UI Fragment Controls ───────────────────────

        val validSubClass = validSubscriptionFingerprint.originalClassDef.type
        val validSubMethod = validSubscriptionFingerprint.originalMethod?.name
            ?: error("Failed to resolve Brave Origin subscription predicate")

        // 7. Neutralize subscription validation result register in onCreatePreferences
        val initFragmentFingerprint = Fingerprint(
            definingClass = "Lorg/chromium/chrome/browser/settings/BraveOriginPreferences;",
            returnType = "V",
            parameters = listOf("Ljava/lang/String;", "Landroid/os/Bundle;"),
            filters = listOf(
                methodCall(
                    definingClass = validSubClass,
                    name = validSubMethod,
                    parameters = listOf("Lorg/chromium/chrome/browser/profiles/Profile;"),
                    returnType = "Z",
                ),
            ),
        )
        val validCheckIndex = initFragmentFingerprint.instructionMatches.first().index
        val resultReg = initFragmentFingerprint.method
            .getInstruction<OneRegisterInstruction>(validCheckIndex + 1).registerA
        initFragmentFingerprint.method.addInstructions(validCheckIndex + 2, "const/4 v$resultReg, 0x0")
        hookedMethods.add("BraveOriginPreferences.onCreatePreferences#validCheck")

        // 8. Neutralize show_restart_prompt boolean flag in onCreatePreferences
        val restartPromptFingerprint = Fingerprint(
            definingClass = "Lorg/chromium/chrome/browser/settings/BraveOriginPreferences;",
            returnType = "V",
            parameters = listOf("Ljava/lang/String;", "Landroid/os/Bundle;"),
            filters = listOf(
                string("show_restart_prompt"),
                opcode(Opcode.IPUT_BOOLEAN),
            ),
        )
        val restartPutIndex = restartPromptFingerprint.instructionMatches[1].index
        val restartPutReg = restartPromptFingerprint.method
            .getInstruction<TwoRegisterInstruction>(restartPutIndex).registerA
        restartPromptFingerprint.method.addInstructions(restartPutIndex, "const/4 v$restartPutReg, 0x0")
        hookedMethods.add("BraveOriginPreferences.onCreatePreferences#restartPrompt")

        // 9. onPreferenceChange(Preference, Object): write the real Chromium pref
        //    for the switch.
        //    The stock body only forwards the toggle to the Origin mojo service,
        //    which ignores it without an active subscription, so the
        //    `brave.<feature>.disabled_by_policy` pref never changed: the native
        //    feature stayed on and the Java gatekeepers kept reading the old
        //    value [observed: Brave 1.101.63]. Writing through PrefService is
        //    what actually gates the feature, and it persists on its own.
        //    The stock body is left to run afterwards for the mojo/UI bookkeeping.
        val onPrefChangeFingerprint = Fingerprint(
            definingClass = "Lorg/chromium/chrome/browser/settings/BraveOriginPreferences;",
            returnType = "Z",
            parameters = listOf("Landroidx/preference/Preference;", "Ljava/lang/Object;"),
        )
        val prefKeyField = onPrefChangeFingerprint.method.implementation?.instructions
            ?.filterIsInstance<ReferenceInstruction>()
            ?.mapNotNull { it.reference as? FieldReference }
            ?.firstOrNull { it.definingClass == "Landroidx/preference/Preference;" && it.type == "Ljava/lang/String;" }
            ?: error("Failed to resolve the Preference key field in onPreferenceChange")
        val lockField = onPrefChangeFingerprint.method.implementation?.instructions
            ?.filterIsInstance<ReferenceInstruction>()
            ?.mapNotNull { it.reference as? FieldReference }
            ?.firstOrNull { it.definingClass == "Lorg/chromium/chrome/browser/settings/BraveOriginPreferences;" && it.type == "Z" }
            ?: error("Failed to resolve the Origin lock field in onPreferenceChange")
        val keyMappingMethod = onPrefChangeFingerprint.method.implementation?.instructions
            ?.filterIsInstance<ReferenceInstruction>()
            ?.mapNotNull { it.reference as? MethodReference }
            ?.firstOrNull {
                it.definingClass == "Lorg/chromium/chrome/browser/settings/BraveOriginPreferences;" &&
                    it.parameterTypes == listOf("Ljava/lang/String;") &&
                    it.returnType == "Ljava/lang/String;"
            }
            ?.name
            ?: error("Failed to resolve the Origin switch key mapping method")

        // PrefService access: <resolver>(Profile|BrowserContextHandle) -> PrefService.
        // Resolved from onCreatePreferences because onPreferenceChange never
        // touches the pref service (it only forwards to the mojo remote).
        val initReferences = initFragmentFingerprint.method.implementation?.instructions
            ?.filterIsInstance<ReferenceInstruction>()
            ?.mapNotNull { it.reference }
            ?: emptyList()
        val prefServiceResolver = initReferences
            .filterIsInstance<MethodReference>()
            .firstOrNull {
                it.returnType == "Lorg/chromium/components/prefs/PrefService;" &&
                    it.parameterTypes.size == 1 &&
                    it.parameterTypes[0] in setOf(
                        "Lorg/chromium/chrome/browser/profiles/Profile;",
                        "Lorg/chromium/content_public/browser/BrowserContextHandle;",
                    )
            }
            ?: error("Failed to resolve the PrefService resolver")
        val prefServiceClass = classDefByOrNull("Lorg/chromium/components/prefs/PrefService;")
            ?: error("PrefService class not found")
        val setBooleanName = prefServiceClass.methods
            .firstOrNull { it.parameterTypes == listOf("Ljava/lang/String;", "Z") && it.returnType == "V" }
            ?.name
            ?: error("Failed to resolve PrefService.setBoolean")
        // hasValue and getBoolean share the (String)Z signature; resolve them
        // from the real call order inside a stock gatekeeper, which checks
        // hasValue first and only then reads getBoolean.
        val orderedPrefGetters = Fingerprint(strings = listOf(ORIGIN_POLICY_PREFS.first().nativePref))
            .method.implementation?.instructions
            ?.filterIsInstance<ReferenceInstruction>()
            ?.mapNotNull { it.reference as? MethodReference }
            ?.filter {
                it.definingClass == "Lorg/chromium/components/prefs/PrefService;" &&
                    it.parameterTypes == listOf("Ljava/lang/String;") &&
                    it.returnType == "Z"
            }
            ?.map { it.name }
            ?.distinct()
            ?: emptyList()
        val hasPrefName = orderedPrefGetters.getOrNull(0)
            ?: error("Failed to resolve PrefService.hasValue")
        val getBooleanName = orderedPrefGetters.getOrNull(1)
            ?: error("Failed to resolve PrefService.getBoolean")

        val profileField = initReferences
            .filterIsInstance<FieldReference>()
            .firstOrNull { it.type == "Lorg/chromium/chrome/browser/profiles/Profile;" }
            ?: error("Failed to resolve the Profile field")

        onPrefChangeFingerprint.method.addInstructions(
            0,
            buildNativePrefWriteHook(
                lockFieldName = lockField.name,
                prefKeyFieldName = prefKeyField.name,
                prefServiceResolver = prefServiceResolver,
                profileField = profileField,
                setBooleanName = setBooleanName,
                keyMappingMethod = keyMappingMethod,
                appContextClass = appContextClass,
                appContextMethod = appContextMethod,
            ),
        )
        hookedMethods.add("BraveOriginPreferences.onPreferenceChange")

        // 10. setupPreference(String): the stock body binds the change listener and
        //     registers a mojo observer, but the observer is only created when the
        //     Origin remote is non-null. Without an active subscription that remote
        //     is null and the method returns early, so nothing ever restores the
        //     switch from the store: the row falls back to its XML default every
        //     time the screen is recreated [observed: Brave 1.101.63].
        //     Prepend a restore from the native pref before the stock body runs.
        val setupMethodName = initFragmentFingerprint.method.implementation?.instructions
            ?.filterIsInstance<ReferenceInstruction>()
            ?.mapNotNull { it.reference as? MethodReference }
            ?.filter {
                it.definingClass == "Lorg/chromium/chrome/browser/settings/BraveOriginPreferences;" &&
                    it.parameterTypes == listOf("Ljava/lang/String;") &&
                    it.returnType == "V"
            }
            ?.map { it.name }
            ?.distinct()
            ?.singleOrNull()
            ?: error("Failed to resolve Brave Origin switch setup method")

        val setupPreferenceFingerprint = Fingerprint(
            definingClass = "Lorg/chromium/chrome/browser/settings/BraveOriginPreferences;",
            name = setupMethodName,
            returnType = "V",
            parameters = listOf("Ljava/lang/String;"),
        )
        val setupReferences = setupPreferenceFingerprint.method.implementation?.instructions
            ?.filterIsInstance<ReferenceInstruction>()
            ?.mapNotNull { it.reference as? MethodReference }
            ?: emptyList()
        val findPreferenceCall = setupReferences.firstOrNull {
            it.returnType == "Landroidx/preference/Preference;" &&
                it.parameterTypes == listOf("Ljava/lang/CharSequence;")
        } ?: error("Failed to resolve Brave Origin findPreference call")
        val switchClass = "Lorg/chromium/components/browser_ui/settings/ChromeSwitchPreference;"
        val switchSuper = classDefByOrNull(switchClass)?.superclass
            ?: error("Failed to resolve $switchClass hierarchy")
        val setCheckedName = classDefByOrNull(switchSuper)?.methods
            ?.firstOrNull { it.parameterTypes == listOf("Z") && it.returnType == "V" && it.name != "<init>" }
            ?.name
            ?: error("Failed to resolve the switch setChecked method on $switchSuper")

        setupPreferenceFingerprint.method.addInstructions(
            0,
            buildNativePrefRestoreHook(
                setCheckedName = setCheckedName,
                switchSuper = switchSuper,
                switchClass = switchClass,
                keyMappingMethod = keyMappingMethod,
                findPreferenceCall = findPreferenceCall,
                appContextClass = appContextClass,
                appContextMethod = appContextMethod,
                prefServiceResolver = prefServiceResolver,
                profileField = profileField,
                hasPrefName = hasPrefName,
                getBooleanName = getBooleanName,
            ),
        )
        hookedMethods.add("BraveOriginPreferences.setupPreference")

        // ── Phase C: Feature Policy Gatekeepers ────────────────────────────────────────

        // Each policy pref has exactly one `(Profile)Z` Java reader, and that
        // reader decides whether the feature shows up in Settings. Leo has a
        // second, feature-flag reader handled below. Answer the readers from
        // the local switch mirror so the toggles take effect.
        ORIGIN_POLICY_PREFS.filter { it.hasGatekeeper }.forEach { entry ->
            // Restrict by signature: the mirror/restore hooks already mention
            // these pref names, and a bare string fingerprint would match them.
            val gatekeeperFingerprint = Fingerprint(
                returnType = "Z",
                parameters = listOf("Lorg/chromium/chrome/browser/profiles/Profile;"),
                strings = listOf(entry.nativePref),
            )
            gatekeeperFingerprint.method.apply {
                clearTryBlocks()
                removeInstructions(0, implementation!!.instructions.count())
                addInstructions(
                    0,
                    buildGatekeeperHook(entry.suffix, entry.gatekeeperInverted, appContextClass, appContextMethod),
                )
            }
            hookedMethods.add("PolicyGatekeeper(${entry.nativePref})")

            // Leo has a second reader beside its gatekeeper: the no-arg
            // feature-flag method in the same class. Answer it from the same
            // mirror entry or the Leo preference survives the switch-off in
            // the screens that consult it instead of the gatekeeper.
            if (entry.nativePref == "brave.ai_chat.enabled_by_policy") {
                Fingerprint(
                    definingClass = gatekeeperFingerprint.originalClassDef.type,
                    returnType = "Z",
                    parameters = emptyList(),
                    strings = listOf("AIChat"),
                ).method.addInstructions(
                    0,
                    buildLeoFlagHook(entry.suffix, appContextClass, appContextMethod),
                )
                hookedMethods.add("PolicyGatekeeper(leo feature flag)")
            }
        }

        val targetClasses = hookedMethods.map { it.substringBefore('.') }.distinct()
        if (hookedMethods.isEmpty()) {
            println("[Brave Origin] WARNING: applied 0 hook(s) -> this feature is NOT active on this APK; its targets moved upstream.")
        } else {
            println(
                "[Brave Origin] Hooked ${hookedMethods.size} core methods across ${targetClasses.size} classes (${hookedMethods.joinToString(", ")}) & wired ${ORIGIN_POLICY_PREFS.size} native prefs"
            )
        }
    }
}
