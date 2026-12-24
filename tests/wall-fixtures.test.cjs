const fs=require('fs'),vm=require('vm'),assert=require('assert');
const src=fs.readFileSync(__dirname+'/../userscripts/anti-adblock-wall.user.js','utf8');
const bundledSrc=fs.readFileSync(__dirname+'/../patches/src/main/resources/anti-adblock-wall.user.js','utf8');
assert.strictEqual(bundledSrc,src,'the .mpp resource must match the reviewed userscript source');
class El{
 constructor(tag,opts={}){this.tagName=tag.toUpperCase();this.children=opts.children||[];this.textContent=opts.text||'';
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
 let now=1000000; const timers=[]; const listeners={};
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
  getComputedStyle:el=>el._cs,MutationObserver:class{observe(){}},
  NodeFilter:{SHOW_TEXT:4},console,
  setTimeout:(fn,ms)=>{timers.push({fn,at:now+ms});return timers.length;},
  Date:{now:()=>now}};
 sandbox.globalThis=sandbox;
 vm.createContext(sandbox); vm.runInContext(src,sandbox);
 return {body,timers,listeners,advance(ms){now+=ms;},flush(){timers.splice(0).forEach(t=>t.fn());}};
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
// 4 grey-blur promo + hidden content (flash-and-gone)
b=backdrop('rgba(150, 150, 150, 0.6)',{backdropFilter:'blur(8px)'});
let r=run([b],{opacity:'0'});assert(b.removed,'case4 grey blur');assert(r.body._cs.opacity==='1','case4 unhide');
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
console.log('wall fixtures: 8/8 pass');
