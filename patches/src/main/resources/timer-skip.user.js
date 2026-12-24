// ==UserScript==
// @name         Timer Skip (Experimental 2)
// @namespace    experimental2
// @version      1.0.5
// @description  Skip client-side countdown timers / enable delayed buttons. Server-side timers cannot be skipped.
// @match        *://*/*
// @grant        none
// @run-at       document-start
// ==/UserScript==
(function(){'use strict';
  const st=window.setTimeout, si=window.setInterval;
  // Only shorten countdown-like delays (1s..120s); leave short UI timers
  // and long background timers alone (1.0.0 shortened everything and its
  // own 1s poll became a 50ms busy loop).
  // 1.0.5: only function callbacks (string-code timers left alone).
  window.setTimeout=(fn,t,...a)=>st(fn,(typeof fn==='function'&&t>=1000&&t<=120000)?50:t,...a);
  // 1.0.3: do NOT shorten setInterval. 1.0.2 cut every 1s..120s interval
  // to 250ms, so site polling/animation/token-refresh timers ran up to
  // 480x too often (breakage + battery). Countdown buttons are handled
  // by enable() below instead.
  // 1.0.2 efficiency/UX: 1.0.1 polled the whole document every second
  // forever (battery/CPU on every page). Now scan on DOM changes
  // (debounced) plus a bounded 1s poll for the first 120s only, then
  // stop completely. Also handle aria-disabled countdown buttons.
  // 1.0.4: run at document-start. At document-end (1.0.3) countdown
  // setTimeout calls the page scheduled while parsing had already
  // captured the original timer, so the main skip mechanism missed
  // exactly the timers it exists for. DOM work below waits for body.
  let polls=0, enabling=false;
  const enable=()=>{
    if(enabling||!document.body) return; enabling=true;
    try{
    document.querySelectorAll('button[disabled],input[disabled],a.disabled,[aria-disabled="true"]').forEach(el=>{
      const txt=(el.textContent||el.value||el.getAttribute('aria-label')||'').toLowerCase();
      // 1.0.5: require a countdown digit/second wording. 1.0.4 enabled
      // any 'please wait' button, including form-submit buttons disabled
      // while processing - re-enabling those risks double submission.
      if(/countdown/.test(txt)||(/wait|second/.test(txt)&&/\d/.test(txt))){
        el.disabled=false;
        el.classList.remove('disabled');
        el.removeAttribute('aria-disabled');
      }
    });
    }finally{ enabling=false; }
  };
  const startDom=()=>{
    enable();
    const poll=si(()=>{ enable(); if(++polls>=120) clearInterval(poll); },1000);
    let queued=false;
    const observer=new MutationObserver(()=>{
      if(queued) return;
      queued=true;
      st(()=>{ queued=false; enable(); },250);
    });
    if(document.body) observer.observe(document.body,{childList:true,subtree:true,attributes:true,attributeFilter:['disabled','class','aria-disabled']});
    st(()=>observer.disconnect(),120000);
  };
  if(document.readyState==='loading')
    document.addEventListener('DOMContentLoaded',startDom);
  else startDom();
})();
