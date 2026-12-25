const fs=require('fs'),vm=require('vm'),assert=require('assert');
const src=fs.readFileSync(__dirname+'/../userscripts/anti-adblock-wall.user.js','utf8');
class El{
 constructor(tag,opts={}){this.nodeType=1;this.tagName=tag.toUpperCase();this.children=opts.children||[];this.textContent=opts.text||'';
  this.className=opts.className||'';this.id=opts.id||'';this.parentElement=opts.parent||null;this.shadowRoot=null;
  this._cs=Object.assign({position:'static',opacity:'1',filter:'none',visibility:'visible',display:'block',pointerEvents:'auto',overflow:'visible',backgroundColor:'rgba(0, 0, 0, 0)',backdropFilter:'none'},opts.cs||{});
  this._rect=opts.rect||{width:1000,height:800};this.removed=false;this._attrs={};
  const set=new Set(this.className.split(/\s+/).filter(Boolean));
  this.classList={add:c=>set.add(c),remove:c=>set.delete(c),contains:c=>set.has(c),[Symbol.iterator]:()=>set[Symbol.iterator]()};
  this.style={setProperty:(k,v)=>{this._cs[k==='opacity'?'opacity':k]=v;},maxHeight:'',height:''};}
 getBoundingClientRect(){return this._rect;}
 querySelector(){return null;} getAttribute(k){return this._attrs[k]||null;}
 hasAttribute(){return false;} removeAttribute(){} remove(){this.removed=true;}
}
function run(elements,bodyCs={}){
 let now=1000000; const timers=[]; const listeners={}; let observer;
 const body=new El('body',{cs:bodyCs}); body.children=elements;
 const docEl=new El('html');
 const document={body,documentElement:docEl,hidden:false,readyState:'complete',
  querySelectorAll(sel){
    if(sel==='*')return elements;
    if(sel.includes('main'))return [];
    if(sel==='div,section,aside')return elements.filter(e=>!e.removed);
    return elements.filter(e=>!e.removed);},
  querySelector(){return null;},createTreeWalker:null,
  addEventListener:(ev,fn)=>{listeners[ev]=fn;}};
 const window={}; window.__zeeDetectionLayerV11=1;
 const sandbox={window,document,location:{hostname:'example.com'},innerWidth:1000,innerHeight:800,
  getComputedStyle:el=>el._cs,MutationObserver:class{constructor(cb){this.cb=cb;observer=this;}observe(){}},
  NodeFilter:{SHOW_TEXT:4},console,
  setTimeout:(fn,ms)=>{timers.push({fn,at:now+ms});return timers.length;},
  Date:{now:()=>now}};
 sandbox.globalThis=sandbox;
 vm.createContext(sandbox); vm.runInContext(src,sandbox);
 return {body,timers,listeners,advance(ms){now+=ms;},emit(records){if(observer)observer.cb(records);},flush(){timers.splice(0).forEach(t=>t.fn());}};
}
const wall=()=>new El('div',{text:'Please disable your ad blocker',className:'adblock-overlay',cs:{position:'fixed'}});
const backdrop=(bg,extra={})=>new El('div',{className:'modal-backdrop',cs:Object.assign({position:'fixed',backgroundColor:bg},extra)});
// 1 wall + near-opaque orphan same sweep
let w=wall(),b=backdrop('rgba(0, 0, 0, 0.82)');run([w,b]);assert(w.removed&&b.removed,'case1');
// 2 transparent legit overlay survives even with wall
w=wall();b=backdrop('rgba(0, 0, 0, 0)');run([w,b]);assert(w.removed&&!b.removed,'case2 transparent');
// 2b low-alpha legit modal backdrop survives
w=wall();b=backdrop('rgba(0, 0, 0, 0.1)');run([w,b]);assert(!b.removed,'case2b low alpha');
// 3 orphan, no prior wall, visible content: stays
b=backdrop('rgba(0, 0, 0, 0.9)');run([b]);assert(!b.removed,'case3 no wall');
// 4 grey-blur promo + an explicit wall + hidden content
w=wall();b=backdrop('rgba(150, 150, 150, 0.6)',{backdropFilter:'blur(8px)'});
let r=run([w,b],{opacity:'0'});
assert(w.removed&&b.removed,'case4 wall and grey blur');assert(r.body._cs.opacity==='1','case4 unhide');
// 4b: coloured blur must not be mistaken for the neutral-grey promo layer
const coloredWall=wall(), coloredEls=[coloredWall], coloredRun=run(coloredEls);
const coloredBlur=backdrop('rgba(20, 80, 160, 0.7)',{backdropFilter:'blur(8px)'});
coloredEls.push(coloredBlur);coloredRun.advance(10000);coloredRun.listeners.click();coloredRun.flush();
assert(!coloredBlur.removed,'case4b coloured blur preserved');
// 5 grace: wall killed, orphan appears later within 25s
w=wall();const els=[w];r=run(els);assert(w.removed,'case5 wall');
b=backdrop('rgba(0, 0, 0, 0.9)');els.push(b);r.advance(10000);
r.listeners.click();r.flush();assert(b.removed,'case5 grace orphan');
// 6 after grace expiry orphan stays
w=wall();const els2=[w];r=run(els2);b=backdrop('rgba(0, 0, 0, 0.9)');els2.push(b);
r.advance(30000);r.listeners.click();r.flush();assert(!b.removed,'case6 grace expired');
// 7: hidden content without wall evidence must not be force-unhidden
b=backdrop('rgba(0, 0, 0, 0.9)');r=run([b],{opacity:'0'});
assert(!b.removed,'case7 dark layer without wall stays');
assert(r.body._cs.opacity==='0','case7 unrelated hidden content stays hidden');
// 8: ordinary article text about ad blockers is not a wall
const article=new El('article',{text:'Please disable your ad blocker? This article explains adblock filters.'});
r=run([article],{opacity:'0'});
assert(!article.removed&&r.body._cs.opacity==='0','case8 article is not a wall');
// 9: wall appears and disappears before the next sweep; observer retains evidence
r=run([],{opacity:'0'});w=wall();
r.emit([{target:r.body,addedNodes:[w],removedNodes:[]},{target:r.body,addedNodes:[],removedNodes:[w]}]);
r.advance(600);r.flush();
assert(r.body._cs.opacity==='1','case9 flash-and-gone restored');
// 10: named absolute-positioned backdrop is removed after a wall
w=wall();b=backdrop('rgba(0, 0, 0, 0.9)',{position:'absolute'});
r=run([w,b]);assert(w.removed&&b.removed,'case10 absolute backdrop');
console.log('wall fixtures: 10/10 cases passed');
