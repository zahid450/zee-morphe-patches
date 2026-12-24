// Experimental 2 runtime (GPL-3.0): anti-adblock wall removal.
// Method learned from uBlock Origin scriptlets / Brave anti-adblock
// list approach (credit: uBlockOrigin/uAssets, Brave adblock resources):
// cosmetic wall removal + scroll unlock + bait/global spoof for rechecks,
// re-applied by MutationObserver because walls re-add themselves.
// Injection route is the proven 1.0.40 one: percent-encoded
// javascript: URL via TabImpl.x(LoadUrlParams) (non-void), http(s) only.
// NEVER WebContents.a3 evaluateJavaScript (WebUI-only, native SIGTRAP).
package exp2.runtime;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.net.URLEncoder;

public final class AntiAdblock {
    private static Method sLoadUrl;
    private static boolean sLookupDone;

    private AntiAdblock() {
    }

    // 2.0.7 BLACK-SCREEN DEEP FIX (Zahid 24 Dec 16:50: Shields OFF
    // + userscript OFF still black). Promo interstitial over grey
    // blurred backdrop + click-under; patched Brave blocks promo
    // image/script but backdrop remains -> near-black. Kill
    // promo+backdrop regardless of text, unblur wrappers, bait +
    // adsbygoogle stub, persistent observer.
    private static final String SCRIPT =
        "(function(){try{ if(window.__exp2AntiAdblock)return;window.__exp2AntiAdblock=1; var spoof={canRunAds:true,isAdBlockActive:false,adblock:false,adBlockEnabled:false,hasAdBlocker:fals"
        + "e,__adblock:false}; for(var k in spoof){try{Object.defineProperty(window,k,{get:(function(v){return function(){return v;};})(spoof[k]),set:function(){},configurable:true});}catch(e"
        + "){}} try{if(!window.adsbygoogle){var q=[];q.push=function(){return 1;};q.loaded=true;Object.defineProperty(window,'adsbygoogle',{get:function(){return q;},set:function(){},configur"
        + "able:true});}}catch(e){} var pats=[/access blocked/i,/detected that you.{0,3}re using an ad ?block/i,/disable your ad ?block/i,/turn off your ad ?block/i,/whitelist this (web)?site"
        + "/i,/ad ?blocker (detected|found)/i,/please (disable|allow) (your )?ad/i,/using an ad ?blocker/i]; var PROMO=/shopee|tiktok promo|god of war|move2link|you are so lucky|protect your "
        + "pc/i; var LOCK=/^(modal-open|no-scroll|noscroll|overflow-hidden|scroll-lock|locked|blur|blurred|content-blur|adblock|adblock-detected|anti-adblock|wall-active)$/i; var NEVER=/^(HTM"
        + "L|BODY|MAIN|ARTICLE|HEADER|NAV|FOOTER|FORM)$/; function kill(el){try{el.remove();}catch(e){try{el.style.setProperty('display','none','important');}catch(x){}}} function ensureBait("
        + "){try{if(!document.body)return;var b=document.getElementById('zee-bait');if(!b){b=document.createElement('div');b.id='zee-bait';b.className='adsbox ad-banner pub_300x250';b.setAttr"
        + "ibute('aria-hidden','true');document.body.appendChild(b);}b.style.cssText='position:absolute!important;left:-9999px!important;top:0!important;width:300px!important;height:250px!imp"
        + "ortant;display:block!important;visibility:visible!important;opacity:1!important;';}catch(e){}} function unhide(el,content){if(!el)return;try{var cs=getComputedStyle(el); if(parseFl"
        + "oat(cs.opacity)<1)el.style.setProperty('opacity','1','important'); if(cs.filter&&cs.filter!=='none')el.style.setProperty('filter','none','important'); if(cs.webkitFilter&&cs.webkit"
        + "Filter!=='none')el.style.setProperty('-webkit-filter','none','important'); if(cs.backdropFilter&&cs.backdropFilter!=='none')el.style.setProperty('backdrop-filter','none','important"
        + "'); if(cs.webkitBackdropFilter&&cs.webkitBackdropFilter!=='none')el.style.setProperty('-webkit-backdrop-filter','none','important'); if(cs.visibility==='hidden'||cs.visibility==='c"
        + "ollapse')el.style.setProperty('visibility','visible','important'); if(content&&cs.display==='none')el.style.setProperty('display','block','important'); if(cs.pointerEvents==='none'"
        + ")el.style.setProperty('pointer-events','auto','important'); if(cs.overflow==='hidden'||cs.overflowY==='hidden')el.style.setProperty('overflow','auto','important'); if(el.style.maxH"
        + "eight&&/^(0|1px|100vh|100dvh)/.test(el.style.maxHeight))el.style.setProperty('max-height','none','important'); if(el.style.height==='0px'||el.style.height==='1px')el.style.setPrope"
        + "rty('height','auto','important'); Array.prototype.slice.call(el.classList).forEach(function(c){if(LOCK.test(c))el.classList.remove(c);}); if(el.hasAttribute&&el.hasAttribute('hidde"
        + "n'))el.removeAttribute('hidden'); if(content&&el.getAttribute&&el.getAttribute('aria-hidden')==='true')el.removeAttribute('aria-hidden'); }catch(e){}} function promoBackdrop(){var "
        + "found=false;try{ document.querySelectorAll('div,section,aside,a').forEach(function(el){ if(NEVER.test(el.tagName||'')||el.id==='zee-bait')return; var txt=(el.textContent||'').trim("
        + "); if(el.querySelector&&el.querySelector('input,form,textarea,select'))return; if(/proceed now|continue|get link/i.test(txt)&&el.querySelector&&el.querySelector('a,button')&&!PROMO"
        + ".test(txt))return; var cs=getComputedStyle(el); if(cs.position!=='fixed'&&cs.position!=='absolute')return; var r=el.getBoundingClientRect(); if(r.width<innerWidth*0.35||r.height<in"
        + "nerHeight*0.25)return; var cover=r.width>=innerWidth*0.85&&r.height>=innerHeight*0.85; var z=parseInt(cs.zIndex,10);var highZ=isNaN(z)?cover:z>=100; if(!highZ&&!cover)return; var b"
        + "g=cs.backgroundColor||''; var m=bg.match(/rgba?\\(\\s*(\\d+)\\s*,\\s*(\\d+)\\s*,\\s*(\\d+)(?:\\s*,\\s*([\\d.]+))?\\)/); var greyDark=false,translucent=false; if(m){var R=+m[1],G=+m[2],B=+m[3],A"
        + "=m[4]===undefined?1:parseFloat(m[4]);translucent=A>0.15&&A<0.98;greyDark=(Math.max(R,G,B)<90)||(Math.abs(R-G)<18&&Math.abs(G-B)<18&&translucent);} var blurred=(cs.backdropFilter&&c"
        + "s.backdropFilter!=='none')||(cs.webkitBackdropFilter&&cs.webkitBackdropFilter!=='none')||(cs.filter&&/blur/.test(cs.filter)); var transparent=parseFloat(cs.opacity)<0.05||bg==='rgb"
        + "a(0, 0, 0, 0)'; var promo=PROMO.test(txt)||!!(el.querySelector&&el.querySelector('img[alt*=\"promo\" i],img[alt*=\"shopee\" i],img[alt*=\"move2link\" i]')); if(cover&&(greyDark||blurred|"
        + "|transparent)){kill(el);found=true;} else if(promo&&txt.length<600&&(cover||blurred||highZ)){kill(el);found=true;} }); }catch(e){}return found;} function unlock(){try{unhide(docume"
        + "nt.documentElement,false);unhide(document.body,false); document.querySelectorAll('main,[role=\"main\"],article,#content,.content,#main,.main-content,#__next,#root,#app,body>div,body>"
        + "section').forEach(function(el){unhide(el,true);}); }catch(e){}} function hiddenContent(){try{var els=[document.body,document.querySelector('main,[role=\"main\"],article,#content')]; "
        + "return els.some(function(el){if(!el)return false;var cs=getComputedStyle(el); return parseFloat(cs.opacity)<0.1||cs.visibility==='hidden'||(cs.filter&&/blur|brightness\\(0/.test(cs."
        + "filter))||(el!==document.body&&cs.display==='none');});}catch(e){return false;}} function sweep(){try{if(document.hidden||!document.body)return;ensureBait();var killed=false; docum"
        + "ent.querySelectorAll('[id*=adblock i],[class*=adblock i],[id*=anti-ad i],[class*=anti-ad i],[id*=ad-block i],[class*=ad-block i]').forEach(function(el){ if(NEVER.test(el.tagName||'"
        + "'))return;var t=(el.textContent||'').slice(0,400); if(pats.some(function(p){return p.test(t);})){kill(el);killed=true;}}); var all=document.querySelectorAll('div,section,aside,dial"
        + "og'); for(var i=0;i<all.length;i++){var el=all[i]; if(!el.isConnected||el.children.length>40)continue; var t=(el.textContent||'');if(t.length<20||t.length>2000)continue; if(!pats.s"
        + "ome(function(p){return p.test(t);}))continue; var node=el,overlay=null; for(var d=0;d<6&&node.parentElement&&node.parentElement!==document.body;d++){ var cs=getComputedStyle(node);"
        + " if(cs.position==='fixed'||cs.position==='absolute'){overlay=node;break;} node=node.parentElement;} kill(overlay||el);killed=true;} try{document.querySelectorAll('*').forEach(funct"
        + "ion(host){var root=host.shadowRoot;if(!root)return; var t=(root.textContent||'').slice(0,1000); if(pats.some(function(p){return p.test(t);})){kill(host);killed=true;}});}catch(e){}"
        + " if(promoBackdrop())killed=true; if(hiddenContent())killed=true; if(killed)unlock(); }catch(e){}} sweep();setTimeout(sweep,400);setTimeout(sweep,1500);setTimeout(sweep,3000);setTim"
        + "eout(sweep,6000); var pending=false; try{var mo=new MutationObserver(function(){if(pending)return;pending=true;setTimeout(function(){pending=false;sweep();},500);}); mo.observe(doc"
        + "ument.documentElement,{childList:true,subtree:true,attributes:true,attributeFilter:['class','style','hidden']});}catch(e){} document.addEventListener('visibilitychange',function(){"
        + "if(!document.hidden)sweep();}); ['click','touchend','scroll'].forEach(function(ev){document.addEventListener(ev,function(){setTimeout(sweep,600);},{passive:true,capture:true});}); "
        + "}catch(e){}})();";

    /** Called from r1k.didFinishNavigationInPrimaryMainFrame hook. */
    public static void onNavigationFinished(Object tab) {
        try {
            if (tab == null) return;
            String url = tabUrl(tab);
            if (url == null || !(url.startsWith("http://") || url.startsWith("https://"))) return;
            Method load = loadUrlMethod(tab.getClass());
            if (load == null) return;
            Class<?> paramsClass = load.getParameterTypes()[0];
            Constructor<?> ctor = paramsClass.getConstructor(int.class, String.class);
            String jsUrl = "javascript:" + URLEncoder.encode(SCRIPT, "UTF-8")
                .replace("+", "%20");
            Object params = ctor.newInstance(0, jsUrl);
            load.invoke(tab, params);
        } catch (Throwable ignored) {
            // Never crash Brave for a wall-removal attempt.
        }
    }

    private static String tabUrl(Object tab) {
        try {
            for (Method m : tab.getClass().getMethods()) {
                if (!m.getName().equals("getUrl") || m.getParameterTypes().length != 0) continue;
                Object gurl = m.invoke(tab);
                if (gurl == null) return null;
                if (gurl instanceof String) return (String) gurl;
                try {
                    Object spec = gurl.getClass().getMethod("getSpec").invoke(gurl);
                    if (spec instanceof String) return (String) spec;
                } catch (Throwable ignored) {
                }
                return String.valueOf(gurl);
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static synchronized Method loadUrlMethod(Class<?> tabClass) {
        if (sLookupDone) return sLoadUrl;
        sLookupDone = true;
        // 1.0.40 lesson: explicit x first, then k, non-void return only;
        // the void variant only sets pending params (blank javascript: page).
        for (String name : new String[]{"x", "k"}) {
            for (Method m : tabClass.getMethods()) {
                if (!m.getName().equals(name)) continue;
                Class<?>[] p = m.getParameterTypes();
                if (p.length != 1) continue;
                if (!p[0].getName().endsWith("LoadUrlParams")) continue;
                if (m.getReturnType() == Void.TYPE) continue;
                try {
                    m.setAccessible(true);
                } catch (Throwable ignored) {
                }
                sLoadUrl = m;
                return m;
            }
        }
        return null;
    }
}
