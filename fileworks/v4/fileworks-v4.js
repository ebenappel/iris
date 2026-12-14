/* FileWorks 4.0.0 — Adobe Acrobat Mobile 5-Tab Architecture, Word-Inspired Editor & Wattle Google Bridge */
(function(){
'use strict';

/* ---------- Storage helpers (localStorage strictly; never hardcoded) ---------- */
const LS_KEYS={
  bridgeUrl:'fw4.bridge.url',
  bridgeToken:'fw4.bridge.token',
  geminiKey:'fw4.gemini.key',
  geminiModel:'fw4.gemini.model',
  starred:'fw4.starred',
  tipDismissed:'fw4.tip.spaces.dismissed',
  alerts:'fw4.alerts',
  spaces:'fw4.spaces',
  recents:'fw4.recents'
};
const storeGet=(k,fb='')=>{try{const v=localStorage.getItem(k);return v==null?fb:v;}catch(e){return fb;}};
const storeSet=(k,v)=>{try{if(v==null||v==='')localStorage.removeItem(k);else localStorage.setItem(k,String(v));return true;}catch(e){return false;}};
const storeJson=(k,fb)=>{try{const v=storeGet(k,'');return v?JSON.parse(v):fb;}catch(e){return fb;}};
const saveJson=(k,v)=>storeSet(k,JSON.stringify(v));

/* ---------- Tiny DOM & Icon helpers ---------- */
const E=(tag,cls,txt)=>{const n=document.createElement(tag);if(cls)n.className=cls;if(txt!=null)n.textContent=txt;return n;};
const svgEl=(paths,vb='0 0 24 24')=>{
  const s=document.createElementNS('http://www.w3.org/2000/svg','svg');
  s.setAttribute('viewBox',vb);s.setAttribute('aria-hidden','true');
  (Array.isArray(paths)?paths:[paths]).forEach(d=>{
    const p=document.createElementNS('http://www.w3.org/2000/svg','path');
    p.setAttribute('d',d);s.appendChild(p);
  });
  return s;
};
const IC={
  switcher:['M4 4h6v6H4z','M14 4h6v6h-6z','M4 14h6v6H4z','M14 14h6v6h-6z'],
  search:['M11 4a7 7 0 1 0 0 14a7 7 0 1 0 0-14z','M20 20l-4.2-4.2'],
  bell:['M18 8a6 6 0 0 0-12 0c0 7-3 9-3 9h18s-3-2-3-9','M13.73 21a2 2 0 0 1-3.46 0'],
  profile:['M12 12a4 4 0 1 0 0-8a4 4 0 0 0 0 8z','M4 20a8 8 0 0 1 16 0'],
  home:['M3 10.5L12 3l9 7.5','M5 9.5V20h14V9.5'],
  create:['M14 3H6a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V9z','M14 3v6h6','M12 12v6','M9 15h6'],
  spaces:['M3 7a2 2 0 0 1 2-2h5l2 2h7a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z','M8 13h8','M8 16h5'],
  files:['M4 6a2 2 0 0 1 2-2h4l2 2h6a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2z'],
  tools:['M14.7 6.3a4 4 0 0 0-5.4 5.4l-5.6 5.6a1.5 1.5 0 0 0 2.1 2.1l5.6-5.6a4 4 0 0 0 5.4-5.4l-2.2 2.2-2.1-2.1z'],
  pdf:['M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z','M14 2v6h6'],
  edit:['M12 20h9','M16.5 3.5a2.1 2.1 0 0 1 3 3L7 19l-4 1 1-4z'],
  combine:['M8 4h11v11','M5 8h11v12H5z'],
  scan:['M4 7V4h3','M17 4h3v3','M4 17v3h3','M20 17v3h-3','M4 12h16'],
  mic:['M12 3a3 3 0 0 0-3 3v6a3 3 0 0 0 6 0V6a3 3 0 0 0-3-3z','M19 11a7 7 0 0 1-14 0','M12 18v3','M8 21h8'],
  star:['M12 3l2.9 6 6.6.9-4.8 4.6 1.2 6.5L12 17.8 6.1 21l1.2-6.5-4.8-4.6 6.6-.9z'],
  dots:['M12 6h.01','M12 12h.01','M12 18h.01'],
  back:['M15 18l-6-6 6-6'],
  undo:['M9 14L4 9l5-5','M4 9h10a6 6 0 1 1 0 12h-3'],
  redo:['M15 14l5-5-5-5','M20 9H10a6 6 0 1 0 0 12h3'],
  save:['M19 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11l5 5v11a2 2 0 0 1-2 2z','M17 21v-8H7v8','M7 3v5h8'],
  cloud:['M18 10h-1.26A8 8 0 1 0 9 20h9a5 5 0 0 0 0-10z'],
  mail:['M4 6h16v12H4z','M4 7l8 6 8-6'],
  camera:['M23 19a2 2 0 0 1-2 2H3a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h4l2-3h6l2 3h4a2 2 0 0 1 2 2z','M12 17a4 4 0 1 0 0-8a4 4 0 0 0 0 8z'],
  device:['M6 2h12a2 2 0 0 1 2 2v16a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2z','M12 18h.01'],
  share:['M4 12v7a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-7','M16 6l-4-4-4 4','M12 2v13'],
  sign:['M3 17c2-4 5-4 6 0s4 4 6 0 4-4 6 0','M3 21h18'],
  comment:['M21 11.5a8.5 8.5 0 0 1-12.4 7.5L3 20l1.5-4.7A8.5 8.5 0 1 1 21 11.5z'],
  liquid:['M4 6h16','M4 11h12','M4 16h16','M4 20h10'],
  speaker:['M11 5L6 9H2v6h4l5 4z','M15.5 8.5a5 5 0 0 1 0 7','M19 5a9 9 0 0 1 0 14'],
  spark:['M12 3l1.8 5.2L19 10l-5.2 1.8L12 17l-1.8-5.2L5 10l5.2-1.8z'],
  grid:['M4 4h7v7H4z','M13 4h7v7h-7z','M4 13h7v7H4z','M13 13h7v7h-7z'],
  crop:['M6 2v14a2 2 0 0 0 2 2h14','M18 22V8a2 2 0 0 0-2-2H2'],
  compress:['M4 14h6v6','M20 10h-6V4','M14 10l7-7','M3 21l7-7'],
  shield:['M12 2l7 4v6c0 5-3.5 9-7 10-3.5-1-7-5-7-10V6z'],
  link:['M10 13a5 5 0 0 0 7.1 0l2.8-2.8a5 5 0 0 0-7.1-7.1L11 4.9','M14 11a5 5 0 0 0-7.1 0L4.1 13.8a5 5 0 0 0 7.1 7.1L13 19.1'],
  send:['M22 2L11 13','M22 2l-7 20-4-9-9-4z']
};

const fmtDateAU=ts=>{
  try{return new Intl.DateTimeFormat('en-AU',{day:'numeric',month:'short',year:'numeric'}).format(new Date(ts||Date.now()));}
  catch(e){return new Date(ts||Date.now()).toISOString().slice(0,10);}
};
const fmtBytes=b=>{
  const n=Number(b||0);
  if(!n)return 'Local';
  if(n<1024)return n+' B';
  if(n<1048576)return (n/1024).toFixed(1)+' KB';
  return (n/1048576).toFixed(2)+' MB';
};
const fileTypeInfo=f=>{
  const ext=String(f.ext||f.name?.split('.').pop()||'file').toLowerCase();
  if(f.kind==='pdf'||ext==='pdf')return {code:'PDF',cls:'t-pdf',label:'PDF'};
  if(f.rich||ext==='docx'||ext==='doc'||ext==='rtf')return {code:'DOCX',cls:'t-docx',label:'Word / DOCX'};
  if(f.kind==='image'||/^(png|jpe?g|webp|gif|bmp)$/.test(ext))return {code:'IMG',cls:'t-img',label:'Image'};
  if(f.kind==='sheet'||/^(xlsx|xls|csv)$/.test(ext))return {code:'XLS',cls:'t-sheet',label:'Spreadsheet'};
  return {code:ext.toUpperCase().slice(0,4)||'TXT',cls:'t-txt',label:'Document'};
};
const estimateSize=f=>{
  if(f.origSize)return f.origSize;
  if(f.bytes&&f.bytes.byteLength)return f.bytes.byteLength;
  if(f.html)return new Blob([f.html]).size;
  if(f.text)return new Blob([f.text]).size;
  return 0;
};

/* ---------- Toast & Alerts ---------- */
let toastEl=null,toastTimer=0;
function toast(msg){
  if(!toastEl){toastEl=E('div','fw4-toast');toastEl.setAttribute('role','status');toastEl.setAttribute('aria-live','polite');document.body.appendChild(toastEl);}
  toastEl.textContent=String(msg||'');
  toastEl.classList.add('show');
  clearTimeout(toastTimer);
  toastTimer=setTimeout(()=>toastEl.classList.remove('show'),3000);
}
function pushAlert(title,detail){
  const list=storeJson(LS_KEYS.alerts,[]);
  list.unshift({id:Date.now()+'-'+Math.random().toString(36).slice(2,6),title,detail:detail||'',at:Date.now(),read:false});
  saveJson(LS_KEYS.alerts,list.slice(0,30));
  updateAlertsBadge();
}
function updateAlertsBadge(){
  const badge=document.getElementById('fw4AlertsBadge');
  if(!badge)return;
  const unread=storeJson(LS_KEYS.alerts,[]).filter(a=>!a.read).length;
  badge.textContent=unread?String(Math.min(99,unread)):'';
}

/* ---------- Modal Dialog Helper ---------- */
function openModal(title,buildFn,id){
  if(id){const old=document.getElementById(id);if(old)old.remove();}
  const d=E('dialog','fw4-dlg');if(id)d.id=id;
  d.setAttribute('aria-label',title);
  const head=E('div','fw4-dlg-head'),h3=E('h3',null,title);
  const closeBtn=E('button','fw4-icon-btn','✕');
  closeBtn.type='button';closeBtn.setAttribute('aria-label','Close');
  closeBtn.onclick=()=>d.close();
  head.append(h3,closeBtn);
  const body=E('div','fw4-dlg-body');
  d.append(head,body);
  d.addEventListener('close',()=>d.remove(),{once:true});
  d.addEventListener('click',e=>{if(e.target===d)d.close();});
  document.body.appendChild(d);
  buildFn(body,d);
  d.showModal();
  return d;
}

/* ---------- Wattle Google Bridge Client (Strict localStorage + exact POST contract) ---------- */
const FW4Bridge={
  getConfig(){
    return {
      url:storeGet(LS_KEYS.bridgeUrl,'').trim(),
      token:storeGet(LS_KEYS.bridgeToken,'').trim()
    };
  },
  setConfig(url,token){
    storeSet(LS_KEYS.bridgeUrl,(url||'').trim());
    storeSet(LS_KEYS.bridgeToken,(token||'').trim());
  },
  async call(action,payload){
    const {url,token}=this.getConfig();
    if(!url)throw new Error('Bridge URL not configured. Open Settings to enter your Wattle Google Bridge URL and token.');
    if(!/^https?:\/\//i.test(url))throw new Error('Bridge URL must start with https:// (or http:// for local testing).');
    const res=await fetch(url,{
      method:'POST',
      headers:{'Content-Type':'text/plain;charset=utf-8'},
      body:JSON.stringify({token,action,payload:payload||{}})
    });
    const text=await res.text();
    let data;
    try{data=JSON.parse(text);}catch(e){data={ok:res.ok,raw:text};}
    if(!res.ok||data.ok===false)throw new Error(data.error||data.message||('Bridge error (HTTP '+res.status+')'));
    return data;
  },
  ping(){return this.call('ping',{});},
  gmailListPdfs(query){return this.call('gmail.listPdfs',{query:query||'has:attachment filename:pdf'});},
  gmailGetAttachment(messageId,attachmentId){return this.call('gmail.getAttachment',{messageId,attachmentId});},
  driveListFiles(query,folderId){return this.call('drive.listFiles',{query:query||'',folderId:folderId||''});},
  driveGetFile(fileId){return this.call('drive.getFile',{fileId});},
  driveSaveFile(name,mimeType,base64,folderId){return this.call('drive.saveFile',{name,mimeType,base64,folderId:folderId||''});}
};
window.FW4Bridge=FW4Bridge;

/* ---------- Base64 helpers ---------- */
function bytesToBase64(bytes){
  const u8=bytes instanceof Uint8Array?bytes:new Uint8Array(bytes);
  let bin='';const chunk=0x8000;
  for(let i=0;i<u8.length;i+=chunk)bin+=String.fromCharCode.apply(null,u8.subarray(i,i+chunk));
  return btoa(bin);
}
function base64ToBytes(b64){
  const clean=String(b64||'').replace(/-/g,'+').replace(/_/g,'/').replace(/\s+/g,'');
  const bin=atob(clean),out=new Uint8Array(bin.length);
  for(let i=0;i<bin.length;i++)out[i]=bin.charCodeAt(i);
  return out;
}

/* ---------- Template Gallery Data (14 Australian English Templates across 6 categories) ---------- */
const TEMPLATE_CATS=['All','Letters','Medical/NDIS','Resumes','Forms','Flyers','Checklists'];
const TEMPLATES=[
  {id:'tpl-blank',title:'Blank Document',cat:'Letters',accent:'#1a56db',bg:'#e8f1ff',sub:'Clean white page ready to write',
   html:'<h1>Untitled Document</h1><p>Start typing or tap the microphone to dictate…</p>'},
  {id:'tpl-formal-letter',title:'Formal Letter',cat:'Letters',accent:'#1d4ed8',bg:'#dbeafe',sub:'Australian formal correspondence',
   html:'<p><strong>Your Name</strong><br>123 Collins Street, Melbourne VIC 3000<br>email@example.com.au</p><p>'+fmtDateAU(Date.now())+'</p><p><strong>Recipient Name</strong><br>Organisation Name</p><p>Dear Sir or Madam,</p><p>I am writing regarding [subject]. Please find the relevant details outlined below.</p><ul><li>Key point one</li><li>Key point two</li></ul><p>Thank you for your time and assistance.</p><p>Yours faithfully,<br><strong>Your Name</strong></p>'},
  {id:'tpl-cover-letter',title:'Job Cover Letter',cat:'Letters',accent:'#2563eb',bg:'#e0e7ff',sub:'Application letter for AU roles',
   html:'<h1>Cover Letter — [Role Title]</h1><p>'+fmtDateAU(Date.now())+'</p><p>Dear Hiring Manager,</p><p>I am excited to apply for the [Role Title] position at [Organisation]. With strong experience across [key skill 1] and [key skill 2], I would welcome the opportunity to contribute to your team.</p><p>Kind regards,<br><strong>Your Name</strong></p>'},
  {id:'tpl-ndis-support',title:'NDIS Support Letter',cat:'Medical/NDIS',accent:'#0f766e',bg:'#ccfbf1',sub:'Participant plan review & evidence',
   html:'<h1>NDIS Plan Review Support Letter</h1><p><strong>Participant Name:</strong> [Full Name]<br><strong>NDIS Number:</strong> [9-digit number]<br><strong>Date:</strong> '+fmtDateAU(Date.now())+'</p><h2>1. Current Functional Capacity</h2><p>Outline daily living supports, communication needs, and mobility considerations.</p><h2>2. Goals &amp; Reasonable and Necessary Supports</h2><ul><li>Core Supports: [Detail hours and frequency]</li><li>Capacity Building: [Allied health / therapy recommendations]</li></ul><h2>3. Sign-off</h2><p>Prepared by: [Name / Role / Provider Registration]</p>'},
  {id:'tpl-med-summary',title:'Medical & Medication Summary',cat:'Medical/NDIS',accent:'#047857',bg:'#d1fae5',sub:'GP, specialists, allergies & meds',
   html:'<h1>Personal Medical &amp; Medication Summary</h1><p><strong>Full Name:</strong> [Name] &nbsp;|&nbsp; <strong>DOB:</strong> [DD/MM/YYYY] &nbsp;|&nbsp; <strong>Medicare:</strong> [Number]</p><h2>Allergies &amp; Alerts</h2><p>List medication or food allergies clearly.</p><h2>Current Medications</h2><table><tr><th>Medication</th><th>Dose</th><th>Schedule</th></tr><tr><td>Example Med</td><td>10 mg</td><td>Morning with food</td></tr></table><h2>Care Team Contacts</h2><p>GP Clinic: [Name &amp; Phone] · Emergency Contact: [Name &amp; Phone]</p>'},
  {id:'tpl-allied-note',title:'Allied Health Progress Note',cat:'Medical/NDIS',accent:'#0d9488',bg:'#e0f5f7',sub:'SOAP format clinical note',
   html:'<h1>Allied Health Progress Note (SOAP)</h1><p><strong>Client:</strong> [Name] &nbsp;|&nbsp; <strong>Date:</strong> '+fmtDateAU(Date.now())+'</p><h2>Subjective</h2><p>Client and family update since last session.</p><h2>Objective</h2><p>Observations, measures, and activities completed.</p><h2>Assessment</h2><p>Progress towards NDIS / therapy goals.</p><h2>Plan</h2><p>Next session focus and home practice.</p>'},
  {id:'tpl-au-resume',title:'Australian Resume',cat:'Resumes',accent:'#6d28d9',bg:'#f1ebff',sub:'Clean modern CV (en-AU)',
   html:'<h1>Your Full Name</h1><p>Sydney NSW · 0400 000 000 · name@example.com.au</p><h2>Professional Summary</h2><p>Dedicated professional with proven skills in organisation, communication, and delivering high-quality outcomes.</p><h2>Experience</h2><h3>Role Title — Organisation (2023–Present)</h3><ul><li>Delivered key project outcomes ahead of schedule.</li><li>Collaborated with stakeholders to streamline workflows.</li></ul><h2>Education &amp; Licences</h2><p>Qualification — Institution (Year)</p><h2>Referees</h2><p>Available upon request.</p>'},
  {id:'tpl-career-cv',title:'Skills-First Resume',cat:'Resumes',accent:'#7c3aed',bg:'#ede9fe',sub:'Highlights core capabilities',
   html:'<h1>Your Name</h1><p>Melbourne VIC · name@example.com.au</p><h2>Core Capabilities</h2><ul><li><strong>Administration &amp; Documentation:</strong> Record keeping, reporting, scheduling.</li><li><strong>Digital Literacy:</strong> PDF workflows, spreadsheets, accessibility tools.</li></ul><h2>Work History</h2><p>Role — Organisation (Dates)</p>'},
  {id:'tpl-intake-form',title:'Client Intake Form',cat:'Forms',accent:'#b45309',bg:'#fef3c7',sub:'Contact, consent & preferences',
   html:'<h1>Client Intake &amp; Consent Form</h1><p><strong>Date:</strong> '+fmtDateAU(Date.now())+'</p><table><tr><th>Field</th><th>Details</th></tr><tr><td>Full Name</td><td></td></tr><tr><td>Preferred Phone / Email</td><td></td></tr><tr><td>Emergency Contact</td><td></td></tr><tr><td>Communication Preferences</td><td></td></tr></table><h2>Consent</h2><p>I confirm the details provided above are accurate and consent to my information being used for service delivery.</p><p>Signature: _______________________ &nbsp; Date: ____/____/______</p>'},
  {id:'tpl-incident-form',title:'Incident & Feedback Form',cat:'Forms',accent:'#c2410c',bg:'#ffedd5',sub:'Structured record & follow-up',
   html:'<h1>Incident / Feedback Report</h1><p><strong>Date of Event:</strong> '+fmtDateAU(Date.now())+'<br><strong>Location:</strong> [Address / Setting]</p><h2>Summary of What Happened</h2><p>Describe factual observations clearly and objectively.</p><h2>Immediate Actions Taken</h2><p>Record first aid, notifications, or immediate steps taken.</p><h2>Follow-up Required</h2><ul><li>Action item 1 — Owner &amp; Due Date</li></ul>'},
  {id:'tpl-event-flyer',title:'Community Event Flyer',cat:'Flyers',accent:'#be123c',bg:'#ffe4e6',sub:'Bold heading, date & RSVP',
   html:'<h1>Community Morning Tea &amp; Workshop</h1><p><strong>Join us for a welcoming local catch-up!</strong></p><h2>Event Details</h2><ul><li><strong>When:</strong> Saturday, 10:00 am – 12:00 pm</li><li><strong>Where:</strong> Local Community Centre, Main Hall</li><li><strong>Cost:</strong> Free entry — tea, coffee &amp; light refreshments provided</li></ul><p><strong>RSVP:</strong> Call 0400 000 000 or email hello@example.com.au</p>'},
  {id:'tpl-notice-flyer',title:'Notice / Information Poster',cat:'Flyers',accent:'#db2777',bg:'#fce7f3',sub:'Clear notice for noticeboards',
   html:'<h1>Important Notice</h1><p><strong>Effective from:</strong> '+fmtDateAU(Date.now())+'</p><p>Please note the updated hours and access arrangements below.</p><ul><li>Monday to Friday: 8:30 am – 5:00 pm</li><li>Accessibility: Step-free entrance via North Street</li></ul><p>For enquiries, please contact reception.</p>'},
  {id:'tpl-care-checklist',title:'Care & Admin Checklist',cat:'Checklists',accent:'#0369a1',bg:'#e0f2fe',sub:'Weekly tasks & appointments',
   html:'<h1>Weekly Care &amp; Admin Checklist</h1><p><strong>Week commencing:</strong> '+fmtDateAU(Date.now())+'</p><ul><li>☐ Confirm upcoming GP / specialist appointments</li><li>☐ Check prescriptions and repeat scripts</li><li>☐ File receipts and NDIS invoices in FileWorks</li><li>☐ Review school / family calendar for next week</li><li>☐ Back up important documents to Google Drive</li></ul>'},
  {id:'tpl-meeting-checklist',title:'Meeting Agenda & Actions',cat:'Checklists',accent:'#334155',bg:'#eef2f7',sub:'Agenda items & action checklist',
   html:'<h1>Meeting Agenda &amp; Action List</h1><p><strong>Date:</strong> '+fmtDateAU(Date.now())+' &nbsp;|&nbsp; <strong>Attendees:</strong> [Names]</p><h2>Agenda</h2><ol><li>Welcome &amp; apologies</li><li>Review of previous actions</li><li>Key decisions &amp; next steps</li></ol><h2>Action Checklist</h2><ul><li>☐ [Action 1] — Owner: [Name]</li><li>☐ [Action 2] — Owner: [Name]</li></ul>'}
];

/* ---------- App State ---------- */
const state={
  tab:'home',
  homeSub:'recent',
  createCat:'All',
  toolsCat:'all',
  toolsQuery:'',
  spaceSelected:new Set(),
  activeSpace:null,
  speechRec:null,
  speaking:false,
  pillPopOpen:null
};

/* ---------- Document text extraction for Spaces, Liquid Mode & Read Aloud ---------- */
async function extractFileText(f){
  if(!f)return '';
  if(f.kind==='pdf'&&f.bytes){
    try{
      const doc=await pdfjsLib.getDocument({data:f.bytes.slice(0),isEvalSupported:false}).promise;
      const parts=[];
      const maxP=Math.min(doc.numPages,40);
      for(let p=1;p<=maxP;p++){
        const page=await doc.getPage(p);
        const tc=await page.getTextContent();
        parts.push('--- Page '+p+' ---\n'+tc.items.map(it=>it.str).join(' '));
      }
      return parts.join('\n\n').trim();
    }catch(e){return '[Could not extract PDF text: '+e.message+']';}
  }
  if(f.rich&&f.html){
    const tmp=E('div');tmp.innerHTML=DOMPurify.sanitize(f.html);
    return (tmp.innerText||tmp.textContent||'').trim();
  }
  if(typeof f.text==='string'&&f.text.trim())return f.text.trim();
  if(f.kind==='sheet'&&f.wb){
    try{
      return f.wb.SheetNames.map(n=>'['+n+']\n'+XLSX.utils.sheet_to_csv(f.wb.Sheets[n])).join('\n\n').trim();
    }catch(e){}
  }
  if(f.kind==='image')return '[Image file: '+f.name+' — run New Scan (OCR) to extract text]';
  return '';
}

/* ---------- Offline & Free-Tier Gemini Synthesis Engine (for Spaces & AI Tools) ---------- */
function splitSentences(text){
  return String(text||'').replace(/\s+/g,' ').split(/(?<=[.!?])\s+/).map(s=>s.trim()).filter(s=>s.length>12);
}
function topKeywords(text,limit=8){
  const stop=new Set(['this','that','with','from','have','will','your','about','their','there','which','would','could','should','into','also','been','were','they','them','then','than','what','when','where','page','file','document','please','more','some','such','only','very','each']);
  const counts=new Map();
  String(text||'').toLowerCase().replace(/[^a-z0-9\s-]/g,' ').split(/\s+/).forEach(w=>{
    if(w.length>=4&&!stop.has(w))counts.set(w,(counts.get(w)||0)+1);
  });
  return [...counts.entries()].sort((a,b)=>b[1]-a[1]).slice(0,limit).map(x=>x[0]);
}
function offlineSummarise(docs){
  const out=['Summary across '+docs.length+' document'+(docs.length===1?'':'s')+' (offline):',''];
  docs.forEach((d,idx)=>{
    const words=(d.text.match(/\S+/g)||[]).length;
    const sents=splitSentences(d.text);
    const keys=topKeywords(d.text,6);
    out.push((idx+1)+'. '+d.name+' ('+words+' words)');
    if(keys.length)out.push('   Key themes: '+keys.join(', '));
    const highlights=sents.slice(0,3);
    if(highlights.length)highlights.forEach(h=>out.push('   • '+h.slice(0,220)));
    else out.push('   • '+(d.text.slice(0,220)||'No readable text extracted yet.'));
    out.push('');
  });
  return out.join('\n').trim();
}
function offlineCompare(docs){
  if(docs.length<2)return 'Select at least 2 documents in this Space to compare them side-by-side.';
  const kwSets=docs.map(d=>new Set(topKeywords(d.text,16)));
  const shared=[...kwSets[0]].filter(w=>kwSets.every(s=>s.has(w)));
  const out=['Comparison across '+docs.length+' documents (offline):',''];
  out.push('Shared themes: '+(shared.length?shared.join(', '):'No strong common keywords detected.'));
  out.push('');
  docs.forEach((d,i)=>{
    const unique=[...kwSets[i]].filter(w=>!shared.includes(w)).slice(0,6);
    const dates=(d.text.match(/\b\d{1,2}[\/-]\d{1,2}[\/-]\d{2,4}\b|\b\d{1,2}\s+(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\s+\d{4}\b/gi)||[]).slice(0,4);
    const words=(d.text.match(/\S+/g)||[]).length;
    out.push('• '+d.name+' — '+words+' words');
    out.push('  Distinct focus: '+(unique.length?unique.join(', '):'General content'));
    if(dates.length)out.push('  Dates noted: '+[...new Set(dates)].join(', '));
  });
  return out.join('\n');
}
function offlineAnswer(docs,question){
  const qWords=String(question||'').toLowerCase().replace(/[^a-z0-9\s]/g,' ').split(/\s+/).filter(w=>w.length>=3);
  const scored=[];
  docs.forEach(d=>{
    const chunks=splitSentences(d.text);
    const list=chunks.length?chunks:[d.text.slice(0,260)];
    list.forEach(s=>{
      const low=s.toLowerCase();
      let score=0;
      qWords.forEach(w=>{if(low.includes(w))score+=w.length;});
      if(score>0)scored.push({score,name:d.name,text:s});
    });
  });
  scored.sort((a,b)=>b.score-a.score);
  if(!scored.length)return 'No direct offline match found for "'+question+'". Try different keywords, add a free-tier Gemini API key in Settings, or tap "Open in Iris".';
  const top=scored.slice(0,5);
  return 'Matches across your Space for "'+question+'" (offline):\n\n'+top.map(r=>'• ['+r.name+'] '+r.text.slice(0,260)).join('\n\n');
}
async function callGeminiOptional(promptText){
  const key=storeGet(LS_KEYS.geminiKey,'').trim();
  if(!key)return null;
  const model=storeGet(LS_KEYS.geminiModel,'gemini-2.5-flash-lite').trim()||'gemini-2.5-flash-lite';
  const url='https://generativelanguage.googleapis.com/v1beta/models/'+encodeURIComponent(model)+':generateContent';
  let delay=1000;
  for(let attempt=0;attempt<3;attempt++){
    const res=await fetch(url,{
      method:'POST',
      headers:{'Content-Type':'application/json','x-goog-api-key':key},
      body:JSON.stringify({contents:[{parts:[{text:promptText.slice(0,28000)}]}]})
    });
    if(res.status===429&&attempt<2){await new Promise(r=>setTimeout(r,delay));delay*=2;continue;}
    if(!res.ok)throw new Error('Gemini API error (HTTP '+res.status+')');
    const j=await res.json();
    const txt=j?.candidates?.[0]?.content?.parts?.map(p=>p.text||'').join('')||'';
    return txt.trim()||null;
  }
  return null;
}

/* ---------- Core Navigation & Document Mode ---------- */
function getStarredSet(){return new Set(storeJson(LS_KEYS.starred,[]));}
function toggleStarFile(name){
  const set=getStarredSet();
  if(set.has(name))set.delete(name);else set.add(name);
  saveJson(LS_KEYS.starred,[...set]);
  renderHomeFiles();
}
function recordRecent(f){
  if(!f||!f.name)return;
  const list=storeJson(LS_KEYS.recents,[]).filter(x=>x.name!==f.name);
  list.unshift({name:f.name,ext:f.ext||'',kind:f.kind||'',size:estimateSize(f),at:Date.now()});
  saveJson(LS_KEYS.recents,list.slice(0,40));
}

function setActiveTab(tab){
  state.tab=tab;
  document.body.classList.remove('fw4-doc-mode','fw4-doc-rich');
  document.body.classList.add('fw4-shell-mode');
  const docBar=document.getElementById('fw4DocBar');if(docBar)docBar.hidden=true;
  const pillWrap=document.getElementById('fw4PillWrap');if(pillWrap)pillWrap.hidden=true;
  closePillPopovers();
  ['home','create','spaces','files','tools'].forEach(t=>{
    const p=document.getElementById('fw4Panel-'+t);
    if(p)p.classList.toggle('active',t===tab);
    const b=document.querySelector('#fw4BottomNav .fw4-nav-btn[data-tab="'+t+'"]');
    if(b)b.setAttribute('aria-current',t===tab?'page':'false');
  });
  const fab=document.getElementById('fw4Fab');
  if(fab)fab.hidden=!(tab==='home'||tab==='files');
  if(tab==='home')renderHomeFiles();
  if(tab==='spaces')renderSpacesPanel();
  if(tab==='tools')renderToolsGrid();
}

function enterDocMode(f){
  if(!f)return;
  cur=f;
  if(!f.openedAt)f.openedAt=Date.now();
  recordRecent(f);
  document.body.classList.remove('fw4-shell-mode');
  document.body.classList.add('fw4-doc-mode');
  document.body.classList.toggle('fw4-doc-rich',!!f.rich);
  const docBar=document.getElementById('fw4DocBar');
  const titleEl=document.getElementById('fw4DocTitle');
  if(docBar)docBar.hidden=false;
  if(titleEl)titleEl.value=f.name||'Untitled';
  const pillWrap=document.getElementById('fw4PillWrap');
  if(pillWrap)pillWrap.hidden=!f.rich;
  updateCommentBadge();
  render();
  positionPillAboveKeyboard();
}

function exitDocMode(){
  stopDictation();
  closePillPopovers();
  setActiveTab(state.tab||'home');
}

function openTemplateDoc(tpl){
  const safe=DOMPurify.sanitize(tpl.html);
  const tmp=E('div');tmp.innerHTML=safe;
  const name=tpl.title.replace(/[^a-zA-Z0-9 _-]/g,'').trim()+'.docx';
  addNew({name,ext:'docx',kind:'text',rich:true,html:safe,text:tmp.textContent||'',openedAt:Date.now(),comments:[]});
  enterDocMode(cur);
  toast('Opened template: '+tpl.title);
}

async function createBlankPdf(){
  const pdf=await PDFLib.PDFDocument.create();
  const page=pdf.addPage([595.28,841.89]);
  const font=await pdf.embedFont(PDFLib.StandardFonts.Helvetica);
  page.drawText('New PDF Document — FileWorks 4.0.0',{x:48,y:770,size:18,font,color:PDFLib.rgb(0.07,0.1,0.16)});
  page.drawText('Created '+fmtDateAU(Date.now()),{x:48,y:742,size:11,font,color:PDFLib.rgb(0.35,0.4,0.48)});
  const bytes=await pdf.save();
  newPdfTab('New-Document-'+new Date().toISOString().slice(0,10)+'.pdf',bytes,[],false);
  enterDocMode(cur);
  toast('Created new A4 PDF');
}

async function exportDocAsPdf(f){
  const text=await extractFileText(f);
  const pdf=await PDFLib.PDFDocument.create();
  const font=await pdf.embedFont(PDFLib.StandardFonts.Helvetica);
  const lines=[];
  const clean=text.replace(/[^\x20-\x7E\n]/g,' ');
  clean.split('\n').forEach(par=>{
    const words=par.split(/\s+/);let line='';
    words.forEach(w=>{
      if((line+' '+w).trim().length>82){lines.push(line.trim());line=w;}
      else line=(line+' '+w).trim();
    });
    lines.push(line);
  });
  let page=pdf.addPage([595.28,841.89]),y=790;
  lines.forEach(ln=>{
    if(y<54){page=pdf.addPage([595.28,841.89]);y=790;}
    if(ln)page.drawText(ln,{x:48,y,size:11,font,color:PDFLib.rgb(0.07,0.1,0.16)});
    y-=16;
  });
  return new Blob([await pdf.save()],{type:'application/pdf'});
}

function openFilePicker(accept,captureMode,onPicked){
  const inp=E('input');inp.type='file';inp.multiple=!captureMode;
  if(accept)inp.accept=accept;
  if(captureMode)inp.setAttribute('capture','environment');
  inp.onchange=async()=>{
    const list=[...(inp.files||[])];
    if(!list.length)return;
    if(onPicked)return onPicked(list);
    for(const fl of list)await addFile(fl);
    if(cur)enterDocMode(cur);else renderHomeFiles();
  };
  inp.click();
}

/* ---------- App Switcher Deep Links / Intents ---------- */
const WATTLE_APPS=[
  {name:'Iris',sub:'AI Assistant & Wellbeing',pkg:'au.iris.listen',url:'https://ebenappel.github.io/iris/'},
  {name:'WattleWrite',sub:'AU English Writing Studio',pkg:'au.iris.wattlewrite',url:'https://ebenappel.github.io/wattlewrite/'},
  {name:'CineVault',sub:'Family Movies & TV',pkg:'au.iris.cinevault',url:'https://ebenappel.github.io/cinevault/'},
  {name:'Wattle Suite',sub:'Download & Updates Centre',pkg:'',url:'https://ebenappel.github.io/wattlesuite/install/'}
];
function launchWattleApp(app){
  const pop=document.getElementById('fw4SwitcherPop');
  if(pop)pop.hidden=true;
  if(typeof window.mobileNative==='function'&&app.pkg){
    window.mobileNative('openApp',{package:app.pkg,url:app.url});
    toast('Opening '+app.name+'…');
    return;
  }
  window.open(app.url,'_blank','noopener,noreferrer');
}

/* ---------- Home Tab Rendering ---------- */
function renderHomeFiles(){
  const host=document.getElementById('fw4HomeList');
  if(!host)return;
  host.replaceChildren();
  const starred=getStarredSet();
  let items=[];
  if(state.homeSub==='recent'){
    items=files.slice().reverse().map(f=>({file:f,name:f.name,meta:fileTypeInfo(f),at:f.openedAt||Date.now(),size:estimateSize(f)}));
  }else if(state.homeSub==='starred'){
    items=files.filter(f=>starred.has(f.name)).reverse().map(f=>({file:f,name:f.name,meta:fileTypeInfo(f),at:f.openedAt||Date.now(),size:estimateSize(f)}));
  }else{
    items=files.slice().map(f=>({file:f,name:f.name,meta:fileTypeInfo(f),at:f.openedAt||Date.now(),size:estimateSize(f)}));
  }
  if(!items.length){
    const box=E('div','fw4-empty-box');
    const msg=state.homeSub==='starred'
      ?'No starred files yet. Tap the star or 3-dot menu on any document to pin it here.'
      :'No open documents yet. Open a PDF, DOCX, photo, or start from a template.';
    box.append(E('p',null,msg));
    const row=E('div','fw4-btn-row');
    const b1=E('button','fw4-btn fw4-btn-primary','Open from device');b1.type='button';b1.onclick=()=>openFilePicker('');
    const b2=E('button','fw4-btn','Browse templates');b2.type='button';b2.onclick=()=>setActiveTab('create');
    row.append(b1,b2);box.append(row);host.append(box);
    return;
  }
  items.forEach(it=>{
    const f=it.file;
    const row=E('div','fw4-file-row');
    row.setAttribute('role','button');row.tabIndex=0;
    const thumb=E('div','fw4-file-thumb '+it.meta.cls);
    if(f.kind==='image'&&f.url){const im=E('img');im.src=f.url;im.alt='';thumb.append(im);}
    else thumb.textContent=it.meta.code;
    const info=E('div','fw4-file-info');
    info.append(E('div','fw4-file-name',it.name));
    const meta=E('div','fw4-file-meta');
    meta.append(E('span','fw4-type-pill',it.meta.label),E('span',null,fmtDateAU(it.at)),E('span',null,'· '+fmtBytes(it.size)));
    info.append(meta);
    const acts=E('div','fw4-file-actions');
    const starBtn=E('button','fw4-icon-btn');starBtn.type='button';
    const isStar=starred.has(it.name);
    starBtn.setAttribute('aria-label',isStar?'Remove star':'Star file');
    starBtn.setAttribute('aria-pressed',String(isStar));
    starBtn.style.color=isStar?'#d97706':'#9ca3af';
    starBtn.append(svgEl(IC.star));
    starBtn.onclick=e=>{e.stopPropagation();toggleStarFile(it.name);};
    const moreBtn=E('button','fw4-icon-btn');moreBtn.type='button';
    moreBtn.setAttribute('aria-label','More actions for '+it.name);
    moreBtn.setAttribute('data-file-menu',it.name);
    moreBtn.append(svgEl(IC.dots));
    moreBtn.onclick=e=>{e.stopPropagation();openFileActionMenu(f);};
    acts.append(starBtn,moreBtn);
    row.append(thumb,info,acts);
    row.onclick=()=>enterDocMode(f);
    row.onkeydown=e=>{if(e.key==='Enter'||e.key===' '){e.preventDefault();enterDocMode(f);}};
    host.append(row);
  });
}

function openFileActionMenu(f){
  const isStar=getStarredSet().has(f.name);
  openModal(f.name,(body,dlg)=>{
    const list=E('div','fw4-sheet-list');
    const addAct=(label,fn,cls)=>{
      const b=E('button','fw4-sheet-item '+(cls||''),label);b.type='button';
      b.onclick=()=>{dlg.close();fn();};list.append(b);
    };
    addAct('Open document',()=>enterDocMode(f));
    addAct(isStar?'Remove from Starred':'Add to Starred',()=>toggleStarFile(f.name));
    addAct('Rename file',()=>{
      openModal('Rename file',(b2,d2)=>{
        const fld=E('div','fw4-field'),lbl=E('label',null,'New filename'),inp=E('input');
        inp.value=f.name;fld.append(lbl,inp);
        const save=E('button','fw4-btn fw4-btn-primary','Rename');save.type='button';
        save.onclick=()=>{const nv=inp.value.trim();if(nv){f.name=nv;renderHomeFiles();toast('Renamed to '+nv);}d2.close();};
        b2.append(fld,save);
      });
    });
    addAct('Add to Spaces',()=>{state.spaceSelected.add(f.id);setActiveTab('spaces');toast('Added to Spaces selection');});
    addAct('Liquid Mode (Mobile Reflow)',()=>openLiquidMode(f));
    addAct('Read Aloud',()=>startReadAloud(f));
    addAct('Export (PDF / DOCX / TXT / ZIP)',()=>openExportModal(f));
    addAct('Save to Google Drive',()=>saveFileToDrive(f));
    addAct('Close / Remove from workspace',()=>{closeFile(f);renderHomeFiles();},'fw4-btn-danger');
    body.append(list);
  },'fw4FileMenuDlg');
}

/* ---------- Create Tab Rendering ---------- */
function renderCreateGallery(){
  const grid=document.getElementById('fw4TemplateGrid');
  if(!grid)return;
  grid.replaceChildren();
  const list=state.createCat==='All'?TEMPLATES:TEMPLATES.filter(t=>t.cat===state.createCat);
  list.forEach(tpl=>{
    const card=E('button','fw4-tpl-card');card.type='button';
    card.setAttribute('data-template-id',tpl.id);
    const prev=E('div','fw4-tpl-preview');prev.style.background=tpl.bg;
    const pg=E('div','fw4-tpl-page');
    const bar=E('div','fw4-tpl-bar');bar.style.background=tpl.accent;
    pg.append(bar,E('div','fw4-tpl-line'),E('div','fw4-tpl-line mid'),E('div','fw4-tpl-line'),E('div','fw4-tpl-line short'));
    prev.append(pg);
    const foot=E('div','fw4-tpl-foot');
    foot.append(E('strong',null,tpl.title),E('span',null,tpl.cat+' · '+tpl.sub));
    card.append(prev,foot);
    card.onclick=()=>openTemplateDoc(tpl);
    grid.append(card);
  });
}

/* ---------- Spaces Tab (Multi-Document Workspace) ---------- */
function renderSpacesPanel(){
  const selWrap=document.getElementById('fw4SpaceSelector');
  const workWrap=document.getElementById('fw4SpaceWorkspace');
  const grid=document.getElementById('fw4SpaceGrid');
  const createBtn=document.getElementById('fw4CreateSpaceBtn');
  if(!selWrap||!workWrap||!grid||!createBtn)return;

  if(state.activeSpace){
    selWrap.hidden=true;workWrap.hidden=false;
    renderActiveSpace(workWrap);
    return;
  }
  selWrap.hidden=false;workWrap.hidden=true;
  grid.replaceChildren();

  /* + Add files card */
  const addCard=E('button','fw4-space-add');addCard.type='button';addCard.id='fw4SpaceAddCard';
  addCard.append(E('div',null,'+ Add files'),E('span','fw4-muted','PDF, DOCX, TXT, CSV'));
  addCard.onclick=()=>openFilePicker('.pdf,.docx,.txt,.md,.csv,.rtf,.html',false,async list=>{
    for(const fl of list){await addFile(fl);if(cur)state.spaceSelected.add(cur.id);}
    renderSpacesPanel();
    toast('Added '+list.length+' file'+(list.length===1?'':'s')+' to Spaces');
  });
  grid.append(addCard);

  /* Selectable thumbnail cards for open files */
  const validIds=new Set(files.map(f=>f.id));
  for(const id of [...state.spaceSelected])if(!validIds.has(id))state.spaceSelected.delete(id);

  files.forEach(f=>{
    const checked=state.spaceSelected.has(f.id);
    const meta=fileTypeInfo(f);
    const card=E('div','fw4-space-card'+(checked?' selected':''));
    card.setAttribute('data-space-file',f.name);
    const chkWrap=E('label','fw4-space-check');
    const chk=E('input');chk.type='checkbox';chk.checked=checked;
    chk.setAttribute('aria-label','Select '+f.name+' for Space');
    chk.onchange=()=>{
      if(chk.checked)state.spaceSelected.add(f.id);else state.spaceSelected.delete(f.id);
      renderSpacesPanel();
    };
    chkWrap.append(chk);
    const thumb=E('div','fw4-file-thumb '+meta.cls,meta.code);
    const title=E('div','fw4-file-name',f.name);
    const sub=E('div','fw4-muted',meta.label+' · '+fmtBytes(estimateSize(f)));
    card.append(chkWrap,thumb,title,sub);
    card.onclick=e=>{
      if(e.target===chk)return;
      if(state.spaceSelected.has(f.id))state.spaceSelected.delete(f.id);else state.spaceSelected.add(f.id);
      renderSpacesPanel();
    };
    grid.append(card);
  });

  const n=state.spaceSelected.size;
  createBtn.textContent=n?'Create Space ('+n+' file'+(n===1?'':'s')+')':'Create Space';
  createBtn.disabled=n===0;
}

async function createSpaceFromSelection(){
  const picked=files.filter(f=>state.spaceSelected.has(f.id));
  if(!picked.length){toast('Tick at least one file to create a Space');return;}
  const docs=[];
  for(const f of picked)docs.push({id:f.id,name:f.name,text:await extractFileText(f)});
  state.activeSpace={
    id:'sp-'+Date.now(),
    title:'Space · '+picked.length+' files',
    docs,
    output:'Space ready with '+picked.length+' document'+(picked.length===1?'':'s')+':\n'+picked.map(d=>'• '+d.name).join('\n')+'\n\nTap Summarise, Compare, or ask Iris / Gemini below.'
  };
  renderSpacesPanel();
}

function renderActiveSpace(host){
  const sp=state.activeSpace;
  host.replaceChildren();
  const top=E('div','fw4-space-bar');
  const back=E('button','fw4-btn','← All files');back.type='button';back.onclick=()=>{state.activeSpace=null;renderSpacesPanel();};
  top.append(back,E('strong',null,sp.title));
  const chips=E('div','fw4-chips');
  sp.docs.forEach(d=>{const c=E('span','fw4-type-pill',d.name);c.style.padding='6px 12px';chips.append(c);});
  const acts=E('div','fw4-btn-row');acts.style.justifyContent='flex-start';
  const sumBtn=E('button','fw4-btn fw4-btn-primary','Summarise');sumBtn.type='button';sumBtn.id='fw4SpaceSummBtn';
  const cmpBtn=E('button','fw4-btn','Compare');cmpBtn.type='button';cmpBtn.id='fw4SpaceCmpBtn';
  const irisBtn=E('button','fw4-btn','Open in Iris');irisBtn.type='button';
  const out=E('div','fw4-space-output',sp.output);out.id='fw4SpaceOutput';out.setAttribute('aria-live','polite');

  const askRow=E('div','fw4-ask-row');
  const askInp=E('input');askInp.id='fw4SpaceAskInput';askInp.type='text';
  askInp.placeholder='Ask Iris or Gemini across all selected files…';
  askInp.setAttribute('aria-label','Ask a question across Space files');
  const askBtn=E('button','fw4-btn fw4-btn-primary','Ask');askBtn.type='button';askBtn.id='fw4SpaceAskBtn';
  askRow.append(askInp,askBtn);

  const runOp=async(mode,q)=>{
    out.textContent='Working across '+sp.docs.length+' files…';
    const joined=sp.docs.map(d=>'=== '+d.name+' ===\n'+d.text.slice(0,8000)).join('\n\n');
    try{
      let ai=null;
      if(storeGet(LS_KEYS.geminiKey,'')){
        const instr=mode==='sum'?'Provide a clear Australian English summary across these documents with bullet points and citations by filename:\n\n'
          :mode==='cmp'?'Compare these documents in Australian English, highlighting shared points, key differences, dates, and numbers:\n\n'
          :'Answer this question in Australian English using only the documents below, citing filenames. Question: '+q+'\n\n';
        ai=await callGeminiOptional(instr+joined);
      }
      if(ai){sp.output=ai;}
      else if(mode==='sum'){sp.output=offlineSummarise(sp.docs);}
      else if(mode==='cmp'){sp.output=offlineCompare(sp.docs);}
      else{sp.output=offlineAnswer(sp.docs,q);}
    }catch(e){
      sp.output=(mode==='sum'?offlineSummarise(sp.docs):mode==='cmp'?offlineCompare(sp.docs):offlineAnswer(sp.docs,q))+'\n\n(Offline fallback used: '+e.message+')';
    }
    out.textContent=sp.output;
  };
  sumBtn.onclick=()=>runOp('sum');
  cmpBtn.onclick=()=>runOp('cmp');
  const doAsk=()=>{const q=askInp.value.trim();if(!q)return toast('Type a question first');runOp('ask',q);};
  askBtn.onclick=doAsk;
  askInp.onkeydown=e=>{if(e.key==='Enter')doAsk();};
  irisBtn.onclick=()=>sendTextToIris(sp.title,sp.docs.map(d=>'['+d.name+']\n'+d.text.slice(0,2500)).join('\n\n'));
  acts.append(sumBtn,cmpBtn,irisBtn);
  host.append(top,chips,acts,askRow,out);
}

/* ---------- Files Tab Sources (Gmail Bridge, Google Drive Bridge, OneDrive, OCR Scan, Batch Organiser) ---------- */
async function openGmailPdfsDialog(){
  openModal('PDFs from Gmail',(body,dlg)=>{
    const status=E('p','fw4-muted','Connecting to Wattle Google Bridge…');
    const list=E('div','fw4-sheet-list');
    const cfgBtn=E('button','fw4-btn','Configure Bridge in Settings');cfgBtn.type='button';
    cfgBtn.onclick=()=>{dlg.close();openV4Settings();};
    body.append(status,list);
    FW4Bridge.gmailListPdfs().then(data=>{
      const items=data.items||data.pdfs||data.files||[];
      status.textContent=items.length?('Found '+items.length+' PDF attachment'+(items.length===1?'':'s')+' in Gmail.'):'No PDF attachments found.';
      items.forEach(it=>{
        const b=E('button','fw4-sheet-item',(it.filename||it.name||'Attachment.pdf')+(it.subject?' — '+it.subject:''));
        b.type='button';
        b.onclick=async()=>{
          status.textContent='Downloading '+(it.filename||it.name)+'…';
          try{
            const att=await FW4Bridge.gmailGetAttachment(it.messageId,it.attachmentId);
            const bytes=base64ToBytes(att.base64||att.data||'');
            newPdfTab(att.filename||it.filename||it.name||'Gmail.pdf',bytes,[],false);
            dlg.close();enterDocMode(cur);toast('Imported PDF from Gmail');
          }catch(e){status.textContent='Error: '+e.message;}
        };
        list.append(b);
      });
    }).catch(e=>{
      status.textContent=e.message;
      body.append(cfgBtn);
    });
  },'fw4GmailDlg');
}

async function openGoogleDriveDialog(){
  openModal('Google Drive',(body,dlg)=>{
    const status=E('p','fw4-muted','Connecting to Wattle Google Bridge…');
    const list=E('div','fw4-sheet-list');
    const acts=E('div','fw4-btn-row');acts.style.justifyContent='flex-start';
    if(cur){
      const upBtn=E('button','fw4-btn fw4-btn-primary','Save "'+cur.name+'" to Drive');upBtn.type='button';
      upBtn.onclick=async()=>{dlg.close();await saveFileToDrive(cur);};
      acts.append(upBtn);
    }
    const cfgBtn=E('button','fw4-btn','Bridge Settings');cfgBtn.type='button';
    cfgBtn.onclick=()=>{dlg.close();openV4Settings();};
    acts.append(cfgBtn);
    body.append(acts,status,list);
    FW4Bridge.driveListFiles().then(data=>{
      const items=data.files||data.items||[];
      status.textContent=items.length?('Showing '+items.length+' Google Drive file'+(items.length===1?'':'s')+'.'):'No files returned from Google Drive.';
      items.forEach(it=>{
        const b=E('button','fw4-sheet-item',(it.name||'Drive file')+(it.mimeType?' ('+it.mimeType.split('/').pop()+')':''));
        b.type='button';
        b.onclick=async()=>{
          status.textContent='Fetching '+it.name+'…';
          try{
            const res=await FW4Bridge.driveGetFile(it.id);
            const bytes=base64ToBytes(res.base64||res.data||'');
            const mime=res.mimeType||it.mimeType||'application/octet-stream';
            const fl=new File([bytes],res.name||it.name||'drive-file',{type:mime});
            await addFile(fl);
            dlg.close();if(cur)enterDocMode(cur);toast('Opened from Google Drive');
          }catch(e){status.textContent='Error: '+e.message;}
        };
        list.append(b);
      });
    }).catch(e=>{status.textContent=e.message;});
  },'fw4DriveDlg');
}

async function saveFileToDrive(f){
  if(!f)return toast('Open a document first');
  try{
    const {blob}=await fileBlob(f);
    const bytes=new Uint8Array(await blob.arrayBuffer());
    const b64=bytesToBase64(bytes);
    await FW4Bridge.driveSaveFile(f.name,blob.type||'application/octet-stream',b64);
    pushAlert('Saved to Google Drive',f.name);
    toast('Saved "'+f.name+'" to Google Drive');
  }catch(e){
    toast('Drive save failed: '+e.message);
  }
}

function openOneDriveDialog(){
  openModal('OneDrive',(body,dlg)=>{
    body.append(E('p','fw4-muted','Pick files from a local OneDrive folder, open OneDrive in your browser, or run FileWorks OneDrive Rescue.'));
    const list=E('div','fw4-sheet-list');
    const b1=E('button','fw4-sheet-item','Pick file from OneDrive folder on device');b1.type='button';
    b1.onclick=()=>{dlg.close();openFilePicker('');};
    const b2=E('button','fw4-sheet-item','Open OneDrive on the web (onedrive.live.com)');b2.type='button';
    b2.onclick=()=>{dlg.close();window.open('https://onedrive.live.com/','_blank','noopener,noreferrer');};
    const b3=E('button','fw4-sheet-item','Open OneDrive Rescue assistant');b3.type='button';
    b3.onclick=()=>{dlg.close();if(window.fw23&&window.fw23.recovery)window.fw23.recovery();};
    list.append(b1,b2,b3);body.append(list);
  },'fw4OneDriveDlg');
}

/* ---------- Camera / Photos OCR Scan (via tesseract.js / window.localOCR) ---------- */
function openPhotoScanOcr(){
  openModal('Photos & Camera Scan (OCR)',(body,dlg)=>{
    body.append(E('p','fw4-muted','Scan a photo or document page offline using built-in English OCR (tesseract.js).'));
    const list=E('div','fw4-sheet-list');
    const runOcrFiles=async flist=>{
      dlg.close();
      const f=flist[0];if(!f)return;
      await addFile(f);
      if(!cur)return;
      if(cur.kind==='pdf'){ocrToText(cur);return;}
      toast('Running offline OCR…');
      try{
        const w=await window.localOCR('eng',{});
        const r=await w.recognize(cur.url||f);
        await w.terminate();
        const txt=(r&&r.data&&r.data.text||'').trim();
        addNew({name:cur.name.replace(/\.[^.]+$/,'')+'_ocr.docx',ext:'docx',kind:'text',rich:true,
          html:'<h1>OCR Scan — '+DOMPurify.sanitize(cur.name)+'</h1><p>'+DOMPurify.sanitize(txt||'No readable text detected.').replace(/\n+/g,'</p><p>')+'</p>',
          text:txt,openedAt:Date.now(),comments:[]});
        enterDocMode(cur);
        toast('OCR complete — editable document ready');
      }catch(e){toast('OCR failed: '+e.message);}
    };
    const camBtn=E('button','fw4-sheet-item','Take photo with camera & run OCR');camBtn.type='button';
    camBtn.onclick=()=>openFilePicker('image/*',true,runOcrFiles);
    const galBtn=E('button','fw4-sheet-item','Choose photo or PDF for OCR');galBtn.type='button';
    galBtn.onclick=()=>openFilePicker('image/*,.pdf',false,runOcrFiles);
    list.append(camBtn,galBtn);body.append(list);
  },'fw4ScanDlg');
}

/* ---------- Batch Organiser (SHA-256 duplicate skipping + ZIP export) ---------- */
function openBatchOrganiser(){
  const suiteBtn=document.getElementById('suite-open');
  openModal('Batch Organiser (SHA-256 Dedupe & ZIP)',(body,dlg)=>{
    body.append(E('p','fw4-muted','Organise open workspace files or pick a batch of local files. Exact duplicate files are skipped automatically using SHA-256 checksums before exporting a clean ZIP.'));
    const status=E('div','fw4-space-output','Ready. Currently '+files.length+' file'+(files.length===1?'':'s')+' in workspace.');
    status.id='fw4BatchStatus';
    const pickedFiles=[];
    const row=E('div','fw4-btn-row');row.style.justifyContent='flex-start';
    const addBtn=E('button','fw4-btn','Add local files');addBtn.type='button';
    addBtn.onclick=()=>openFilePicker('',false,list=>{
      list.forEach(fl=>pickedFiles.push(fl));
      status.textContent='Queued '+pickedFiles.length+' picked file(s) + '+files.length+' open workspace file(s).';
    });
    const runBtn=E('button','fw4-btn fw4-btn-primary','Deduplicate & Export ZIP');runBtn.type='button';runBtn.id='fw4BatchExportBtn';
    runBtn.onclick=async()=>{
      const sources=[];
      for(const f of files){const out=await fileBlob(f);sources.push({name:out.name||f.name,blob:out.blob});}
      for(const fl of pickedFiles)sources.push({name:fl.name,blob:fl});
      if(!sources.length){status.textContent='Add or open at least one file first.';return;}
      const seen=new Map(),zip=new JSZip(),kept=[],skipped=[];
      for(const item of sources){
        const buf=await item.blob.arrayBuffer();
        const hashBuf=await crypto.subtle.digest('SHA-256',buf);
        const hash=Array.from(new Uint8Array(hashBuf),b=>b.toString(16).padStart(2,'0')).join('');
        if(seen.has(hash)){skipped.push(item.name+' (duplicate of '+seen.get(hash)+')');continue;}
        seen.set(hash,item.name);
        const safeName=item.name.replace(/[\\/:*?"<>|]+/g,'_');
        zip.file(safeName,buf);
        kept.push({name:safeName,hash:hash.slice(0,16),bytes:buf.byteLength});
      }
      zip.file('manifest-sha256.json',JSON.stringify({created:new Date().toISOString(),kept,skipped},null,2));
      const outBlob=await zip.generateAsync({type:'blob'});
      download(outBlob,'FileWorks-Batch-'+new Date().toISOString().slice(0,10)+'.zip');
      status.textContent='Exported '+kept.length+' unique file(s). Skipped '+skipped.length+' duplicate(s).'+(skipped.length?'\nSkipped:\n• '+skipped.join('\n• '):'');
      toast('Batch ZIP exported ('+kept.length+' unique, '+skipped.length+' skipped)');
    };
    row.append(addBtn,runBtn);
    if(suiteBtn){
      const wwBtn=E('button','fw4-btn','Open WattleWrite Batch Organiser');wwBtn.type='button';
      wwBtn.onclick=()=>{dlg.close();suiteBtn.click();};
      row.append(wwBtn);
    }
    body.append(row,status);
  },'fw4BatchDlg');
}

/* ---------- Liquid Mode (Mobile Text Reflow) ---------- */
async function openLiquidMode(targetFile){
  const f=targetFile||cur||files[files.length-1];
  if(!f)return toast('Open a PDF or document first to use Liquid Mode');
  const txt=await extractFileText(f);
  openModal('Liquid Mode — '+f.name,(body)=>{
    let sz=17;
    const controls=E('div','fw4-btn-row');controls.style.justifyContent='flex-start';
    const smaller=E('button','fw4-btn','A−');smaller.type='button';
    const bigger=E('button','fw4-btn','A+');bigger.type='button';
    const readBtn=E('button','fw4-btn fw4-btn-primary','Read Aloud');readBtn.type='button';
    const content=E('div','fw4-liquid-body');
    const paras=txt.split(/\n{2,}/).filter(Boolean);
    if(!paras.length)content.append(E('p',null,'No readable text found in this file. Try running New Scan (OCR).'));
    else paras.forEach(p=>{
      const t=p.trim();
      if(/^---\s*Page\s+\d+\s*---$/i.test(t))content.append(E('h2',null,t.replace(/-/g,'').trim()));
      else content.append(E('p',null,t));
    });
    smaller.onclick=()=>{sz=Math.max(13,sz-2);content.style.fontSize=sz+'px';};
    bigger.onclick=()=>{sz=Math.min(28,sz+2);content.style.fontSize=sz+'px';};
    readBtn.onclick=()=>startReadAloud(f);
    controls.append(smaller,bigger,readBtn);
    body.append(controls,content);
  },'fw4LiquidDlg');
}

/* ---------- Read Aloud (Web Speech Synthesis) ---------- */
async function startReadAloud(targetFile){
  const f=targetFile||cur||files[files.length-1];
  if(!f)return toast('Open a document first to use Read Aloud');
  const txt=await extractFileText(f);
  if(!txt)return toast('No readable text found in '+f.name);
  const bar=document.getElementById('fw4ReadAloudBar');
  const lbl=document.getElementById('fw4ReadAloudLabel');
  if(bar)bar.hidden=false;
  if(lbl)lbl.textContent='Reading: '+f.name;
  state.speaking=true;
  if(!('speechSynthesis' in window)){toast('Read Aloud ready (speech synthesis unavailable in this browser)');return;}
  try{
    window.speechSynthesis.cancel();
    const utt=new SpeechSynthesisUtterance(txt.slice(0,12000));
    utt.lang='en-AU';
    const voices=window.speechSynthesis.getVoices()||[];
    const au=voices.find(v=>/en[-_]AU/i.test(v.lang));
    if(au)utt.voice=au;
    utt.onend=()=>{state.speaking=false;if(lbl)lbl.textContent='Finished: '+f.name;};
    window.speechSynthesis.speak(utt);
  }catch(e){toast('Read Aloud started (fallback)');}
}
function stopReadAloud(){
  state.speaking=false;
  try{if('speechSynthesis' in window)window.speechSynthesis.cancel();}catch(e){}
  const bar=document.getElementById('fw4ReadAloudBar');if(bar)bar.hidden=true;
}

/* ---------- Crop Pages (Real PDFLib setCropBox) ---------- */
function openCropPagesDialog(){
  const f=(cur&&(cur.kind==='pdf'||cur.kind==='image'))?cur:(files.find(x=>x.kind==='pdf')||files.find(x=>x.kind==='image'));
  if(!f)return toast('Open a PDF or image first to crop');
  if(f.kind==='image'){if(window.fw23&&window.fw23.studio)window.fw23.studio();return;}
  if(f.kind!=='pdf')return toast('Crop Pages works on PDF or image files');
  openModal('Crop PDF Pages — '+f.name,(body,dlg)=>{
    body.append(E('p','fw4-muted','Trim margins from all pages of this PDF (in points; 1 mm ≈ 2.83 pt). A cropped copy opens immediately.'));
    const mkNum=(lbl,val)=>{
      const w=E('div','fw4-field'),l=E('label',null,lbl),i=E('input');
      i.type='number';i.min='0';i.max='250';i.value=String(val);w.append(l,i);return [w,i];
    };
    const [wT,iT]=mkNum('Top margin trim (pt)',24);
    const [wB,iB]=mkNum('Bottom margin trim (pt)',24);
    const [wL,iL]=mkNum('Left margin trim (pt)',24);
    const [wR,iR]=mkNum('Right margin trim (pt)',24);
    const apply=E('button','fw4-btn fw4-btn-primary','Apply Crop');apply.type='button';apply.id='fw4ApplyCropBtn';
    apply.onclick=async()=>{
      try{
        const pdf=await PDFLib.PDFDocument.load(f.bytes.slice(0),{ignoreEncryption:true});
        const t=+iT.value||0,b=+iB.value||0,l=+iL.value||0,r=+iR.value||0;
        pdf.getPages().forEach(pg=>{
          const sz=pg.getSize();
          const nw=Math.max(72,sz.width-l-r),nh=Math.max(72,sz.height-t-b);
          pg.setCropBox(l,b,nw,nh);
        });
        const out=await pdf.save();
        newPdfTab(f.name.replace(/\.pdf$/i,'')+'_cropped.pdf',out,[],false);
        dlg.close();enterDocMode(cur);toast('Cropped PDF pages applied');
      }catch(e){toast('Crop failed: '+e.message);}
    };
    body.append(wT,wB,wL,wR,apply);
  },'fw4CropDlg');
}

/* ---------- Export Modal (PDF / DOCX / TXT / ZIP + Google Drive) ---------- */
function openExportModal(targetFile){
  const f=targetFile||cur||files[files.length-1];
  if(!f)return toast('Open a file first to export');
  openModal('Export — '+f.name,(body,dlg)=>{
    const list=E('div','fw4-sheet-list');
    const stem=f.name.replace(/\.[^.]+$/,'')||'document';
    const add=(label,fn)=>{const b=E('button','fw4-sheet-item',label);b.type='button';b.onclick=async()=>{dlg.close();await fn();};list.append(b);};
    add('Export as PDF (.pdf)',async()=>{
      const blob=f.kind==='pdf'?(await fileBlob(f)).blob:await exportDocAsPdf(f);
      download(blob,stem+'.pdf');toast('Exported '+stem+'.pdf');
    });
    add('Export as Word (.docx)',async()=>{
      if(f.rich){download(await buildDocx(f),stem+'.docx');toast('Exported '+stem+'.docx');return;}
      const txt=await extractFileText(f);
      const tmp={name:stem+'.docx',rich:true,html:'<p>'+DOMPurify.sanitize(txt).replace(/\n+/g,'</p><p>')+'</p>'};
      download(await buildDocx(tmp),stem+'.docx');toast('Exported '+stem+'.docx');
    });
    add('Export as Plain Text (.txt)',async()=>{
      const txt=await extractFileText(f);
      download(new Blob([txt],{type:'text/plain;charset=utf-8'}),stem+'.txt');toast('Exported '+stem+'.txt');
    });
    add('Export as ZIP Archive (.zip)',async()=>{
      const z=new JSZip(),out=await fileBlob(f);z.file(out.name||f.name,await out.blob.arrayBuffer());
      download(await z.generateAsync({type:'blob'}),stem+'.zip');toast('Exported '+stem+'.zip');
    });
    add('Save to Google Drive (via Wattle Bridge)',()=>saveFileToDrive(f));
    body.append(list);
  },'fw4ExportDlg');
}

/* ---------- Tools Tab Registry (All 15 Requested Tools + Batch Organiser) ---------- */
const TOOL_CATS=[
  {id:'all',label:'All'},
  {id:'read',label:'Read'},
  {id:'create',label:'Create'},
  {id:'edit',label:'Edit'},
  {id:'convert',label:'Convert'},
  {id:'ai',label:'AI Tools'}
];
const TOOLS=[
  {id:'fill-sign',title:'Fill & Sign',sub:'Sign PDFs & fill forms',cat:'edit',tone:'fw4-pastel-blue',icon:IC.sign,run:()=>{if(cur&&cur.kind==='pdf'){enterDocMode(cur);openSign();}else openSign();}},
  {id:'add-comment',title:'Add Comment',sub:'Review notes on documents',cat:'edit',tone:'fw4-pastel-amber',icon:IC.comment,run:()=>{if(cur&&cur.kind==='pdf'){enterDocMode(cur);if(PDFT.setTool)PDFT.setTool('note');toast('Tap any page to place a comment');}else if(cur){enterDocMode(cur);openCommentsModal();}else toast('Open a document first to add comments');}},
  {id:'liquid-mode',title:'Liquid Mode',sub:'Mobile text reflow reader',cat:'read',tone:'fw4-pastel-teal',icon:IC.liquid,run:()=>openLiquidMode()},
  {id:'read-aloud',title:'Read Aloud',sub:'Listen via Web Speech',cat:'read',tone:'fw4-pastel-lavender',icon:IC.speaker,run:()=>startReadAloud()},
  {id:'create-pdf',title:'Create PDF',sub:'Blank A4 PDF or from doc',cat:'create',tone:'fw4-pastel-rose',icon:IC.pdf,run:()=>createBlankPdf()},
  {id:'new-scan-ocr',title:'New Scan (OCR)',sub:'Offline tesseract.js OCR',cat:'create',tone:'fw4-pastel-mint',icon:IC.scan,run:()=>openPhotoScanOcr()},
  {id:'ai-assistant',title:'AI Assistant',sub:'Ask Iris / Gemini across files',cat:'ai',tone:'fw4-pastel-lavender',icon:IC.spark,run:()=>setActiveTab('spaces')},
  {id:'combine-files',title:'Combine Files',sub:'Merge multiple PDFs',cat:'convert',tone:'fw4-pastel-blue',icon:IC.combine,run:()=>openMerge()},
  {id:'gen-summary',title:'Generative Summary',sub:'Summarise docs offline or AI',cat:'ai',tone:'fw4-pastel-teal',icon:IC.spark,run:async()=>{
    const f=cur||files[files.length-1];
    if(!f){setActiveTab('spaces');return;}
    state.spaceSelected.add(f.id);setActiveTab('spaces');await createSpaceFromSelection();
    document.getElementById('fw4SpaceSummBtn')?.click();
  }},
  {id:'organise-pages',title:'Organise Pages',sub:'Reorder, rotate & split PDFs',cat:'edit',tone:'fw4-pastel-peach',icon:IC.grid,run:()=>{
    const p=cur?.kind==='pdf'?cur:files.find(x=>x.kind==='pdf');
    if(!p)return toast('Open a PDF first to organise pages');
    enterDocMode(p);if(window.__fwPdfTools?.organise)window.__fwPdfTools.organise(p);
  }},
  {id:'crop-pages',title:'Crop Pages',sub:'Trim margins on PDF pages',cat:'edit',tone:'fw4-pastel-amber',icon:IC.crop,run:()=>openCropPagesDialog()},
  {id:'edit-pdf-docx',title:'Edit PDF / DOCX',sub:'Word-style canvas & PDF tools',cat:'edit',tone:'fw4-pastel-blue',icon:IC.edit,run:()=>{
    if(cur)return enterDocMode(cur);
    if(files.length)return enterDocMode(files[files.length-1]);
    openTemplateDoc(TEMPLATES[0]);
  }},
  {id:'compress',title:'Compress',sub:'Shrink PDF & photo sizes',cat:'convert',tone:'fw4-pastel-mint',icon:IC.compress,run:()=>{
    const f=cur||files[files.length-1];
    if(!f)return toast('Open a PDF or image first to compress');
    if(window.__fwScan?.shrink)window.__fwScan.shrink(f);
  }},
  {id:'export',title:'Export (PDF/DOCX/TXT/ZIP)',sub:'Convert & save anywhere',cat:'convert',tone:'fw4-pastel-slate',icon:IC.share,run:()=>openExportModal()},
  {id:'protect-redact',title:'Protect / Redact',sub:'Redact sensitive data or lock',cat:'edit',tone:'fw4-pastel-rose',icon:IC.shield,run:()=>{
    const p=cur?.kind==='pdf'?cur:files.find(x=>x.kind==='pdf');
    if(!p)return openCert();
    enterDocMode(p);if(PDFT.setTool)PDFT.setTool('redact');toast('Draw over areas to redact, then apply');
  }},
  {id:'batch-organiser',title:'Batch Organiser',sub:'SHA-256 dedupe & ZIP export',cat:'convert',tone:'fw4-pastel-peach',icon:IC.combine,run:()=>openBatchOrganiser()}
];

function renderToolsGrid(){
  const grid=document.getElementById('fw4ToolsGrid');
  if(!grid)return;
  grid.replaceChildren();
  const q=state.toolsQuery.trim().toLowerCase();
  const list=TOOLS.filter(t=>(state.toolsCat==='all'||t.cat===state.toolsCat)&&(!q||t.title.toLowerCase().includes(q)||t.sub.toLowerCase().includes(q)));
  if(!list.length){grid.append(E('p','fw4-muted','No tools match "'+state.toolsQuery+'".'));return;}
  list.forEach(t=>{
    const card=E('button','fw4-tool-card');card.type='button';card.setAttribute('data-tool-id',t.id);
    const ico=E('div','fw4-tool-card-ico '+t.tone);ico.append(svgEl(t.icon));
    card.append(ico,E('strong',null,t.title),E('span',null,t.sub));
    card.onclick=()=>t.run();
    grid.append(card);
  });
}

/* ---------- Word-Inspired Editor Pill Toolbar, Dictation, Comments & Handoff ---------- */
function activeEditor(){
  const page=document.querySelector('#view .richdoc');
  return page&&page._fw?page._fw:null;
}

function closePillPopovers(){
  document.querySelectorAll('.fw4-pill-popover').forEach(p=>{p.hidden=true;});
  state.pillPopOpen=null;
}

function showPillPopover(id,anchorBtn,buildFn){
  if(state.pillPopOpen===id){closePillPopovers();return;}
  closePillPopovers();
  let pop=document.getElementById(id);
  if(!pop){pop=E('div','fw4-pill-popover');pop.id=id;document.body.appendChild(pop);}
  pop.replaceChildren();
  buildFn(pop);
  pop.hidden=false;
  const r=anchorBtn.getBoundingClientRect();
  pop.style.bottom=(window.innerHeight-r.top+10)+'px';
  pop.style.left=Math.max(12,Math.min(window.innerWidth-260,r.left-20))+'px';
  state.pillPopOpen=id;
}

function insertDictatedText(text){
  const clean=String(text||'').trim();
  if(!clean)return;
  const ed=activeEditor();
  if(ed){
    ed.insertText((ed.last&&ed.last.f&&ed.last.f.o>0?' ':'')+clean);
    toast('Dictated text inserted');
    return;
  }
  const active=document.activeElement;
  if(active&&(active.tagName==='INPUT'||active.tagName==='TEXTAREA')){
    active.value=(active.value?active.value+' ':'')+clean;
    active.dispatchEvent(new Event('input',{bubbles:true}));
  }
}

/* Hook Android native dictation callback for all apps */
const prevMobileDictated=window.mobileDictated;
window.mobileDictated=function(text){
  if(document.body.classList.contains('fw4-doc-mode')&&activeEditor()){insertDictatedText(text);return;}
  if(typeof prevMobileDictated==='function')return prevMobileDictated(text);
  insertDictatedText(text);
};

function stopDictation(){
  if(state.speechRec){try{state.speechRec.stop();}catch(e){}state.speechRec=null;}
  document.getElementById('fw4PillMic')?.classList.remove('recording');
  document.getElementById('fw4ToolsMic')?.classList.remove('recording');
}

function toggleDictation(targetMode){
  if(state.speechRec){stopDictation();toast('Dictation stopped');return;}
  if(typeof window.mobileNative==='function'&&targetMode==='doc'){
    window.mobileNative('dictate');toast('Listening via Android Dictate…');return;
  }
  const SR=window.SpeechRecognition||window.webkitSpeechRecognition;
  if(!SR){
    openModal('Voice Dictation',(body,dlg)=>{
      body.append(E('p','fw4-muted','Web Speech dictation is unavailable in this browser context. Type or paste dictated text below to insert at the cursor.'));
      const fld=E('div','fw4-field'),ta=E('textarea');ta.rows=3;ta.placeholder='Enter dictated note…';fld.append(ta);
      const ins=E('button','fw4-btn fw4-btn-primary','Insert text');ins.type='button';
      ins.onclick=()=>{
        const v=ta.value.trim();dlg.close();
        if(targetMode==='tools'){
          const inp=document.getElementById('fw4ToolsSearch');
          if(inp){inp.value=v;state.toolsQuery=v;renderToolsGrid();}
        }else insertDictatedText(v);
      };
      body.append(fld,ins);
    },'fw4DictateDlg');
    return;
  }
  const rec=new SR();rec.lang='en-AU';rec.interimResults=false;rec.continuous=false;
  state.speechRec=rec;
  const btn=document.getElementById(targetMode==='tools'?'fw4ToolsMic':'fw4PillMic');
  btn?.classList.add('recording');
  rec.onresult=e=>{
    const txt=[...e.results].map(r=>r[0]?.transcript||'').join(' ').trim();
    if(!txt)return;
    if(targetMode==='tools'){
      const inp=document.getElementById('fw4ToolsSearch');
      if(inp){inp.value=txt;state.toolsQuery=txt;renderToolsGrid();}
    }else insertDictatedText(txt);
  };
  rec.onerror=()=>{stopDictation();toast('Voice input ended');};
  rec.onend=()=>stopDictation();
  try{rec.start();toast('Listening (en-AU)…');}catch(e){stopDictation();}
}

function updateCommentBadge(){
  const b=document.getElementById('fw4CommentCount');
  if(!b)return;
  const n=(cur&&Array.isArray(cur.comments))?cur.comments.length:0;
  b.textContent=n?String(n):'';
}

function openCommentsModal(){
  if(!cur)return toast('Open a document first');
  if(!Array.isArray(cur.comments))cur.comments=[];
  openModal('Comments — '+cur.name,(body)=>{
    const list=E('div','fw4-sheet-list');
    const drawList=()=>{
      list.replaceChildren();
      if(!cur.comments.length){list.append(E('p','fw4-muted','No comments on this document yet.'));return;}
      cur.comments.forEach((c,idx)=>{
        const row=E('div','fw4-file-row');row.style.cursor='default';
        const info=E('div','fw4-file-info');
        info.append(E('div','fw4-file-name',c.text),E('div','fw4-file-meta',fmtDateAU(c.at)));
        const del=E('button','fw4-icon-btn','✕');del.type='button';del.setAttribute('aria-label','Delete comment');
        del.onclick=()=>{cur.comments.splice(idx,1);updateCommentBadge();drawList();};
        row.append(info,del);list.append(row);
      });
    };
    const fld=E('div','fw4-field'),ta=E('textarea');ta.rows=2;ta.id='fw4CommentInput';ta.placeholder='Add a review comment…';
    fld.append(ta);
    const add=E('button','fw4-btn fw4-btn-primary','Add comment');add.type='button';add.id='fw4CommentSaveBtn';
    add.onclick=()=>{
      const t=ta.value.trim();if(!t)return;
      cur.comments.push({text:t,at:Date.now()});ta.value='';markDirty(cur);updateCommentBadge();drawList();
      toast('Comment added');
    };
    drawList();
    body.append(fld,add,list);
  },'fw4CommentsDlg');
}

async function sendCurrentToWattleWrite(){
  const f=cur;if(!f)return;
  const txt=await extractFileText(f);
  if(window.IrisWrite&&typeof window.IrisWrite.open==='function'){
    window.IrisWrite.open(txt,{title:f.name});
    toast('Opened in WattleWrite');
  }else{
    launchWattleApp(WATTLE_APPS[1]);
  }
}

function sendTextToIris(title,text){
  const payload='[FileWorks: '+title+']\n'+String(text||'').slice(0,4000);
  if(navigator.clipboard&&navigator.clipboard.writeText){
    navigator.clipboard.writeText(payload).catch(()=>{});
  }
  try{
    if(window.parent&&window.parent!==window){
      window.parent.postMessage({type:'fileworks-to-iris',title,text:payload},location.origin);
    }
  }catch(e){}
  toast('Prepared for Iris (copied to clipboard)');
  launchWattleApp(WATTLE_APPS[0]);
}

function positionPillAboveKeyboard(){
  const wrap=document.getElementById('fw4PillWrap');
  if(!wrap)return;
  const vv=window.visualViewport;
  if(vv){
    const kb=Math.max(0,window.innerHeight-vv.height-vv.offsetTop);
    wrap.style.bottom=(kb>40?kb+8:12)+'px';
  }else{
    wrap.style.bottom='12px';
  }
}

/* ---------- Top Bar Search, Alerts & Settings Modals ---------- */
function openGlobalSearch(){
  openModal('Search FileWorks',(body,dlg)=>{
    const fld=E('div','fw4-field'),inp=E('input');
    inp.id='fw4GlobalSearchInput';inp.placeholder='Search files, templates, or tools…';
    fld.append(inp);
    const res=E('div','fw4-sheet-list');
    const draw=()=>{
      res.replaceChildren();
      const q=inp.value.trim().toLowerCase();
      files.filter(f=>!q||f.name.toLowerCase().includes(q)).slice(0,5).forEach(f=>{
        const b=E('button','fw4-sheet-item','File: '+f.name);b.type='button';
        b.onclick=()=>{dlg.close();enterDocMode(f);};res.append(b);
      });
      TEMPLATES.filter(t=>!q||t.title.toLowerCase().includes(q)||t.cat.toLowerCase().includes(q)).slice(0,4).forEach(t=>{
        const b=E('button','fw4-sheet-item','Template: '+t.title+' ('+t.cat+')');b.type='button';
        b.onclick=()=>{dlg.close();openTemplateDoc(t);};res.append(b);
      });
      TOOLS.filter(t=>!q||t.title.toLowerCase().includes(q)).slice(0,5).forEach(t=>{
        const b=E('button','fw4-sheet-item','Tool: '+t.title);b.type='button';
        b.onclick=()=>{dlg.close();t.run();};res.append(b);
      });
    };
    inp.oninput=draw;draw();
    body.append(fld,res);
  },'fw4SearchDlg');
}

function openAlertsDialog(){
  const list=storeJson(LS_KEYS.alerts,[]);
  list.forEach(a=>{a.read=true;});
  saveJson(LS_KEYS.alerts,list);
  updateAlertsBadge();
  openModal('Alerts & Activity',(body)=>{
    if(!list.length){body.append(E('p','fw4-muted','All caught up. File exports, Drive saves, and Space notices appear here.'));return;}
    const wrap=E('div','fw4-sheet-list');
    list.forEach(a=>{
      const r=E('div','fw4-file-row');r.style.cursor='default';
      const info=E('div','fw4-file-info');
      info.append(E('div','fw4-file-name',a.title),E('div','fw4-file-meta',(a.detail?a.detail+' · ':'')+fmtDateAU(a.at)));
      r.append(info);wrap.append(r);
    });
    const clr=E('button','fw4-btn','Clear alerts');clr.type='button';
    clr.onclick=()=>{saveJson(LS_KEYS.alerts,[]);body.replaceChildren(E('p','fw4-muted','Alerts cleared.'));};
    body.append(wrap,clr);
  },'fw4AlertsDlg');
}

function openV4Settings(){
  openModal('Profile & Settings',(body,dlg)=>{
    const cfg=FW4Bridge.getConfig();
    const mkF=(id,lbl,val,type='text',ph='')=>{
      const w=E('div','fw4-field'),l=E('label',null,lbl),i=E('input');
      l.htmlFor=id;i.id=id;i.type=type;i.value=val;i.placeholder=ph;i.autocomplete='off';
      w.append(l,i);return [w,i];
    };
    body.append(E('p','fw4-muted','FileWorks 4.0.0 · Local-first AU workspace. Bridge credentials and optional free-tier API keys are stored strictly in this browser’s localStorage and never hardcoded.'));
    const [wUrl,iUrl]=mkF('fw4BridgeUrl','Wattle Google Bridge URL',cfg.url,'url','https://script.google.com/macros/s/…/exec');
    const [wTok,iTok]=mkF('fw4BridgeToken','Bridge Token',cfg.token,'password','Enter private bridge token');
    const [wGem,iGem]=mkF('fw4GeminiKey','Optional Free-Tier Gemini API Key',storeGet(LS_KEYS.geminiKey,''),'password','Stored locally only (optional)');
    const status=E('div','fw4-muted','');status.id='fw4BridgeStatus';

    const row=E('div','fw4-btn-row');row.style.justifyContent='flex-start';
    const saveBtn=E('button','fw4-btn fw4-btn-primary','Save settings');saveBtn.type='button';saveBtn.id='fw4SaveSettingsBtn';
    saveBtn.onclick=()=>{
      FW4Bridge.setConfig(iUrl.value,iTok.value);
      storeSet(LS_KEYS.geminiKey,iGem.value.trim());
      status.textContent='Saved to localStorage.';
      toast('Settings saved locally');
    };
    const pingBtn=E('button','fw4-btn','Test Bridge (ping)');pingBtn.type='button';pingBtn.id='fw4PingBridgeBtn';
    pingBtn.onclick=async()=>{
      FW4Bridge.setConfig(iUrl.value,iTok.value);
      status.textContent='Pinging bridge…';
      try{
        const r=await FW4Bridge.ping();
        status.textContent='Bridge connected: '+(r.message||r.status||'OK');
        toast('Wattle Bridge connected');
      }catch(e){status.textContent='Ping failed: '+e.message;}
    };
    const clearBtn=E('button','fw4-btn fw4-btn-danger','Clear keys');clearBtn.type='button';
    clearBtn.onclick=()=>{
      FW4Bridge.setConfig('','');storeSet(LS_KEYS.geminiKey,'');
      iUrl.value='';iTok.value='';iGem.value='';status.textContent='Cleared from localStorage.';
    };
    row.append(saveBtn,pingBtn,clearBtn);

    const extra=E('div','fw4-sheet-list');
    const adv=E('button','fw4-sheet-item','Document & Display Settings');adv.type='button';
    adv.onclick=()=>{dlg.close();if(typeof openSettings==='function')openSettings();};
    const statBtn=E('button','fw4-sheet-item','App Status & Self-Check');statBtn.type='button';
    statBtn.onclick=()=>{dlg.close();document.querySelector('.fwStatusButton')?.click();};
    const recBtn=E('button','fw4-sheet-item','Recovery Centre & Backups');recBtn.type='button';
    recBtn.onclick=()=>{dlg.close();window.fw23?.recovery?.();};
    extra.append(adv,statBtn,recBtn);

    body.append(wUrl,wTok,wGem,row,status,extra);
  },'fw4SettingsDlg');
}

function openFabSheet(){
  openModal('Create or Open',(body,dlg)=>{
    const list=E('div','fw4-sheet-list');
    const add=(label,fn)=>{const b=E('button','fw4-sheet-item',label);b.type='button';b.onclick=()=>{dlg.close();fn();};list.append(b);};
    add('New blank document',()=>openTemplateDoc(TEMPLATES[0]));
    add('Create PDF',()=>createBlankPdf());
    add('New Scan (OCR)',()=>openPhotoScanOcr());
    add('Dictate Note',()=>{openTemplateDoc(TEMPLATES[0]);setTimeout(()=>toggleDictation('doc'),150);});
    add('Open file from device',()=>openFilePicker(''));
    add('Batch Organiser (SHA-256 & ZIP)',()=>openBatchOrganiser());
    body.append(list);
  },'fw4FabSheet');
}

/* ---------- Build the v4.0.0 DOM Shell ---------- */
function buildShell(){
  if(document.getElementById('fw4TopBar'))return;

  /* 1. Clean White Top Bar */
  const topBar=E('header');topBar.id='fw4TopBar';topBar.setAttribute('aria-label','FileWorks navigation');
  const tl=E('div','fw4-top-left'),tr=E('div','fw4-top-right');
  const swBtn=E('button','fw4-icon-btn');swBtn.id='fw4SwitcherBtn';swBtn.type='button';
  swBtn.setAttribute('aria-label','Wattle App Switcher');swBtn.setAttribute('aria-expanded','false');
  swBtn.append(svgEl(IC.switcher));
  const brand=E('div','fw4-brand','FileWorks');
  tl.append(swBtn,brand);

  const srchBtn=E('button','fw4-icon-btn');srchBtn.id='fw4SearchBtn';srchBtn.type='button';
  srchBtn.setAttribute('aria-label','Search');srchBtn.append(svgEl(IC.search));srchBtn.onclick=openGlobalSearch;
  const alertBtn=E('button','fw4-icon-btn');alertBtn.id='fw4AlertsBtn';alertBtn.type='button';
  alertBtn.setAttribute('aria-label','Alerts');alertBtn.append(svgEl(IC.bell));
  const badge=E('span','fw4-badge');badge.id='fw4AlertsBadge';alertBtn.append(badge);
  alertBtn.onclick=openAlertsDialog;
  const setBtn=E('button','fw4-icon-btn');setBtn.id='fw4SettingsBtn';setBtn.type='button';
  setBtn.setAttribute('aria-label','Profile and Settings');setBtn.append(svgEl(IC.profile));setBtn.onclick=openV4Settings;
  tr.append(srchBtn,alertBtn,setBtn);
  topBar.append(tl,tr);

  /* Wattle App Switcher Popover */
  const swPop=E('div');swPop.id='fw4SwitcherPop';swPop.hidden=true;swPop.setAttribute('role','menu');
  swPop.append(E('div','fw4-switcher-title','Wattle Suite'));
  const swGrid=E('div','fw4-switcher-grid');
  WATTLE_APPS.forEach(a=>{
    const item=E('button','fw4-switcher-app');item.type='button';item.setAttribute('data-app-link',a.name.toLowerCase());
    item.append(E('strong',null,a.name),E('span',null,a.sub));
    item.onclick=()=>launchWattleApp(a);
    swGrid.append(item);
  });
  swPop.append(swGrid);
  swBtn.onclick=e=>{
    e.stopPropagation();
    const next=!swPop.hidden;swPop.hidden=next;swBtn.setAttribute('aria-expanded',String(!next));
  };
  document.addEventListener('click',e=>{
    if(!swPop.hidden&&!swPop.contains(e.target)&&e.target!==swBtn){swPop.hidden=true;swBtn.setAttribute('aria-expanded','false');}
    if(state.pillPopOpen&&!e.target.closest('.fw4-pill-popover')&&!e.target.closest('#fw4PillBar'))closePillPopovers();
  });

  /* 2. Document Mode White Top Bar */
  const docBar=E('div');docBar.id='fw4DocBar';docBar.hidden=true;
  const backBtn=E('button','fw4-icon-btn');backBtn.id='fw4DocBack';backBtn.type='button';
  backBtn.setAttribute('aria-label','Back to FileWorks');backBtn.append(svgEl(IC.back));backBtn.onclick=exitDocMode;
  const docTitle=E('input');docTitle.id='fw4DocTitle';docTitle.type='text';docTitle.setAttribute('aria-label','Document title');
  docTitle.onchange=()=>{if(cur&&docTitle.value.trim()){cur.name=docTitle.value.trim();markDirty(cur);}};
  const undoBtn=E('button','fw4-icon-btn');undoBtn.type='button';undoBtn.setAttribute('aria-label','Undo');undoBtn.append(svgEl(IC.undo));
  undoBtn.onclick=()=>{const ed=activeEditor();if(ed)ed.undo();else window.__fwUndo?.();};
  const redoBtn=E('button','fw4-icon-btn');redoBtn.type='button';redoBtn.setAttribute('aria-label','Redo');redoBtn.append(svgEl(IC.redo));
  redoBtn.onclick=()=>{const ed=activeEditor();if(ed)ed.redo();else window.__fwRedo?.();};
  const saveBtn=E('button','fw4-icon-btn');saveBtn.id='fw4DocSave';saveBtn.type='button';saveBtn.setAttribute('aria-label','Export or Save');
  saveBtn.append(svgEl(IC.save));saveBtn.onclick=()=>openExportModal(cur);
  const moreBtn=E('button','fw4-icon-btn');moreBtn.id='fw4DocMore';moreBtn.type='button';moreBtn.setAttribute('aria-label','Document actions');
  moreBtn.append(svgEl(IC.dots));moreBtn.onclick=()=>{if(cur)openFileActionMenu(cur);};
  docBar.append(backBtn,docTitle,undoBtn,redoBtn,saveBtn,moreBtn);

  /* 3. Main 5-Tab Shell */
  const shell=E('main');shell.id='fw4Shell';

  /* --- HOME PANEL --- */
  const pHome=E('section','fw4-panel active');pHome.id='fw4Panel-home';
  pHome.append(E('h1','fw4-h1','Welcome'));

  /* Dismissible Spaces Tip Card */
  const tip=E('div','fw4-tip-card');tip.id='fw4SpacesTip';
  if(storeGet(LS_KEYS.tipDismissed,'')==='1')tip.hidden=true;
  const tipIco=E('div','fw4-tip-ico');tipIco.append(svgEl(IC.spaces));
  const tipBody=E('div','fw4-tip-body');
  tipBody.append(E('strong',null,'Organise projects with Spaces'),E('p',null,'Group multiple PDFs, DOCX files, and notes to summarise, compare, or ask Iris and Gemini across every file at once.'));
  const tipCta=E('button','fw4-tip-cta','Try Spaces');tipCta.type='button';tipCta.id='fw4SpacesTipBtn';
  tipCta.onclick=()=>setActiveTab('spaces');
  tipBody.append(tipCta);
  const tipClose=E('button','fw4-tip-dismiss','✕');tipClose.type='button';tipClose.id='fw4SpacesTipClose';
  tipClose.setAttribute('aria-label','Dismiss Spaces tip');
  tipClose.onclick=()=>{tip.hidden=true;storeSet(LS_KEYS.tipDismissed,'1');};
  tip.append(tipIco,tipBody,tipClose);
  pHome.append(tip);

  /* Horizontal Scrollable Pastel Quick Action Tiles */
  pHome.append(E('h2','fw4-h2','What would you like to do?'));
  const strip=E('div','fw4-tile-strip');strip.id='fw4QuickTiles';
  [
    ['create-pdf','Create PDF','fw4-pastel-blue',IC.pdf,()=>createBlankPdf()],
    ['edit-pdf','Edit PDF','fw4-pastel-lavender',IC.edit,()=>{const p=files.find(x=>x.kind==='pdf');if(p)enterDocMode(p);else openFilePicker('.pdf');}],
    ['combine-files','Combine Files','fw4-pastel-mint',IC.combine,()=>openMerge()],
    ['new-scan-ocr','New Scan OCR','fw4-pastel-amber',IC.scan,()=>openPhotoScanOcr()],
    ['dictate-note','Dictate Note','fw4-pastel-rose',IC.mic,()=>{openTemplateDoc(TEMPLATES[0]);setTimeout(()=>toggleDictation('doc'),150);}]
  ].forEach(([id,label,tone,icon,fn])=>{
    const b=E('button','fw4-action-tile '+tone);b.type='button';b.setAttribute('data-quick-tile',id);
    const ic=E('div','fw4-tile-ico');ic.append(svgEl(icon));
    b.append(ic,E('span',null,label));b.onclick=fn;strip.append(b);
  });
  pHome.append(strip);

  /* Recent | Starred | On Device Sub-tabs */
  const subBar=E('div','fw4-subtabs');subBar.id='fw4HomeSubtabs';subBar.setAttribute('role','tablist');
  [['recent','Recent'],['starred','Starred'],['device','On Device']].forEach(([id,lbl])=>{
    const b=E('button','fw4-subtab',lbl);b.type='button';b.setAttribute('role','tab');
    b.setAttribute('data-subtab',id);b.setAttribute('aria-selected',String(state.homeSub===id));
    b.onclick=()=>{
      state.homeSub=id;
      subBar.querySelectorAll('.fw4-subtab').forEach(x=>x.setAttribute('aria-selected',String(x.getAttribute('data-subtab')===id)));
      renderHomeFiles();
    };
    subBar.append(b);
  });
  const homeList=E('div','fw4-file-list');homeList.id='fw4HomeList';
  pHome.append(subBar,homeList);

  /* --- CREATE PANEL --- */
  const pCreate=E('section','fw4-panel');pCreate.id='fw4Panel-create';
  pCreate.append(E('h1','fw4-h1','Create'));
  const cChips=E('div','fw4-chips');cChips.id='fw4CreateChips';
  TEMPLATE_CATS.forEach(cat=>{
    const b=E('button','fw4-chip',cat);b.type='button';b.setAttribute('data-create-cat',cat);
    b.setAttribute('aria-pressed',String(state.createCat===cat));
    b.onclick=()=>{
      state.createCat=cat;
      cChips.querySelectorAll('.fw4-chip').forEach(x=>x.setAttribute('aria-pressed',String(x.getAttribute('data-create-cat')===cat)));
      renderCreateGallery();
    };
    cChips.append(b);
  });
  const tplGrid=E('div','fw4-template-grid');tplGrid.id='fw4TemplateGrid';
  pCreate.append(cChips,tplGrid);

  /* --- SPACES PANEL --- */
  const pSpaces=E('section','fw4-panel');pSpaces.id='fw4Panel-spaces';
  pSpaces.append(E('h1','fw4-h1','Spaces'));
  const spSel=E('div');spSel.id='fw4SpaceSelector';
  spSel.append(E('p','fw4-muted','Tick multiple PDFs, Word documents, or text files to summarise, compare, or ask Iris and Gemini across them.'));
  const spGrid=E('div','fw4-space-grid');spGrid.id='fw4SpaceGrid';
  const spBar=E('div','fw4-space-bar');
  const spBtn=E('button','fw4-btn fw4-btn-primary','Create Space');spBtn.type='button';spBtn.id='fw4CreateSpaceBtn';
  spBtn.onclick=createSpaceFromSelection;
  spBar.append(E('span','fw4-muted','Works 100% offline · optional Gemini key'),spBtn);
  spSel.append(spGrid,spBar);
  const spWork=E('div','fw4-space-workspace');spWork.id='fw4SpaceWorkspace';spWork.hidden=true;
  pSpaces.append(spSel,spWork);

  /* --- FILES PANEL --- */
  const pFiles=E('section','fw4-panel');pFiles.id='fw4Panel-files';
  pFiles.append(E('h1','fw4-h1','Files'));
  const srcList=E('div','fw4-source-list');srcList.id='fw4FilesList';
  [
    ['on-device','On this device','Local documents, PDFs & spreadsheets','fw4-pastel-blue',IC.device,()=>openFilePicker('')],
    ['shared-exports','Shared / Exports','Batch Organiser (SHA-256 ZIP) & Recovery Centre','fw4-pastel-mint',IC.share,()=>openBatchOrganiser()],
    ['photos-scan','Photos & Camera Scan','Scan pages with offline OCR (tesseract.js)','fw4-pastel-amber',IC.camera,()=>openPhotoScanOcr()],
    ['gmail-pdfs','PDFs from Gmail','List & import PDFs via Wattle Google Bridge','fw4-pastel-rose',IC.mail,()=>openGmailPdfsDialog()],
    ['google-drive','Google Drive','Browse, open & save via Wattle Google Bridge','fw4-pastel-teal',IC.cloud,()=>openGoogleDriveDialog()],
    ['onedrive','OneDrive','Local file picker, OneDrive web & rescue','fw4-pastel-lavender',IC.cloud,()=>openOneDriveDialog()],
    ['browse-more','Browse more files','System file picker for all formats','fw4-pastel-slate',IC.files,()=>openFilePicker('')]
  ].forEach(([id,title,sub,tone,icon,fn])=>{
    const row=E('button','fw4-source-row');row.type='button';row.setAttribute('data-file-source',id);
    const ico=E('div','fw4-source-ico '+tone);ico.append(svgEl(icon));
    const txt=E('div','fw4-source-text');txt.append(E('strong',null,title),E('span',null,sub));
    row.append(ico,txt,E('span','fw4-chevron','›'));
    row.onclick=fn;srcList.append(row);
  });
  pFiles.append(srcList);

  /* --- TOOLS PANEL --- */
  const pTools=E('section','fw4-panel');pTools.id='fw4Panel-tools';
  pTools.append(E('h1','fw4-h1','Tools'));
  const sBox=E('div','fw4-search-box');
  const sInp=E('input');sInp.id='fw4ToolsSearch';sInp.type='search';sInp.placeholder='Search tools…';sInp.setAttribute('aria-label','Search tools');
  sInp.oninput=()=>{state.toolsQuery=sInp.value;renderToolsGrid();};
  const sMic=E('button','fw4-icon-btn');sMic.id='fw4ToolsMic';sMic.type='button';sMic.setAttribute('aria-label','Voice search tools');
  sMic.append(svgEl(IC.mic));sMic.onclick=()=>toggleDictation('tools');
  sBox.append(svgEl(IC.search),sInp,sMic);
  const tTabs=E('div','fw4-chips');tTabs.id='fw4ToolsTabs';tTabs.setAttribute('role','tablist');
  TOOL_CATS.forEach(c=>{
    const b=E('button','fw4-chip',c.label);b.type='button';b.setAttribute('role','tab');
    b.setAttribute('data-tools-cat',c.id);b.setAttribute('aria-selected',String(state.toolsCat===c.id));
    b.onclick=()=>{
      state.toolsCat=c.id;
      tTabs.querySelectorAll('.fw4-chip').forEach(x=>x.setAttribute('aria-selected',String(x.getAttribute('data-tools-cat')===c.id)));
      renderToolsGrid();
    };
    tTabs.append(b);
  });
  const tGrid=E('div','fw4-tools-grid');tGrid.id='fw4ToolsGrid';
  pTools.append(sBox,tTabs,tGrid);

  shell.append(pHome,pCreate,pSpaces,pFiles,pTools);

  /* 4. Floating Blue + FAB (Home & Files ONLY) */
  const fab=E('button');fab.id='fw4Fab';fab.type='button';fab.textContent='+';
  fab.setAttribute('aria-label','Create or open file');fab.onclick=openFabSheet;

  /* 5. Fixed 5-Tab Bottom Navigation */
  const nav=E('nav');nav.id='fw4BottomNav';nav.setAttribute('aria-label','Primary tabs');
  [
    ['home','Home',IC.home],
    ['create','Create',IC.create],
    ['spaces','Spaces',IC.spaces],
    ['files','Files',IC.files],
    ['tools','Tools',IC.tools]
  ].forEach(([id,lbl,icon])=>{
    const b=E('button','fw4-nav-btn');b.type='button';b.setAttribute('data-tab',id);
    b.setAttribute('aria-current',id==='home'?'page':'false');
    const pill=E('span','fw4-nav-pill');pill.append(svgEl(icon));
    b.append(pill,E('span',null,lbl));
    b.onclick=()=>setActiveTab(id);
    nav.append(b);
  });

  /* 6. Floating Rounded Pill Formatting Toolbar (Word-Inspired Editor) */
  const pillWrap=E('div');pillWrap.id='fw4PillWrap';pillWrap.hidden=true;
  const pillBar=E('div');pillBar.id='fw4PillBar';pillBar.setAttribute('role','toolbar');pillBar.setAttribute('aria-label','Document formatting');
  const mkPill=(id,lbl,title,fn,extraCls='')=>{
    const b=E('button','fw4-pill-btn '+extraCls);b.type='button';if(id)b.id=id;
    b.title=title;b.setAttribute('aria-label',title);
    if(typeof lbl==='string')b.textContent=lbl;else b.append(lbl);
    b.onmousedown=e=>e.preventDefault();
    b.onclick=fn;
    pillBar.append(b);
    return b;
  };
  const sep=()=>{pillBar.append(E('span','fw4-pill-sep'));};

  /* + Insert menu */
  const plusBtn=mkPill('fw4PillPlus','+','Insert block',()=>{
    showPillPopover('fw4PopInsert',plusBtn,pop=>{
      [
        ['Heading 1',()=>activeEditor()?.setBlockType('h1')],
        ['Heading 2',()=>activeEditor()?.setBlockType('h2')],
        ['Normal text',()=>activeEditor()?.setBlockType('p')],
        ['Table (3×3)',()=>activeEditor()?.insertTable(3,3)],
        ['Divider line',()=>activeEditor()?.insertHr()],
        ['Today’s date',()=>activeEditor()?.insertText(fmtDateAU(Date.now()))]
      ].forEach(([n,act])=>{
        const x=E('button','fw4-btn',n);x.type='button';x.onclick=()=>{closePillPopovers();act();};pop.append(x);
      });
    });
  });

  /* Mic Dictation */
  mkPill('fw4PillMic',svgEl(IC.mic),'Mic Dictation',()=>toggleDictation('doc'));
  sep();

  /* Bold, Italic, Underline */
  const applyFmt=(markKey,val)=>{
    const ed=activeEditor();if(!ed)return;
    if(!ed.toggleMark(markKey,val)){ed.selectAll();ed.toggleMark(markKey,val);}
  };
  mkPill('fw4PillBold','B','Bold',()=>applyFmt('b')).style.fontWeight='800';
  mkPill('fw4PillItalic','I','Italic',()=>applyFmt('i')).style.fontStyle='italic';
  mkPill('fw4PillUnderline','U','Underline',()=>applyFmt('u')).style.textDecoration='underline';
  sep();

  /* Highlight colour */
  const hiBtn=mkPill('fw4PillHighlight','HL','Highlight colour',()=>{
    showPillPopover('fw4PopHighlight',hiBtn,pop=>{
      [['#fff59d','Yellow'],['#c8e6c9','Mint'],['#bbdefb','Sky'],['#f8bbd0','Pink'],['','Clear']].forEach(([hex,name])=>{
        const sw=E('button','fw4-swatch',hex?'':'✕');sw.type='button';sw.setAttribute('aria-label','Highlight '+name);
        sw.style.background=hex||'#ffffff';
        sw.onclick=()=>{
          closePillPopovers();const ed=activeEditor();if(!ed)return;
          if(!hex){if(!ed.removeMarks(['bg'])){ed.selectAll();ed.removeMarks(['bg']);}}
          else applyFmt('bg',hex);
        };
        pop.append(sw);
      });
    });
  });

  /* Font colour */
  const fgBtn=mkPill('fw4PillColor','A','Font colour',()=>{
    showPillPopover('fw4PopColor',fgBtn,pop=>{
      [['#111827','Black'],['#1a56db','Blue'],['#dc2626','Red'],['#15803d','Green'],['#7c3aed','Purple'],['','Reset']].forEach(([hex,name])=>{
        const sw=E('button','fw4-swatch',hex?'A':'✕');sw.type='button';sw.setAttribute('aria-label','Font colour '+name);
        sw.style.color=hex||'#111827';sw.style.background='#ffffff';
        sw.onclick=()=>{
          closePillPopovers();const ed=activeEditor();if(!ed)return;
          if(!hex){if(!ed.removeMarks(['fg'])){ed.selectAll();ed.removeMarks(['fg']);}}
          else applyFmt('fg',hex);
        };
        pop.append(sw);
      });
    });
  });
  fgBtn.style.borderBottom='3px solid #1a56db';
  sep();

  /* Bullets, Numbering, Indent */
  mkPill('fw4PillBullets','•','Bulleted list',()=>activeEditor()?.toggleList('ul'));
  mkPill('fw4PillNumbering','1.','Numbered list',()=>activeEditor()?.toggleList('ol'));
  const indBtn=mkPill('fw4PillIndent','⇥','Indent paragraph',()=>{
    const ed=activeEditor();if(!ed)return;
    ed.adjustIndent(1);
  });
  indBtn.ondblclick=()=>activeEditor()?.adjustIndent(-1);
  sep();

  /* Comments */
  const cmtBtn=mkPill('fw4PillComments',svgEl(IC.comment),'Comments',()=>openCommentsModal());
  const cmtCnt=E('span','fw4-badge');cmtCnt.id='fw4CommentCount';cmtBtn.style.position='relative';cmtBtn.append(cmtCnt);

  /* Link */
  mkPill('fw4PillLink',svgEl(IC.link),'Insert link',()=>{
    const ed=activeEditor();if(!ed)return;
    openModal('Insert Link',(b,d)=>{
      const fld=E('div','fw4-field'),inp=E('input');inp.id='fw4LinkUrlInput';inp.type='url';inp.value='https://';inp.placeholder='https://example.com.au';
      fld.append(E('label',null,'Link URL (https:// or mailto:)'),inp);
      const ok=E('button','fw4-btn fw4-btn-primary','Apply link');ok.type='button';ok.id='fw4ApplyLinkBtn';
      ok.onclick=async()=>{
        const u=inp.value.trim();d.close();
        if(!await ed.addLink(u)){ed.selectAll();await ed.addLink(u);}
      };
      b.append(fld,ok);
    },'fw4LinkDlg');
  });

  /* Send to WattleWrite / Iris */
  const sendBtn=mkPill('fw4PillSend',svgEl(IC.send),'Send to WattleWrite or Iris',()=>{
    showPillPopover('fw4PopSend',sendBtn,pop=>{
      const bW=E('button','fw4-btn fw4-btn-primary','Send to WattleWrite');bW.type='button';bW.id='fw4SendWattleWrite';
      bW.onclick=()=>{closePillPopovers();sendCurrentToWattleWrite();};
      const bI=E('button','fw4-btn','Send to Iris');bI.type='button';bI.id='fw4SendIris';
      bI.onclick=async()=>{closePillPopovers();if(cur)sendTextToIris(cur.name,await extractFileText(cur));};
      pop.append(bW,bI);
    });
  });

  pillWrap.append(pillBar);

  /* 7. Read Aloud Floating Bar */
  const raBar=E('div');raBar.id='fw4ReadAloudBar';raBar.hidden=true;
  const raLbl=E('span');raLbl.id='fw4ReadAloudLabel';raLbl.style.flex='1';raLbl.style.fontSize='13px';
  const raStop=E('button',null,'Stop');raStop.type='button';raStop.id='fw4ReadAloudStop';raStop.onclick=stopReadAloud;
  raBar.append(raLbl,raStop);

  document.body.prepend(topBar,swPop,docBar,shell);
  document.body.append(fab,nav,pillWrap,raBar);

  if(window.visualViewport){
    window.visualViewport.addEventListener('resize',positionPillAboveKeyboard);
    window.visualViewport.addEventListener('scroll',positionPillAboveKeyboard);
  }
  window.addEventListener('orientationchange',()=>setTimeout(positionPillAboveKeyboard,120));
  window.addEventListener('resize',positionPillAboveKeyboard);

  renderCreateGallery();
  renderToolsGrid();
  updateAlertsBadge();
  setActiveTab('home');
}

/* ---------- Hook FileWorks render() so opening files switches cleanly into v4 Document Mode ---------- */
const prevRender=render;
render=function(...args){
  const res=prevRender.apply(this,args);
  if(cur&&document.body.classList.contains('fw4-doc-mode')){
    document.body.classList.toggle('fw4-doc-rich',!!cur.rich);
    const pillWrap=document.getElementById('fw4PillWrap');
    if(pillWrap)pillWrap.hidden=!cur.rich;
    const titleEl=document.getElementById('fw4DocTitle');
    if(titleEl&&document.activeElement!==titleEl)titleEl.value=cur.name||'Untitled';
  }
  if(!cur&&document.body.classList.contains('fw4-doc-mode')){
    setActiveTab(state.tab||'home');
  }
  return res;
};

/* Hook addFile so external opens automatically refresh Home/Spaces */
const prevAddFile=addFile;
addFile=async function(...args){
  const r=await prevAddFile.apply(this,args);
  if(cur&&!cur.openedAt)cur.openedAt=Date.now();
  if(cur)recordRecent(cur);
  if(document.body.classList.contains('fw4-shell-mode')){renderHomeFiles();renderSpacesPanel();}
  return r;
};

window.fw4={
  version:'4.0.0',
  setActiveTab,
  enterDocMode,
  exitDocMode,
  openTemplateDoc,
  createBlankPdf,
  openLiquidMode,
  startReadAloud,
  stopReadAloud,
  openCropPagesDialog,
  openBatchOrganiser,
  openExportModal,
  openV4Settings,
  openCommentsModal,
  bridge:FW4Bridge,
  templates:TEMPLATES,
  tools:TOOLS,
  state
};

buildShell();
})();
