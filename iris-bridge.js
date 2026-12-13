/* Iris bridge. Add one line to any app hosted on https://ebenappel.github.io:
   <script src="https://ebenappel.github.io/iris/iris-bridge.js" data-app="CineVault" defer></script> */
(function(){
if(window.IrisBridge)return;
var sc=document.currentScript,BASE=new URL('./',(sc&&sc.src)||'https://ebenappel.github.io/iris/iris-bridge.js').href,ORIGIN=new URL(BASE).origin;
var APP=(sc&&sc.dataset.app)||document.title||'App',ctxFn=null,acts={},host,sh,fab,sheet,frame,sframe,ready={},waiters={},pend={},seq=0,bottom=+((sc&&sc.dataset.bottom)||96);
function context(){try{if(ctxFn){var c=ctxFn();return typeof c==='string'?c:JSON.stringify(c)}}catch(e){}var r=document.querySelector('main')||document.body;return(r.innerText||'').replace(/\n{3,}/g,'\n\n').slice(0,5000)}
function post(f,m){f.contentWindow.postMessage(m,ORIGIN)}
function hello(f){post(f,{type:'iris.hello',app:APP,url:location.href,title:document.title,context:context(),actions:Object.keys(acts).map(function(k){return{name:k,description:acts[k].d}})})}
function whenReady(f,fn){if(ready[f.id])fn();else(waiters[f.id]=waiters[f.id]||[]).push(fn)}
function build(){
 host=document.createElement('div');host.id='iris-bridge-host';sh=host.attachShadow({mode:'open'});
 sh.innerHTML='<style>.fab{position:fixed;right:12px;bottom:'+bottom+'px;width:52px;height:52px;border-radius:50%;border:2px solid #fff;background:conic-gradient(#b49cff,#3fdcf5,#ff7ad9,#b49cff);z-index:2147483000;padding:0;touch-action:none;box-shadow:0 4px 14px rgba(0,0,0,.5);cursor:pointer}.fab:after{content:"";position:absolute;inset:14px;border-radius:50%;background:#0b0f1a}.sheet{position:fixed;inset:0;z-index:2147483001;background:rgba(0,0,0,.6)}.sheet[hidden]{display:none}iframe{position:absolute;bottom:0;left:50%;transform:translateX(-50%);width:min(100%,720px);height:92%;border:0;border-radius:18px 18px 0 0;background:#0b0f1a}</style><button class="fab" aria-label="Ask Iris"></button><div class="sheet" hidden><iframe id="irisSheet" allow="microphone; clipboard-write; autoplay" title="Iris"></iframe></div>';
 document.body.appendChild(host);fab=sh.querySelector('.fab');sheet=sh.querySelector('.sheet');frame=sh.querySelector('iframe');
 var pos=null;try{pos=JSON.parse(localStorage.getItem('irisFab:'+APP))}catch(e){}if(pos){fab.style.left=pos.l;fab.style.top=pos.t;fab.style.right='auto';fab.style.bottom='auto'}
 var sx,sy,ox,oy,moved=false;
 fab.addEventListener('keydown',function(e){if(e.key==='Enter'||e.key===' '){e.preventDefault();open()}});fab.addEventListener('pointerdown',function(e){sx=e.clientX;sy=e.clientY;var r=fab.getBoundingClientRect();ox=r.left;oy=r.top;moved=false;fab.setPointerCapture(e.pointerId)});
 fab.addEventListener('pointermove',function(e){if(!fab.hasPointerCapture(e.pointerId))return;var dx=e.clientX-sx,dy=e.clientY-sy;if(Math.abs(dx)+Math.abs(dy)>10)moved=true;if(moved){fab.style.left=Math.max(0,Math.min(innerWidth-52,ox+dx))+'px';fab.style.top=Math.max(0,Math.min(innerHeight-52,oy+dy))+'px';fab.style.right='auto';fab.style.bottom='auto'}});
 fab.addEventListener('pointerup',function(){if(moved){try{localStorage.setItem('irisFab:'+APP,JSON.stringify({l:fab.style.left,t:fab.style.top}))}catch(e){}}else open()});
 sheet.addEventListener('click',function(e){if(e.target===sheet)close()});
}
function open(prompt,mode){if(!host)build();if(!frame.src)frame.src=BASE+'?embed=1';sheet.hidden=false;whenReady(frame,function(){hello(frame);if(prompt||mode)post(frame,{type:'iris.prefill',prompt:prompt,mode:mode})})}
function close(){if(sheet)sheet.hidden=true}
function silent(){if(!sframe){sframe=document.createElement('iframe');sframe.id='irisSilent';sframe.style.cssText='position:fixed;width:0;height:0;border:0;opacity:0;pointer-events:none';sframe.src=BASE+'?embed=1&silent=1';document.body.appendChild(sframe)}return sframe}
addEventListener('message',function(e){if(e.origin!==ORIGIN)return;var d=e.data;if(!d||typeof d!=='object')return;
 var f=(frame&&e.source===frame.contentWindow)?frame:(sframe&&e.source===sframe.contentWindow)?sframe:null;
 if(!f)return;if(d.type==='iris.ready'&&f){ready[f.id]=true;(waiters[f.id]||[]).splice(0).forEach(function(fn){fn()})}
 else if(d.type==='iris.close')close();
 else if(d.type==='iris.action'&&f===frame&&!sheet.hidden&&Object.prototype.hasOwnProperty.call(acts,d.name)){try{acts[d.name].fn(d.args||{})}catch(err){console.error(err)}}
 else if((d.type==='iris.reply'||d.type==='iris.error')&&pend[d.id]){var p=pend[d.id];delete pend[d.id];d.type==='iris.reply'?p.ok(d.text):p.no(new Error(d.error))}});
function start(){if(document.body&&!(sc&&sc.dataset.button==='off'))build()}
window.IrisBridge={
 open:open,close:close,
 setContext:function(fn){ctxFn=fn},
 register:function(name,desc,fn){acts[name]={d:desc,fn:fn}},
 ask:function(prompt,o){o=o||{};var f=silent();return new Promise(function(ok,no){var id='q'+(++seq);pend[id]={ok:ok,no:no};whenReady(f,function(){post(f,{type:'iris.ask',id:id,prompt:prompt,mode:o.mode,context:o.context||context()})});setTimeout(function(){if(pend[id]){delete pend[id];no(new Error('Iris did not reply in time'))}},90000)})},
 showButton:function(){if(!host)build();fab.style.display=''},
 hideButton:function(){if(fab)fab.style.display='none'}
};
if(document.readyState==='loading')document.addEventListener('DOMContentLoaded',start);else start();
})();
