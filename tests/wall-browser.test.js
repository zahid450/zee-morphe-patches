const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const { chromium } = require("playwright");

const scriptPath = path.resolve(__dirname, "../userscripts/anti-adblock-wall.user.js");
const script = fs.readFileSync(scriptPath, "utf8");
const antiAntiPath = path.resolve(__dirname, "../userscripts/anti-anti-adblock.user.js");
const antiAntiScript = fs.readFileSync(antiAntiPath, "utf8");

async function newPage(browser) {
  const page = await browser.newPage({ viewport: { width: 1000, height: 800 } });
  await page.setContent("<!doctype html><html><head></head><body><main id='content'>Visible content</main></body></html>");
  await page.addScriptTag({ content: script });
  return page;
}

async function newAntiAntiPage(browser) {
  const page = await browser.newPage({ viewport: { width: 1000, height: 800 } });
  await page.setContent("<!doctype html><html><head></head><body><main id='content'>Visible content</main></body></html>");
  await page.addScriptTag({ content: antiAntiScript });
  return page;
}

async function newCombinedPage(browser) {
  const page = await browser.newPage({ viewport: { width: 1000, height: 800 } });
  await page.setContent("<!doctype html><html><head></head><body><main id='content'>Visible content</main></body></html>");
  await page.addScriptTag({ content: script });
  await page.addScriptTag({ content: antiAntiScript });
  return page;
}

async function waitForSweep(page) {
  // MutationObserver debounce is 500ms; allow an extra event-loop margin.
  await page.waitForTimeout(850);
}

async function evaluate(page, expression) {
  return page.evaluate(expression);
}

(async () => {
  const browser = await chromium.launch({ headless: true });
  const passed = [];
  try {
    // 1. Explicit wall + dark fixed backdrop: remove both, restore body.
    {
      const page = await newPage(browser);
      await page.evaluate(() => {
        document.body.style.opacity = "0";
        const wall = document.createElement("div");
        wall.className = "adblock-overlay";
        wall.style.cssText = "position:fixed;inset:10%;z-index:9999";
        wall.textContent = "Please disable your ad blocker";
        document.body.append(wall);
        const bg = document.createElement("div");
        bg.className = "modal-backdrop";
        bg.style.cssText = "position:fixed;inset:0;background:rgba(0,0,0,.82)";
        document.body.append(bg);
      });
      await waitForSweep(page);
      const result = await evaluate(page, () => ({
        wall: !!document.querySelector(".adblock-overlay"),
        backdrop: !!document.querySelector(".modal-backdrop"),
        opacity: getComputedStyle(document.body).opacity
      }));
      assert.deepEqual(result, { wall: false, backdrop: false, opacity: "1" });
      passed.push("wall + dark backdrop restores content");
      await page.close();
    }

    // 2. Transparent and low-alpha overlays must survive a wall recovery.
    for (const alpha of ["0", "0.1"]) {
      const page = await newPage(browser);
      await page.evaluate((alpha) => {
        const wall = document.createElement("div");
        wall.className = "adblock-overlay";
        wall.style.cssText = "position:fixed;inset:10%;z-index:9999";
        wall.textContent = "Please disable your ad blocker";
        document.body.append(wall);
        const bg = document.createElement("div");
        bg.className = "modal-backdrop";
        bg.style.cssText = `position:fixed;inset:0;background:rgba(0,0,0,${alpha})`;
        document.body.append(bg);
      }, alpha);
      await waitForSweep(page);
      const result = await evaluate(page, () => ({
        wall: !!document.querySelector(".adblock-overlay"),
        backdrop: !!document.querySelector(".modal-backdrop")
      }));
      assert.equal(result.wall, false, `wall removed for alpha=${alpha}`);
      assert.equal(result.backdrop, true, `overlay preserved for alpha=${alpha}`);
      passed.push(`transparent/low-alpha overlay preserved (${alpha})`);
      await page.close();
    }

    // 3. A dark orphan with no wall evidence must not be removed.
    {
      const page = await newPage(browser);
      await page.evaluate(() => {
        const bg = document.createElement("div");
        bg.className = "modal-backdrop";
        bg.style.cssText = "position:fixed;inset:0;background:rgba(0,0,0,.9)";
        document.body.append(bg);
      });
      await waitForSweep(page);
      assert.equal(await evaluate(page, () => !!document.querySelector(".modal-backdrop")), true);
      passed.push("orphan without wall evidence preserved");
      await page.close();
    }

    // 4. Hidden content without any wall evidence must stay hidden.
    {
      const page = await newPage(browser);
      await page.evaluate(() => { document.body.style.opacity = "0"; });
      await waitForSweep(page);
      assert.equal(await evaluate(page, () => getComputedStyle(document.body).opacity), "0");
      passed.push("unrelated hidden page not force-unhidden");
      await page.close();
    }

    // 5. Article prose mentioning ad blockers must not be treated as a wall.
    {
      const page = await newPage(browser);
      await page.evaluate(() => {
        const article = document.createElement("article");
        article.textContent = "Please disable your ad blocker? This article explains adblock filters.";
        document.body.append(article);
      });
      await waitForSweep(page);
      const result = await evaluate(page, () => ({
        article: !!document.querySelector("article"),
        text: document.querySelector("article")?.textContent
      }));
      assert.equal(result.article, true);
      assert.match(result.text, /article explains adblock filters/);
      passed.push("article text about adblock preserved");
      await page.close();
    }

    // 6. A brief wall added and removed before the debounced sweep is remembered.
    {
      const page = await newPage(browser);
      await page.evaluate(() => {
        document.body.style.opacity = "0";
        const wall = document.createElement("div");
        wall.className = "adblock-overlay";
        wall.style.cssText = "position:fixed;inset:10%;z-index:9999";
        wall.textContent = "Please disable your ad blocker";
        document.body.append(wall);
        wall.remove();
      });
      await waitForSweep(page);
      assert.equal(await evaluate(page, () => getComputedStyle(document.body).opacity), "1");
      passed.push("flash-and-gone wall restored content");
      await page.close();
    }

    // 7. Neutral-grey blur can be removed after wall evidence; coloured blur stays.
    {
      const page = await newPage(browser);
      await page.evaluate(() => {
        const wall = document.createElement("div");
        wall.className = "adblock-overlay";
        wall.style.cssText = "position:fixed;inset:10%;z-index:9999";
        wall.textContent = "Please disable your ad blocker";
        document.body.append(wall);
        const grey = document.createElement("div");
        grey.className = "grey-backdrop";
        grey.style.cssText = "position:fixed;inset:0;background:rgba(150,150,150,.6);backdrop-filter:blur(8px)";
        document.body.append(grey);
        const blue = document.createElement("div");
        blue.className = "blue-backdrop";
        blue.style.cssText = "position:fixed;inset:0;background:rgba(20,80,160,.7);backdrop-filter:blur(8px)";
        // Put the coloured overlay below the grey overlay for the first sweep.
        document.body.append(blue);
      });
      await waitForSweep(page);
      const result = await evaluate(page, () => ({
        wall: !!document.querySelector(".adblock-overlay"),
        grey: !!document.querySelector(".grey-backdrop"),
        blue: !!document.querySelector(".blue-backdrop")
      }));
      assert.equal(result.wall, false);
      assert.equal(result.grey, false);
      assert.equal(result.blue, true);
      passed.push("neutral-grey blur removed; coloured blur preserved");
      await page.close();
    }

    // 8. Near-opaque orphan within the 25s grace window is removed.
    {
      const page = await newPage(browser);
      await page.evaluate(() => {
        const wall = document.createElement("div");
        wall.className = "adblock-overlay";
        wall.style.cssText = "position:fixed;inset:10%;z-index:9999";
        wall.textContent = "Please disable your ad blocker";
        document.body.append(wall);
      });
      await waitForSweep(page);
      await page.evaluate(() => {
        const bg = document.createElement("div");
        bg.className = "grace-backdrop";
        bg.style.cssText = "position:fixed;inset:0;background:rgba(0,0,0,.9)";
        document.body.append(bg);
      });
      await waitForSweep(page);
      assert.equal(await evaluate(page, () => !!document.querySelector(".grace-backdrop")), false);
      passed.push("near-opaque orphan removed during grace");
      await page.close();
    }

    // 9. A legitimate interactive dialog after an earlier wall must not
    // trigger a second page-wide unhide when its underlying main content is hidden.
    {
      const page = await newPage(browser);
      await page.evaluate(() => {
        const wall = document.createElement("div");
        wall.className = "adblock-overlay";
        wall.style.cssText = "position:fixed;inset:10%;z-index:9999";
        wall.textContent = "Please disable your ad blocker";
        document.body.append(wall);
      });
      await waitForSweep(page);
      assert.equal(await evaluate(page, () => !!document.querySelector(".adblock-overlay")), false);
      await page.evaluate(() => {
        document.querySelector("main").style.opacity = "0";
        const dialog = document.createElement("section");
        dialog.setAttribute("role", "dialog");
        dialog.setAttribute("aria-modal", "true");
        dialog.style.cssText = "position:fixed;inset:20%;z-index:2000;background:white";
        dialog.innerHTML = "<p>Legitimate sign-in dialog</p><button>Close</button>";
        document.body.append(dialog);
      });
      await waitForSweep(page);
      const result = await evaluate(page, () => ({
        mainOpacity: getComputedStyle(document.querySelector("main")).opacity,
        dialog: !!document.querySelector('[role="dialog"]'),
        button: !!document.querySelector('[role="dialog"] button')
      }));
      assert.equal(result.mainOpacity, "0");
      assert.equal(result.dialog, true);
      assert.equal(result.button, true);
      passed.push("legitimate interactive dialog does not trigger page-wide unhide");
      await page.close();
    }

    // 10. A named absolute overlay is eligible after wall evidence.
    {
      const page = await newPage(browser);
      await page.evaluate(() => {
        const wall = document.createElement("div");
        wall.className = "adblock-overlay";
        wall.style.cssText = "position:fixed;inset:10%;z-index:9999";
        wall.textContent = "Please disable your ad blocker";
        document.body.append(wall);
        const bg = document.createElement("div");
        bg.className = "modal-backdrop";
        bg.style.cssText = "position:absolute;inset:0;z-index:1000;background:rgba(0,0,0,.9)";
        document.body.append(bg);
      });
      await waitForSweep(page);
      assert.equal(await evaluate(page, () => !!document.querySelector(".modal-backdrop")), false);
      passed.push("named absolute backdrop removed after wall");
      await page.close();
    }

    // 11. General Anti-Anti-Adblock must preserve a legitimate blurred modal
    // on an ordinary site when no wall or promo was detected.
    {
      const page = await newAntiAntiPage(browser);
      await page.evaluate(() => {
        const modal = document.createElement("div");
        modal.className = "modal-backdrop";
        modal.style.cssText = "position:fixed;inset:0;z-index:1000;background:rgba(150,150,150,.6);backdrop-filter:blur(8px)";
        modal.innerHTML = "<section><p>Privacy settings</p><button>Continue</button></section>";
        document.body.append(modal);
      });
      await waitForSweep(page);
      assert.equal(await evaluate(page, () => !!document.querySelector(".modal-backdrop")), true);
      passed.push("Anti-Anti-Adblock preserves unrelated blurred interactive modal");
      await page.close();
    }

    // 12. General Anti-Anti-Adblock still removes a real wall and dark backdrop.
    {
      const page = await newAntiAntiPage(browser);
      await page.evaluate(() => {
        const wall = document.createElement("div");
        wall.className = "adblock-overlay";
        wall.style.cssText = "position:fixed;inset:10%;z-index:9999";
        wall.textContent = "Please disable your ad blocker";
        document.body.append(wall);
        const bg = document.createElement("div");
        bg.className = "modal-backdrop";
        bg.style.cssText = "position:fixed;inset:0;background:rgba(0,0,0,.82)";
        document.body.append(bg);
      });
      await waitForSweep(page);
      const result = await evaluate(page, () => ({
        wall: !!document.querySelector(".adblock-overlay"),
        backdrop: !!document.querySelector(".modal-backdrop")
      }));
      assert.deepEqual(result, { wall: false, backdrop: false });
      passed.push("Anti-Anti-Adblock removes a wall-associated dark backdrop");
      await page.close();
    }

    // 13. Re-injection is idempotent: globals and XHR wrappers are installed once.
    {
      const page = await newAntiAntiPage(browser);
      await page.evaluate(() => {
        window.__xhrOpenBeforeSecondRun = XMLHttpRequest.prototype.open;
        window.__xhrSendBeforeSecondRun = XMLHttpRequest.prototype.send;
      });
      await page.addScriptTag({ content: antiAntiScript });
      const result = await evaluate(page, () => ({
        marker: window.__zeeAntiAnti,
        detectionMarker: window.__zeeDetectionLayerV11,
        openSame: window.__xhrOpenBeforeSecondRun === XMLHttpRequest.prototype.open,
        sendSame: window.__xhrSendBeforeSecondRun === XMLHttpRequest.prototype.send,
        openWrapped: XMLHttpRequest.prototype.open.__zeeWrapped === true,
        sendWrapped: XMLHttpRequest.prototype.send.__zeeWrapped === true
      }));
      assert.deepEqual(result, {
        marker: 1, detectionMarker: true,
        openSame: true, sendSame: true,
        openWrapped: true, sendWrapped: true
      });
      passed.push("Anti-Anti-Adblock reinjection is idempotent");
      await page.close();
    }

    // 14. Both installed userscripts must cooperate on the same page.
    {
      const page = await newCombinedPage(browser);
      await page.evaluate(() => {
        document.body.style.opacity = "0";
        const wall = document.createElement("div");
        wall.className = "adblock-overlay";
        wall.style.cssText = "position:fixed;inset:10%;z-index:9999;background:white";
        wall.textContent = "Please disable your ad blocker";
        document.body.append(wall);
        const backdrop = document.createElement("div");
        backdrop.className = "modal-backdrop";
        backdrop.style.cssText = "position:fixed;inset:0;background:rgba(0,0,0,.82)";
        document.body.append(backdrop);
      });
      await waitForSweep(page);
      const result = await evaluate(page, () => ({
        wall: !!document.querySelector(".adblock-overlay"),
        backdrop: !!document.querySelector(".modal-backdrop"),
        bodyOpacity: getComputedStyle(document.body).opacity,
        antiAntiMarker: window.__zeeAntiAnti,
        wallMarker: window.__exp2AntiAdblock
      }));
      assert.deepEqual(result, {
        wall: false,
        backdrop: false,
        bodyOpacity: "1",
        antiAntiMarker: 1,
        wallMarker: 1
      });
      passed.push("both userscripts cooperate on the same page");
      await page.close();
    }

    console.log(`wall and userscript browser regression: ${passed.length}/15 passed`);
    for (const name of passed) console.log(`PASS: ${name}`);
  } finally {
    await browser.close();
  }
})().catch(error => {
  console.error(error);
  process.exitCode = 1;
});
