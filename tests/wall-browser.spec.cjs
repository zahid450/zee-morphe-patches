const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const { pathToFileURL } = require("node:url");
const { chromium } = require("playwright");

const fixture = pathToFileURL(path.join(__dirname, "wall-fixture.html")).href;
const source = fs.readFileSync(path.join(__dirname, "../userscripts/anti-adblock-wall.user.js"), "utf8");
const bundled = fs.readFileSync(path.join(__dirname, "../patches/src/main/resources/anti-adblock-wall.user.js"), "utf8");
assert.equal(bundled, source, "the script shipped in the MPP must match the reviewed source");

const clockShim = `
(() => {
  const realNow = Date.now.bind(Date);
  let offset = 0;
  Date.now = () => realNow() + offset;
  window.__advanceWallClock = (ms) => { offset += ms; };
})();
`;

let browser;
test.before(async () => { browser = await chromium.launch({ headless: true }); });
test.after(async () => { await browser?.close(); });

async function freshPage() {
  const page = await browser.newPage();
  await page.addInitScript(clockShim + "\n" + source);
  await page.goto(fixture);
  return page;
}
async function click(page, name) {
  await page.getByRole("button", { name }).click();
}

test("wall and dark backdrop are removed", async () => {
  const page = await freshPage();
  await click(page, "1 wall+dark backdrop");
  await page.waitForFunction(() => !document.querySelector(".adblock-overlay") && !document.querySelector(".modal-backdrop"));
  assert.equal(await page.locator("main").isVisible(), true);
  await page.close();
});

test("transparent and low-alpha overlays survive a wall removal", async () => {
  for (const label of ["2 wall+transparent overlay", "2b wall+low-alpha overlay"]) {
    const page = await freshPage();
    await click(page, label);
    await page.waitForFunction(() => !document.querySelector(".adblock-overlay"));
    assert.equal(await page.locator(".modal-backdrop").count(), 1, label);
    await page.close();
  }
});

test("near-opaque orphan without a preceding wall is preserved", async () => {
  const page = await freshPage();
  await click(page, "6 near-opaque orphan (click after wall)");
  await page.waitForTimeout(800);
  assert.equal(await page.locator(".modal-backdrop").count(), 1);
  await page.close();
});

test("neutral-grey blur is removed and hidden content restored", async () => {
  const page = await freshPage();
  await click(page, "4 grey-blur+hidden");
  await page.waitForFunction(() => getComputedStyle(document.body).opacity === "1" && !document.querySelector(".modal-backdrop"));
  await page.close();
});

test("coloured blurred overlay is preserved even when a wall is found", async () => {
  const page = await freshPage();
  await click(page, "4b wall+coloured blur");
  await page.waitForFunction(() => !document.querySelector(".adblock-overlay"));
  assert.equal(await page.locator(".modal-backdrop").count(), 1);
  await page.close();
});

test("flash-and-gone wall restores hidden page content", async () => {
  const page = await freshPage();
  await click(page, "5 flash-and-gone hidden content");
  await page.waitForFunction(() => getComputedStyle(document.body).opacity === "1");
  await page.close();
});

test("orphan backdrop is removed inside grace but preserved after expiry", async () => {
  const page = await freshPage();
  await click(page, "3 wall");
  await page.waitForFunction(() => !document.querySelector(".adblock-overlay"));
  await click(page, "6 near-opaque orphan (click after wall)");
  await page.waitForFunction(() => !document.querySelector(".modal-backdrop"));
  await page.close();

  const expired = await freshPage();
  await click(expired, "3 wall");
  await expired.waitForFunction(() => !document.querySelector(".adblock-overlay"));
  await expired.evaluate(() => window.__advanceWallClock(30000));
  await click(expired, "6 near-opaque orphan (click after wall)");
  await expired.waitForTimeout(800);
  assert.equal(await expired.locator(".modal-backdrop").count(), 1);
  await expired.close();
});
