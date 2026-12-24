// ==UserScript==
// @name         Move2Link + Siendu Cleaner
// @namespace    zahid.move2link
// @version      1.2.0
// @description  Targeted cleaner for move2link.co -> siendu.com download flow: blocks popups/popunders and redirect traps, removes ads, neutralizes anti-adblock detection, unhides black/hidden content, highlights Proceed. Final download navigation is preserved.
// @match        *://move2link.co/*
// @match        *://*.move2link.co/*
// @match        *://siendu.com/*
// @match        *://*.siendu.com/*
// @run-at       document-start
// @grant        none
// ==/UserScript==
// Zahid, 24 Dec 2026. Flow: move2link.co/<code> -> siendu.com
// subdomains (def/trending/knowledge) 3-step article gate with
// "Step 1/3 Proceed Now", then final destination. On Brave with
// Shields ON the new page after Proceed showed an "Access Blocked /
// ad blocker" wall briefly, then a black screen with content hidden.
// This script is deliberately aggressive but ONLY on these domains.
// It does NOT skip step timers: the step token is verified
// server-side, skipping the wait can invalidate the token and break
// the final link. It highlights Proceed instead.
(function(){'use strict';
  if(window.__zeeMove2linkCleaner) return;
  window.__zeeMove2linkCleaner=1; window.__zeeMove2LinkCleanerV120=true;
  const HOST=location.hostname;
  const FLOW=/(^|\.)(move2link\.co|siendu\.com)$/i;
  const AD_HOST=/(doubleclick|googlesyndication|googleadservices|adservice|adnxs|adsrvr|popads|popcash|propellerads|adsterra|hilltopads|exoclick|juicyads|trafficjunky|clickadu|pushame|notix|richpush|datsun|onclickads|onclkds|my.rtmark|ad-maven|admaven|bidvertiser|yllix|infolinks|taboola|outbrain|mgid|revcontent|zergnet)/i;
  const WALL=/ad ?block/i;
  const PLEA=/(disable|turn off|whitelist|detected|allow|enable ads|using an ad|access blocked|please)/i;
  const PROCEED=/proceed|continue|get link|download|next step|verify|i'?m not a robot|click here/i;
  // 1.1.0 (24 Dec, Zahid: Shields OFF + script OFF still black):
  // browser observation without adblock showed the real mechanism:
  // a promo interstitial (Shopee/TikTok/God of War x Move2Link)
  // centered over a full-page GREY heavily-blurred backdrop, plus an
  // invisible click-under layer. In patched Brave the promo image/
  // script is blocked by hosts/native/filters but the backdrop
  // element remains -> near-black page, no wall text, no close X.
  // v1.0.0 backdrop sweep missed it: it required position:fixed,
  // >=90% viewport, <=5 children, <=80 chars, and rgba(0,0,0..) or
  // backdrop-filter. Grey rgba, absolute positioning, promo text,
  // pseudo-element backdrop, or blur filter on the main wrapper all
  // escaped. 1.1.0 kills promo+backdrop regardless of text and
  // unblurs ancestors/wrappers.
  const PROMO=/shopee|tiktok promo|god of war|move2link|promo|prize|bonus|you are so lucky|protect your pc|play free|download now/i;

  // ---- 1. Anti-adblock detection neutralization (document-start) --
  // Spoof common detection globals before page scripts read them.
  const spoof={canRunAds:true,isAdBlockActive:false,adBlockEnabled:false,
    hasAdBlocker:false,adblockDetected:false,blockAdBlock:false};
  if(!window.__zeeDetectionLayerV11){ window.__zeeDetectionLayerV11=true;
  for(const k in spoof){
    try{ if(Object.prototype.hasOwnProperty.call(window,k)) continue;
      Object.defineProperty(window,k,{
      get:(v=>()=>v)(spoof[k]), set(){}, configurable:true, enumerable:false}); }catch(e){}
  } }
  // Fake ad-library presence: if hosts/native/filters block the real
  // adsbygoogle.js, detectors checking window.adsbygoogle see it
  // missing -> wall. Provide a harmless stub queue.
  try{
    if(!window.adsbygoogle){
      const q=[]; q.push=function(){return 1;}; q.loaded=true;
      Object.defineProperty(window,'adsbygoogle',
        {get:()=>q,set(){},configurable:true});
    }
  }catch(e){}
  // Bait-element trap: detectors insert a div with ad-like class and
  // check offsetHeight/display. Shields may hide it -> detected.
  // Keep a visible bait alive so the check passes.
  function ensureBait(){
    try{
      if(!document.body) return;
      let bait=document.getElementById('zee-bait');
      if(!bait){
        bait=document.createElement('div');
        bait.id='zee-bait';
        bait.className='adsbox ad-banner pub_300x250';
        bait.setAttribute('aria-hidden','true');
        document.body.appendChild(bait);
      }
      bait.style.cssText='position:absolute!important;left:-9999px!important;'+
        'top:0!important;width:300px!important;height:250px!important;'+
        'display:block!important;visibility:visible!important;opacity:1!important;';
    }catch(e){}
  }

  // ---- 2. Popup / popunder guard ----------------------------------
  // Allow window.open only from a genuine click on a Proceed /
  // Continue / Download control, and never to known ad hosts.
  let lastClick={t:0,proceed:false};
  document.addEventListener('click',e=>{
    try{
      const el=e.target&&e.target.closest?
        e.target.closest('a,button,[role="button"],input'):null;
      const txt=el?((el.textContent||'')+' '+(el.value||'')):'';
      lastClick={t:Date.now(),proceed:PROCEED.test(txt)};
    }catch(err){ lastClick={t:Date.now(),proceed:false}; }
  },true);
  const realOpen=window.open;
  window.open=function(url){
    try{
      const u=String(url||'');
      const fresh=Date.now()-lastClick.t<1800;
      if(AD_HOST.test(u)) return fakeWindow();
      if(!fresh||!lastClick.proceed) return fakeWindow();
      // Proceed click: allow flow domains and final destination.
      return realOpen.apply(window,arguments);
    }catch(e){ return fakeWindow(); }
  };
  function fakeWindow(){
    const w={closed:false,close(){this.closed=true;},focus(){},blur(){},
      postMessage(){},document:{write(){},close(){}}};
    w.self=w; w.window=w; return w;
  }
  // Strip target=_blank popunder behaviour from non-proceed links.
  function fixBlankTargets(root){
    try{
      (root||document).querySelectorAll('a[target="_blank"]').forEach(a=>{
        if(!PROCEED.test(a.textContent||'')&&AD_HOST.test(a.href||''))
          a.removeAttribute('target');
      });
    }catch(e){}
  }

  // ---- 3. Redirect traps -------------------------------------------
  // Remove meta-refresh redirects (step flow uses real clicks).
  function killMetaRefresh(){
    try{
      document.querySelectorAll('meta[http-equiv="refresh" i]')
        .forEach(m=>{ const c=m.getAttribute('content')||'';
          const mm=c.match(/url\s*=\s*['"]?([^;'"]+)/i);
          if(mm&&AD_HOST.test(mm[1])) m.remove(); });
    }catch(e){}
  }
  // Block beforeunload traps that hijack leaving the page.
  window.addEventListener('beforeunload',e=>{
    try{ e.stopImmediatePropagation(); }catch(err){}
  },true);
  try{ Object.defineProperty(window,'onbeforeunload',
    {get:()=>null,set(){},configurable:true}); }catch(e){}

  // ---- 4. Ad removal + content unhide (CSS, targeted domains) -----
  const CSS=[
    'ins.adsbygoogle,[id*="google_ads" i],[class*="adsbygoogle" i],',
    '[id*="taboola" i],[class*="taboola" i],[id*="outbrain" i],',
    '[class*="mgid" i],[id*="mgid" i],iframe[src*="doubleclick" i],',
    'iframe[src*="googlesyndication" i],iframe[src*="adsterra" i],',
    'iframe[src*="propeller" i],iframe[src*="popads" i],',
    'iframe[src*="exoclick" i],iframe[src*="hilltopads" i],',
    '[class*="sticky-ad" i],[id*="sticky-ad" i],',
    '[class*="ad-container" i],[id*="ad-container" i],',
    '[class*="banner-ad" i],[id*="banner-ad" i]',
    '{display:none!important;visibility:hidden!important;}',
    // Unhide: wall hides content itself -> black screen. Targeted
    // domains only, so forcing visibility here is safe.
    'html,body,main,article,[role="main"],#content,.content,#main,',
    '.main-content,#__next,#root,#app,body>div,body>section{opacity:1!important;',
    'filter:none!important;-webkit-filter:none!important;',
    'backdrop-filter:none!important;-webkit-backdrop-filter:none!important;',
    'visibility:visible!important;pointer-events:auto!important;}',
    // Pseudo-element backdrop (grey blur layer with no DOM node):
    'html::before,html::after,body::before,body::after,',
    'main::before,main::after{backdrop-filter:none!important;',
    '-webkit-backdrop-filter:none!important;filter:none!important;}',
    'html,body{overflow:auto!important;max-height:none!important;}',
    '.zee-proceed{outline:3px solid #22c55e!important;',
    'outline-offset:2px!important;box-shadow:0 0 0 4px rgba(34,197,94,.35)!important;}'
  ].join('');
  function injectCss(){
    try{
      if(document.getElementById('zee-cleaner-css')) return;
      const s=document.createElement('style');
      s.id='zee-cleaner-css'; s.textContent=CSS;
      (document.head||document.documentElement).appendChild(s);
    }catch(e){}
  }

  const NEVER_KILL=/^(HTML|BODY|MAIN|ARTICLE|HEADER|NAV|FOOTER|FORM)$/;
  function kill(el){
    try{ el.remove(); }
    catch(e){ try{ el.style.setProperty('display','none','important'); }catch(x){} }
  }
  function isWallText(t){ return !!t&&WALL.test(t)&&PLEA.test(t); }

  function sweep(){
    if(!document.body) return;
    injectCss(); ensureBait(); killMetaRefresh(); fixBlankTargets();
    try{
      // Wall overlays by name or text.
      document.querySelectorAll(
        'div,section,aside,dialog,[role="alertdialog"]'
      ).forEach(el=>{
        if(NEVER_KILL.test(el.tagName||'')) return;
        const name=((el.id||'')+' '+(el.className||''));
        const t=(el.textContent||'').slice(0,800);
        if(!isWallText(t)) return;
        let node=el,overlay=null;
        for(let d=0;d<6&&node&&node!==document.body;d++){
          if(NEVER_KILL.test(node.tagName||'')) break;
          const pos=getComputedStyle(node).position;
          if(pos==='fixed'||pos==='absolute'||node.tagName==='DIALOG'||
             /modal|overlay|popup|wall|dialog|backdrop/i.test(
               (node.id||'')+' '+(node.className||''))){ overlay=node; break; }
          node=node.parentElement;
        }
        kill(overlay||el);
      });
      // Promo interstitial + grey-blur backdrop + click-under layer,
      // regardless of wall text (1.1.0). Promo: fixed/absolute,
      // large, high z-index, promo text/img/link, no Proceed/form.
      // Backdrop: fixed/absolute covering >=85% viewport, grey/dark
      // translucent bg OR backdrop blur, no Proceed inside.
      // Click-under: fixed/absolute covering >=85%, transparent.
      document.querySelectorAll('div,section,aside,a').forEach(el=>{
        if(NEVER_KILL.test(el.tagName||'')) return;
        if(el.id==='zee-bait'||el.id==='zee-cleaner-css') return;
        const txt=(el.textContent||'').trim();
        if(PROCEED.test(txt)&&!/step\s*:?\s*\d\s*\/\s*3/i.test(txt)&&
           el.querySelector&&el.querySelector('a,button')) {
          // Container holding the real Proceed control: keep, unless
          // it is itself only a promo (checked below by PROMO+img).
          if(!PROMO.test(txt)) return;
        }
        if(el.querySelector&&el.querySelector('input,form,textarea,select')) return;
        const cs=getComputedStyle(el);
        if(cs.position!=='fixed'&&cs.position!=='absolute') return;
        const r=el.getBoundingClientRect();
        if(r.width<innerWidth*0.35||r.height<innerHeight*0.25) return;
        const cover=r.width>=innerWidth*0.85&&r.height>=innerHeight*0.85;
        const z=parseInt(cs.zIndex,10);
        const highZ=isNaN(z)?cover:z>=100;
        if(!highZ&&!cover) return;
        const bg=cs.backgroundColor||'';
        const m=bg.match(/rgba?\(\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)(?:\s*,\s*([\d.]+))?\)/);
        let greyDark=false,translucent=false;
        if(m){
          const R=+m[1],G=+m[2],B=+m[3],A=m[4]===undefined?1:parseFloat(m[4]);
          translucent=A>0.15&&A<0.98;
          greyDark=(Math.max(R,G,B)<90)||
            (Math.abs(R-G)<18&&Math.abs(G-B)<18&&translucent);
        }
        const blurred=(cs.backdropFilter&&cs.backdropFilter!=='none')||
          (cs.webkitBackdropFilter&&cs.webkitBackdropFilter!=='none')||
          (cs.filter&&/blur/.test(cs.filter));
        const op=parseFloat(cs.opacity);
        const transparent=op<0.05||bg==='rgba(0, 0, 0, 0)';
        const promo=PROMO.test(txt)||
          !!(el.querySelector&&el.querySelector(
            'img[alt*="promo" i],img[alt*="shopee" i],img[alt*="move2link" i],a[href*="shopee" i]'));
        if(cover&&(greyDark||blurred||transparent)) kill(el);
        else if(promo&&txt.length<600) kill(el);
        else if(cover&&transparent) kill(el);
      });
      // Unblur ancestors/wrappers: blur may sit on a plain wrapper
      // div (not body/main), or brightness(0) black filter.
      document.querySelectorAll('body>div,body>section,main,article,#content,#main')
        .forEach(el=>{
          try{
            const cs=getComputedStyle(el);
            if(cs.filter&&cs.filter!=='none')
              el.style.setProperty('filter','none','important');
            if(cs.backdropFilter&&cs.backdropFilter!=='none')
              el.style.setProperty('backdrop-filter','none','important');
            if(cs.webkitBackdropFilter&&cs.webkitBackdropFilter!=='none')
              el.style.setProperty('-webkit-backdrop-filter','none','important');
            if(parseFloat(cs.opacity)<1)
              el.style.setProperty('opacity','1','important');
            if(cs.visibility==='hidden')
              el.style.setProperty('visibility','visible','important');
          }catch(e){}
        });
      // Ad iframes to known ad hosts.
      document.querySelectorAll('iframe').forEach(f=>{
        if(AD_HOST.test(f.src||'')) kill(f);
      });
      // Unhide direct content wrappers + remove lock classes.
      [document.documentElement,document.body].forEach(el=>{
        if(!el) return;
        [...el.classList].forEach(c=>{
          if(/^(modal-open|no-scroll|noscroll|overflow-hidden|scroll-lock|locked|blur|blurred|adblock|adblock-detected|anti-adblock|wall-active)$/i.test(c))
            el.classList.remove(c);
        });
        el.style.setProperty('opacity','1','important');
        el.style.setProperty('filter','none','important');
        el.style.setProperty('visibility','visible','important');
        el.style.setProperty('overflow','auto','important');
      });
      highlightProceed();
    }catch(e){}
  }

  // ---- 5. Proceed highlight (no timer skip: token safety) ---------
  let scrolled=false;
  function highlightProceed(){
    try{
      const els=[...document.querySelectorAll('a,button,[role="button"]')];
      const btn=els.find(el=>PROCEED.test((el.textContent||'').trim())&&
        el.getBoundingClientRect().width>40);
      if(!btn) return;
      btn.classList.add('zee-proceed');
      if(!scrolled){
        scrolled=true;
        setTimeout(()=>{ try{ btn.scrollIntoView(
          {behavior:'smooth',block:'center'}); }catch(e){} },800);
      }
    }catch(e){}
  }

  // ---- Persistent observer for page life ---------------------------
  let started=false;
  function start(){
    if(started||!document.body) return; started=true;
    sweep();
    [400,1500,3000,6000].forEach(ms=>setTimeout(sweep,ms));
    let queued=false;
    const obs=new MutationObserver(()=>{
      if(queued) return; queued=true;
      setTimeout(()=>{ queued=false; sweep(); },400);
    });
    obs.observe(document.documentElement,
      {childList:true,subtree:true,attributes:true,
       attributeFilter:['class','style','hidden']});
    ['click','touchend','scroll'].forEach(ev=>
      document.addEventListener(ev,()=>setTimeout(sweep,500),
        {passive:true,capture:true}));
    document.addEventListener('visibilitychange',
      ()=>{ if(!document.hidden) sweep(); });
  }
  injectCss();
  if(document.readyState==='loading')
    document.addEventListener('DOMContentLoaded',start,{once:true});
  else start();
})();
