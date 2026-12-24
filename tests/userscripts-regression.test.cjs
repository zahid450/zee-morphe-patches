const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const root = path.resolve(__dirname, '..');
const wall = fs.readFileSync(path.join(root, 'userscripts/anti-adblock-wall.user.js'), 'utf8');
const general = fs.readFileSync(path.join(root, 'userscripts/anti-anti-adblock.user.js'), 'utf8');

test('wall cleanup state is scoped to one sweep', () => {
  assert.match(wall, /function sweep\(\)[\s\S]*?let wallFound=false,killed=false;/);
  assert.doesNotMatch(wall, /let killed=false\s*,\s*lastSweep/);
});

test('orphan backdrop is inspected first and only removed after wall confirmation', () => {
  assert.match(wall, /function killBackdrops\(remove=true\)/);
  assert.match(wall, /found=true;\s*if\(remove\) kill\(el\);/);
  assert.match(wall, /if\(!wallFound&&contentHidden\(\)&&killBackdrops\(false\)\) wallFound=true;/);
  assert.match(wall, /if\(killed\|\|wallFound\) unlock\(\);/);
  assert.match(wall, /function unlock\(\)[\s\S]*?killBackdrops\(\);/);
});

test('backdrop cleanup is not called unconditionally during every sweep', () => {
  const sweepStart = wall.indexOf('function sweep()');
  const phase2 = wall.indexOf('// Phase 2:', sweepStart);
  assert.notEqual(sweepStart, -1);
  assert.notEqual(phase2, -1);
  const sweep = wall.slice(sweepStart, phase2);
  assert.equal((sweep.match(/killBackdrops\(/g) || []).length, 1);
  assert.match(sweep, /contentHidden\(\)&&killBackdrops\(false\)/);
});

test('general script sets its own initialization guard before installing wrappers', () => {
  assert.match(general, /if\(window\.__zeeAntiAnti\) return;\s*window\.__zeeAntiAnti=1;\s*window\.__zeeDetectionLayerV11=true;/);
});

test('XHR open and send wrappers carry idempotence markers', () => {
  assert.match(general, /wrappedOpen\.__zeeWrapped=true;\s*XMLHttpRequest\.prototype\.open=wrappedOpen;/);
  assert.match(general, /wrappedSend\.__zeeWrapped=true;\s*XMLHttpRequest\.prototype\.send=wrappedSend;/);
});

test('all userscripts parse as JavaScript', () => {
  for (const name of fs.readdirSync(path.join(root, 'userscripts')).filter(name => name.endsWith('.user.js'))) {
    const source = fs.readFileSync(path.join(root, 'userscripts', name), 'utf8');
    // Parsing only; execution is covered by the separate device/browser test matrix.
    assert.doesNotThrow(() => new Function(source), name);
  }
});
