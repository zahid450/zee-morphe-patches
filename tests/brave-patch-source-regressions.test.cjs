const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");

const root = path.resolve(__dirname, "..");
const read = (relativePath) => fs.readFileSync(path.join(root, relativePath), "utf8");

test("both Mintegral implementations use valid DEX class descriptors", () => {
  const files = [
    "patches/src/main/kotlin/app/zee/patches/brave/clean/adobo/dev/jkcarino/adobo/patches/all/contentblocker/ads/mintegral/MintegralPatch.kt",
    "patches/src/main/kotlin/app/zee/patches/brave/clean/blaze/app/ftl/patches/RemoveAdsLite/ads/mintegral/MintegralPatch.kt",
  ];
  for (const file of files) {
    const source = read(file);
    const descriptors = source.split('"').filter((value) => value.startsWith("Lcom/"));
    assert.ok(descriptors.length > 0, `expected Mintegral descriptors in ${file}`);
    for (const descriptor of descriptors) {
      assert.ok(descriptor.endsWith(";"), `${file}: invalid DEX descriptor: ${descriptor}`);
    }
  }
});

test("hosts parser skips the hosts-file mapping address and validates DNS labels", () => {
  const source = read("patches/src/main/kotlin/app/zee/patches/brave/clean/adobo/dev/jkcarino/adobo/patches/all/contentblocker/hosts/HostsBlocker.kt");
  assert.match(source, /val hostTokens = if \(isHostsAddressToken\(tokens\.first\(\)\)\)/);
  assert.match(source, /tokens\.drop\(1\)/);
  assert.match(source, /private fun isHostsAddressToken\(token: String\)/);
  assert.match(source, /InetAddress\.getByName\(token\) is Inet6Address/);
  assert.match(source, /private fun isValidDomainLabel\(label: String\)/);
  assert.match(source, /label\.all \{ isAsciiAlphaNumeric\(it\) \|\| it == '-' \}/);
});

test("NTP patch matches the pref-result register and proves the branch skips the write", () => {
  const source = read("patches/src/main/kotlin/app/zee/patches/brave/clean/dh6k/app/morphe/patches/brave/BraveNtpFourColumnTilesPatch.kt");
  assert.match(source, /branch\.registerA != result\.registerA/);
  assert.match(source, /val targetAddress = addresses\[branchIndex\] \+ branch\.codeOffset/);
  assert.match(source, /if \(targetIndex > writeIndex\) matches\.add\(branchIndex\)/);
  assert.match(source, /return matches\.singleOrNull\(\)/);
  assert.match(source, /default = false/);
});

test("VPN library removal is enabled by default (Zahid decision 25 Dec 2026: Brave VPN needs Origin)", () => {
  const source = read("patches/src/main/kotlin/app/zee/patches/brave/clean/kveld/app/morphe/patches/brave/BraveNativeBloatSlimmerPatch.kt");
  assert.match(source, /key = "removeVpnLibrary",\s*default = true/s);
  assert.match(source, /Brave VPN stops working while this option is enabled/);
  assert.match(source, /libwg-go\.so/);
});


test("Remove Ads Lite hosts parser skips mapping addresses and retains path-scoped entries", () => {
  const source = read("patches/src/main/kotlin/app/zee/patches/brave/clean/blaze/app/ftl/patches/RemoveAdsLite/hosts/HostsBlocker.kt");
  assert.match(source, /val hostEntries = if \(isHostsAddressToken\(entries\.first\(\)\)\)/);
  assert.match(source, /entries\.drop\(1\)/);
  assert.match(source, /private fun isHostsAddressToken\(token: String\)/);
  assert.match(source, /InetAddress\.getByName\(token\) is Inet6Address/);
  assert.match(source, /private fun isValidDomainLabel\(label: String\)/);
  assert.match(source, /path\.startsWith\(requiredPath, ignoreCase = true\)/);
});

test("Social Embeds patch remains available with its original preference helper", () => {
  const source = read("patches/src/main/kotlin/app/zee/patches/brave/merged/zahid/privacy/PrivacyPatches.kt");
  assert.match(source, /val socialEmbedsPatch = bytecodePatch\(/);
  assert.match(source, /name = "Social Embeds Blocked"/);
  assert.match(source, /"zahidSocialEmbeds", 7/);
  assert.match(source, /brave\.fb_embed_default/);
  assert.match(source, /brave\.twitter_embed_default/);
  assert.match(source, /brave\.linkedin_embed_default/);
});


test("Stop Unused Feature Wakeups clearly warns that opting in disables active features", () => {
  const source = read("patches/src/main/kotlin/app/zee/patches/brave/runtime/zahid/runtime/patches/brave/StopUnusedFeatureWakeupsPatch.kt");
  assert.match(source, /default = false/);
  assert.match(source, /OPT-IN, ALL-OR-NOTHING/);
  assert.match(source, /VPN will stop working/);
  assert.match(source, /Playlist playback services/);
  assert.match(source, /widgets disappear/);
});


test("Startup optimization does not guess an obfuscated Boolean field", () => {
  const source = read("patches/src/main/kotlin/app/zee/patches/brave/clean/dh6k/app/morphe/patches/brave/BraveStartupPerformancePatch.kt");
  assert.match(source, /candidates\.singleOrNull\(\)/);
  assert.match(source, /Expected exactly one Boolean initialized flag field/);
  assert.doesNotMatch(source, /\?: "b"/);
});


test("Bookmark Speed Dial resolves Brave 1.102.72 Tab interface field", () => {
  const source = read("patches/src/main/kotlin/app/zee/patches/brave/clean/heval/app/template/patches/brave/speeddial/BookmarkSpeedDialPatch.kt");
  assert.match(source, /singleInstanceField\(TAB_INTERFACE\)/);
  assert.doesNotMatch(source, /singleInstanceField\(TAB_IMPL\)/);
  assert.match(source, /Brave 1\.102\.72 declares the tab field as the Tab interface/);
});


test("default-on Brave background and notification hooks expose their actual scope", () => {
  const background = read("patches/src/main/kotlin/app/zee/patches/brave/clean/kveld/app/morphe/patches/brave/BraveBackgroundSyncPatch.kt");
  assert.match(background, /name = "Stop Background Wakeups"/);
  assert.match(background, /default = true/);
  assert.match(background, /shouldDisableBackgroundSync/);
  assert.match(background, /const\/4 v0, 0x1/);

  const notifications = read("patches/src/main/kotlin/app/zee/patches/brave/clean/kveld/app/morphe/patches/brave/BraveNotificationSchedulerOptimizationPatch.kt");
  assert.match(notifications, /name = "Stop Promo Notifications"/);
  assert.match(notifications, /default = true/);
  assert.match(notifications, /NotificationSchedulerTask;/);
  assert.match(notifications, /name = "schedule"/);
  assert.match(notifications, /addInstructions\(0, "return-void"\)/);
});

test("default-on first-run and startup patches retain explicit audited behavior", () => {
  const firstRun = read("patches/src/main/kotlin/app/zee/patches/brave/clean/kveld/app/morphe/patches/chromium/SkipFirstRunPatch.kt");
  assert.match(firstRun, /name = "Skip Welcome Screens"/);
  assert.match(firstRun, /default = true/);
  assert.match(firstRun, /first_run_flow/);
  assert.match(firstRun, /const\/4 v0, 0x1/);

  const startup = read("patches/src/main/kotlin/app/zee/patches/brave/clean/dh6k/app/morphe/patches/brave/BraveStartupPerformancePatch.kt");
  assert.match(startup, /name = "Brave Startup Performance Optimization"/);
  assert.match(startup, /default = true/);
  assert.match(startup, /isIncognitoDisabled/);
  assert.match(startup, /returnBooleanSmali\(false\)/);
  assert.match(startup, /partnerHomepageRejectAnchors/);
});

test("DelayedPrefTask2 serializes Handler posting with pending-state updates so failed posts cannot strand concurrent IDs", () => {
  const source = read("extension-sources/brave-runtime/e171/src/exp2/runtime/DelayedPrefTask2.java");
  const scheduleStart = source.indexOf("public static void schedule(int id, Object p)");
  const scheduleEnd = source.indexOf("\n    /** Throw-guarded Handler post", scheduleStart);
  assert.ok(scheduleStart >= 0 && scheduleEnd > scheduleStart, "schedule() method must be present");
  const schedule = source.slice(scheduleStart, scheduleEnd);
  assert.match(schedule, /synchronized \(PENDING\) \{[\s\S]*?if \(DONE\[id\]\) return;[\s\S]*?if \(started\) return;[\s\S]*?started = true;[\s\S]*?if \(!postSafeMain\(new DelayedPrefTask2\(\), DELAY_MS\)\) \{\s*started = false;\s*\}\s*\}/);
  assert.doesNotMatch(schedule, /if \(PENDING\[id\] \|\| DONE\[id\]\) return;/);
});
