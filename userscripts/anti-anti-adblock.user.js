// ==UserScript==
// @name         Anti-Anti-Adblock (general)
// @namespace    zahid.antianti
// @version      1.0.0
// @description  Reusable anti-anti-adblock layer: bait alive, fake ad globals, spoofed ad-script load + bait network success, wall/promo/backdrop removal, unblur. Stealth everywhere; aggressive clean only on allowlisted wall sites (move2link/siendu). Brave privacy defaults stay intact globally.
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
// @exclude      *://*.paypal.com/*
// @exclude      *://*.stripe.com/*
// @run-at       document-start
// @grant        none
// ==/UserScript==
// Zahid, 24 Dec 2026. Detection methods countered:
//  1 bait element (adsbox div offsetHeight/display check)
//  2 ad script load check (adsbygoogle.js onload/onerror, globals)
//  3 network request check (fetch/XHR to ad URL, expects failure)
//  4 computed style of bait/ad slots
//  5 iframe ad slot presence/size
//  6 global vars (canRunAds, isAdBlockActive, ...)
// Modes: STEALTH (everywhere): bait+globals+script/network spoof,
// wall/backdrop removal only when wall signature found.
// ALLOWLIST (move2link/siendu): aggressive promo/backdrop/click-
// under removal + unblur; pair with Shields OFF for that site only
// so detection never triggers, script cleans silently.
// Risks: fetch/XHR spoof only for known ad-check URLs; script-load
// spoof only for known ad hosts; never spoof first-party APIs.
(function(){'use strict';
  if(window.__zeeAntiAnti) return; window.__zeeAntiAnti=1;
  const HOST=location.hostname;
  const AGGRESSIVE=/(^|\.)(move2link\.co|siendu\.com)$/i.test(HOST);
  const AD_HOST=/(doubleclick|googlesyndication|googleadservices|adservice|pagead|adsbygoogle|adnxs|adsrvr|popads|popcash|propellerads|adsterra|hilltopads|exoclick|juicyads|clickadu|onclickads|onclkds|admaven|bidvertiser|taboola|outbrain|mgid|revcontent)/i;
  const WALL=/ad ?block/i;
  const PLEA=/(disable|turn off|whitelist|detected|allow|enable ads|using an ad|access blocked|please)/i;
  const PROMO=/shopee|tiktok promo|god of war|move2link|you are so lucky|protect your pc/i;
  const NEVER=/^(HTML|BODY|MAIN|ARTICLE|HEADER|NAV|FOOTER|FORM)$/;

  // --- globals + adsbygoogle stub (script-load check) ---
  const spoof={canRunAds:true,isAdBlockActive:false,adblock:false,
    adBlockEnabled:false,hasAdBlocker:false,__adblock:false,
    adblockDetected:false};
  for(const k in spoof){try{Object.defineProperty(window,k,
    {get:(v=>()=>v)(spoof[k]),set(){},configurable:true});}catch(e){}}
  try{if(!window.adsbygoogle){const q=[];q.push=()=>1;q.loaded=true;
    Object.defineProperty(window,'adsbygoogle',
      {get:()=>q,set(){},configurable:true});}}catch(e){}

  // --- script load spoof: ad script inserted -> fake success ---
  try{
    const origAppend=Node.prototype.appendChild;
    Node.prototype.appendChild=function(node){
      try{
        if(node&&node.tagName==='SCRIPT'&&AD_HOST.test(node.src||'')){
          setTimeout(()=>{try{node.dispatchEvent(new Event('load'));
            if(typeof node.onload==='function')node.onload();}catch(e){}},0);
          return node; // not inserted: no real ad code runs
        }
      }catch(e){}
      return origAppend.call(this,node);
    };
  }catch(e){}

  // --- network bait check: fetch/XHR to ad URL -> fake 200 ---
  try{
    const origFetch=window.fetch;
    if(origFetch)window.fetch=function(input,init){
      const u=String((input&&input.url)||input||'');
      if(AD_HOST.test(u))return Promise.resolve(
        new Response('',{status:200,statusText:'OK'}));
      return origFetch.apply(this,arguments);
    };
  }catch(e){}
  try{
    const origOpen=XMLHttpRequest.prototype.open;
    const origSend=XMLHttpRequest.prototype.send;
    XMLHttpRequest.prototype.open=function(m,u){
      this.__zeeAdCheck=AD_HOST.test(String(u||''));
      return origOpen.apply(this,arguments);
    };
    XMLHttpRequest.prototype.send=function(){
      if(this.__zeeAdCheck){
        const xhr=this;
        setTimeout(()=>{try{
          Object.defineProperty(xhr,'readyState',{get:()=>4});
          Object.defineProperty(xhr,'status',{get:()=>200});
          Object.defineProperty(xhr,'responseText',{get:()=>''});
          if(typeof xhr.onreadystatechange==='function')xhr.onreadystatechange();
          if(typeof xhr.onload==='function')xhr.onload();
          xhr.dispatchEvent(new Event('load'));
        }catch(e){}},0);
        return;
      }
      return origSend.apply(this,arguments);
    };
  }catch(e){}

  function kill(el){try{el.remove();}
    catch(e){try{el.style.setProperty('display','none','important');}catch(x){}}}
  function ensureBait(){
    try{if(!document.body)return;
      let b=document.getElementById('zee-bait');
      if(!b){b=document.createElement('div');b.id='zee-bait';
        b.className='adsbox ad-banner pub_300x250';
        b.setAttribute('aria-hidden','true');document.body.appendChild(b);}
      b.style.cssText='position:absolute!important;left:-9999px!important;'+
        'top:0!important;width:300px!important;height:250px!important;'+
        'display:block!important;visibility:visible!important;opacity:1!important;';
    }catch(e){}
  }
  function unhide(el,content){
    if(!el)return;try{const cs=getComputedStyle(el);
      if(parseFloat(cs.opacity)<1)el.style.setProperty('opacity','1','important');
      if(cs.filter&&cs.filter!=='none')el.style.setProperty('filter','none','important');
      if(cs.backdropFilter&&cs.backdropFilter!=='none')
        el.style.setProperty('backdrop-filter','none','important');
      if(cs.webkitBackdropFilter&&cs.webkitBackdropFilter!=='none')
        el.style.setProperty('-webkit-backdrop-filter','none','important');
      if(cs.visibility==='hidden')el.style.setProperty('visibility','visible','important');
      if(content&&cs.display==='none')el.style.setProperty('display','block','important');
      if(cs.pointerEvents==='none')el.style.setProperty('pointer-events','auto','important');
      if(cs.overflow==='hidden'||cs.overflowY==='hidden')
        el.style.setProperty('overflow','auto','important');
      [...el.classList].forEach(c=>{
        if(/^(modal-open|no-scroll|noscroll|overflow-hidden|scroll-lock|locked|blur|blurred|adblock|adblock-detected|anti-adblock|wall-active)$/i.test(c))
          el.classList.remove(c);});
    }catch(e){}
  }
  function promoBackdrop(){
    let found=false;
    try{document.querySelectorAll('div,section,aside,a').forEach(el=>{
      if(NEVER.test(el.tagName||'')||el.id==='zee-bait')return;
      const txt=(el.textContent||'').trim();
      if(el.querySelector&&el.querySelector('input,form,textarea,select'))return;
      if(/proceed now|continue|get link/i.test(txt)&&
         el.querySelector&&el.querySelector('a,button')&&!PROMO.test(txt))return;
      const cs=getComputedStyle(el);
      if(cs.position!=='fixed'&&cs.position!=='absolute')return;
      const r=el.getBoundingClientRect();
      if(r.width<innerWidth*0.35||r.height<innerHeight*0.25)return;
      const cover=r.width>=innerWidth*0.85&&r.height>=innerHeight*0.85;
      const z=parseInt(cs.zIndex,10);
      const highZ=isNaN(z)?cover:z>=100;
      if(!highZ&&!cover)return;
      const bg=cs.backgroundColor||'';
      const m=bg.match(/rgba?\(\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)(?:\s*,\s*([\d.]+))?\)/);
      let greyDark=false;
      if(m){const R=+m[1],G=+m[2],B=+m[3],
        A=m[4]===undefined?1:parseFloat(m[4]);
        greyDark=(Math.max(R,G,B)<90)||
          (Math.abs(R-G)<18&&Math.abs(G-B)<18&&A>0.15&&A<0.98);}
      const blurred=(cs.backdropFilter&&cs.backdropFilter!=='none')||
        (cs.webkitBackdropFilter&&cs.webkitBackdropFilter!=='none')||
        (cs.filter&&/blur/.test(cs.filter));
      const transparent=parseFloat(cs.opacity)<0.05||bg==='rgba(0, 0, 0, 0)';
      const promo=PROMO.test(txt)||!!(el.querySelector&&
        el.querySelector('img[alt*="promo" i],img[alt*="shopee" i],img[alt*="move2link" i]'));
      // Stealth: only with wall/promo signature. Aggressive: any
      // covering grey/blur/transparent layer on allowlisted sites.
      if(cover&&(greyDark||blurred||transparent)&&(AGGRESSIVE||promo||blurred)){
        kill(el);found=true;}
      else if(promo&&txt.length<600&&(cover||blurred||highZ)){
        kill(el);found=true;}
    });}catch(e){}
    return found;
  }
  function sweep(){
    if(!document.body||document.hidden)return;
    ensureBait();let killed=false;
    try{
      document.querySelectorAll('div,section,aside,dialog').forEach(el=>{
        if(NEVER.test(el.tagName||''))return;
        const t=(el.textContent||'').slice(0,800);
        if(!(WALL.test(t)&&PLEA.test(t)))return;
        let node=el,overlay=null;
        for(let d=0;d<6&&node&&node!==document.body;d++){
          if(NEVER.test(node.tagName||''))break;
          const pos=getComputedStyle(node).position;
          if(pos==='fixed'||pos==='absolute'){overlay=node;break;}
          node=node.parentElement;}
        kill(overlay||el);killed=true;
      });
      document.querySelectorAll('*').forEach(h=>{
        const root=h.shadowRoot;if(!root)return;
        const t=(root.textContent||'').slice(0,800);
        if(WALL.test(t)&&PLEA.test(t)){kill(h);killed=true;}
      });
    }catch(e){}
    if(promoBackdrop())killed=true;
    if(killed||AGGRESSIVE){
      unhide(document.documentElement,false);
      unhide(document.body,false);
      document.querySelectorAll('main,[role="main"],article,#content,#main,body>div,body>section')
        .forEach(el=>unhide(el,true));
    }
  }
  let started=false;
  function start(){
    if(started||!document.body)return;started=true;
    sweep();[400,1500,3000,6000].forEach(ms=>setTimeout(sweep,ms));
    let q=false;
    const obs=new MutationObserver(()=>{
      if(q)return;q=true;setTimeout(()=>{q=false;sweep();},500);});
    obs.observe(document.documentElement,{childList:true,subtree:true,
      attributes:true,attributeFilter:['class','style','hidden']});
    ['click','touchend','scroll'].forEach(ev=>
      document.addEventListener(ev,()=>setTimeout(sweep,600),
        {passive:true,capture:true}));
    document.addEventListener('visibilitychange',
      ()=>{if(!document.hidden)sweep();});
  }
  if(document.readyState==='loading')
    document.addEventListener('DOMContentLoaded',start,{once:true});
  else start();
})();
