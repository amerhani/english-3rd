/* English for Iraq 3: keeps the app's own page on the phone so it opens without internet. Lessons are kept by the page itself (cache efi-files). */
const SHELL='efi-shell',OWN=['./','manifest.webmanifest','cover.webp','icon-192.png','icon-512.png','icon-180.png'];
self.addEventListener('install',e=>{self.skipWaiting();e.waitUntil(caches.open(SHELL).then(c=>c.addAll(OWN.map(u=>new Request(u,{cache:'no-cache'})))));});
self.addEventListener('activate',e=>e.waitUntil(self.clients.claim()));
self.addEventListener('fetch',e=>{const u=new URL(e.request.url),root=new URL('./',self.location).href;if(e.request.method!=='GET'||!u.href.startsWith(root)||u.href.startsWith(root+'lessons/'))return;
  if(e.request.mode==='navigate'){e.respondWith((async()=>{const c=await caches.open(SHELL),net=fetch(root,{cache:'no-cache'}).then(r=>{if(r.ok)c.put(root,r.clone());return r;});net.catch(()=>{});
    const old=await c.match(root);if(!old)return net;const r=await Promise.race([net.catch(()=>null),new Promise(k=>setTimeout(k,3000))]);return r&&r.ok?r:old;})());return;}
  e.respondWith((async()=>{const c=await caches.open(SHELL),old=await c.match(e.request,{ignoreSearch:true}),net=fetch(e.request,{cache:'no-cache'}).then(r=>{if(r.ok)c.put(e.request,r.clone());return r;});if(old){net.catch(()=>{});return old;}return net;})());});
