const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const root = path.resolve(__dirname, "..");
const read = (p) => fs.readFileSync(path.join(root, p), "utf8");

test("SHARED-01 release workflow: env tag, format validation, no clobber, sha256", () => {
  const y = read(".github/workflows/release.yml");
  assert.match(y, /INPUT_TAG: \$\{\{ inputs\.tag \}\}/);
  assert.doesNotMatch(y, /TAG="\$\{\{/);
  assert.match(y, /Invalid release tag format/);
  assert.doesNotMatch(y, /release upload[^\n]*--clobber/);
  assert.match(y, /sha256sum/);
});
test("VIV-03 no index-0 fallback in MainSettings hooks", () => {
  for (const f of ["VivaldiDisablePromptsPatch.kt", "VivaldiBlockSyncJavaPatch.kt"]) {
    const s = read(`patches/src/main/kotlin/app/zee/patches/vivaldi/app/morphe/patches/vivaldi/${f}`);
    assert.doesNotMatch(s, /else 0/);
    assert.match(s, /size != 1/);
  }
});
test("VID-03 namespace-aware manifest attrs", () => {
  const s = read("patches/src/main/kotlin/app/zee/patches/video/app/zahid/patches/videodownloader/ManifestPatches.kt");
  assert.match(s, /getAttributeNS/);
});
test("ADM-01 arm64-only metadata", () => {
  const s = read("patches/src/main/kotlin/app/zee/patches/adm/zahid/adm/patches/shared/Constants.kt");
  assert.match(s, /SupportedAbi\.ARM64_V8A to 140044/);
});
test("extension files present in bundle resources", () => {
  const dir = path.join(root, "patches/src/main/resources/extensions");
  const files = fs.readdirSync(dir).filter((f) => f.endsWith(".mpe"));
  assert.ok(files.length >= 10, `expected .mpe extensions, got ${files.length}`);
});
