const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");

const source = fs.readFileSync(
  path.resolve(__dirname, "../userscripts/anti-adblock-wall.user.js"),
  "utf8"
);
const bundled = fs.readFileSync(
  path.resolve(__dirname, "../patches/src/main/resources/anti-adblock-wall.user.js"),
  "utf8"
);

assert.equal(
  bundled,
  source,
  "The bundled default userscript must match the reviewed source userscript."
);
assert.match(source, /@version\s+1\.5\.3\b/);
console.log("Bundled Anti-Adblock Wall script matches source (1.5.3).");
