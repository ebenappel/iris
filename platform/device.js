(()=>{
const app='__APP__';
window.__IRIS_NATIVE__='android';
const queue=window.mobileQueue=[];
window.mobileApp=app;
window.mobileOpenApp=(req)=>{if(req&&typeof req==='object')queue.push({openApp:req})};
window.mobileNative=(action,extra)=>{if(extra&&typeof extra==='object')queue.push(Object.assign({native:String(action)},extra));else if(action)queue.push({nativeAction:String(action)})};
window.mobileSave=async(url,name)=>{
try{
 const blob=await (await fetch(url)).blob();if(blob.size>16000000)throw Error('Use the web app for exports over 16 MB.');
 const reader=new FileReader();reader.onload=()=>queue.push({type:blob.type.split(';')[0]||'application/octet-stream',name:name||'Export',data:reader.result.split(',')[1]});reader.readAsDataURL(blob);
}catch(e){queue.push({error:'Cannot export this file. '+e.message})}};
const old=HTMLAnchorElement.prototype.click;
HTMLAnchorElement.prototype.click=function(){if(/^(blob:|data:)/.test(this.href)){mobileSave(this.href,this.download);return}return old.call(this)};
document.addEventListener('click',e=>{let a=e.target.closest?.('a[download]');if(a&&/^(blob:|data:)/.test(a.href)){e.preventDefault();mobileSave(a.href,a.download)}},true);
window.print=()=>queue.push({print:true});
window.mobileHandoff=async(list,action)=>{
 if(list.reduce((n,f)=>n+f.size,0)>16000000)return queue.push({error:'Use FileWorks directly for files over 16 MB.'});
 const files=[];for(const f of list){const a=new Uint8Array(await f.arrayBuffer());let s='';for(let i=0;i<a.length;i+=16384)s+=String.fromCharCode(...a.subarray(i,i+16384));files.push({name:f.name,data:btoa(s)})}queue.push({files,action})
};
window.mobileReceive=async (items,action)=>{
 try{
 const a=items.map(f=>new File([Uint8Array.from(atob(f.data),c=>c.charCodeAt(0))],f.name,{type:f.mime||'application/octet-stream'}));
 if(app==='WattleWrite'){await IrisWrite.load(a[0]);if(a.length>1)queue.push({error:'Only the first file was opened.'});return}
 if(app==='FileWorks'){const count=files.length;await openMany(a.map(x=>[x,null]));if(files.length===count)return;
 if(action==='merge'){openMerge();const choices=document.querySelectorAll('#mergeList input');for(let c of choices)c.checked=files.slice(count).some(f=>f.id===+c.value)}
 else if(action&&action!=='edit'){const k=action==='txt'&&cur.kind==='pdf'?'text':action;const e=CONVERSIONS.find(c=>c.kind===cur.kind&&(c.id===cur.kind+'.'+k||c.format===k));if(e)exportSingle(e.id);else queue.push({error:'Choose a supported export for this document.'})}}
 if(app==='Iris'){for(let i=0;i<100&&typeof S._snap==='undefined';i++)await new Promise(r=>setTimeout(r,70));closeSheet();localFiles=a;source='';edited=false;fileHub();let dt=new DataTransfer();a.forEach(f=>dt.items.add(f));document.querySelector('#choose').files=dt.files;document.querySelector('#choose').dispatchEvent(new Event('change'))}
 if(app==='CineVault'&&a.length===1&&a[0].name.toLowerCase().endsWith('.json')&&confirm('Review this JSON backup in CineVault? Only proceed with a trusted backup.')){const dt=new DataTransfer();dt.items.add(a[0]);const c=document.getElementById('input-restore-own-backup');c.files=dt.files;c.dispatchEvent(new Event('change',{bubbles:true}))}
 }catch(e){queue.push({error:'Could not open: '+e.message})}
};
})();
