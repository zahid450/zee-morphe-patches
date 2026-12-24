// ==UserScript==
// @name         Age Gate Auto-Accept (Experimental 2)
// @namespace    experimental2
// @version      1.0.2
// @description  Auto-accept 18+ / adult age-verification popups: pre-seeds common age-verified cookies and clicks the affirmative button in a detected age gate. For adults only. Does not bypass real ID/age verification, login walls, or server-side checks.
// @match        *://*/*
// @grant        none
// @run-at       document-start
// ==/UserScript==
// Pattern credit: Morphe/ReVanced "Remove subreddit dialog" (Reddit NSFW
// warning auto-dismiss) and "Remove viewer discretion dialog" (YouTube
// age-restricted dialog auto-accept) — GPL-3.0 ecosystem. Those patches
// dismiss a native dialog; in Brave the gate is web DOM, so the same
// idea is implemented here as a userscript (install via Tampermonkey
// extension or Brave Userscripts). Cookie names from common age-gate
// implementations (age_verified / ageVerified / over18 style gates).
(function(){'use strict';
  // Phase 1 (document-start): pre-seed the cookie/localStorage names
  // common age gates check before rendering, so many gates never show.
  // First-party only; 1 year. Installing this script is the opt-in.
  const YEAR=365*24*60*60;
  // 1.0.1: disclaimer_accepted removed - it is not age-specific and
  // could pre-accept a non-age disclaimer on an unrelated site.
  const cookies={age_verified:'1',ageVerified:'true',over18:'1',
    is_adult:'1',adult_verified:'1',age_verification:'1',
    age_gate_accepted:'1'};
  try{
    for(const k in cookies)
      document.cookie=k+'='+cookies[k]+'; path=/; max-age='+YEAR+'; SameSite=Lax';
  }catch(e){}
  try{
    for(const k in cookies) localStorage.setItem(k,cookies[k]);
  }catch(e){}

  // Phase 2: if a gate still renders, click its affirmative control.
  // Only inside a container whose text actually looks like an age gate,
  // and never an exit/under-age control.
  const GATE=/\b(18\s*\+|over\s*18|18\s*(years|or older)|age\s*(verification|gate|restricted)|adult\s*(content|only|website)|are you (of )?(legal )?age|confirm (your|you are).{0,20}(age|18|adult)|i am (an )?adult)\b/i;
  // 1.0.1 false-click guard: strong age wording anywhere in the label,
  // OR a generic word only as the WHOLE label. 1.0.0 matched generic
  // words inside any label, so "Continue shopping" inside a page
  // section mentioning adult content could be clicked.
  const YES_STRONG=/\b(i am (18|an adult|over)|i'?m (18|over|an adult)|yes[, ]+i am|enter (site|website)|18\s*\+|over 18|of legal age)\b/i;
  const YES_GENERIC=/^(yes|enter|continue|confirm|agree|accept|proceed|verify|i understand)[.!]?$/i;
  const NO=/\b(exit|leave|under|below|no\b|not (18|an adult)|go back|close)\b/i;
  // 1.0.2: bounded retry. 1.0.1's WeakSet meant a button whose first
  // click did not dismiss the gate (checkbox race, re-render) was
  // never retried. Now max 3 attempts per element, 2s apart.
  const attempts=new WeakMap();
  let scanning=false;

  function visible(el){
    if(!el||!el.getBoundingClientRect) return false;
    const r=el.getBoundingClientRect();
    if(r.width===0||r.height===0) return false;
    const s=getComputedStyle(el);
    return s.display!=='none'&&s.visibility!=='hidden';
  }
  function gateContainer(el){
    // Walk up a few levels looking for age-gate wording around the button.
    let n=el;
    for(let i=0;i<6&&n;i++){
      const t=(n.textContent||'').slice(0,2000);
      if(GATE.test(t)) return n;
      n=n.parentElement;
    }
    return null;
  }
  function scan(){
    if(scanning||!document.body) return; scanning=true;
    try{
      const btns=document.querySelectorAll(
        'button,a,input[type="button"],input[type="submit"],[role="button"]');
      for(const el of btns){
        const att=attempts.get(el);
        if((att&&(att.n>=3||Date.now()-att.t<2000))||!visible(el)) continue;
        const txt=(el.textContent||el.value||el.getAttribute('aria-label')||'')
          .trim().replace(/\s+/g,' ');
        if(!txt||txt.length>80||NO.test(txt)||!(YES_STRONG.test(txt)||YES_GENERIC.test(txt))) continue;
        const gate=gateContainer(el);
        if(!gate) continue;
        // Tick only age-confirmation checkboxes inside the gate.
        // 1.0.0 ticked EVERY checkbox in the container, which could
        // opt into newsletter/marketing/terms boxes sharing the gate.
        // click() (not checked=true) so framework-controlled
        // checkboxes see the real input/change events.
        gate.querySelectorAll('input[type="checkbox"]').forEach(c=>{
          if(c.checked) return;
          let label=(c.id&&gate.querySelector('label[for="'+c.id+'"]')||{}).textContent||'';
          if(!label&&c.closest) label=(c.closest('label')||{}).textContent||'';
          const ctx=(label+' '+(c.name||'')+' '+(c.id||'')+' '+
            (c.getAttribute('aria-label')||'')).toLowerCase();
          if(/18|age|adult|legal|confirm|verify|over/.test(ctx)&&
             !/newsletter|marketing|subscribe|offers/.test(ctx)) c.click();
        });
        attempts.set(el,{n:(att?att.n:0)+1,t:Date.now()});
        el.click();
        return; // one accept per scan; observer re-scans if another appears
      }
    }finally{ scanning=false; }
  }

  const start=()=>{
    scan();
    // Bounded: observe DOM changes (debounced) for 60s, then stop.
    // No forever polling (timer-skip 1.0.2 lesson: battery/breakage).
    let queued=false;
    const obs=new MutationObserver(()=>{
      if(queued) return; queued=true;
      setTimeout(()=>{ queued=false; scan(); },250);
    });
    if(document.body)
      obs.observe(document.body,{childList:true,subtree:true});
    setTimeout(()=>obs.disconnect(),60000);
  };
  if(document.readyState==='loading')
    document.addEventListener('DOMContentLoaded',start);
  else start();
})();
