// Drives the debug app on an emulator. usage: node test/run.mjs <site folder> <debug.apk> <release.apk> <out folder>
import {execFileSync} from 'node:child_process';import http from 'node:http';import fs from 'node:fs';import path from 'node:path';
const [,,SITE,DBG,REL,OUT]=process.argv,PKG='com.englishiraq.third',URL0='http://localhost:8097/app/';fs.mkdirSync(OUT,{recursive:true});
const adb=(...a)=>execFileSync('adb',a,{encoding:'utf8',maxBuffer:1e8}),sh=c=>adb('shell',c),zz=ms=>new Promise(r=>setTimeout(r,ms));
const shot=n=>{fs.writeFileSync(`${OUT}/${n}.png`,execFileSync('adb',['exec-out','screencap','-p'],{maxBuffer:1e8}));};
let fails=0;const log=[],say=s=>{console.log(s);log.push(s);fs.writeFileSync(OUT+'/log.txt',log.join('\n'));},ok=(c,t)=>{say((c?'PASS ':'FAIL ')+t);if(!c)fails++;};
let v2=false,hits=[];const T={html:'text/html',js:'text/javascript',json:'application/json',png:'image/png',webp:'image/webp',mp4:'video/mp4',mp3:'audio/mpeg',webmanifest:'application/manifest+json'};
const html=fs.readFileSync(SITE+'/app/index.html','utf8');let changed='';
const html2=(()=>{const m=/(<script type="application\/json" id="catalog">)([\s\S]*?)(<\/script>)/.exec(html),c=JSON.parse(m[2]),l=c.units[0].lessons[1],f=l.files.find(f=>/\.(webp|mp3)$/.test(f[0]));changed='/app/lessons/'+l.id+'/'+f[0];f[2]='beef'+f[2].slice(4);c.built=(typeof c.built==='number'?c.built+1:c.built+'z');
  return html.replace(m[0],()=>m[1]+JSON.stringify(c)+m[3]).replace('<title>English for Iraq 3','<title>VERSION TWO').replace("'English for Iraq')","'English for Iraq NEW')");})();
const srv=http.createServer((q,r)=>{const p=decodeURIComponent(new URL(q.url,'http://x').pathname);hits.push(p);const h={'cache-control':'max-age=600'};
  if(p==='/app/'||p==='/app/index.html'){r.writeHead(200,{...h,'content-type':T.html});return r.end(v2?html2:html);}
  const f=path.join(SITE,path.normalize(p));if(!fs.existsSync(f)||fs.statSync(f).isDirectory()){r.writeHead(404);return r.end();}r.writeHead(200,{...h,'content-type':T[f.split('.').pop()]||'application/octet-stream','content-length':fs.statSync(f).size});fs.createReadStream(f).pipe(r);});
await new Promise(r=>srv.listen(8097,r));
const net=on=>{sh(`svc wifi ${on?'enable':'disable'}`);sh(`svc data ${on?'enable':'disable'}`);on?adb('reverse','tcp:8097','tcp:8097'):adb('reverse','--remove-all');};
let ws,id=0,wait={};
async function attach(){for(let i=0;i<60;i++){try{const pid=sh(`pidof ${PKG}`).trim();adb('forward','tcp:9222',`localabstract:webview_devtools_remote_${pid}`);const l=await (await fetch('http://localhost:9222/json')).json(),t=l.find(x=>x.type==='page');if(t){ws=new WebSocket(t.webSocketDebuggerUrl);await new Promise((a,b)=>{ws.onopen=a;ws.onerror=b;});wait={};ws.onmessage=e=>{const m=JSON.parse(e.data);if(wait[m.id]){wait[m.id](m);delete wait[m.id];}};return;}}catch(e){}await zz(1500);}throw new Error('no page');}
const js=x=>new Promise(r=>{const n=++id;wait[n]=m=>r(m.result&&m.result.result?m.result.result.value:JSON.stringify(m));setTimeout(()=>r('TIMEOUT'),20000);ws.send(JSON.stringify({id:n,method:'Runtime.evaluate',params:{expression:x,awaitPromise:true,returnByValue:true,userGesture:false}}));});
const until=async(x,s)=>{for(let i=0;i<s;i++){if(await js(x)===true)return true;await zz(1000);}return false;};
const start=async()=>{sh(`am start -W -n ${PKG}/.MainActivity --es url ${URL0}`);await attach();await until('!!(window.__t&&document.getElementById("app").dataset.v==="menu")',60);};
const ALL='(()=>{const l=__t.CAT.units[0].lessons.flatMap(l=>l.files.map(f=>"lessons/"+l.id+"/"+f[0]));return l.every(f=>__t.have.has(f))})()';
const ui=()=>{for(let i=0;i<4;i++)try{sh('rm -f /sdcard/u.xml; uiautomator dump /sdcard/u.xml');return sh('cat /sdcard/u.xml');}catch(e){}say('screen could not be read');return '';};
const tap=t=>{const m=new RegExp(`text="${t}"[^>]*bounds="\\[(\\d+),(\\d+)\\]\\[(\\d+),(\\d+)\\]"`).exec(ui());if(m)sh(`input tap ${(+m[1]+ +m[3])/2} ${(+m[2]+ +m[4])/2}`);return !!m;};
const hint=()=>{if(ui().includes('Android System WebView')){say('hint about the old web view: closed '+tap('لاحقًا'));}};
try{
  say('Android '+sh('getprop ro.build.version.release').trim()+' WebView '+(sh('dumpsys webviewupdate').match(/Current WebView package.*/)||[''])[0]);
  if(process.env.LOOK){adb('install','-r',DBG);net(true);await start();await js('__t.enter("u1l2")');await until('document.getElementById("app").dataset.v==="home"',30);await zz(9000);
    const see=()=>js('(()=>{const p=document.getElementById("pic"),s=document.getElementById("stage"),r=e=>{const b=e.getBoundingClientRect();return [b.x,b.y,b.width,b.height].map(Math.round)};return JSON.stringify({fit:document.getElementById("app").dataset.fit,stage:r(s),pic:r(p),n:p.dataset.n,ok:p.complete,w:p.naturalWidth,t:p.style.transform,bg:s.style.backgroundImage.slice(0,60)})})()');
    for(const [a,b,n] of [[2,0,'build'],[3,0,'quiz-after-build'],[0,0,'words'],[3,0,'quiz-direct'],[3,1,'quiz-2'],[3,0,'quiz-back']]){await js(`__t.open(${a},${b})`);await zz(3000);say(n+' '+await see());shot('q-'+n);}
    srv.close();process.exit(0);}
  if(!process.env.ONLY_GATE){
  adb('install','-r',DBG);net(true);await start();await zz(4000);shot('1-first');
  say('UA '+await js('navigator.userAgent'));ok(await js('navigator.standalone')===true,'the book sees an installed app');ok(await js('document.querySelector(".inst")===null')===true,'no "install" or "open in Chrome" row');
  say('storage '+await js('navigator.storage.estimate().then(e=>JSON.stringify(e))'));
  ok(await until(ALL,400),'Unit 1 downloads by itself');ok(await until('!!navigator.serviceWorker.controller||navigator.serviceWorker.ready.then(()=>true)',30),'the page is kept for offline');
  say('storage '+await js('navigator.storage.estimate().then(e=>JSON.stringify(e))'));say('persisted '+await js('navigator.storage.persisted()'));await zz(1500);shot('2-downloaded');
  adb('install','-r',DBG);await zz(1000);
  net(false);sh(`am force-stop ${PKG}`);await zz(1500);await start();ok(await until(ALL,15),'no internet, app reopened: the unit is still here');await zz(1000);shot('3-offline-menu');
  const en=await js('__t.enter("u1l2")');if(en)say('enter: '+en);ok(await until('document.getElementById("app").dataset.v==="home"',20),'offline: a lesson opens');await zz(1500);shot('4-offline-lesson');await js('__t.open(2,0)');await zz(2500);shot('4b-build');await js('__t.open(3,0)');await zz(2500);shot('4c-quiz');
  await js('__t.open(1,0)');ok(await until('__t.film.currentTime>1',40),'offline: the film plays without a tap');shot('5-offline-film');
  await js('__t.open(0,0)');ok(await until('__t.au.currentTime>.1',15),'offline: the word is spoken');
  sh('input keyevent 4');ok(await until('document.getElementById("app").dataset.v==="home"',8),'Back: from the step to the lesson');
  sh('input keyevent 4');ok(await until('document.getElementById("app").dataset.v==="menu"',8),'Back: from the lesson to the list');
  sh('input keyevent 4');await zz(1500);ok(!/ResumedActivity.*com\.englishiraq/.test(sh('dumpsys activity activities')),'Back on the list leaves the app');
  await start();await js('__t.enter("u1l2")');await until('document.getElementById("app").dataset.v==="home"',15);await js('__t.open(0,0)');sh('input keyevent 3');
  // an update is published while the app stays open in the background
  v2=true;net(true);hits=[];await zz(9000);sh(`am start -W -n ${PKG}/.MainActivity`);await attach();await zz(4000);ok(await js('document.title')!=='VERSION TWO','an open lesson is not interrupted');sh('input keyevent 4');await zz(1500);sh('input keyevent 4');ok(await until('document.title==="VERSION TWO"',40),'back on the list: the published change arrives');
  ok(await until(ALL,60),'changed lesson file arrives');await zz(1500);shot('6-updated');const L=hits.filter(h=>h.includes('/lessons/'));say('lesson files fetched: '+JSON.stringify(L));ok(L.length===1&&L[0]===changed,'only the changed file was downloaded again');
  net(false);sh(`am force-stop ${PKG}`);await zz(1500);await start();ok(await js('document.title')==='VERSION TWO','no internet after the update: the new version opens');
  adb('uninstall',PKG);}
  // the sign-in screen (no Google account on an emulator, so only the screen and its way out are checked)
  net(true);adb('install','-r',DBG);sh(`am start -W -n ${PKG}/.MainActivity --es url ${URL0} --es gate 1`);await zz(6000);hint();await zz(1500);shot('a-sign-in');
  
  ok(tap('المتابعة بحساب Google'),'sign-in screen shows');await zz(9000);say('on top: '+(sh('dumpsys activity activities').match(/ResumedActivity.*/)||[''])[0]);say(adb('logcat','-b','crash','-d').slice(0,3000));say(adb('logcat','-d','-v','brief').split('\n').filter(l=>/Killing|has died|am_kill|am_crash|Force stopping|Force finishing/.test(l)).slice(-15).join('\n'));shot('b-sign-in-no-account');for(let i=0;i<4&&!/ResumedActivity.*com\.englishiraq/.test(sh('dumpsys activity activities'));i++){sh('input keyevent 4');await zz(2500);}ok(tap('المتابعة بدون حساب'),'way out offered when no account can be used');await zz(2500);shot('c-after');net(false);adb('uninstall',PKG);
  if(!process.env.ONLY_GATE){
  // the release build with the real public address
  adb('install','-r',REL);sh(`am start -W -n ${PKG}/.MainActivity`);await zz(6000);hint();await zz(1500);shot('7a-release-sign-in');ok(tap('المتابعة بحساب Google'),'release: sign-in screen comes first');await zz(10000);say('on top: '+(sh('dumpsys activity activities').match(/ResumedActivity.*/)||[''])[0]);
  say('sign-in answer: '+adb('logcat','-d','-v','brief').split('\n').filter(l=>/English3SignIn/.test(l)).join(' | '));shot('7b-release-after-tap');for(let i=0;i<4&&!/ResumedActivity.*com\.englishiraq/.test(sh('dumpsys activity activities'));i++){sh('input keyevent 4');await zz(2500);}await zz(2000);
  ok(tap('المتابعة بدون حساب'),'release: way out when no account can be used');await zz(1500);shot('7-release-no-internet');
  ok(ui().includes('حاول مرة أخرى'),'first opening without internet: clear message');
  net(true);await zz(45000);shot('8-release-live');ok(!ui().includes('حاول مرة أخرى'),'internet back: the live book opens by itself');
  sh('settings put system accelerometer_rotation 0');sh('settings put system user_rotation 1');await zz(4000);shot('9-release-landscape');sh('settings put system user_rotation 0');}
}catch(e){say('ERROR '+e.stack);fails++;}
fs.writeFileSync(OUT+'/logcat.txt',adb('logcat','-d','-v','brief').split('\n').filter(l=>/chromium|AndroidRuntime|englishiraq/i.test(l)).slice(-200).join('\n'));
say(fails?`${fails} FAILED`:'ALL PASSED');srv.close();process.exit(fails?1:0);
