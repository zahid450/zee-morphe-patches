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

test("VPN library removal remains available but is not enabled by default", () => {
  const source = read("patches/src/main/kotlin/app/zee/patches/brave/clean/kveld/app/morphe/patches/brave/BraveNativeBloatSlimmerPatch.kt");
  assert.match(source, /key = "removeVpnLibrary",\s*default = false/s);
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
