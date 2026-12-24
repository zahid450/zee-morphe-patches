// ==UserScript==
// @name         Anti-Adblock Wall Off (Experimental 2)
// @namespace    zahid.exp2
// @version      1.5.3
// @description  Removes anti-adblock walls, restores hidden/blurred/black content and unlocks scroll only when a wall was found, spoofs detection globals. Ads stay blocked.
// @match        *://*/*
// @exclude      *://*.janitorai.com/*
// @exclude      *://aistudio.google.com/*
// @exclude      *://gemini.google.com/*
// @exclude      *://*.chatgpt.com/*
// @exclude      *://*.claude.ai/*
// @exclude      *://accounts.google.com/*
// @exclude      *://mail.google.com/*
// @exclude      *://*.facebook.com/*
// @exclude      *://*.instagram.com/*
// @exclude      *://*.whatsapp.com/*
// @exclude      *://*.github.com/*
// @exclude      *://*.x.com/*
// @exclude      *://*.twitter.com/*
// @exclude      *://*.tiktok.com/*
// @exclude      *://*.paypal.com/*
// @exclude      *://*.stripe.com/*
// @exclude      *://move2link.co/*
// @exclude      *://*.move2link.co/*
// @exclude      *://siendu.com/*
// @exclude      *://*.siendu.com/*
// @run-at       document-start
// @grant        none
// ==/UserScript==
// 1.1.0 audit rewrite (was a minified one-liner, v1.0.56):
// - DANGER FIX: 1.0.56 killed any element whose id/class contained
//   "adblock" and whose text matched - including <body class="adblock">
//   style pages, i.e. it could remove the whole page body. Now
//   html/body/main/article/header/nav/footer/form are never removed,
//   and a text-matched element is only removed if it is (or sits in) a
//   fixed/absolute/dialog/modal-style overlay. An article ABOUT
//   adblockers is no longer deleted.
// - FALSE POSITIVE FIX: standalone /access blocked/i removed
//   Cloudflare/geo/paywall banners. Wall text must now be
//   adblock-specific (or a whitelist plea inside an overlay).
// - PERF FIX: 1.0.56 ran querySelectorAll('div,section,aside,dialog')
//   plus full textContent on every element, every 1s x30 AND on every
//   debounced mutation for 120s - O(n^2)-ish on big pages. Now: cheap
//   id/class candidate sweep first, then one capped text-node walk
//   (6000 nodes max). No interval polling at all; observer disconnects
//   10s after a wall is killed, 90s otherwise.
// - Spoof globals moved to document-start (at document-end the page's
//   detection had already run, so they did almost nothing) and the
//   generic names `adblock`/`__adblock` were dropped: silently
//   swallowing assignments to window.adblock could break unrelated
//   site code using that name.
// - Scroll unlock only touches overflow/classes when scroll is
//   actually locked, and no longer forces body position:static
//   !important (that broke fixed app-shell layouts). Unlock also runs
//   when wall text is found but Brave Shields already removed the
//   overlay, leaving scroll locked.
// - Sensitive apps @excluded + runtime-blocked. YouTube/Reddit stay
//   allowed: their anti-adblock walls are a main use case.
(function(){'use strict';
  const BLOCKED=/(^|\.)(janitorai\.com|aistudio\.google\.com|gemini\.google\.com|chatgpt\.com|claude\.ai|facebook\.com|instagram\.com|whatsapp\.com|github\.com|x\.com|twitter\.com|tiktok\.com|paypal\.com|stripe\.com)$/;
  if(BLOCKED.test(location.hostname)) return;
  if(/(^|\.)(move2link\.co|siendu\.com)$/i.test(location.hostname)) return; // cleaner owns DOM there
  if(window.__exp2AntiAdblock) return;
  window.__exp2AntiAdblock=1;

  // Phase 1 (document-start): spoof common detection globals before
  // page scripts read them.
  const spoof={canRunAds:true,isAdBlockActive:false,
    adBlockEnabled:false,hasAdBlocker:false};
  if(!window.__zeeDetectionLayerV11) for(const k in spoof){
    try{
      if(Object.prototype.hasOwnProperty.call(window,k)) continue;
      Object.defineProperty(window,k,{
        get:(v=>()=>v)(spoof[k]), set(){}, configurable:true, enumerable:false});
    }catch(e){}
  }

  // Wall text must be adblock-specific.
  const WALL=/ad ?block/i;
  const PLEA=/(disable|turn off|whitelist|detected|allow|enable ads|using an ad|please)/i;
  const WHITELIST=/whitelist (this )?(web ?)?site/i;
  const isWallText=t=>!!t&&((WALL.test(t)&&PLEA.test(t))||WHITELIST.test(t));
  const NEVER_KILL=/^(HTML|BODY|MAIN|ARTICLE|HEADER|NAV|FOOTER|FORM)$/;
  const MODALISH=/modal|overlay|popup|pop-up|wall|dialog|lightbox|backdrop/i;

  // 1.2.0 BLACK-SCREEN FIX (Zahid, def.siendu.com 24 Dec): killing the
  // overlay left a black page. Walls also hide the content itself:
  // body/main opacity:0, filter:blur/brightness(0), visibility:hidden,
  // display:none on the content wrapper, height/max-height clamp,
  // pointer-events:none, blur/locked classes on html/body, plus a
  // separate full-screen dark backdrop sibling with no text. 1.1.0
  // only restored overflow, so all of that stayed. restore() undoes
  // each, only after a wall was actually found/killed.
  const LOCK_CLASS=/^(modal-open|no-scroll|noscroll|overflow-hidden|scroll-lock|locked|blur|blurred|content-blur|adblock|adblock-detected|anti-adblock|wall-active)$/i;
  function unhide(el,isContent){
    if(!el) return;
    try{
      const cs=getComputedStyle(el);
      if(parseFloat(cs.opacity)<1) el.style.setProperty('opacity','1','important');
      if(cs.filter&&cs.filter!=='none') el.style.setProperty('filter','none','important');
      if(cs.webkitFilter&&cs.webkitFilter!=='none') el.style.setProperty('-webkit-filter','none','important');
      if(cs.visibility==='hidden'||cs.visibility==='collapse')
        el.style.setProperty('visibility','visible','important');
      if(isContent&&cs.display==='none') el.style.setProperty('display','block','important');
      if(cs.pointerEvents==='none') el.style.setProperty('pointer-events','auto','important');
      if(cs.overflow==='hidden'||cs.overflowY==='hidden')
        el.style.setProperty('overflow','auto','important');
      if(el.style.maxHeight&&/^(0|1px|100vh|100dvh)/.test(el.style.maxHeight))
        el.style.setProperty('max-height','none','important');
      if(el.style.height==='0px'||el.style.height==='1px')
        el.style.setProperty('height','auto','important');
      [...el.classList].forEach(c=>{ if(LOCK_CLASS.test(c)) el.classList.remove(c); });
      if(el.hasAttribute&&el.hasAttribute('hidden')) el.removeAttribute('hidden');
      if(el.getAttribute&&el.getAttribute('aria-hidden')==='true'&&isContent)
        el.removeAttribute('aria-hidden');
    }catch(e){}
  }
  // 1.5.0 ALPHA GATE (PR2 findings 2-3): parse alpha; MODALISH naming
  // alone never qualifies. Wall sweep: dark alpha>=0.3 or blurred
  // alpha>=0.3. Orphan/grace sweep: near-opaque alpha>=0.85, or
  // grey-blur promo (blur + alpha>=0.5). Transparent legit overlays stay.
  function bgAlpha(c){
    if(!c||c==='transparent') return 0;
    const m=/rgba?\(\s*[\d.]+\s*,\s*[\d.]+\s*,\s*[\d.]+\s*(?:,\s*([\d.]+)\s*)?\)/.exec(c);
    if(!m) return 0;
    return m[1]===undefined?1:parseFloat(m[1]);
  }
  function rgbChannels(c){
    const m=/rgba?\(\s*([\d.]+)\s*,\s*([\d.]+)\s*,\s*([\d.]+)/.exec(c||'');
    return m?[Number(m[1]),Number(m[2]),Number(m[3])]:null;
  }
  function isDark(c){
    const rgb=rgbChannels(c);
    return !!rgb&&rgb.every(v=>v<=129);
  }
  function isGrey(c){
    const rgb=rgbChannels(c);
    return !!rgb&&Math.max(...rgb)-Math.min(...rgb)<=24&&
      (rgb[0]+rgb[1]+rgb[2])/3<=190;
  }
  function killBackdrops(orphan){
    let removed=0;
    try{
      document.querySelectorAll('div,section,aside').forEach(el=>{
        if(NEVER_KILL.test(el.tagName||'')||el.children.length>8) return;
        if(el.querySelector&&el.querySelector('form,input,button,a,[role="button"]')) return;
        if((el.textContent||'').trim().length>80) return;
        const cs=getComputedStyle(el);
        if(cs.position!=='fixed'&&cs.position!=='absolute') return;
        const r=el.getBoundingClientRect();
        if(r.width<innerWidth*0.9||r.height<innerHeight*0.9) return;
        const name=(el.className||'')+' '+(el.id||'');
        const namedBackdrop=MODALISH.test(name);
        const z=parseInt(cs.zIndex,10);
        // Absolute layers are accepted only when their name or z-index
        // identifies them as an overlay; ordinary positioned content stays.
        if(cs.position==='absolute'&&!namedBackdrop&&!(Number.isFinite(z)&&z>=100)) return;
        const a=bgAlpha(cs.backgroundColor), dark=isDark(cs.backgroundColor);
        const blurred=(cs.backdropFilter&&cs.backdropFilter!=='none')||
                      (cs.webkitBackdropFilter&&cs.webkitBackdropFilter!=='none');
        // A blurred layer must be neutral grey; coloured app overlays
        // are not evidence of an anti-adblock backdrop.
        const greyBlur=isGrey(cs.backgroundColor)&&blurred;
        const qualifies=orphan
          ? (dark&&a>=0.85)||(greyBlur&&a>=0.5)
          : (dark&&a>=0.3)||(greyBlur&&a>=0.3);
        if(qualifies){ kill(el); removed++; }
      });
    }catch(e){}
    return removed;
  }
  function unlock(){
    try{
      unhide(document.documentElement,false);
      unhide(document.body,false);
      document.querySelectorAll('main,[role="main"],article,#content,.content,#main,.main-content,#__next,#root,#app')
        .forEach(el=>unhide(el,true));
      // Content wrapper may be a plain direct child of body with a
      // generic class: unhide large direct children too.
      if(document.body) [...document.body.children].forEach(el=>{
        try{ const r=el.getBoundingClientRect();
          if(r.width>innerWidth*0.5) unhide(el,true); }catch(e){}
      });
      killBackdrops(false);
    }catch(e){}
  }
  function hasVisibleInteractiveDialog(){
    try{
      return [...document.querySelectorAll(
        'dialog[open],[role="dialog"],[role="alertdialog"],[aria-modal="true"]'
      )].some(el=>{
        const cs=getComputedStyle(el), rect=el.getBoundingClientRect();
        if(cs.display==='none'||cs.visibility==='hidden'||parseFloat(cs.opacity)<0.1||
           rect.width<1||rect.height<1) return false;
        return !!el.querySelector('form,input,button,a,[role="button"]');
      });
    }catch(e){ return false; }
  }
  function contentHidden(){
    try{
      // A legitimate interactive modal can hide its underlying page.
      // Do not interpret that page-level hidden state as a reappeared wall.
      if(hasVisibleInteractiveDialog()) return false;
      const els=[document.body,document.querySelector('main,[role="main"],article,#content')];
      return els.some(el=>{
        if(!el) return false;
        const cs=getComputedStyle(el);
        return parseFloat(cs.opacity)<0.1||cs.visibility==='hidden'||
          (cs.filter&&/blur|brightness\(0/.test(cs.filter))||
          (el!==document.body&&cs.display==='none');
      });
    }catch(e){ return false; }
  }
  function kill(el){
    try{ el.remove(); }
    catch(e){ try{ el.style.setProperty('display','none','important'); }catch(x){} }
  }
  function overlayOf(el){
    // Climb to a fixed/absolute/dialog/modal-style ancestor. Returns
    // null for plain in-flow content (articles, banners in layout).
    let node=el;
    for(let d=0;d<8&&node&&node!==document.body&&node!==document.documentElement;d++){
      if(NEVER_KILL.test(node.tagName||'')) return null;
      const role=node.getAttribute&&node.getAttribute('role');
      if(node.tagName==='DIALOG'||role==='dialog'||role==='alertdialog'||
         MODALISH.test((node.className||'')+' '+(node.id||''))) return node;
      try{
        const pos=getComputedStyle(node).position;
        if(pos==='fixed'||pos==='absolute') return node;
      }catch(e){}
      node=node.parentElement;
    }
    return null;
  }

  let lastSweep=0,lastWallAt=0,wallSeen=false;
  const GRACE_MS=25000; // bounded backdrop-only grace after a wall
  function noteWall(){
    wallSeen=true;
    lastWallAt=Date.now();
  }
  function mutationContainsWall(node,target){
    if(!node) return false;
    const text=node.nodeType===3?(node.nodeValue||''):
      (node.textContent||'').slice(0,1000);
    if(!isWallText(text)) return false;
    const candidates=[];
    if(node.nodeType===1) candidates.push(node);
    if(node.parentElement) candidates.push(node.parentElement);
    if(target&&target.nodeType===1) candidates.push(target);
    return candidates.some(el=>{
      const role=el.getAttribute&&el.getAttribute('role');
      const name=(el.className||'')+' '+(el.id||'');
      return role==='dialog'||role==='alertdialog'||
        MODALISH.test(name)||!!overlayOf(el);
    });
  }
  function rememberWallMutations(records){
    for(const record of records||[]){
      for(const node of [...(record.addedNodes||[]),...(record.removedNodes||[])]){
        if(mutationContainsWall(node,record.target)){ noteWall(); return; }
      }
    }
  }
  function sweep(){
    const now=Date.now(); if(now-lastSweep<450) return; lastSweep=now;
    if(!document.body||document.hidden) return;
    let wallFound=false,killed=false;
    try{
      // Cheap pass: elements already named like an adblock wall.
      document.querySelectorAll(
        '[id*="adblock" i],[class*="adblock" i],dialog,[role="dialog"],'+
        '[role="alertdialog"],[class*="overlay" i],[id*="overlay" i],'+
        '[class*="modal" i],[id*="modal" i]'
      ).forEach(el=>{
        if(NEVER_KILL.test(el.tagName||'')) return;
        const t=(el.textContent||'').slice(0,1000);
        if(isWallText(t)){
          const overlay=overlayOf(el);
          if(overlay){ kill(overlay); killed=true; wallFound=true; noteWall(); }
        }
      });
      // Text-node walk (capped) for walls with generic class names.
      if(document.createTreeWalker){ // 1.2.0: re-added walls too, not only first
        const walker=document.createTreeWalker(document.body,NodeFilter.SHOW_TEXT);
        let node,seen=0;
        while((node=walker.nextNode())&&seen++<6000){
          const parent=node.parentElement;
          if(!parent||/^(SCRIPT|STYLE|NOSCRIPT|TEXTAREA)$/.test(parent.tagName||'')) continue;
          if(!isWallText(node.nodeValue||'')) continue;
          const overlay=overlayOf(parent);
          if(overlay){
            kill(overlay); killed=true; wallFound=true; noteWall();
            break; // one wall per sweep; observer re-sweeps if more appear
          }
        }
      }
    }catch(e){}
    // Shadow-DOM walls: text walk cannot see inside shadow roots.
    try{
      document.querySelectorAll('*').forEach(host=>{
        const root=host.shadowRoot; if(!root) return;
        const t=(root.textContent||'').slice(0,1000);
        if(isWallText(t)){
          const overlay=overlayOf(host);
          if(overlay){ kill(overlay); killed=true; wallFound=true; noteWall(); }
        }
      });
    }catch(e){}
    // Shields may have removed the overlay before us, leaving only the
    // hidden/blurred content + lock classes: that is still a wall.
    // 1.3.0 fresh-page wall: overlay may flash and be gone before
    // first sweep, leaving only hidden/black content, no lock class.
    // A hidden body alone is not proof of an anti-adblock wall. Only
    // recover hidden content after this page has supplied wall evidence.
    if(!wallFound&&wallSeen&&contentHidden()) wallFound=true; // flash-and-gone / timer re-lock
    if(killed||wallFound){ noteWall(); unlock(); }
    else if(lastWallAt&&now-lastWallAt<GRACE_MS) killBackdrops(true); // orphan backdrop only, no blind unlock
  }

  // Phase 2: DOM sweeps. Observer-driven, bounded, no polling loop.
  let started=false;
  function start(){
    if(started||!document.body) return; started=true;
    sweep();
    // Two bounded late sweeps for walls injected after a delay with no
    // DOM mutation we can see (e.g. shown by a timer + class we missed).
    setTimeout(sweep,400); setTimeout(sweep,1500); setTimeout(sweep,3000);
    // 1.2.0: do NOT disconnect 10s after a kill - wall scripts re-hide
    // content on a timer/recheck after the overlay is removed, which
    // is exactly the black-screen return. Full 90s window, debounced.
    // 1.3.0 LATE-WALL FIX (Zahid video 24 Dec): wall can arrive after
    // scroll / Proceed click, minutes into the page, long after a
    // 90s observer died. Observer is now persistent for page life
    // (debounced, cheap sweep), renewed sweeps on interaction, and
    // shadow-DOM walls are scanned too.
    let queued=false;
    const queueSweep=delay=>{
      if(queued) return;
      queued=true;
      setTimeout(()=>{ queued=false; sweep(); },delay);
    };
    const obs=new MutationObserver(records=>{
      // Keep a signal if a wall is added and removed before the next sweep.
      rememberWallMutations(records);
      queueSweep(500);
    });
    obs.observe(document.documentElement,{childList:true,subtree:true,attributes:true,attributeFilter:['class','style','hidden']});
    document.addEventListener('visibilitychange',()=>{ if(!document.hidden) queueSweep(0); });
    ['click','touchend','scroll'].forEach(ev=>
      document.addEventListener(ev,()=>queueSweep(600),{passive:true,capture:true}));
  }
  if(document.readyState==='loading')
    document.addEventListener('DOMContentLoaded',start,{once:true});
  else start();
})();
