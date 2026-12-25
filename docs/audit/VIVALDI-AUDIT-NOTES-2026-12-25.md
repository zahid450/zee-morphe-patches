# Vivaldi audit notes — 2026-12-25 (VIV-03/04/06/07/08/09/10/11)

Target stock: Vivaldi 8.3.4192.96 arm64 (`com.vivaldi.browser`).
Build/patch-time success is not runtime success: every row below marked
"clone test" still needs a device clone test before it can be called
verified. Test defaults first, then opt-ins **one at a time**.

> Provenance note: the ChatGPT audit `.docx` itself is not in this clone,
> so VIV-04/06/07/09 are covered here as documentation / test-matrix
> notes for the gaps observable in the code (experimental native-host
> patches, already-logged-in Sync caveat, universal-vs-Vivaldi-only
> selection, count regeneration). Map these rows to the exact audit
> wording when merging the final repair list; do not treat the row
> labels below as quotations of the audit.

## Code fixes recorded here

- **VIV-03 — MainSettings removePreference exactly-one + super anchor.**
  Both `VivaldiBlockSyncJavaPatch` and `VivaldiDisablePromptsPatch`
  (section 9) now require **exactly one** `(String)V`
  remove-preference candidate in `MainSettings` (stock: `Q0`); zero or
  more than one throws `PatchException` with the candidate names.
  Insertion is after the `super.onStart()` call only — the anchor is
  required and there is **no index-0 fallback** (inserting at 0 would
  run before `super.onStart()` / PreferenceScreen setup and can NPE).
  Previously Disable Prompts silently skipped on zero candidates and
  fell back to index 0 when no super call was found.
- **VIV-08 — `DelayedPrefTask` fail-open accessors.**
  `isOtr` (`Profile.i()`) and `nativeAlive` (`Profile.h()`) are now
  tri-state: `TRUE`/`FALSE` only for a verified boolean accessor,
  `null` = unknown shape (missing method, wrong return type, invoke
  failure, non-Boolean result). Unknown shape **skips** the pref write
  for that launch with a `Log.w("ZeeVivaldiDelayedPref", …)`
  diagnostic; it no longer fails open as "not OTR" / "native alive".
  The once-ever flag file stays unwritten, so a later launch with a
  known shape can still apply the pref. Known-dead native profile
  still retries with the existing backoff.
- **VIV-10 — README count reconciled to generated inventory.**
  `patches-list.json` integration v2.1.9 (generated, do not hand-edit): 158 patches / 101 default ON, Vivaldi 38/23 (main v1.2.1 was 160/105)
  patches total, **38 Vivaldi-compatible, 23 default ON** (36 Vivaldi-only + 2 also Brave-compatible in that generated list — Locale PAK Slimmer and Skip First Run; defaults 23 = 21 Vivaldi-only + 2 shared. Recounted from `patches-list.json` 25 Dec 2026; earlier 33 + 5 wording was wrong).
  README now labels the old standalone `Zee-Vivaldi-1.1.1.mpp` count
  (40) as a legacy artifact, distinct from the integrated bundle's
  Vivaldi count. After patch changes, regenerate with
  `./gradlew :patches:generatePatchesList` and re-derive the README
  numbers from the new `patches-list.json`.
- **VIV-11 — "Universal Telemetry Neutralizer" is Vivaldi-only.**
  Name kept for selection compatibility; description now says
  Vivaldi-only (`compatibleWith(COMPATIBILITY_VIVALDI)`), and points
  other apps at the genuinely universal `Block Trackers (Universal)`
  (default OFF, no `compatibleWith`). Do not select both for Vivaldi
  expecting double coverage — they overlap on permissions/components.

## Documentation / test-matrix notes (VIV-04/06/07/09)

| # | Area | Selection | Clone-test check | Expected / failure sign |
|---|---|---|---|---|
| 1 | Defaults baseline | Default ON set only (23 in generated list) | Fresh clone install, first run, browse, restart | Starts, no crash loop; prefs applied once (flag files `zee_vivaldi_pref_110_*`) |
| 2 | Sync Java block | Block Vivaldi Sync (Java UI) ON | Open Sync login + sign-up from Settings/menu; open Settings list | Both activities finish immediately, no NPE on destroy; `vivaldi_sync` row absent; `rate_vivaldi` / `default_browser_promo` rows also absent (VIV-03) |
| 3 | Sync caveat | — (documentation) | Profile already logged into Sync **before** patching | Java block does **not** stop native sync for that profile — log out / clear data first; do not claim otherwise |
| 4 | Experimental native hosts | Hosts Blocker **or** Sync native hosts, one at a time, never both first | Cold start ×3, browse, downloads/adblock list update | No startup SIGTRAP/crash (old whole-URL method crashed); hosts patch also blocks adblock/DDG list updates via downloads host |
| 5 | Delayed prefs / OTR | Tier 1 prefs ON | Normal tab vs Incognito (OTR) profile; check pref values after ~6 s + stagger | Applied in normal profile only; nothing applied via OTR profile |
| 6 | Delayed prefs unknown shape | Tier 1 prefs ON (simulated/renamed accessor build only) | Logcat filter `ZeeVivaldiDelayedPref` | `skipped: … unknown shape` warning, no pref write, no crash, flag unwritten (VIV-08) |
| 7 | Command-line features | Parallel Downloading ON; ECH experimental separately | `chrome://version` command line | `enable-features` merged, not overwritten; feature not also in `disable-features`; ECH efficacy unverified — weak-evidence strings |
| 8 | Resource / Locale slimming | Resource Slimmer, Locale PAK Slimmer ON | Launch, open Settings/menus, check images/locales | No missing-resource crash; unknown file formats left untouched (only png/gif/jpg stubbed) |
| 9 | Startup performance | ON | Cold start ×3 | No crash from Boolean initialized-flag handling; exactly-one field enforced at patch time |
| 10 | Telemetry selection | Universal Telemetry Neutralizer (Vivaldi) ON; Block Trackers (Universal) OFF for Vivaldi | Manifest/permissions check after patch | AD_ID etc. stripped once; no duplicate-component errors (VIV-11) |
| 11 | Opt-in spoofs / NSC | Each OFF-by-default spoof, NSC, screenshots, wake-locks patch **alone** | Feature named in its description (proxy/DNS, VPN classification, USB-debugging, cleartext, user CAs) | Only the documented behaviour changes; proxy/DNS spoof kills system-proxy use by design |
| 12 | Prompts | Disable Prompts ON (14 handlers asserted at patch time) | Rate/donation/search-switch prompts, default-browser promo, Vivaldia menu entry | No prompts; game entry hidden; patch fails loudly if handler count ≠ 14 on a new stock |
| 13 | Count / inventory | — (documentation) | Regenerate `patches-list.json`, recount Vivaldi-compatible + default ON, compare README | README matches generated inventory; legacy standalone count labelled as legacy (VIV-10) |

## Not verified by this note

- No device/clone runtime test was run for the VIV-03/VIV-08 changes;
  they are patch-time / compile-time changes only.
- `patches-list.json` was not regenerated (that is a release step);
  the VIV-11 description change will appear in the inventory only
  after the next `generatePatchesList` run.
