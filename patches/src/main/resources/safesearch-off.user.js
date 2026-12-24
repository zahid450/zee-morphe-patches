// ==UserScript==
// @name         SafeSearch Always Off
// @namespace    experimental2
// @version      1.0.1
// @description  Google safe=off, Brave Search safesearch=off cookie, Bing adlt=off, DuckDuckGo kp=-2. Adults only. Pair with Experimental 2 SafeSearch patch (Secure DNS) - a network DNS lock (forcesafesearch) ignores safe=off until Secure DNS bypasses the network resolver.
// @match        *://*.google.com/search*
// @match        *://*.google.co.uk/search*
// @match        *://*.google.com.pk/search*
// @match        *://search.brave.com/*
// @match        *://*.bing.com/search*
// @match        *://duckduckgo.com/*
// @run-at       document-start
// @grant        none
// ==/UserScript==
// Pattern credit: Brave Community safesearch=off cookie scriptlet
// (community.brave.app) + SearXNG Brave engine cookie mapping (AGPL).
(function () {
  'use strict';
  var host = location.hostname;
  var url = new URL(location.href);
  var changed = false;
  function setParam(k, v) {
    if (url.searchParams.get(k) !== v) { url.searchParams.set(k, v); changed = true; }
  }
  if (host.indexOf('google.') !== -1) {
    setParam('safe', 'off');
  } else if (host === 'search.brave.com') {
    // Brave Search reads safesearch from cookie (off/moderate/strict).
    // 1.0.1: exact cookie parse (1.0.0 substring check could match an
    // unrelated cookie containing 'safesearch=off') + Secure flag.
    var hasOff = document.cookie.split(';').some(function (c) {
      return c.trim() === 'safesearch=off';
    });
    if (!hasOff) {
      document.cookie = 'safesearch=off; path=/; max-age=31536000; SameSite=Lax; Secure';
      try { if (url.searchParams.has('q') && !sessionStorage.getItem('ssOffReload')) { sessionStorage.setItem('ssOffReload','1'); changed = true; } } catch (e) {}
    }
  } else if (host.indexOf('bing.com') !== -1) {
    setParam('adlt', 'off');
  } else if (host === 'duckduckgo.com') {
    setParam('kp', '-2');
  }
  if (changed) location.replace(url.toString());
})();
