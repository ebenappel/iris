const C='iris-v4.0.1',base=self.registration.scope;
const shell=['./','./index.html','./manifest.json','./iris-bridge.js','./icon-192.png','./icon-512.png','./icon-maskable-512.png','./fileworks/','./fileworks/index.html','./fileworks/v4/wattle-templates.js','./fileworks/v4/fileworks-v4.js','./fileworks/v4/fileworks-v4.css'];
self.addEventListener('install',e=>e.waitUntil((async()=>{const c=await caches.open(C);await c.addAll(shell.slice(0,5));await Promise.allSettled(shell.slice(9).map(u=>c.add(u)));await self.skipWaiting()})()));
self.addEventListener('activate',e=>e.waitUntil((async()=>{for(const k of await caches.keys())if(k!==C&&/^iris-v\d/.test(k))await caches.delete(k);await clients.claim()})()));
self.addEventListener('fetch',e=>{
 const req=e.request,u=new URL(req.url);u.search='';u.hash='';
 if(req.method!=='GET'||!shell.some(s=>new URL(s,base).href===u.href))return;
 e.respondWith((async()=>{const c=await caches.open(C);try{const res=await fetch(req);if(res.ok)await c.put(u.href,res.clone()).catch(()=>{});return res}catch(err){return await c.match(u.href)||Response.error()}})())
});
