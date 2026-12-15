/* Wattle Suite Template Library v3.0.0 — 200 Australian English Templates across 10 Categories
 * 100% offline, $0 free-tier, A4 printCss + My Details ({{FULL_NAME}}, {{ADDRESS}}, {{PHONE}}, {{EMAIL}}, {{DATE_AU}})
 */
(function(){
'use strict';

const PROFILE_KEY='wattle_profile';

const PRINT_CSS=[
  '@page{size:A4 portrait;margin:18mm 18mm 20mm 18mm}',
  '.wattle-a4,.richdoc{box-sizing:border-box;background:#ffffff;color:#111827;font-family:Calibri,Carlito,"Segoe UI",Roboto,Helvetica,Arial,sans-serif;font-size:11pt;line-height:1.55}',
  '.wattle-a4 h1,.richdoc h1{font-size:18pt;line-height:1.25;margin:0 0 8pt;color:#0f172a;font-weight:700}',
  '.wattle-a4 h2,.richdoc h2{font-size:13pt;line-height:1.3;margin:14pt 0 6pt;color:#1e3a8a;font-weight:700;border-bottom:1px solid #e2e8f0;padding-bottom:3pt}',
  '.wattle-a4 h3,.richdoc h3{font-size:11.5pt;line-height:1.35;margin:10pt 0 4pt;color:#1f2937;font-weight:700}',
  '.wattle-a4 p,.richdoc p{margin:0 0 8pt}',
  '.wattle-a4 ul,.wattle-a4 ol,.richdoc ul,.richdoc ol{margin:0 0 10pt 18pt;padding:0}',
  '.wattle-a4 li,.richdoc li{margin:0 0 4pt}',
  '.wattle-a4 table,.richdoc table{width:100%;border-collapse:collapse;margin:8pt 0 12pt;font-size:10.5pt}',
  '.wattle-a4 th,.wattle-a4 td,.richdoc th,.richdoc td{border:1px solid #cbd5e1;padding:6pt 8pt;text-align:left;vertical-align:top}',
  '.wattle-a4 th,.richdoc th{background:#f1f5f9;font-weight:700;color:#0f172a}',
  '.wattle-a4 hr,.richdoc hr{border:none;border-top:1px solid #cbd5e1;margin:12pt 0}',
  '@media print{body{background:#fff!important}#fw4TopBar,#fw4BottomNav,#fw4Fab,#fw4DocBar,#fw4PillWrap{display:none!important}.richdoc{box-shadow:none!important;border:none!important;padding:0!important;max-width:none!important}}'
].join('\n');

const CATEGORIES=[
  {id:'letters',name:'Letters & Correspondence',accent:'#1d4ed8',bg:'#dbeafe'},
  {id:'medical-ndis',name:'Medical & NDIS',accent:'#0f766e',bg:'#ccfbf1'},
  {id:'resumes-careers',name:'Resumes & Careers',accent:'#6d28d9',bg:'#ede9fe'},
  {id:'forms-agreements',name:'Forms & Agreements',accent:'#b45309',bg:'#fef3c7'},
  {id:'flyers-notices',name:'Flyers & Notices',accent:'#be123c',bg:'#ffe4e6'},
  {id:'checklists-planners',name:'Checklists & Planners',accent:'#0369a1',bg:'#e0f2fe'},
  {id:'finance-invoices',name:'Finance & Invoices',accent:'#047857',bg:'#d1fae5'},
  {id:'business-reports',name:'Business & Reports',accent:'#334155',bg:'#e2e8f0'},
  {id:'education-guides',name:'Education & Guides',accent:'#4338ca',bg:'#e0e7ff'},
  {id:'ai-spaces',name:'AI Spaces & Iris Prompts',accent:'#7c3aed',bg:'#f3e8ff'}
];

const CAT_MAP=Object.fromEntries(CATEGORIES.map(c=>[c.id,c]));

function dateAU(d){
  try{return new Intl.DateTimeFormat('en-AU',{day:'numeric',month:'long',year:'numeric'}).format(d||new Date());}
  catch(e){return new Date().toISOString().slice(0,10);}
}

function getProfile(){
  try{
    const raw=localStorage.getItem(PROFILE_KEY);
    const p=raw?JSON.parse(raw):{};
    return {
      fullName:String(p.fullName||'').trim(),
      address:String(p.address||'').trim(),
      phone:String(p.phone||'').trim(),
      email:String(p.email||'').trim()
    };
  }catch(e){
    return {fullName:'',address:'',phone:'',email:''};
  }
}

function saveProfile(profile){
  const clean={
    fullName:String(profile&&profile.fullName||'').trim(),
    address:String(profile&&profile.address||'').trim(),
    phone:String(profile&&profile.phone||'').trim(),
    email:String(profile&&profile.email||'').trim()
  };
  try{localStorage.setItem(PROFILE_KEY,JSON.stringify(clean));}catch(e){}
  return clean;
}

function escHtml(s){
  return String(s||'').replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;').replace(/"/g,'&quot;');
}

function fillTokens(str,profile,escapeValues){
  if(!str)return '';
  const p=profile||getProfile();
  const val=(v,fallback)=>{
    const out=v&&String(v).trim()?String(v).trim():fallback;
    return escapeValues?escHtml(out):out;
  };
  return String(str)
    .replace(/\{\{\s*FULL_NAME\s*\}\}/g,val(p.fullName,'[Your Full Name]'))
    .replace(/\{\{\s*ADDRESS\s*\}\}/g,val(p.address,'[Your Street Address, Suburb STATE Postcode]'))
    .replace(/\{\{\s*PHONE\s*\}\}/g,val(p.phone,'[0400 000 000]'))
    .replace(/\{\{\s*EMAIL\s*\}\}/g,val(p.email,'[you@example.com.au]'))
    .replace(/\{\{\s*DATE_AU\s*\}\}/g,val(p.dateAU||dateAU(),dateAU()));
}

/* Builders for rich A4 Australian English document layouts */
const HDR_LETTER='<p><strong>{{FULL_NAME}}</strong><br>{{ADDRESS}}<br>Phone: {{PHONE}} · Email: {{EMAIL}}</p><p>{{DATE_AU}}</p>';

function buildLetter(title,recipient,subject,opening,bullets,closing){
  return HDR_LETTER+
    '<p><strong>'+recipient+'</strong><br>[Organisation / Department]<br>[Recipient Address]</p>'+
    '<h2>Re: '+subject+'</h2>'+
    '<p>Dear '+recipient+',</p>'+
    '<p>'+opening+'</p>'+
    '<ul>'+bullets.map(b=>'<li>'+b+'</li>').join('')+'</ul>'+
    '<p>'+closing+' Please contact me on {{PHONE}} or {{EMAIL}} if any further details are required.</p>'+
    '<p>Yours sincerely,<br><strong>{{FULL_NAME}}</strong></p>';
}

function buildMedical(title,metaRows,sections){
  return '<h1>'+title+'</h1>'+
    '<p><strong>Prepared by / Participant:</strong> {{FULL_NAME}} · <strong>Date:</strong> {{DATE_AU}}<br>'+
    '<strong>Address:</strong> {{ADDRESS}} · <strong>Contact:</strong> {{PHONE}} | {{EMAIL}}</p>'+
    '<table><tr><th>Field</th><th>Details</th></tr>'+
    metaRows.map(r=>'<tr><td><strong>'+r[0]+'</strong></td><td>'+r[1]+'</td></tr>').join('')+
    '</table>'+
    sections.map(s=>'<h2>'+s[0]+'</h2><p>'+s[1]+'</p>'+(s[2]?'<ul>'+s[2].map(x=>'<li>'+x+'</li>').join('')+'</ul>':'')).join('');
}

function buildResume(roleTitle,summary,skills,highlights){
  return '<h1>{{FULL_NAME}}</h1>'+
    '<p>{{ADDRESS}} · {{PHONE}} · {{EMAIL}}</p>'+
    '<h2>Target Focus: '+roleTitle+'</h2>'+
    '<p>'+summary+'</p>'+
    '<h2>Core Capabilities</h2>'+
    '<ul>'+skills.map(s=>'<li>'+s+'</li>').join('')+'</ul>'+
    '<h2>Experience &amp; Achievements</h2>'+
    '<h3>'+roleTitle+' — [Organisation Name] ([Year] – Present)</h3>'+
    '<ul>'+highlights.map(h=>'<li>'+h+'</li>').join('')+'</ul>'+
    '<h2>Education, Licences &amp; Checks</h2>'+
    '<p>[Qualification / Australian Licence / Working with Children or Police Check] — [Institution] ([Year])</p>'+
    '<h2>Referees</h2><p>Available upon request.</p>';
}

function buildForm(title,intro,fields,declaration){
  return '<h1>'+title+'</h1>'+
    '<p><strong>Date:</strong> {{DATE_AU}} · <strong>Submitted by:</strong> {{FULL_NAME}} ({{PHONE}} · {{EMAIL}})</p>'+
    '<p>'+intro+'</p>'+
    '<table><tr><th>Item</th><th>Response / Record</th></tr>'+
    fields.map(f=>'<tr><td><strong>'+f[0]+'</strong></td><td>'+f[1]+'</td></tr>').join('')+
    '</table>'+
    '<h2>Declaration &amp; Sign-off</h2>'+
    '<p>'+declaration+'</p>'+
    '<p><strong>Name:</strong> {{FULL_NAME}} &nbsp;&nbsp; <strong>Signature:</strong> ______________________ &nbsp;&nbsp; <strong>Date:</strong> {{DATE_AU}}</p>';
}

function buildFlyer(headline,tagline,details,cta){
  return '<h1>'+headline+'</h1>'+
    '<p><strong>'+tagline+'</strong></p><hr>'+
    '<h2>Key Information</h2>'+
    '<ul>'+details.map(d=>'<li><strong>'+d[0]+':</strong> '+d[1]+'</li>').join('')+'</ul>'+
    '<h2>Get Involved / Contact</h2>'+
    '<p>'+cta+'</p>'+
    '<p><strong>Organiser:</strong> {{FULL_NAME}} · {{ADDRESS}}<br><strong>Enquiries:</strong> {{PHONE}} · {{EMAIL}} · <strong>Published:</strong> {{DATE_AU}}</p>';
}

function buildChecklist(title,subtitle,groups){
  return '<h1>'+title+'</h1>'+
    '<p><strong>Owner:</strong> {{FULL_NAME}} · <strong>Date:</strong> {{DATE_AU}} · <strong>Contact:</strong> {{PHONE}}</p>'+
    '<p>'+subtitle+'</p>'+
    groups.map(g=>'<h2>'+g[0]+'</h2><ul>'+g[1].map(item=>'<li>☐ '+item+'</li>').join('')+'</ul>').join('')+
    '<h2>Notes &amp; Follow-up</h2><p>Record reminders, reference numbers, or next steps here.</p>';
}

function buildFinance(title,refLabel,rows,notes){
  return '<h1>'+title+'</h1>'+
    '<p><strong>From:</strong> {{FULL_NAME}}<br>{{ADDRESS}}<br>Phone: {{PHONE}} · Email: {{EMAIL}}</p>'+
    '<p><strong>Date:</strong> {{DATE_AU}} &nbsp;|&nbsp; <strong>'+refLabel+':</strong> [REF-001] &nbsp;|&nbsp; <strong>ABN:</strong> [00 000 000 000]</p>'+
    '<table><tr><th>Description</th><th>Qty / Period</th><th>Rate (AUD)</th><th>Amount (AUD)</th></tr>'+
    rows.map(r=>'<tr><td>'+r[0]+'</td><td>'+r[1]+'</td><td>'+r[2]+'</td><td>'+r[3]+'</td></tr>').join('')+
    '<tr><td colspan="3"><strong>Total (AUD, GST status noted below)</strong></td><td><strong>$0.00</strong></td></tr></table>'+
    '<h2>Payment &amp; Notes</h2><p>'+notes+'</p>';
}

function buildReport(title,purpose,kpis,sections){
  return '<h1>'+title+'</h1>'+
    '<p><strong>Author:</strong> {{FULL_NAME}} ({{EMAIL}}) · <strong>Date:</strong> {{DATE_AU}} · <strong>Location:</strong> {{ADDRESS}}</p>'+
    '<h2>1. Purpose &amp; Executive Summary</h2><p>'+purpose+'</p>'+
    '<table><tr><th>Measure / Area</th><th>Current Status</th><th>Owner / Target</th></tr>'+
    kpis.map(k=>'<tr><td><strong>'+k[0]+'</strong></td><td>'+k[1]+'</td><td>'+k[2]+'</td></tr>').join('')+
    '</table>'+
    sections.map((s,i)=>'<h2>'+(i+2)+'. '+s[0]+'</h2><p>'+s[1]+'</p>').join('');
}

function buildGuide(title,audience,steps,tips){
  return '<h1>'+title+'</h1>'+
    '<p><strong>Prepared by:</strong> {{FULL_NAME}} · <strong>Updated:</strong> {{DATE_AU}} · <strong>Support:</strong> {{EMAIL}}</p>'+
    '<p><strong>Audience &amp; Goal:</strong> '+audience+'</p>'+
    '<h2>Step-by-Step Guide</h2><ol>'+steps.map(s=>'<li>'+s+'</li>').join('')+'</ol>'+
    '<h2>Key Tips &amp; Checks</h2><ul>'+tips.map(t=>'<li>'+t+'</li>').join('')+'</ul>';
}

/* Raw catalogue definitions — 20 items × 10 categories = 200 items */
const RAW=[];
function add(id,catId,title,subtitle,tags,kind,apps,payload){
  const c=CAT_MAP[catId];
  RAW.push(Object.assign({
    id,
    category:c.name,
    categoryId:catId,
    title,
    subtitle,
    tags,
    kind,
    apps,
    accent:c.accent,
    bg:c.bg
  },payload));
}

/* ==================== 1. LETTERS & CORRESPONDENCE (20) ==================== */
[
  ['ltr-01','Blank A4 Document','Clean white A4 page ready for typing or dictation',['blank','page','note','write','a4'],
   '<h1>Untitled Document</h1><p><strong>Author:</strong> {{FULL_NAME}} · <strong>Date:</strong> {{DATE_AU}}</p><p>Start typing or tap the microphone to dictate in Australian English…</p>'],
  ['ltr-02','Formal Australian Letter','Standard Australian business & personal correspondence',['formal','letter','post','enquiry'],
   buildLetter('Formal Letter','[Recipient Name]','[Subject of Correspondence]','I am writing regarding the matter outlined below and appreciate your attention to the following details:',['Key background point and relevant dates','Reference or account number: [Reference]','Requested action or written confirmation'],'Thank you for your prompt assistance.')],
  ['ltr-03','Consumer Complaint Letter (ACL)','Faulty goods or service remedy under Australian Consumer Law',['consumer','complaint','refund','acl','accc','repair'],
   buildLetter('Consumer Guarantee Claim','Customer Relations Manager','Faulty Product / Service Remedy Under Australian Consumer Law','On [Purchase Date], I purchased [Product/Service] from your [Store/Website] for $[Amount] AUD (Receipt #[Number]). Unfortunately, the item has failed to meet consumer guarantees under the Australian Consumer Law:',['Description of fault: [Detail issue clearly]','Previous contact on [Date] has not resolved the problem','Remedy sought: Full refund / replacement within 10 business days'],'Please confirm next steps in writing.')],
  ['ltr-04','Tenancy Repair & Maintenance Request','Formal notice to landlord or property manager',['rental','tenancy','repair','maintenance','real estate','lease'],
   buildLetter('Tenancy Maintenance Request','Property Manager','Maintenance Request for {{ADDRESS}}','I am writing as the tenant at {{ADDRESS}} to request maintenance attention for the following issue(s) identified on [Date]:',['Issue description and location within the property','Impact on safety, water efficiency, or daily amenity','Preferred access times for a licensed tradesperson (contact {{PHONE}})'],'Thank you for arranging this repair promptly.')],
  ['ltr-05','Notice of Intention to Vacate','End-of-lease written notice for residential tenancy',['vacate','lease','bond','rental','moving','tenancy'],
   buildLetter('Notice to Vacate','Property Manager','Notice of Intention to Vacate — {{ADDRESS}}','Please accept this letter as formal notice that I intend to vacate the premises at {{ADDRESS}}, with final handover on [Vacate Date] in accordance with our residential tenancy agreement.',['Final rent calculation confirmed up to [Vacate Date]','Property will be cleaned to entry condition report standard','Bond refund reference details to be confirmed at outgoing inspection'],'Please advise a suitable time for the final inspection.')],
  ['ltr-06','Council Service & Local Issue Letter','Report footpaths, trees, bins, or local hazards to council',['council','local','footpath','rates','community','hazard'],
   buildLetter('Council Service Request','Customer Service Team — Local Council','Local Amenity / Infrastructure Request Near {{ADDRESS}}','I wish to bring a local maintenance issue to Council’s attention for inspection and action:',['Exact location: [Street / Landmark near {{ADDRESS}}]','Nature of issue: [Damaged footpath / tree branch / lighting / waste]','Observed date and safety considerations for pedestrians'],'Please provide a customer request reference number for tracking.')],
  ['ltr-07','Utility Hardship & Payment Plan Request','Request flexible billing or hardship support for power/water/telco',['utility','electricity','water','hardship','payment plan','bills'],
   buildLetter('Payment Arrangement Request','Hardship & Billing Team','Account #[Account Number] — Flexible Payment Arrangement','I am contacting you regarding Account #[Account Number] at {{ADDRESS}} to request an affordable payment arrangement under your customer hardship policy.',['Proposed fortnightly instalment: $[Amount] AUD starting [Date]','Request to pause late fees while the arrangement is active','Request to check eligibility for state utility concessions or rebates'],'Thank you for your understanding and written confirmation.')],
  ['ltr-08','Dispute an Incorrect Bill or Charge','Challenge an unexpected fee, duplicate charge, or meter error',['dispute','billing','overcharge','invoice','refund','bank'],
   buildLetter('Billing Dispute','Billing Enquiries Team','Dispute of Charge on Account #[Number]','I am writing to query and dispute an incorrect charge of $[Amount] AUD dated [Charge Date] on my statement.',['Expected amount based on agreed plan/quote: $[Expected] AUD','Supporting evidence attached (invoice / meter photo / receipt)','Requesting an itemised review and credit adjustment'],'Please place the disputed portion on hold while under review.')],
  ['ltr-09','Insurance Claim Cover Letter','Submit supporting documents for home, motor, or travel claim',['insurance','claim','policy','damage','storm','accident'],
   buildLetter('Insurance Claim Submission','Claims Assessor','Policy #[Policy Number] — Claim #[Claim Number]','Please find enclosed supporting documentation for my insurance claim relating to the event on [Incident Date] at {{ADDRESS}}.',['Summary of loss or damage sustained','Itemised receipts, quotes, and photographs attached','Preferred contact details for assessor inspection: {{PHONE}}'],'I look forward to your update on claim assessment timeframes.')],
  ['ltr-10','Neighbour Fencing & Tree Notice','Friendly, clear note regarding shared boundary fence or overhanging branches',['neighbour','fence','dividing fence','trees','boundary','quotes'],
   buildLetter('Boundary Fence / Tree Enquiry','Neighbour','Shared Boundary Maintenance Adjacent to {{ADDRESS}}','I hope you are keeping well. I am writing to chat about maintenance along our shared boundary fence / overhanging branches.',['Proposed work: [Repair / replacement / pruning]','Two written contractor quotes attached for comparison','Happy to discuss timing and 50/50 cost sharing at your convenience'],'Feel free to call or text me on {{PHONE}}.')],
  ['ltr-11','School Absence & Excursion Note','Parent/carer letter to teacher or school office',['school','absence','student','teacher','parent','carer'],
   buildLetter('School Absence Notification','Class Teacher / School Administration','Student Absence Notice — [Student Name], Class [Class]','Please be advised that [Student Name] was / will be absent from school on [Date(s)] due to [medical appointment / illness / family commitment].',['Medical certificate or appointment confirmation: [Attached / N/A]','Request for any key homework or reading tasks missed','Parent/Carer daytime contact: {{FULL_NAME}} ({{PHONE}})'],'Thank you for updating the attendance roll.')],
  ['ltr-12','Character Reference Letter','Personal or community character reference',['character','reference','rental','court','community','volunteer'],
   buildLetter('Character Reference','To Whom It May Concern','Character Reference for [Person’s Full Name]','I have known [Person’s Name] for [Number] years in my capacity as [relationship / role] and am pleased to provide this character reference.',['Consistently demonstrates honesty, reliability, and respect for others','Active contributor to [workplace / family / local community]','Contactable on {{PHONE}} or {{EMAIL}} to verify this reference'],'I have no hesitation in commending [Person’s Name] to you.')],
  ['ltr-13','Resignation Letter','Polite, professional notice of resignation',['resignation','leave job','notice period','employment','hr'],
   buildLetter('Notice of Resignation','[Manager Name]','Resignation from [Role Title]','Please accept this letter as formal notice of my resignation from my position as [Role Title] with [Organisation]. In line with my notice period, my final working day will be [Last Day Date].',['Committed to completing current priorities and documenting handover notes','Happy to assist in briefing colleagues before departure','Requesting final payslip and entitlements summary to {{EMAIL}}'],'Thank you for the support and opportunities during my time with the team.')],
  ['ltr-14','Thank You & Appreciation Letter','Warm note of thanks after help, care, or hospitality',['thank you','gratitude','appreciation','card','kindness'],
   buildLetter('Note of Appreciation','[Recipient Name]','Thank You','I wanted to send a heartfelt thank you for your generosity, time, and support recently.',['Your assistance with [occasion / task] made a genuine difference','Deeply appreciated your patience and practical care','Hope to catch up properly very soon'],'With warm regards and gratitude.')],
  ['ltr-15','Subscription & Membership Cancellation','Cancel gym, streaming, club, or recurring service in writing',['cancel','subscription','membership','direct debit','stop'],
   buildLetter('Membership Cancellation','Memberships Team','Cancellation of Membership / Subscription #[Member ID]','Please cancel my membership (#[Member ID]) registered under {{FULL_NAME}} ({{EMAIL}}) effective [Effective Date].',['Cease all future direct debit or card renewals after final cycle','Confirm any final pro-rata balance in writing','Send written confirmation of cancellation to {{EMAIL}}'],'Thank you for processing this request.')],
  ['ltr-16','Freedom of Information (FOI) Request','Request personal records under Australian FOI / privacy laws',['foi','privacy','records','government','information','access'],
   buildLetter('FOI / Personal Information Access Request','FOI & Privacy Officer','Access to Personal Records — {{FULL_NAME}}','Pursuant to applicable Freedom of Information / Australian Privacy Principles legislation, I request access to documents held by your agency relating to me:',['Date range of records requested: [Start Date] to [End Date]','Specific file, claim, or reference numbers: [Reference]','Preferred delivery format: Electronic PDF via {{EMAIL}} (proof of ID attached)'],'Please acknowledge receipt and advise statutory processing timeframes.')],
  ['ltr-17','Fundraising & Sponsorship Request','Community club, school, or charity sponsorship letter',['fundraising','sponsorship','charity','community','donation','club'],
   buildLetter('Community Sponsorship Invitation','Community Partnerships Manager','Sponsorship Opportunity — [Event / Community Initiative]','On behalf of [Group / Club Name], I warmly invite [Business Name] to partner with us for [Event Name] on [Event Date].',['Expected local attendance and positive community impact','Sponsorship recognition tiers: signage, newsletter, and event thank-you','Tax-deductible receipt / invoice details provided upon confirmation'],'We would love to welcome your support.')],
  ['ltr-18','Condolence & Sympathy Letter','Gentle, compassionate letter of condolence',['condolence','sympathy','bereavement','family','support'],
   buildLetter('Message of Sympathy','[Recipient Name & Family]','Thinking of You','I was deeply saddened to hear of the passing of [Loved One’s Name] and wanted to offer my sincere condolences to you and your family.',['Remembering [Loved One’s Name]’s warmth, kindness, and generosity','Please do not feel any need to reply right now','Here to help with meals, errands, or practical support whenever needed'],'Holding you in my thoughts.')],
  ['ltr-19','Statutory Declaration Draft Notes','Structured facts draft before completing an official Stat Dec',['statutory declaration','stat dec','witness','jp','facts','affidavit'],
   buildLetter('Draft Statement of Facts (For Statutory Declaration)','Witness / Justice of the Peace Review','Draft Chronology of Facts — {{FULL_NAME}}','I, {{FULL_NAME}}, of {{ADDRESS}}, prepare the following factual statement for transcription onto an official Commonwealth or State Statutory Declaration form (or myGov digital declaration):',['Fact 1 (Date, place, and direct observation)','Fact 2 (Supporting document or reference number)','Note: Must be signed in front of an authorised witness (or completed via myGov)'],'Draft prepared on {{DATE_AU}}.')],
  ['ltr-20','Change of Address & Contact Details','Notify banks, providers, and clubs of new Australian address',['change of address','moving','relocation','contact','update'],
   buildLetter('Change of Contact Details','Customer Records Team','Update of Address & Contact Details — {{FULL_NAME}}','Please update your records for my account (#[Account/Member Number]) effective [Effective Date] to the details below:',['Full Name: {{FULL_NAME}}','New Residential & Postal Address: {{ADDRESS}}','Phone: {{PHONE}} · Email: {{EMAIL}}'],'Please confirm once my profile has been updated.')]
].forEach(([id,title,sub,tags,html])=>add(id,'letters',title,sub,tags,'document',['fileworks','wattlewrite'],{html}));

/* ==================== 2. MEDICAL & NDIS (20) ==================== */
[
  ['med-01','NDIS Plan Review Support Summary','Evidence & goals summary for NDIS plan reassessment',['ndis','plan review','reassessment','goals','supports','participant'],
   buildMedical('NDIS Plan Reassessment Summary',[['Participant','{{FULL_NAME}}'],['NDIS Number','[43X XXX XXX]'],['Plan Dates','[Start] – [End]'],['Primary Disability','[Diagnosis]']],[['Daily Functional Impact','Summarise mobility, self-care, communication, and executive functioning across good and hard days.',['Core daily living assistance hours required','Equipment / assistive technology in regular use']],['Goals & Requested Supports','Outline short- and medium-term NDIS goals and reasonable & necessary funding.',['Core Supports: Assistance with daily life & community access','Capacity Building: OT, physiotherapy, speech pathology, support coordination']]])],
  ['med-02','Personal Medication & Allergy List','Wallet/A4 sheet for GP, hospital, and emergency visits',['medication','allergies','medicare','gp','pharmacy','scripts'],
   buildMedical('Personal Medication & Allergy Record',[['Full Name','{{FULL_NAME}}'],['Medicare / DVA','[Number & Ref]'],['GP Clinic','[Clinic & Phone]'],['Known Allergies','[List drug/food allergies & reaction]']],[['Current Regular Medications','Bring this updated sheet to all GP, specialist, and hospital appointments.',['[Medication 1] — [Strength] — [Morning / Night] — [Purpose]','[Medication 2] — [Strength] — [Schedule] — [Purpose]','PRN / As-needed medicines and supplements']]])],
  ['med-03','GP & Specialist Appointment Prep Sheet','Questions, symptoms, and script renewals for your visit',['gp','doctor','specialist','appointment','questions','symptoms'],
   buildMedical('Medical Appointment Preparation Sheet',[['Patient','{{FULL_NAME}}'],['Practitioner','Dr [Name]'],['Appointment Date','[Date & Time]']],[['Top 3 Priorities Today','Focus on the most important concerns first:',['Main symptom or change since last visit (onset, triggers, severity)','Repeat prescriptions, referrals, or pathology results needed','Forms or NDIS/Centrelink evidence requiring clinician input']],['Clinician Advice & Next Steps','Record instructions, blood tests, imaging, and follow-up date during the consult.']])],
  ['med-04','Allied Health Progress Note (SOAP)','Clinical SOAP note for OT, physio, speech, or psychology',['soap','allied health','ot','physio','speech','progress note','clinical'],
   buildMedical('Allied Health Clinical Note (SOAP)',[['Client','{{FULL_NAME}}'],['Session Date','{{DATE_AU}}'],['Clinician & Discipline','[Name / Registration]']],[['Subjective','Client/carer report on wellbeing, pain, sleep, and home routine since last session.'],['Objective','Observed participation, standardised measures, and therapeutic interventions completed.'],['Assessment & Plan','Progress towards NDIS goals and agreed actions for next appointment.']])],
  ['med-05','NDIS Service Agreement Summary','Plain-English schedule of supports between participant & provider',['ndis','service agreement','provider','pricing','cancellation','schedule'],
   buildMedical('NDIS Service Agreement & Schedule of Supports',[['Participant','{{FULL_NAME}}'],['Provider & ABN','[Provider Name / ABN]'],['Plan Management','[Agency / Plan-Managed / Self-Managed]']],[['Agreed Supports & Line Items','Supports delivered in line with current NDIS Pricing Arrangements:',['Support item code, hourly rate, and weekly hours','Cancellation notice terms and travel claim agreement']],['Participant Preferences & Consent','Preferred communication method ({{PHONE}} / {{EMAIL}}), feedback process, and exit notice.']])],
  ['med-06','Carer Handover & Daily Routine Sheet','Clear household & personal care guide for support workers',['carer','support worker','handover','routine','shift','disability'],
   buildMedical('Support Worker Shift Handover & Routine Guide',[['Person Supported','{{FULL_NAME}}'],['Home Address','{{ADDRESS}}'],['Emergency Contact','[Name & Phone]']],[['Morning, Midday & Evening Routine','Key preferences, communication style, meal prep, and mobility safety:',['Preferred routine and sensory/communication cues','Safe transfer, equipment checks, and household tasks']],['End-of-Shift Notes','Record meals, community outings, mood, and supplies running low.']])],
  ['med-07','Home Blood Pressure & Vitals Log','Structured A4 table for home BP, pulse, and symptom readings',['blood pressure','bp','pulse','heart','vitals','hypertension','log'],
   buildMedical('Home Blood Pressure & Heart Rate Log',[['Name','{{FULL_NAME}}'],['Cuff Arm & Position','Seated, rested 5 mins'],['Target Range','[e.g. < 135/85 mmHg per GP]']],[['7-Day Morning & Evening Readings','Take two readings 1 minute apart before morning medication and before dinner:',['Date / AM Systolic-Diastolic / Pulse — Notes','Date / PM Systolic-Diastolic / Pulse — Notes']]])],
  ['med-08','Symptom, Pain & Fatigue Diary','Track flare-ups, triggers, rest, and relief strategies',['pain','fatigue','chronic','symptoms','diary','triggers','migraine'],
   buildMedical('Symptom, Pain & Energy Diary',[['Name','{{FULL_NAME}}'],['Tracking Period','Week commencing {{DATE_AU}}']],[['Daily Entries','Rate pain/fatigue (0–10), note sleep quality, weather/activity triggers, and what helped:',['Monday – Wednesday observations','Thursday – Sunday observations']],['Patterns to Share with Care Team','Summarise key trends before your next review.']])],
  ['med-09','NDIS Support Worker Shift Log','Record hours delivered, goals worked on, and kilometres',['ndis','shift log','timesheet','kilometres','support worker','invoice'],
   buildMedical('NDIS Support Shift & Kilometre Log',[['Participant','{{FULL_NAME}}'],['Support Worker','[Worker Name]'],['Period','[Fortnight Ending]']],[['Completed Shifts','Confirm start/finish times, community transport km, and participant sign-off:',['Shift 1: Date, Start–End, Hours, Support description, Transport km','Shift 2: Date, Start–End, Hours, Support description, Transport km']]])],
  ['med-10','Assistive Technology (AT) Justification','Functional evidence template for low/mid-cost NDIS AT',['assistive technology','at','equipment','ndis','ot','trial'],
   buildMedical('NDIS Assistive Technology Evidence Summary',[['Participant','{{FULL_NAME}}'],['AT Item & Cost','[Item Name — $AUD]'],['Assessor','[Clinician Name]']],[['Functional Need & Trial Outcome','Explain how the AT item reduces disability barriers, increases independence, and represents value for money:',['Current barrier without AT and safety risk','Trial results compared with lower-cost alternatives','Maintenance, warranty, and training plan']]])],
  ['med-11','Hospital Admission & Discharge Checklist','Pack list, medication reconciliation, and home follow-up',['hospital','admission','discharge','surgery','recovery','checklist'],
   buildMedical('Hospital Stay & Safe Discharge Plan',[['Patient','{{FULL_NAME}}'],['Hospital & Ward','[Facility Name]'],['Next of Kin','[Name & Phone]']],[['Before Admission','Medicare card, private health details, current medication list, advance care preferences.'],['Before Leaving Hospital','Updated discharge summary sent to GP, new scripts explained, wound/mobility plan, follow-up bookings.']])],
  ['med-12','Mental Health Wellbeing & Safety Plan','Personal early warning signs, grounding steps, and AU helplines',['mental health','wellbeing','safety plan','calm','support','lifeline'],
   buildMedical('Personal Wellbeing & Support Plan',[['Name','{{FULL_NAME}}'],['Trusted Contact','[Name & Phone]'],['GP / Psychologist','[Clinic & Phone]']],[['Early Signs & Calming Strategies','Notice early signs of overwhelm and use practical grounding tools:',['Breathing, quiet walk, hydration, low-sensory break','Trusted family/friends I can phone or text']],['24/7 Australian Crisis & Support Contacts','Lifeline 13 11 14 · Beyond Blue 1300 22 4636 · 13YARN 13 92 76 · Emergency 000.']])],
  ['med-13','NDIS Goal Tracking Worksheet','Track practical milestones, evidence, and barriers',['ndis','goals','milestones','outcomes','evidence','tracking'],
   buildMedical('NDIS Goal Progress Tracker',[['Participant','{{FULL_NAME}}'],['Review Quarter','{{DATE_AU}}']],[['Goal 1 — Daily Living & Independence','Baseline, steps taken this quarter, wins achieved, and supports still needed.'],['Goal 2 — Community, Work, or Learning','Activities attended, confidence gained, and adjustments for next quarter.']])],
  ['med-14','Carer Impact Statement for NDIS','Family/informal carer statement on sustainability of care',['carer statement','ndis','informal support','family','burnout','respite'],
   buildMedical('Carer Impact Statement (NDIS Evidence)',[['Carer Name','{{FULL_NAME}}'],['Person Supported','[Participant Name]'],['Address','{{ADDRESS}}']],[['Daily Care Provided','Detail overnight supervision, personal care, transport, advocacy, and administrative hours provided informally.'],['Sustainability & Risks','Explain impact on carer health, employment, and why funded formal supports/respite are essential.']])],
  ['med-15','Medical Consent & Authority to Share','Authorise clinics and allied health providers to share reports',['consent','medical records','privacy','authority','share','allied health'],
   buildMedical('Authority to Obtain & Share Health Information',[['Full Name','{{FULL_NAME}}'],['Address','{{ADDRESS}}'],['Phone / Email','{{PHONE}} · {{EMAIL}}']],[['Authorised Providers','I authorise the following practitioners/services to exchange relevant reports and care plans for coordinated care:',['GP / Medical Clinic: [Name]','Allied Health / Support Coordinator: [Name]','Valid until: [Date — may be revoked at any time in writing]']]])],
  ['med-16','Sensory & Communication Passport','One-page profile of communication strengths and sensory needs',['sensory','communication','autism','neurodivergent','passport','accessibility'],
   buildMedical('Communication & Sensory Profile',[['Name','{{FULL_NAME}}'],['Best Way to Communicate','[Spoken / Written / AAC / Extra processing time]']],[['What Helps Me Thrive','Clear plain-English info, quiet seating, advance notice of schedule changes.'],['Sensory Triggers & Supports','Bright lights/noise considerations, headphones, movement breaks, calm check-in preferences.']])],
  ['med-17','Seizure / Emergency Action Card','Clear first-response steps and emergency contacts',['emergency','seizure','anaphylaxis','action plan','first aid','000'],
   buildMedical('Personal Emergency Response Summary',[['Name','{{FULL_NAME}}'],['Condition / Alert','[Condition]'],['Emergency Contact','[Name & Phone]']],[['Immediate First-Aid Steps','Follow clinician-approved action plan:',['Stay calm, time the episode, protect head/airway, never restrain','Call 000 immediately if [clinician red-flag criteria]']]])],
  ['med-18','NDIS Plan Budget & Invoice Tracker','Monitor Core, Capacity Building, and Capital spending',['ndis','budget','plan managed','self managed','invoices','funding'],
   buildMedical('NDIS Funding & Invoice Log',[['Participant','{{FULL_NAME}}'],['Plan End Date','[Date]'],['Plan Manager','[Name & Email]']],[['Budget Categories','Track allocated budget, spent to date, and remaining balance across Core, Capacity Building, and Capital:',['Invoice Date · Provider · Category · Amount ($AUD) · Status']]])],
  ['med-19','Workplace Reasonable Adjustments Plan','Collaborate on ergonomic, sensory, or flexible work supports',['workplace','adjustments','disability','ergonomic','flexible work','hr'],
   buildMedical('Workplace Reasonable Adjustments Summary',[['Employee','{{FULL_NAME}}'],['Role / Team','[Role]'],['Review Date','{{DATE_AU}}']],[['Agreed Adjustments','Practical, low-cost adjustments supporting productivity and wellbeing:',['Equipment / software / quiet workspace / flexible hours','Check-in cadence with manager to review effectiveness']]])],
  ['med-20','Telehealth Consultation Checklist','Setup, Medicare rebate check, and notes for video/phone consults',['telehealth','video consult','medicare','gp','phone appointment'],
   buildMedical('Telehealth Appointment Sheet',[['Patient','{{FULL_NAME}}'],['Phone for Call-back','{{PHONE}}'],['Date & Link','[Date / Time / Link]']],[['Pre-Call Check','Quiet space, medication bottles nearby, recent BP/weight/temp readings, pharmacy email ready for eScripts.'],['Consult Notes & eScript Token','Record advice, pathology forms, and SMS/email eScript confirmation.']])]
].forEach(([id,title,sub,tags,html])=>add(id,'medical-ndis',title,sub,tags,'document',['fileworks','wattlewrite'],{html}));

/* ==================== 3. RESUMES & CAREERS (20) ==================== */
[
  ['res-01','Classic Australian Resume','Clean 2-page Australian CV with achievements & referees',['resume','cv','job','australian','classic','employment'],
   buildResume('Administration & Operations Professional','Reliable, detail-oriented professional with strong communication, digital literacy, and stakeholder coordination experience across Australian workplaces.',['Customer service & front-desk coordination','Document preparation, spreadsheets & record accuracy','Team collaboration & WHS awareness'],['Improved turnaround times on client enquiries through clear templates','Maintained 100% accuracy across compliance and scheduling records'])],
  ['res-02','Skills-First Functional CV','Ideal for career changers or returning to work',['skills','career change','return to work','functional','cv'],
   buildResume('Transferable Skills Profile','Adaptable problem-solver transitioning into [Target Sector], bringing proven organisation, customer care, and project coordination strengths.',['Organisation & scheduling under tight deadlines','Clear written Australian English & active listening','Rapid adoption of cloud, PDF & office suites'],['Coordinated multi-stakeholder schedules and community initiatives','Delivered clear documentation and practical process improvements'])],
  ['res-03','Graduate & Entry-Level Resume','Highlights study, placements, volunteering, and casual work',['graduate','student','entry level','uni','tafe','first job'],
   buildResume('Graduate / Early-Career Candidate','Motivated graduate completing [Degree / Certificate] with hands-on placement experience, strong digital skills, and customer-facing casual employment.',['Research, report writing & data analysis','Teamwork across university/TAFE capstone projects','Reliable customer service in fast-paced retail/hospitality'],['Completed [Hours]-hour industry placement with commendation','Balanced study deadlines with 15+ hours/week casual work'])],
  ['res-04','Trades, Construction & Logistics CV','Highlights White Card, tickets, licences, and safety record',['trades','construction','forklift','white card','warehousing','driver'],
   buildResume('Licensed Trades & Logistics Operator','Safety-focused operator holding current Australian tickets, White Card, and clean driver licence, experienced on commercial and residential sites.',['Construction Induction (White Card) & WHS SWMS compliance','Forklift (LF) / EWP / MR-HR Licence: [Details]','Preventative maintenance, stock control & site handover'],['Zero lost-time safety incidents across multi-site operations','Completed jobs on schedule while maintaining tidy work zones'])],
  ['res-05','Healthcare, Nursing & Aged Care CV','AHPRA registration, NDIS Worker Screening, and clinical skills',['nursing','aged care','healthcare','ahpra','support worker','clinical'],
   buildResume('Registered Healthcare / Support Professional','Compassionate practitioner dedicated to person-centred care, clinical safety, accurate documentation, and multidisciplinary teamwork.',['AHPRA Registration / Cert III–IV Individual Support','Current NDIS Worker Screening, WWCC, First Aid & CPR','Medication safety, infection control & progress notes'],['Supported residents/participants to achieve daily independence goals','Collaborated closely with families, GPs, and allied health clinicians'])],
  ['res-06','IT, Software & Cyber Engineering CV','Technical stack, systems architecture, and delivery metrics',['it','software','developer','engineer','cyber','tech','cloud'],
   buildResume('Software & Systems Engineer','Pragmatic engineer experienced in building accessible, resilient web and cloud systems with strong security and testing discipline.',['JavaScript/TypeScript, Python, SQL & modern web APIs','Cloud infrastructure, CI/CD automation & security hardening','Performance optimisation & technical documentation'],['Reduced page load and build times while improving test coverage','Delivered offline-capable, privacy-preserving client tooling'])],
  ['res-07','Teaching & Education Support Resume','VIT/NESA registration, WWCC, and inclusive classroom practice',['teacher','education','aide','classroom','school','wwcc'],
   buildResume('Educator / Learning Support Officer','Engaging educator committed to inclusive learning, differentiated literacy/numeracy support, and positive student wellbeing.',['Australian Curriculum planning & formative assessment','Inclusive support for neurodivergent and EAL/D learners','Current Teacher Registration / WWCC / Anaphylaxis & First Aid'],['Designed differentiated resources lifting student engagement','Partnered warmly with parents, carers, and allied health specialists'])],
  ['res-08','Retail, Hospitality & Customer Service CV','RSA/RSG, POS, barista, and friendly customer care',['retail','hospitality','barista','rsa','customer service','casual'],
   buildResume('Customer Service & Hospitality Team Member','Warm, energetic team member experienced in high-volume customer service, POS transactions, stock presentation, and food safety.',['POS operation, EFTPOS reconciliation & stock replenishment','Current RSA / Food Safety Certificate (as applicable)','Calm problem resolution during peak trading periods'],['Consistently praised by customers for friendly, efficient service','Trained new casual staff on opening and closing procedures'])],
  ['res-09','Australian Public Service (APS / State) CV','Aligned to APS Work Level Standards and capability frameworks',['aps','government','public service','policy','administration','state gov'],
   buildResume('APS / Public Sector Officer','Outcome-focused public sector officer experienced in policy delivery, stakeholder engagement, ministerial/briefing drafting, and governance.',['Supports strategic direction & achieves results','Communicates with influence in clear Australian English','Record-keeping, procurement & legislative compliance'],['Drafted clear briefings and SOPs adopted across branch teams','Coordinated cross-agency consultations on time and within budget'])],
  ['res-10','Executive & Senior Leadership Bio','Board/executive 1-page leadership profile',['executive','leadership','board','director','manager','bio'],
   buildResume('Senior Operations & Strategy Leader','Collaborative leader with a track record of guiding multidisciplinary teams, governance uplift, financial stewardship, and service transformation.',['Strategic planning, P&L & budget governance','Stakeholder, board & regulatory engagement','Inclusive team culture, mentoring & change delivery'],['Led service redesign improving quality outcomes and budget sustainability','Strengthened risk, safety, and compliance frameworks'])],
  ['res-11','Tailored Australian Job Cover Letter','Customisable 1-page cover letter addressing key criteria',['cover letter','job application','seek','hiring manager','apply'],
   buildLetter('Job Application Cover Letter','Hiring Manager','Application for [Role Title] ([Reference #])','I am pleased to submit my application for the [Role Title] role with [Organisation]. My background in [field/skill] aligns closely with your team’s priorities:',['Proven experience delivering [Key Requirement 1]','Strong communication, organisation, and commitment to quality outcomes','Available to commence from [Availability / Notice Period]'],'Thank you for considering my application. I would welcome an interview.')],
  ['res-12','APS / Government Pitch (STAR Method)','750-word public sector pitch using Situation–Task–Action–Result',['aps pitch','selection criteria','star','government job','merit'],
   buildReport('Selection Criteria / APS Capability Pitch','Demonstrating suitability for [Role Title & Classification] using concrete STAR examples.',[['Criterion 1',' stakeholder engagement & communication','Demonstrated'],['Criterion 2','Delivering results under pressure','Demonstrated']],[['Situation & Task','Outline the operational context, complexity, and specific objective you were responsible for.'],['Action & Measurable Result','Detail your personal actions, collaboration, and quantified outcome achieved for clients or the agency.']])],
  ['res-13','Key Selection Criteria Responses','Structured responses for education, health, and NFP roles',['selection criteria','ksc','application','nfp','education','health'],
   buildReport('Key Selection Criteria Statement','Addressing advertised essential and desirable criteria for [Role Title] at [Organisation].',[['Applicant','{{FULL_NAME}}'],['Contact','{{PHONE}} · {{EMAIL}}'],['Date','{{DATE_AU}}']],[['Criterion 1: [Paste Criterion Heading]','Context, concrete actions taken, and measurable outcome (STAR).'],['Criterion 2: [Paste Criterion Heading]','Context, concrete actions taken, and measurable outcome (STAR).'],['Criterion 3: [Paste Criterion Heading]','Context, concrete actions taken, and measurable outcome (STAR).']])],
  ['res-14','Interview Preparation & STAR Worksheet','Prepare answers, questions to ask, and practical logistics',['interview','prep','questions','star','career','notes'],
   buildChecklist('Job Interview Preparation Sheet','Role: [Role Title] at [Organisation] — Interview Date/Time: [Date]',[['Before the Interview',['Research organisation values, recent projects, and team structure','Prepare 4 STAR examples (teamwork, problem solving, deadline, conflict)','Confirm video link / travel route and smart attire']],['Questions to Ask the Panel',['What does success look like in the first 90 days?','How does the team collaborate day-to-day?','What are the next steps and expected timeline?']]])],
  ['res-15','Post-Interview Thank-You Email','Polite follow-up note within 24 hours of an interview',['thank you','interview','follow up','hiring','email'],
   buildLetter('Post-Interview Follow-up','[Interviewer Name(s)]','Thank You — [Role Title] Interview','Thank you for taking the time to meet with me today regarding the [Role Title] opportunity at [Organisation].',['Enjoyed learning more about [specific project or team goal discussed]','Reconfirmed my enthusiasm for contributing [key strength] to the team','Happy to provide referee details or work samples whenever helpful'],'Thank you again for your time and consideration.')],
  ['res-16','Referee List & Briefing Sheet','Clean A4 referee contact page with permission confirmed',['referees','references','job','contacts','verification'],
   buildForm('Professional Referees — {{FULL_NAME}}','All referees listed below have given permission to be contacted regarding my application for [Role Title].',[['Referee 1 — Name & Title','[Name, Title, Organisation]'],['Relationship & Dates','[Direct Manager, 2023–Present]'],['Phone & Work Email','[Phone · Email]'],['Referee 2 — Name & Title','[Name, Title, Organisation]'],['Relationship & Dates','[Supervisor / Colleague, Dates]'],['Phone & Work Email','[Phone · Email]']],'Prepared by {{FULL_NAME}} ({{PHONE}} · {{EMAIL}}).')],
  ['res-17','Salary & Role Review Proposal','Constructive case for remuneration or classification review',['salary review','pay rise','promotion','performance','career'],
   buildReport('Remuneration & Role Scope Review','Prepared for discussion with [Manager Name] ahead of annual review.',[['Current Role','[Current Title]'],['Tenure','[Years/Months]'],['Proposed Outcome','[Adjustment / Reclassification]']],[['Expanded Responsibilities & Achievements','Summarise key outcomes delivered above baseline expectations over the past 12 months.'],['Market Alignment & Next 12 Months','Outline Australian market benchmarks and goals for the upcoming year.']])],
  ['res-18','Flexible Work Arrangement Request','Fair Work s65 flexible hours / work-from-home proposal',['flexible work','wfh','fair work','part time','carer','hours'],
   buildLetter('Flexible Working Arrangement Request','[Manager / HR Name]','Request for Flexible Working Arrangement','I am writing to request a flexible working arrangement for my role as [Role Title], commencing [Proposed Start Date].',['Proposed pattern: [e.g. Hybrid WFH Tuesdays/Thursdays or adjusted start/finish times]','Reason / context (if applicable under Fair Work Act): [Carer / disability / study / commute]','Plan to maintain team availability, handovers, and service targets'],'I suggest a 3-month review check-in to ensure the arrangement works smoothly for the team.')],
  ['res-19','Professional Development & Training Request','Business case for course, conference, or certification',['training','pd','course','certification','upskilling','budget'],
   buildReport('Professional Development Proposal','Request to attend / complete [Course or Certification Name] on [Dates].',[['Provider','[Institution]'],['Cost (AUD)','$[Amount]'],['Study Time','[Hours]']],[['Direct Benefit to Team & Role','Explain practical skills gained and how learnings will be shared with colleagues.']])],
  ['res-20','30-60-90 Day New Role Onboarding Plan','Structured plan for starting a new job with confidence',['onboarding','new job','30 60 90','probation','goals'],
   buildChecklist('30–60–90 Day New Role Plan','Starting as [Role Title] on [Start Date]',[['First 30 Days — Learn & Connect',['Meet key teammates and understand tools, SOPs, and priorities','Complete mandatory WHS, privacy, and systems induction']],['Days 31–60 — Contribute & Deliver',['Take ownership of recurring workflows and first project deliverables','Seek mid-probation feedback from manager']],['Days 61–90 — Optimise & Plan Ahead',['Propose one practical process improvement','Set 6-month performance and learning goals']]])]
].forEach(([id,title,sub,tags,html])=>add(id,'resumes-careers',title,sub,tags,'document',['fileworks','wattlewrite'],{html}));

/* ==================== 4. FORMS & AGREEMENTS (20) ==================== */
[
  ['frm-01','Client Intake & Registration Form','Contact, emergency details, and communication preferences',['intake','client','registration','onboarding','form'],
   buildForm('Client Intake & Registration Form','Please complete all sections clearly. Information is handled in accordance with the Australian Privacy Principles.',[['Client Full Name',''],['Date of Birth',''],['Residential Address',''],['Phone & Email',''],['Emergency Contact & Relationship',''],['Accessibility / Interpreter Needs','']],'I confirm the details above are accurate and consent to being contacted regarding requested services.')],
  ['frm-02','Informed Privacy & Service Consent','Plain-English consent for collecting and storing records',['consent','privacy','app','records','authorisation','signature'],
   buildForm('Privacy & Service Consent Form','This form explains how your information is collected, stored securely, and only shared with your permission.',[['Participant / Client Name',''],['Scope of Service',''],['Approved Third-Party Contacts',''],['Preferred Contact Channel','Phone / SMS / Email / Post']],'I understand I can view my records or withdraw consent at any time in writing.')],
  ['frm-03','Workplace / Community Incident Report','Factual record of injury, near-miss, or hazard',['incident','whs','safety','near miss','injury','hazard','report'],
   buildForm('Incident, Injury & Near-Miss Report','Record objective facts as soon as the area is safe.',[['Date & Time of Incident',''],['Exact Location',''],['Person(s) Involved',''],['What Happened (Factual Summary)',''],['Immediate First Aid / Make-Safe Actions',''],['Preventative Follow-up & Owner','']],'Reported accurately to the best of my knowledge.')],
  ['frm-04','Photo, Video & Media Talent Release','Permission to use event photos in newsletters or web',['media release','photo consent','video','permission','event'],
   buildForm('Photo & Media Consent Release','Permission for [Organisation / Event] to use photographs or video recorded on [Date].',[['Participant Name',''],['Parent/Guardian (if under 18)',''],['Permitted Channels','Newsletter / Website / Social Media / Print Flyer'],['Exclusions or Conditions','']],'I grant permission for the media use ticked above without expectation of remuneration.')],
  ['frm-05','Equipment & Asset Loan Sign-Out Form','Track laptops, keys, kits, or mobility gear on loan',['equipment','loan','asset','sign out','keys','return'],
   buildForm('Equipment & Asset Loan Agreement','Record condition at handover and agreed return date.',[['Borrower Name & Contact',''],['Item Description & Serial / Asset #',''],['Accessories Included',''],['Condition at Issue','Good / Minor wear noted:'],['Due Return Date','']],'I agree to take reasonable care of the item above and return it by the due date.')],
  ['frm-06','Volunteer Registration & Emergency Sheet','Onboard community volunteers with WWCC & emergency contacts',['volunteer','community','club','wwcc','emergency','registration'],
   buildForm('Volunteer Registration Form','Thank you for volunteering with [Organisation / Group].',[['Volunteer Name',''],['Phone & Email',''],['Emergency Contact & Phone',''],['WWCC / Police Check # & Expiry',''],['Availability & Preferred Roles',''],['Medical / Allergy Alerts (Optional)','']],'I agree to follow safety guidelines and respectful conduct policies.')],
  ['frm-07','Contractor / Visitor Site Sign-In Sheet','WHS visitor register with emergency evacuation acknowledgement',['visitor','sign in','contractor','whs','register','site'],
   buildForm('Visitor & Contractor Site Register','All visitors must sign in on arrival and sign out on departure.',[['Visitor Name & Company','[Name / Organisation] · Host: [Host]'],['Time In / Time Out','In: ____:____   Out: ____:____'],['Mobile Number',''],['Site Safety & Emergency Briefing Read','Yes / Initials: ______']],'Site supervisor sign-off at end of day.')],
  ['frm-08','Private Second-Hand Sale Receipt (Car/Goods)','Bill of sale for Gumtree/Facebook Marketplace/private vehicle sale',['bill of sale','receipt','used car','private sale','marketplace','vin'],
   buildForm('Private Goods / Vehicle Sale Receipt','Keep one signed copy each for buyer and seller.',[['Seller','{{FULL_NAME}}, {{ADDRESS}}, {{PHONE}}'],['Buyer Name & Address',''],['Item / Vehicle Make, Model & VIN/Serial',''],['Agreed Sale Price (AUD)','$[Amount] — Paid via [PayID / Bank Transfer / Cash]'],['Condition','Sold as inspected on {{DATE_AU}}, free of encumbrances']],'Both parties confirm full payment and handover of the item above.')],
  ['frm-09','Shared House / Flatmate Agreement','Friendly written agreement on rent, bills, cleaning, and guests',['flatmate','share house','rent','bills','bond','roommate'],
   buildForm('Flatmate Household Agreement','Clear expectations for peaceful shared living at {{ADDRESS}}.',[['Flatmates','{{FULL_NAME}} and [Flatmate Name(s)]'],['Rent Split & Due Day','$[Amount] per [week/fortnight] due every [Day]'],['Utilities & Internet Split','Equal split within 7 days of bill'],['Shared Roster & Quiet Hours','Cleaning schedule & weeknight quiet hours'],['Notice Period to Move Out','[2–4] weeks written notice']],'Agreed in good faith by all household members.')],
  ['frm-10','Event Venue Booking & Hire Form','Community hall, room, or sports facility hire record',['venue hire','hall booking','event','bond','community centre'],
   buildForm('Facility & Room Hire Booking Form','Complete to reserve community or meeting facilities.',[['Hirer Name & Organisation','{{FULL_NAME}}'],['Event Date & Access Hours','[Date] from [Start] to [Finish]'],['Expected Attendance','[Number] guests'],['Bond & Hire Fee (AUD)','Hire: $[Amount] · Refundable Bond: $[Amount]'],['Pack-down & Key Return','Leave clean, rubbish removed, lights/AC off']],'I accept responsibility for safe use and tidy pack-down of the venue.')],
  ['frm-11','Reimbursement & Expense Claim Form','Submit out-of-pocket receipts for club, work, or NDIS',['reimbursement','expenses','receipts','claim','petty cash'],
   buildForm('Out-of-Pocket Expense Reimbursement Claim','Attach itemised tax receipts for all claimed purchases.',[['Claimant','{{FULL_NAME}} ({{EMAIL}})'],['Expense 1 — Date, Supplier & Purpose','[Details] — $[Amount]'],['Expense 2 — Date, Supplier & Purpose','[Details] — $[Amount]'],['Total Claimed (AUD)','$[Total]'],['BSB & Account / PayID','BSB: [000-000] · Acc: [00000000]']],'I certify these expenses were incurred legitimately and have not been claimed elsewhere.')],
  ['frm-12','Pet Sitting & Boarding Care Sheet','Vet details, feeding routine, and emergency authority',['pet sitting','dog','cat','vet','holiday','care instructions'],
   buildForm('Pet Care & Veterinary Authority Sheet','Everything needed to care for our pet(s) while away.',[['Owner & Travel Contact','{{FULL_NAME}} ({{PHONE}} · {{EMAIL}})'],['Pet Name, Breed & Microchip #',''],['Feeding & Medication Schedule',''],['Regular Vet Clinic & Phone',''],['Emergency Vet Spend Authority','Authorised up to $[Amount] AUD if owner unreachable']],'Authorised by {{FULL_NAME}} for dates [Start] to [End].')],
  ['frm-13','Mutual Non-Disclosure (NDA) Summary','Simple Australian mutual confidentiality undertaking',['nda','confidentiality','ip','project','agreement','business'],
   buildForm('Mutual Confidentiality Undertaking','Protects confidential project ideas and business records shared between parties.',[['Party A','{{FULL_NAME}} of {{ADDRESS}}'],['Party B','[Name / Organisation & ABN]'],['Permitted Purpose','Evaluating collaboration on [Project Name]'],['Confidentiality Term','24 months from {{DATE_AU}}; return/destroy files on request'],['Governing Law','State/Territory of Australia']],'Each party agrees to keep disclosed non-public information strictly confidential.')],
  ['frm-14','Freelance Scope of Work & Sign-Off','Clear deliverables, milestones, revisions, and payment terms',['freelance','scope of work','sow','contract','client','project'],
   buildForm('Project Scope of Work & Sign-Off','Prevents scope creep by confirming deliverables upfront.',[['Provider','{{FULL_NAME}} ({{EMAIL}})'],['Client','[Client Name & Organisation]'],['Deliverables Included','1. [Deliverable A] · 2. [Deliverable B] (includes 2 revision rounds)'],['Timeline & Milestones','Start: [Date] · Draft: [Date] · Final: [Date]'],['Fee & Payment Schedule','$[Total] AUD (50% deposit, 50% on delivery)']],'Approved to proceed on the scope and fee above.')],
  ['frm-15','Child Excursion & Activity Permission','Parent/carer medical, emergency, and transport permission slip',['excursion','permission slip','school','sport','child','camp'],
   buildForm('Activity & Excursion Permission Form','Return signed form prior to [Activity Date].',[['Child Name & Date of Birth',''],['Activity, Venue & Date',''],['Transport Arrangements',''],['Allergies, Asthma / Action Plans',''],['Parent/Carer Emergency Contact','{{FULL_NAME}} — {{PHONE}}']],'I give permission for my child to participate and authorise urgent medical care if required.')],
  ['frm-16','Feedback, Compliment & Complaint Form','Capture service feedback and resolution actions',['feedback','compliment','complaint','quality','continuous improvement'],
   buildForm('Feedback, Compliment & Complaint Record','We welcome your feedback to help us improve.',[['Your Name (or Anonymous)','{{FULL_NAME}}'],['Contact (if reply requested)','{{PHONE}} · {{EMAIL}}'],['Type of Feedback','Compliment / Suggestion / Complaint'],['Details',''],['Desired Outcome','']],'Office use: Logged on {{DATE_AU}} · Assigned to: ____________')],
  ['frm-17','Key Holding & Spare Key Register','Record who holds spare home, office, or lockbox keys',['keys','lockbox','security','register','property'],
   buildForm('Key & Access Code Issue Register','Track spare keys and access fobs securely.',[['Property / Premises','{{ADDRESS}}'],['Key / Fob Identifier',''],['Issued To (Name & Phone)',''],['Reason (Cleaner / Carer / Staff)',''],['Date Issued & Returned','Issued: {{DATE_AU}} · Returned: ________']],'Holder agrees not to duplicate keys and to report loss immediately.')],
  ['frm-18','Residential Condition Inspection Notes','Room-by-room notes for entry or exit rental inspection',['condition report','rental','inspection','bond','entry','exit'],
   buildForm('Room-by-Room Property Condition Notes','Supplement your official state tenancy condition report with dated photos.',[['Property Address','{{ADDRESS}}'],['Inspection Type','Entry / Routine / Exit'],['Kitchen & Appliances','Clean, working / Notes:'],['Living & Bedrooms','Walls, carpets, blinds / Notes:'],['Bathroom, Laundry & Exterior','Tiles, fans, garden / Notes:']],'Inspected on {{DATE_AU}} with timestamped photos saved.')],
  ['frm-19','Meeting Attendance & Sign-In Sheet','Track attendees for AGM, committee, or training sessions',['attendance','agm','committee','training','sign in','quorum'],
   buildForm('Meeting / Training Attendance Register','Session: [Title] · Date: {{DATE_AU}} · Chair/Facilitator: {{FULL_NAME}}',[['Attendee 1 — Name, Role & Signature',''],['Attendee 2 — Name, Role & Signature',''],['Attendee 3 — Name, Role & Signature',''],['Attendee 4 — Name, Role & Signature',''],['Apologies Recorded','']],'Quorum / attendance verified by session convenor.')],
  ['frm-20','Work Completion & Handover Certificate','Confirm trade job, repair, or project completion',['handover','completion','sign off','trade','defect','acceptance'],
   buildForm('Work Completion & Acceptance Sign-Off','Confirms agreed works have been inspected and accepted.',[['Project / Job Reference',''],['Location','{{ADDRESS}}'],['Summary of Completed Works',''],['Minor Snags / Follow-up (if any)',''],['Warranty / Manuals Provided','Yes / Attached']],'Works inspected and accepted on {{DATE_AU}}.')]
].forEach(([id,title,sub,tags,html])=>add(id,'forms-agreements',title,sub,tags,'form',['fileworks','wattlewrite'],{html}));

/* ==================== 5. FLYERS & NOTICES (20) ==================== */
[
  ['fly-01','Community Morning Tea & Catch-Up Flyer','Warm A4 poster for local hall, library, or street noticeboard',['morning tea','community','flyer','poster','event','social'],
   buildFlyer('Community Morning Tea','Everyone is welcome — pop in for a cuppa and a friendly chat!',[['When','Saturday, 10:00 am – 12:00 pm'],['Where','Local Community Hall (step-free access)'],['Cost','Free — tea, coffee & biscuits provided']],'RSVP appreciated for catering, or simply drop by on the day.')],
  ['fly-02','Garage Sale & Moving Clearance Poster','High-visibility A4 street and noticeboard sign',['garage sale','moving sale','bargains','weekend','poster'],
   buildFlyer('Huge Garage Sale This Weekend','Furniture, books, tools, kitchenware, kids gear & plants!',[['Address','{{ADDRESS}}'],['Hours','Saturday 7:30 am – 1:00 pm (no early birds please)'],['Payment','Cash & PayID welcome']],'Bring reusable bags — everything priced to clear.')],
  ['fly-03','Lost Pet Alert Poster','Clear A4 notice with description, suburb, and phone number',['lost pet','missing dog','missing cat','suburb','poster','alert'],
   buildFlyer('LOST PET — PLEASE CHECK SHEDS & YARDS','Friendly family pet missing near {{ADDRESS}} — microchipped',[['Name & Description','[Pet Name] — [Breed, colour, collar colour]'],['Last Seen','[Street / Park & Date/Time]'],['Approach Tip','Gentle — please call immediately if spotted']],'Please phone or text {{PHONE}} day or night.')],
  ['fly-04','Found Item / Found Pet Notice','Local noticeboard flyer to reunite lost property or pets',['found','lost property','keys','pet','community','notice'],
   buildFlyer('FOUND IN LOCAL AREA','Helping reunite this item / pet with its rightful owner',[['Found Near','[Park / Street Name] on {{DATE_AU}}'],['Summary','[Brief description — owner to confirm identifying detail]']],'Contact {{FULL_NAME}} on {{PHONE}} or {{EMAIL}} to claim.')],
  ['fly-05','Local Tutoring & Music Lessons Flyer','Advertise maths, English, coding, or instrument tutoring',['tutoring','lessons','music','maths','english','wwcc','flyer'],
   buildFlyer('Local Tutoring & Study Support','Patient, structured 1-on-1 lessons tailored to Australian Curriculum',[['Subjects / Levels','[Primary / High School / Adult Digital Skills]'],['Format','In-person near {{ADDRESS}} or online'],['Credentials','Current Working with Children Check · References available']],'Book a free 15-minute intro chat on {{PHONE}} or {{EMAIL}}.')],
  ['fly-06','School Fete / Fundraising Sausage Sizzle','Vibrant notice for school, sport club, or scout fundraiser',['sausage sizzle','fete','fundraiser','bbq','school','club'],
   buildFlyer('Community Fundraiser & Sausage Sizzle','Supporting [Club / School Name] — every snag helps!',[['Date & Time','[Day & Date], 9:00 am – 2:00 pm'],['Location','[Venue / Forecourt]'],['Menu','Sausages, veggie options, cold drinks & bake stall']],'Volunteers and cake donations warmly welcomed!')],
  ['fly-07','Building / Strata Maintenance Notice','Polite notice of water shut-off, trade work, or lift access',['strata','apartment','water shut off','maintenance','body corporate','notice'],
   buildFlyer('Scheduled Maintenance Notice','Advance notice for residents and occupants',[['Building / Address','{{ADDRESS}}'],['Date & Window','[Date], [Start Time] – [End Time]'],['Impact','[Temporary water shut-off / trades on site / driveway access]']],'Thank you for your patience while essential maintenance is completed.')],
  ['fly-08','Public Holiday & Updated Hours Sign','Clean A4 door sign for clinics, shops, and offices',['opening hours','public holiday','closed','trading hours','sign'],
   buildFlyer('Updated Opening Hours','Please note our trading hours for the upcoming holiday period',[['Standard Hours','Monday – Friday: 8:30 am – 5:00 pm'],['Holiday Closure','Closed [Holiday Date(s)] — reopening [Reopen Date]'],['Urgent Enquiries','Email {{EMAIL}} or phone {{PHONE}}']],'Wishing everyone a safe and restful break.')],
  ['fly-09','Working Bee & Community Garden Day','Invite volunteers for planting, tidy-up, and shared lunch',['working bee','community garden','landcare','volunteer','planting'],
   buildFlyer('Weekend Working Bee','Lend a hand for an hour or the whole morning!',[['When','Sunday, 8:30 am – 11:30 am'],['Where','[Garden / Club Grounds]'],['What to Bring','Sunhat, closed shoes, water bottle & garden gloves']],'Morning tea provided for all helpers.')],
  ['fly-10','Street Christmas / Neighbour BBQ Invite','Friendly letterbox drop for getting to know neighbours',['street party','neighbours','bbq','christmas','community'],
   buildFlyer('Neighbour Get-Together','Let’s catch up and welcome new faces on our street!',[['When','[Day & Date] from [Time]'],['Where','[Front yard / Park near {{ADDRESS}}]'],['BYO','Fold-up chair, favourite drink & a small plate to share']],'Text {{FULL_NAME}} on {{PHONE}} with any dietary notes.')],
  ['fly-11','Accessibility & Quiet Hour Welcome Sign','Clear venue sign showing step-free entry and sensory-friendly hours',['accessibility','quiet hour','sensory friendly','inclusion','welcome'],
   buildFlyer('Accessible & Sensory-Friendly Space','Everyone is welcome here',[['Quiet Hour','[Day & Time] — dimmed lighting & low background noise'],['Access','Step-free entry, accessible amenities & service animals welcome'],['Need Assistance?','Just ask our team or call ahead on {{PHONE}}']],'Tell us if we can make your visit easier.')],
  ['fly-12','Workplace WHS & First Aid Poster','Display first-aider names, defib location, and emergency 000',['whs','first aid','aed','emergency','evacuation','safety sign'],
   buildFlyer('First Aid & Emergency Contacts','In a life-threatening emergency, call 000 immediately',[['Site Address','{{ADDRESS}}'],['First Aid Officer','{{FULL_NAME}} ({{PHONE}})'],['First Aid Kit & AED','Located at [Exact Location] · Assembly Point: [Area]']],'Report all hazards and incidents promptly.')],
  ['fly-13','Book Club / Hobby Group Invitation','Start a local reading, walking, craft, or chess group',['book club','walking group','craft','hobby','library','seniors'],
   buildFlyer('Join Our Local Interest Group','Friendly monthly meet-up — beginners and newcomers welcome!',[['Group Focus','[Books / Walking / Photography / Craft / Board Games]'],['Schedule','First [Day] of each month at [Time]'],['Meeting Spot','[Library / Cafe / Community Room]']],'Register interest with {{FULL_NAME}} at {{EMAIL}}.')],
  ['fly-14','Babysitting / Lawn Mowing Local Service Flyer','Trustworthy neighbourhood helper flyer',['lawn mowing','gardening','babysitting','dog walking','local service'],
   buildFlyer('Reliable Local Home & Garden Help','Prompt, tidy service right here in our neighbourhood',[['Services','[Lawn mowing, weeding, dog walking, odd jobs]'],['Availability','Weekends & weekday afternoons'],['Rates','Fair local rates — free quick quote']],'Call or SMS {{FULL_NAME}} on {{PHONE}}.')],
  ['fly-15','AGM & Annual Community Meeting Notice','Formal notice of Annual General Meeting and nominations',['agm','notice of meeting','committee','incorporated association','voting'],
   buildFlyer('Notice of Annual General Meeting (AGM)','All members and supporters are invited to attend',[['Date & Time','[Date] at [Time]'],['Venue / Online Link','[Location & Video Link]'],['Business','Annual reports, financial statement & committee election']],'Send apologies or nominations to {{EMAIL}} by [Cutoff Date].')],
  ['fly-16','Severe Weather / Bushfire Prep Reminder','Seasonal household and community readiness notice',['bushfire','storm','ses','emergency kit','summer','readiness'],
   buildFlyer('Seasonal Storm & Bushfire Readiness','Take 15 minutes this week to check your household plan',[['Clean & Clear','Clear gutters, secure loose outdoor items, trim branches'],['Emergency Kit','Torch, radio, power bank, medications, copies of key PDFs'],['Stay Informed','Download state emergency app · SES 132 500 · Emergency 000']],'Check in on older neighbours when severe weather is forecast.')],
  ['fly-17','Free Workshop / Digital Literacy Session','Library or community tech-help workshop flyer',['workshop','digital literacy','seniors tech','training','free class'],
   buildFlyer('Free Practical Tech & Document Workshop','Hands-on help with PDFs, forms, scams, and phone tips',[['Session Date','[Date & Time]'],['Venue','[Room / Library] — bring your phone, tablet, or laptop'],['Cost','100% free community session']],'Spots limited — book via {{PHONE}} or {{EMAIL}}.')],
  ['fly-18','Room for Rent / Flatmate Wanted Poster','Clear room listing with transport, rent, and vibe',['room for rent','flatmate wanted','accommodation','uni','sharehouse'],
   buildFlyer('Sunny Room Available in Friendly Share House','Clean, quiet home close to public transport & shops',[['Location','Near {{ADDRESS}}'],['Rent & Bond','$[Amount]/week + shared bills · Available [Date]'],['Features','[Built-in robe, NBN Wi-Fi, off-street parking, yard]']],'Message {{FULL_NAME}} on {{PHONE}} to arrange an inspection.')],
  ['fly-19','Allergy-Aware / Nut-Free Zone Sign','Clear classroom, clubroom, or kitchen food-safety sign',['allergy','nut free','anaphylaxis','food safety','school','kitchen'],
   buildFlyer('Allergy-Aware Space — Thank You for Caring','Help keep everyone safe from severe food allergies',[['Please Avoid Bringing','[Peanuts, tree nuts, or specified allergens]'],['Hygiene','Wash hands before and after meals and avoid sharing utensils'],['First Aid','EpiPen / Action Plan located at [Location]']],'Questions? Speak with {{FULL_NAME}} ({{PHONE}}).')],
  ['fly-20','Thank You Volunteers & Supporters Poster','Celebrate community achievement after an event',['thank you','volunteers','fundraiser total','community','celebration'],
   buildFlyer('A Huge Thank You to Our Community','Together we achieved a wonderful result!',[['Highlight','Raised $[Amount] / Welcomed [Number] local attendees'],['Special Thanks','To every volunteer, local business, and family who pitched in'],['Next Meet-Up','[Date] — stay connected via {{EMAIL}}']],'We couldn’t have done it without you.')]
].forEach(([id,title,sub,tags,html])=>add(id,'flyers-notices',title,sub,tags,'flyer',['fileworks','wattlewrite'],{html}));

/* ==================== 6. CHECKLISTS & PLANNERS (20) ==================== */
[
  ['chk-01','Moving House Master Checklist (AU)','Utilities, Australia Post redirection, bond clean, and packing',['moving house','relocation','australia post','utilities','bond','packing'],
   buildChecklist('Moving House Master Checklist','Moving to/from {{ADDRESS}}',[
     ['4 Weeks Before Move',['Book removalist or hire van and confirm insurance','Give written notice to property manager (if renting)','Declutter and donate unused items']],['1–2 Weeks Before Move',['Arrange Australia Post mail redirection','Transfer electricity, gas, NBN internet, and water','Update address on Medicare, myGov, AEC electoral roll, bank & state driver licence']],['Moving Day & Final Check',['Photograph final electricity/gas/water meter readings','Complete bond clean, lock windows, and return all keys']]])],
  ['chk-02','End of Financial Year (EOFY) Tax Checklist','Prepare receipts, WFH hours, and records before 30 June / October',['eofy','tax return','ato','mygov','deductions','receipts','30 june'],
   buildChecklist('Australian EOFY Tax Return Checklist','Financial Year 2025–26 preparation',[
     ['Income & Statements',['Confirm employer STP Income Statement is marked "Tax ready" in myGov','Download bank interest, dividend, and private health statements']],['Work-Related Deductions & Receipts',['Compile WFH hours diary and internet/electricity bills','Gather tool, uniform, union/registration, and self-education receipts','Save DGR charity donation receipts in one FileWorks PDF/ZIP']]])],
  ['chk-03','Weekly Care, Household & Admin Planner','Calm weekly rhythm for appointments, meds, meals, and bills',['weekly planner','care','admin','household','appointments','routine'],
   buildChecklist('Weekly Care & Admin Checklist','Week commencing {{DATE_AU}}',[
     ['Health & Appointments',['Confirm GP, allied health, or school bookings for the week','Check repeat scripts and pill organiser']],['Home & Paperwork',['Pay or schedule bills due this week','File new PDFs/invoices and back up important files','Plan 4 simple dinners and grocery essentials']]])],
  ['chk-04','Travel & Holiday Packing Checklist','Domestic & international packing, travel insurance, and home lock-up',['travel','packing','holiday','passport','smartraveller','flights'],
   buildChecklist('Travel & Packing Checklist','Trip dates: [Departure] – [Return]',[
     ['Documents & Essentials',['Passport / ID, boarding passes, travel insurance PDF (offline copy)','Medications in original packaging + GP letter if travelling overseas','Check Smartraveller advice and notify bank of travel dates']],['Clothing, Tech & Home Lock-up',['Chargers, power adaptor, sunscreen, hat & comfortable shoes','Empty fridge perishables, put bins out, switch off appliances, lock up']]])],
  ['chk-05','Emergency 72-Hour Grab-and-Go Kit','Ready checklist for bushfire, flood, or power outage',['emergency kit','bushfire','flood','72 hour','evacuation','documents'],
   buildChecklist('72-Hour Household Emergency Kit','Keep stored in a waterproof tub near exits at {{ADDRESS}}',[
     ['Critical Documents & Comms',['Offline PDF copies of IDs, insurance policies, Medicare & scripts on phone/USB','Battery radio, head torch, spare batteries & charged power bank']],['Health, Water & Supplies',['3 days drinking water (3L per person/day) & non-perishable food','7 days regular medications, first-aid kit, pet food & leads']]])],
  ['chk-06','New Baby & Parental Leave Admin List','Medicare, Centrelink PPL, birth registration, and home prep',['new baby','parental leave','birth certificate','medicare','centrelink'],
   buildChecklist('New Arrival & Parental Leave Checklist','Practical admin steps for growing families',[
     ['Before Arrival',['Confirm employer parental leave dates in writing','Install and check approved child car restraint','Pack hospital bags and save maternal health contacts']],['First Weeks After Birth',[' Lodge State/Territory birth registration','Enrol baby on Medicare and My Health Record / immunisation register','Finalise Paid Parental Leave / Family Tax Benefit proof of birth in myGov']]])],
  ['chk-07','First Home Buyer Settlement Checklist','Building/pest, conveyancer, insurance, and pre-settlement inspection',['first home','property','settlement','conveyancer','mortgage','inspection'],
   buildChecklist('Property Purchase & Settlement Checklist','Target property & settlement countdown',[
     ['Contract & Finance',['Confirm unconditional finance approval and conveyancer review','Arrange building & pest inspection (or strata report)','Take out home building insurance effective from contract/settlement per state rules']],['Pre-Settlement Week',['Complete final pre-settlement inspection (test taps, lights, appliances, keys)','Verify trust account transfer details by phone call (never email alone)']]])],
  ['chk-08','Event & Workshop Planning Checklist','Venue, accessibility, catering, run-sheet, and pack-down',['event planning','workshop','catering','venue','run sheet'],
   buildChecklist('Event & Workshop Run Checklist','Event: [Name] · Date: [Date]',[
     ['2–4 Weeks Out',['Confirm venue booking, public liability cover, and step-free access','Send flyer/invitations and collect dietary/accessibility requirements']],['On the Day',['Set up signage, sign-in sheet, water/tea station, and AV test','Welcome attendees, note feedback, and complete venue pack-down']]])],
  ['chk-09','Digital Privacy & Security Tune-Up','Passphrases, MFA, scam checks, and encrypted backups',['cyber security','passwords','2fa','mfa','scams','backups','privacy'],
   buildChecklist('Personal Digital Security & Backup Audit','Quarterly 20-minute security check',[
     ['Accounts & Sign-In',['Enable multi-factor authentication (MFA) on email, myGov, banking, and cloud','Update reused passwords using a reputable password manager','Review connected third-party apps and revoke unused tokens']],['Backups & Scam Safety',['Export encrypted backups of critical files to an offline drive','Verify recovery phone/email details are current']]])],
  ['chk-10','Back-to-School Term Readiness List','Uniforms, stationery, medical plans, and term calendar',['back to school','term','uniform','stationery','parent','school'],
   buildChecklist('School Term Readiness Checklist','Term [1/2/3/4] preparation',[
     ['Gear & Uniforms',['Check uniform and shoe sizes; label hats, jumpers, lunchboxes, and bottles','Check BYOD tablet/laptop charger and school bag']],['Health & Admin',['Provide updated asthma/allergy action plans to school office','Add pupil-free days, sport days, and parent nights to family calendar']]])],
  ['chk-11','End-of-Lease Bond Clean Checklist','Room-by-room cleaning checklist to secure full bond refund',['bond clean','end of lease','tenancy','cleaning','inspection'],
   buildChecklist('End-of-Lease Bond Clean Checklist','Property: {{ADDRESS}}',[
     ['Kitchen & Living',['Oven, rangehood filters, stovetop, cupboards inside/out, dishwasher filter','Skirting boards, window tracks, blinds, light switches, cobwebs, floors']],['Bathrooms, Bedrooms & Outdoors',['Shower screen descaled, grout, exhaust fans, mirrors, wardrobes','Lawns mowed, weeds cleared, bins emptied, garage swept']]])],
  ['chk-12','Car Service & Road-Trip Safety Check','Tyres, fluids, rego/CTP, roadside assist, and first-aid kit',['car','road trip','maintenance','rego','tyres','safety'],
   buildChecklist('Vehicle & Road-Trip Safety Check','Before long drives or seasonal check-up',[
     ['Under Bonnet & Tyres',['Check tyre pressures (including spare) and tread depth','Check engine oil, coolant, brake fluid, and windscreen washer water','Test headlights, indicators, brake lights, and wipers']],['Rego & Emergency Gear',['Confirm registration, CTP, insurance, and roadside assistance are current','Pack first-aid kit, drinking water, sunshade, and phone cable']]])],
  ['chk-13','Small Business Launch Checklist (AU)','ABN, business name, bank account, insurance, and invoicing',['abn','small business','startup','asic','gst','launch'],
   buildChecklist('Australian Small Business Launch Checklist','Setting up cleanly from day one',[
     ['Registrations & Structure',['Apply for ABN (free via abr.gov.au) and register ASIC business name if needed','Check GST registration threshold ($75k turnover) and PAYG withholding']],['Operations & Protection',['Open dedicated business bank account and set aside tax/super buffer','Arrange public liability / professional indemnity insurance','Set up ATO-compliant tax invoice template in FileWorks']]])],
  ['chk-14','NDIS Plan Reassessment Prep Checklist','Gather allied health reports, quotes, and impact statements early',['ndis','plan review','checklist','reports','ot','evidence'],
   buildChecklist('NDIS Plan Reassessment Preparation','Start 8–12 weeks before your plan reassessment date',[
     ['Evidence & Reports',['Confirm OT / physio / speech progress reports include clear hours & recommendations','Obtain written quotes for any assistive technology or home modifications']],['Participant & Carer Input',['Update Carer Impact Statement and Goal Progress Worksheet','Combine all reports into an indexed Space or clean PDF bundle']]])],
  ['chk-15','Deceased Estate Practical Admin Guide','Gentle, ordered checklist for immediate and follow-up tasks',['bereavement','estate','executor','funeral','admin','checklist'],
   buildChecklist('Practical Bereavement & Estate Admin Checklist','Take one step at a time and ask family/friends to share tasks',[
     ['First Days',['Contact close family, GP/hospital, and chosen funeral director','Locate Will, funeral wishes, and secure home/mail/pets']],['Following Weeks (Once Death Certificate Arrives)',['Use Australian Death Notification Service (deathnotification.gov.au) for banks/utilities','Notify Services Australia (Medicare/Centrelink), ATO, super funds, and insurers']]])],
  ['chk-16','Daily Deep-Work & Energy Planner','Time-blocked A4 day sheet with top 3 priorities and breaks',['daily planner','time blocking','focus','adhd friendly','priorities','tasks'],
   buildChecklist('Calm Daily Focus Sheet','Date: {{DATE_AU}} — Choose at most 3 must-do outcomes today',[
     ['Today’s Top 3 Outcomes',['Must-do 1 (most important when energy is freshest)','Must-do 2','Must-do 3']],['Quick Errands & Self-Care',['2-minute admin calls / messages','Lunch away from screen, water refill, and 15-minute walk']]])],
  ['chk-17','Spring Home Maintenance & Safety Audit','Smoke alarms, RCD test, gutters, filters, and pests',['home maintenance','smoke alarm','gutters','rcd','safety','seasonal'],
   buildChecklist('6-Monthly Home Safety & Maintenance Check','Property: {{ADDRESS}}',[
     ['Fire & Electrical Safety',['Test all photoelectric smoke alarms and clean dust with vacuum brush','Press "Test" button on switchboard RCD safety switches','Clean dryer lint filter and air-conditioner return filters']],['Water & Exterior',['Clear roof gutters and downpipes; check under sinks for drips','Check fire extinguisher / fire blanket expiry in kitchen']]])],
  ['chk-18','Meeting Preparation & Chairing Checklist','Ensure meetings have an agenda, decisions, and finish on time',['meeting','chair','agenda','minutes','governance','team'],
   buildChecklist('Effective Meeting Checklist','Meeting: [Title] · Date: {{DATE_AU}}',[
     ['Before the Meeting',['Circulate 1-page agenda and pre-reading 48 hours ahead','Confirm accessibility, video link, and note-taker']],['During & After',['Confirm quorum/apologies and restate decisions clearly before closing','Send action items (who + due date) within 24 hours']]])],
  ['chk-19','Document Scanning & Paper Declutter Plan','Turn paper piles into searchable, backed-up PDFs',['declutter','scanning','ocr','paperless','filing','organise'],
   buildChecklist('Paper-to-PDF Declutter Checklist','Use FileWorks New Scan (OCR) and Batch Organiser',[
     ['Sort into 3 Piles',['Keep physical original (birth/marriage certs, passports, Wills, property deeds)','Scan to searchable PDF then shred/recycle (bills, statements, warranties, medical)','Recycle immediately (junk mail, expired flyers)']],['File & Back Up',['Name files YYYY-MM-DD_Category_Topic.pdf','Deduplicate & zip archive via FileWorks Batch Organiser']]])],
  ['chk-20','Retirement & Pre-Retirement Readiness List','Superannuation, myGov/Age Pension check, concessions, and estate',['retirement','superannuation','age pension','seniors card','planning'],
   buildChecklist('Pre-Retirement Readiness Checklist','Review key Australian milestones and documents',[
     ['Super & Income',['Consolidate super accounts and verify binding death benefit nominations','Review super investment risk option and fee statement','Check Age Pension / Commonwealth Seniors Health Card eligibility']],['Legal & Lifestyle',['Ensure Will, Enduring Power of Attorney, and Advance Care Directive are current','Apply for State Seniors Card transport and utility concessions']]])]
].forEach(([id,title,sub,tags,html])=>add(id,'checklists-planners',title,sub,tags,'checklist',['fileworks','wattlewrite'],{html}));

/* ==================== 7. FINANCE & INVOICES (20) ==================== */
[
  ['fin-01','Australian Tax Invoice (GST Registered)','ATO-compliant Tax Invoice with ABN and 10% GST breakdown',['tax invoice','gst','abn','ato','billing','invoice'],
   buildFinance('TAX INVOICE','Invoice #',[['Professional Services — [Description]','1','0.00','0.00'],['Subtotal (ex GST)','','','0.00'],['GST (10%)','','','0.00']],'Payment due within 14 days to BSB [000-000] Account [00000000] ({{FULL_NAME}}). Please quote Invoice # as reference.')],
  ['fin-02','Invoice (No GST / Sole Trader Under $75k)','Clean Australian invoice stating "No GST has been charged"',['invoice','no gst','sole trader','freelance','abn','payment'],
   buildFinance('INVOICE (No GST Charged)','Invoice #',[['Service / Deliverable — [Description]','[Hours / Qty]','0.00','0.00']],'No GST has been charged (supplier not registered/required to be registered for GST). Pay via BSB [000-000] Acc [00000000] or PayID {{PHONE}}.')],
  ['fin-03','NDIS Support Worker / Provider Invoice','Includes NDIS participant number, line item code, and dates',['ndis invoice','plan manager','support item','line item','claiming'],
   buildFinance('NDIS SERVICE INVOICE','Invoice #',[['[Support Item Code e.g. 01_011_0107_1_1] — Assistance with Daily Life on [Date]','[Hours] hrs','$0.00','$0.00'],['Provider Travel / Non-Face-to-Face (if agreed)','[Qty]','$0.00','$0.00']],'Participant: [Name] · NDIS #: [43X XXX XXX]. GST-free supply under s38-38 GST Act. Remit to BSB [000-000] Acc [00000000].')],
  ['fin-04','Formal Quote & Cost Estimate','Itemised 30-day quote with inclusions, exclusions, and acceptance',['quote','estimate','pricing','proposal','trades','client'],
   buildFinance('QUOTATION / COST ESTIMATE','Quote #',[['Scope Item 1 — [Labour & Materials]','1','0.00','0.00'],['Scope Item 2 — [Optional Add-on]','1','0.00','0.00']],'Quote valid for 30 days from {{DATE_AU}}. Reply in writing or sign below to accept and schedule work.')],
  ['fin-05','Payment Receipt & Paid Confirmation','Official receipt confirming payment received in full',['receipt','paid','payment confirmation','proof of purchase'],
   buildFinance('PAYMENT RECEIPT — PAID IN FULL','Receipt #',[['Payment received for [Invoice # / Item Description]','1','0.00','0.00']],'Received with thanks on {{DATE_AU}} via [Bank Transfer / PayID / Card / Cash]. Balance remaining: $0.00 AUD.')],
  ['fin-06','Statement of Account / Overdue Reminder','Polite summary of open and overdue invoices',['overdue','statement','payment reminder','accounts receivable'],
   buildFinance('STATEMENT OF ACCOUNT','Account Ref',[['Invoice #[001] dated [Date] (Due [Due Date])','Overdue','0.00','0.00'],['Invoice #[002] dated [Date] (Current)','Current','0.00','0.00']],'If payment has crossed in the post/transfer today, please disregard. Otherwise please remit overdue balance within 7 days.')],
  ['fin-07','Household Monthly Budget Planner','Track Australian fortnightly/monthly income, bills, and savings',['budget','household','fortnightly','cost of living','bills','savings'],
   buildFinance('Household Monthly Budget','Budget Month',[['Net Income (Wages / Pension / Payments)','Month','—','$0.00'],['Housing, Rates, Strata / Rent','Month','—','$0.00'],['Groceries, Utilities, Transport & Health','Month','—','$0.00'],['Buffer / Emergency Savings','Month','—','$0.00']],'Tip: Align automated transfers with fortnightly paydays so bill buckets stay funded effortlessly.')],
  ['fin-08','ATO Work-From-Home & Expense Log','Diary of WFH hours and work-related tax deductions',['wfh','ato','tax diary','hours log','deductions','home office'],
   buildFinance('Work-From-Home Hours & Deduction Log','Financial Year',[['WFH Hours Logged — [Month / Period]','[Hours] hrs','$0.70/hr ref','Record'],['Equipment / Stationery / Software Receipt','1 item','$0.00','$0.00']],'Keep electricity/internet bills and itemised tax receipts alongside this log for myTax or your registered tax agent.')],
  ['fin-09','Vehicle Logbook & Cents-Per-Km Record','Track business/support trips with odometer and purpose',['car logbook','kilometres','ato','odometer','travel claim'],
   buildFinance('Work & Support Vehicle Trip Log','Vehicle Rego',[['[Date] — [Start Suburb] to [Destination] (Purpose: [Client/Site])','[km] km','Odo: [Start–End]','$0.00']],'ATO cents-per-km method allows up to 5,000 business km per car with a clear diary of work-related trips.')],
  ['fin-10','Statement by a Supplier (No ABN Hobby)','Record details when supplying goods/services as a private hobby',['no abn','statement by a supplier','hobby','withholding'],
   buildFinance('Private / Hobby Supply Invoice Summary','Ref #',[['Private / Hobby Supply — [Description]','1','0.00','0.00']],'Note: Attach official ATO "Statement by a supplier" form where an ABN is not quoted so 47% PAYG withholding does not apply.')],
  ['fin-11','Credit Note / Refund Adjustment','Issue a formal credit adjustment against a prior invoice',['credit note','refund','adjustment','gst','accounting'],
   buildFinance('CREDIT NOTE / ADJUSTMENT','Credit Note #',[['Credit adjustment against Invoice #[Original Invoice] — [Reason]','-1','0.00','-0.00']],'This credit may be applied to your next invoice or refunded directly to your nominated Australian bank account.')],
  ['fin-12','Rental Ledger & Rent Payment Receipt','Track rent dates, periods paid, and receipt numbers',['rent receipt','rental ledger','tenancy','landlord','payment log'],
   buildFinance('Residential Rent Payment Receipt & Ledger','Tenancy Ref',[['Rent for {{ADDRESS}} — Period [From Date] to [To Date]','2 weeks','$0.00','$0.00']],'Paid by [Tenant Name] via [Method] on {{DATE_AU}}. Paid-to date updated accordingly.')],
  ['fin-13','Club / Community Treasurer Cash Sheet','Simple float, takings, expenses, and two-person count',['treasurer','cash count','float','club','fundraiser','reconciliation'],
   buildFinance('Event Takings & Float Reconciliation','Event Ref',[['Opening Cash Float','Start','—','$0.00'],['Gross Cash & EFTPOS Takings','Counted','—','$0.00'],['Less Approved Cash Expenses (Receipts Attached)','Less','—','-$0.00']],'Counted and verified jointly by 1) {{FULL_NAME}} and 2) [Second Counter Name] before banking.')],
  ['fin-14','Purchase Order (PO) Request','Approve supplier purchases before ordering',['purchase order','po','procurement','supplier','approval'],
   buildFinance('PURCHASE ORDER','PO #',[['[Item / SKU] — [Specification]','[Qty]','$0.00','$0.00'],['Delivery to {{ADDRESS}}','1','$0.00','$0.00']],'Please quote this PO # on your Tax Invoice and send to {{EMAIL}}.')],
  ['fin-15','Petty Cash Voucher & Log','Track small office or club cash disbursements',['petty cash','voucher','receipts','office','club'],
   buildFinance('Petty Cash Reconciliation Sheet','Float Ref',[['Opening Petty Cash Balance','Start','—','$100.00'],['[Date] — [Milk / Postage / Supplies] (Receipt #1)','1','$0.00','-$0.00']],'Physical cash in tin + receipts total must equal approved float amount.')],
  ['fin-16','Bill Calendar & Subscription Audit','Spot unused renewals and map annual bills across 12 months',['subscriptions','bills','audit','save money','renewals','insurance'],
   buildFinance('Annual Bills & Subscription Audit','Review Date',[['Council Rates / Water / Rego / Insurances','Annual','—','$0.00'],['Internet, Mobile & Streaming Subscriptions','Monthly','—','$0.00']],'Mark each row: Keep · Negotiate better rate · Cancel.')],
  ['fin-17','Grant Budget & Acquittal Worksheet','Plan and acquit community, arts, or local council grants',['grant','acquittal','funding','community','council','budget'],
   buildFinance('Grant Budget & Expenditure Acquittal','Grant ID',[['Grant Income Received from [Funding Body]','Grant','—','$0.00'],['Approved Project Costs (Venue, Materials, Facilitators)','Actual','—','$0.00']],'Attach copies of all tax invoices and event photos for grant acquittal sign-off.')],
  ['fin-18','Split Group Trip / Shared Expense Sheet','Track who paid what on family holidays or group gifts',['group expenses','split bills','holiday','family','reimburse'],
   buildFinance('Shared Group Expense Tracker','Trip / Event',[['[Accommodation / Groceries / Fuel] — Paid by {{FULL_NAME}}','Shared','$0.00','$0.00'],['[Activity / Dinner] — Paid by [Name]','Shared','$0.00','$0.00']],'Settle net difference via PayID at end of trip.')],
  ['fin-19','Asset & Home Contents Inventory','Valuation register for insurance cover and serial numbers',['home contents','insurance inventory','valuables','serial numbers','assets'],
   buildFinance('Home Contents & Valuables Inventory','Policy Ref',[['[Appliance / Laptop / Bike / Jewellery] — Serial #[Number]','Purchased [Yr]','Receipt saved','$0.00']],'Store a copy of this inventory + photos in Google Drive / off-site in case of fire or theft claim.')],
  ['fin-20','Debt Snowball & Repayment Tracker','Clear visual plan to pay down cards or loans faster',['debt payoff','snowball','loans','credit card','financial wellbeing'],
   buildFinance('Debt Repayment Priority Plan','As at {{DATE_AU}}',[['Balance 1 — [Card/Loan] (Rate: [X]%)','Min $[0]','Extra $[0]','$0.00'],['Balance 2 — [Card/Loan] (Rate: [X]%)','Min $[0]','Roll-over','$0.00']],'Free confidential help is always available via the National Debt Helpline on 1800 007 007.')]
].forEach(([id,title,sub,tags,html])=>add(id,'finance-invoices',title,sub,tags,'table',['fileworks','wattlewrite'],{html}));

/* ==================== 8. BUSINESS & REPORTS (20) ==================== */
[
  ['biz-01','Meeting Minutes & Action Register','Clean governance minutes with decisions, owners, and due dates',['minutes','meeting','actions','governance','committee','board'],
   buildReport('Meeting Minutes & Action Register','Record of decisions and assigned actions from meeting held on {{DATE_AU}}.',[['Attendees','{{FULL_NAME}}, [Names]'],['Apologies','[Names]'],['Next Meeting','[Date & Time]']],[['Key Discussions & Resolutions','Summarise motions moved, decisions agreed, and key context.'],['Action Items','1. [Action] — Owner: [Name] — Due: [Date]\n2. [Action] — Owner: [Name] — Due: [Date]']])],
  ['biz-02','One-Page Project Brief','Align goals, scope, timeline, budget, and stakeholders on 1 A4 page',['project brief','charter','scope','milestones','stakeholders'],
   buildReport('One-Page Project Brief','Clear alignment before kicking off [Project Name].',[['Sponsor / Lead','{{FULL_NAME}}'],['Target Delivery','[Date]'],['Budget','$[Amount] AUD']],[['Problem & Desired Outcome','What user or operational need are we solving, and how will we measure success?'],['Scope (In & Out) & Milestones','List core deliverables included, explicit exclusions, and 3 key milestone dates.']])],
  ['biz-03','Weekly / Monthly Status Report','RAG status (Green/Amber/Red), wins, blockers, and next steps',['status report','weekly update','rag','progress','management'],
   buildReport('Project & Operations Status Update','Reporting period ending {{DATE_AU}}.',[['Overall Health','GREEN / AMBER'],['Schedule','On track'],['Risks / Blockers','[None / 1 item]']],[['Completed This Period','Bullet key deliverables shipped and milestones met.'],['Priorities & Decisions Needed Next Period','Highlight upcoming tasks and any leadership unblocking required.']])],
  ['biz-04','Standard Operating Procedure (SOP)','Repeatable step-by-step workplace procedure with version control',['sop','procedure','manual','operations','quality','training'],
   buildReport('Standard Operating Procedure (SOP)','Documented process to ensure safe, consistent quality every time.',[['Document ID','SOP-001 (v1.0)'],['Process Owner','{{FULL_NAME}}'],['Review Cycle','Annual']],[['Prerequisites & Safety','Tools, permissions, and WHS precautions required before starting.'],['Step-by-Step Procedure','1. Step one\n2. Step two\n3. Quality check and record filing.']])],
  ['biz-05','Risk Assessment & SWMS Worksheet','Identify workplace/event hazards, likelihood, and controls',['risk assessment','swms','whs','hazards','controls','safety'],
   buildReport('Risk Assessment & Control Register','Site / Activity assessed at {{ADDRESS}} on {{DATE_AU}}.',[['Activity','[Task / Event]'],['Initial Risk','Medium / High'],['Residual Risk','Low (with controls)']],[['Identified Hazards & Hierarchy of Controls','List each hazard, who may be harmed, practical control measures (Eliminate, Substitute, Isolate, Engineering, Admin, PPE), and responsible person.']])],
  ['biz-06','Executive Briefing Note','1-page decision brief with options and clear recommendation',['briefing note','exec brief','decision','recommendation','policy'],
   buildReport('Executive Decision Brief','Concise briefing for approval on [Topic].',[['Prepared For','[Decision Maker]'],['Action Required','Approve Option B by [Date]'],['Financial Impact','$[Amount] AUD']],[['Background & Options Considered','Compare Option A (Status quo), Option B (Recommended), and Option C with pros, cons, and risks.'],['Recommendation','Approve Option B and authorise next implementation steps.']])],
  ['biz-07','Post-Incident / Project Retrospective','Blameless review of what worked, what didn’t, and fixes',['retrospective','post mortem','lessons learned','continuous improvement'],
   buildReport('Blameless Retrospective & Lessons Learned','Reviewing [Project / Incident] held on {{DATE_AU}}.',[['Facilitator','{{FULL_NAME}}'],['Outcome','Completed'],['Follow-up Actions','3 actions logged']],[['What Went Well','Practices, teamwork, and safeguards worth keeping.'],['Where Friction Occurred & Preventative Fixes','Root causes (systems, not blame) and concrete improvements with owners.']])],
  ['biz-08','Business Plan (Lean One-Page)','Customers, value proposition, channels, costs, and revenue',['business plan','lean canvas','strategy','small business','startup'],
   buildReport('One-Page Business Plan','Practical roadmap for [Business / Service Name].',[['Founder','{{FULL_NAME}}'],['Target Market','[Australian customer segment]'],['Break-even Target','[Units/Month]']],[['Value Proposition & Differentiation','Why customers choose us and the concrete problem we solve.'],['Channels, Pricing & 90-Day Goals','How customers find us, unit economics, and immediate priorities.']])],
  ['biz-09','Vendor / Quote Comparison Matrix','Compare 3 quotes objectively across price, quality, and warranty',['quote comparison','procurement','vendors','evaluation','matrix'],
   buildReport('Supplier & Quote Evaluation Matrix','Comparing quotes received for [Goods / Works].',[['Quote A — [Vendor]','$[Amount]','[Lead time / Warranty]'],['Quote B — [Vendor]','$[Amount]','[Lead time / Warranty]'],['Quote C — [Vendor]','$[Amount]','[Lead time / Warranty]']],[['Value-for-Money Recommendation','Document why the preferred supplier offers the best overall value, reliability, and ABN/insurance compliance.']])],
  ['biz-10','Privacy Policy (Australian Small Org)','Plain-English Australian Privacy Principles summary',['privacy policy','australian privacy principles','oaic','website','data'],
   buildReport('Privacy Collection & Handling Statement','How we protect personal information in line with the Privacy Act 1988 (Cth).',[['Organisation','[Business / Group Name]'],['Privacy Contact','{{FULL_NAME}} ({{EMAIL}})'],['Effective Date','{{DATE_AU}}']],[['What We Collect & Why','We collect only the contact and service details needed to deliver your requested services and meet Australian legal obligations.'],['Storage, Access & Complaints','Data is stored securely; contact {{EMAIL}} to access/correct your details or raise a privacy concern.']])],
  ['biz-11','Staff 1-on-1 & Coaching Check-In','Supportive fortnightly check-in covering wellbeing, wins, and growth',['1 on 1','coaching','manager','supervision','team','wellbeing'],
   buildReport('1-on-1 Check-In Notes','Confidential catch-up on {{DATE_AU}}.',[['Team Member','[Name]'],['Lead / Supervisor','{{FULL_NAME}}'],['Next Check-In','[Date]']],[['Wellbeing, Workload & Wins','How is energy and workload feeling this fortnight? Recent wins to celebrate.'],['Support Needed & Career Growth','Blockers to clear and learning opportunities ahead.']])],
  ['biz-12','Media Release (Australian Press Format)','Immediate-release announcement with quotes and media contact',['media release','press release','pr','announcement','community','news'],
   buildReport('MEDIA RELEASE — FOR IMMEDIATE RELEASE','[Compelling Headline Summarising Local Impact]',[['Release Date','{{DATE_AU}}'],['Location','[City/Suburb, STATE]'],['Media Contact','{{FULL_NAME}} · {{PHONE}} · {{EMAIL}}']],[['Lead & Key Facts','Who, what, when, where, and why it matters to the local Australian community.'],['Quote & Background','"Direct quote in natural conversational Australian English," said {{FULL_NAME}}. ENDS.']])],
  ['biz-13','Case Study / Client Success Story','Challenge, solution, and measurable results',['case study','portfolio','testimonial','results','marketing'],
   buildReport('Project Case Study','How [Client / Community Group] achieved [Key Outcome].',[['Sector','[Industry]'],['Timeframe','[Weeks/Months]'],['Headline Result','[Quantified improvement]']],[['The Challenge','Describe the starting pain point and constraints.'],['The Approach & Outcome','Practical solution delivered and verified benefits achieved.']])],
  ['biz-14','Change Log & Release Notes','Clear user-facing summary of new features, fixes, and security',['release notes','changelog','software','product','update'],
   buildReport('Release Notes — Version [X.Y.Z]','Published {{DATE_AU}} by {{FULL_NAME}}.',[['Release','v[X.Y.Z]'],['Compatibility','Web, Android & Windows'],['Migration Needed','None']],[['What’s New','Highlight user-visible improvements in plain Australian English.'],['Fixes, Accessibility & Security','List bug fixes, tap-target/contrast improvements, and security hardening.']])],
  ['biz-15','Stakeholder Communication Plan','Map audiences, messages, channels, and timing',['stakeholders','comms plan','change management','engagement'],
   buildReport('Stakeholder Engagement & Comms Plan','Ensuring timely, clear updates for [Initiative].',[['Audience 1 — Clients/Users','Plain-English email & FAQ','[Owner / Date]'],['Audience 2 — Team/Partners','Briefing & Q&A','[Owner / Date]']],[['Key Messages & Feedback Loop','Core messages to keep consistent and how questions are answered.']])],
  ['biz-16','Internal Audit & Compliance Review','Verify licences, insurances, records, and safety checks',['audit','compliance','governance','quality','licences'],
   buildReport('Internal Compliance & Quality Review','Periodic self-audit completed on {{DATE_AU}}.',[['Reviewer','{{FULL_NAME}}'],['Scope','WHS, Privacy, Insurances & Records'],['Findings','[0 Critical / X Minor]']],[['Summary of Checks & Corrective Actions','Document verified controls and any minor remediation items with due dates.']])],
  ['biz-17','Annual President / Director Report','Warm annual summary for incorporated associations, clubs, or boards',['annual report','agm','president report','nonprofit','club'],
   buildReport('Annual Overview Report','Presented at the Annual General Meeting on {{DATE_AU}}.',[['Prepared By','{{FULL_NAME}}'],['Year Reviewed','2025–2026'],['Membership / Reach','[Count]']],[['Year in Review & Highlights','Celebrate milestones, community impact, and volunteer contributions.'],['Financial Stewardship & Year Ahead','Summarise sustainability and priorities for the coming year.']])],
  ['biz-18','Training Needs & Skills Matrix','Map team capabilities, mandatory certificates, and renewals',['skills matrix','training','certificates','first aid','hr'],
   buildReport('Team Skills & Mandatory Certificate Matrix','Updated {{DATE_AU}}.',[['First Aid & CPR','Current / Renewal date','All field staff'],['WWCC / NDIS Screening','Verified','All client-facing staff'],['Cyber & Privacy Refresher','Completed','All team']],[['Upcoming Renewals & Coaching Plan','List certificates expiring in the next 90 days.']])],
  ['biz-19','Business Continuity & Outage Plan','Keep operating smoothly when internet, power, or systems drop',['bcp','disaster recovery','outage','offline','continuity'],
   buildReport('Business Continuity & Offline Operations Plan','Practical fallback procedures for {{ADDRESS}}.',[['Coordinator','{{FULL_NAME}} ({{PHONE}})'],['Critical Offline Tools','FileWorks offline HTML/APK + printed contacts'],['RTO Target','< 2 hours']],[['Immediate Outage Steps','Switch to offline workflows, notify key contacts via mobile, and sync once connectivity returns.']])],
  ['biz-20','Handover Document (Leaving Role / Leave)','Everything a colleague needs to cover your role smoothly',['handover','annual leave','role transition','documentation','continuity'],
   buildReport('Role & Leave Handover Guide','Prepared by {{FULL_NAME}} covering [Dates / Transition].',[['Primary Cover','[Colleague Name]'],['Escalation Contact','[Manager Name]'],['Key Folder / Space','[Location]']],[['Recurring Tasks & Deadlines','List daily/weekly responsibilities and exact due dates.'],['Active Projects & Key Contacts','Current status and stakeholder phone/email details.']])]
].forEach(([id,title,sub,tags,html])=>add(id,'business-reports',title,sub,tags,'document',['fileworks','wattlewrite'],{html}));

/* ==================== 9. EDUCATION & GUIDES (20) ==================== */
[
  ['edu-01','Lesson Plan (Australian Curriculum)','Learning intention, success criteria, differentiation, and reflection',['lesson plan','teaching','australian curriculum','classroom','school'],
   buildGuide('Classroom Lesson Plan','Year Level / Subject: [Year & Learning Area] — Duration: [50 mins]',['Hook & Learning Intention (5 mins): Connect to prior knowledge and state clear goal','Explicit Teaching & Worked Example (15 mins): Model concept step-by-step','Guided & Independent Practice (20 mins): Collaborative task with extension & scaffolding','Plenary & Exit Ticket (10 mins): Check understanding against success criteria'],['Curriculum code alignment: [AC9...]','Adjustments included for diverse and neurodivergent learners'])],
  ['edu-02','Cornell Study & Lecture Notes','Cue column, structured summary notes, and active recall review',['study notes','cornell','university','tafe','exam','revision'],
   buildGuide('Structured Study & Revision Sheet','Topic: [Subject / Module] — Date: {{DATE_AU}}',['Key Concepts & Definitions: Write core ideas in your own words','Worked Examples / Case Authorities: Step through 2 concrete problems','Self-Test Questions: Turn headings into active-recall quiz prompts','3-Sentence Summary: Condense the entire topic at the bottom'],['Review after 24 hours, 7 days, and 21 days for long-term retention'])],
  ['edu-03','How-To Tech Guide for Family & Seniors','Large, jargon-free step-by-step instructions for relatives',['seniors','family tech','how to','phone guide','plain english','accessibility'],
   buildGuide('Simple Step-by-Step Device Guide','Written in plain Australian English with zero jargon for [Device / Task]',['Tap the icon shown on the Home screen (take your time — nothing can break!)','Follow the 3 numbered buttons in order','If an unexpected pop-up asks for money or passwords, close it and call {{FULL_NAME}} on {{PHONE}}'],['Never share SMS security codes with anyone calling unexpectedly'])],
  ['edu-04','Book / Article Critical Summary','Thesis, key arguments, evidence quality, and practical takeaways',['book review','literature review','article summary','reading','research'],
   buildGuide('Reading & Critical Summary Sheet','Source: [Title, Author, Year]',['Core Thesis: What main question or claim does the author make?','3 Key Arguments & Evidence: Summarise strongest supporting points','Limitations / Gaps: Note assumptions, bias, or Australian context differences','Practical Application: How does this inform my project or practice?'],['Record exact page numbers alongside direct quotes'])],
  ['edu-05','Individual Learning Plan (ILP / IEP)','Student strengths, adjustments, and measurable term goals',['ilp','iep','learning support','school','adjustments','nccd'],
   buildGuide('Individual Learning & Support Plan','Student: [Name] · Year: [Level] · Review Date: [Date]',['Strengths & Interests: Celebrate what engages and motivates the student','Classroom Adjustments: Visual schedules, chunked instructions, quiet break card, assistive tech','SMART Term Goals: 2–3 achievable literacy, numeracy, or social-emotional goals','Home–School Check-in: Shared communication with family ({{FULL_NAME}})'],['Aligned with NCCD evidence and positive strengths-based language'])],
  ['edu-06','Essay & Assignment Planner','Break word counts into clear sections with citations',['essay','assignment','academic writing','structure','referencing'],
   buildGuide('Essay & Report Structure Planner','Question: [Assignment Prompt] · Word Target: [1,500 words] · Due: [Date]',['Introduction (10%): Context, clear thesis statement, and roadmap','Body Paragraph 1–3 (75%): Topic sentence, evidence/citation, analysis, link back','Conclusion (15%): Synthesise findings without introducing new sources','Final Polish: Run Australian English spellcheck and verify APA/Harvard references'],['Save versioned drafts in FileWorks before submission'])],
  ['edu-07','Workshop Facilitator Run-Sheet','Minute-by-minute timing, materials, and group activities',['facilitator','run sheet','workshop','training','agenda'],
   buildGuide('Workshop Facilitator Run-Sheet','Session: [Title] · Length: [90 mins] · Facilitator: {{FULL_NAME}}',['00:00 — Welcome, Acknowledgement of Country & housekeeping','00:10 — Warm-up & participant goals','00:25 — Core Activity 1 + small-group practice','01:05 — Action planning, Q&A & feedback form'],['Build in a 10-minute buffer and movement/tea break'])],
  ['edu-08','Acknowledgement of Country Guide','Respectful guide for meetings, events, and documents',['acknowledgement of country','first nations','welcome','events','protocol'],
   buildGuide('Acknowledgement of Country — Event & Document Guide','Customise respectfully with the Traditional Custodians of your local Country',['Identify the Traditional Custodians of the land where you are meeting (e.g. via AIATSIS map or local land council)','Example wording: "I would like to acknowledge the Traditional Custodians of the land on which we meet today, [Nation/People], and pay my respects to Elders past and present."','Connect genuinely to caring for Country, community, and learning together'],['Check local Aboriginal Land Council guidance for specific Nation spellings'])],
  ['edu-09','Scam Spotting & Safe Banking Guide','Practical Australian scam-defence reference sheet (Scamwatch)',['scams','scamwatch','phishing','payid','banking','cyber safety'],
   buildGuide('Spotting & Stopping Scams (Australian Guide)','Keep beside your computer or share with family members',['Stop: Urgent texts/calls claiming to be myGov, ATO, Australia Post, banks, or road tolls with links are almost always scams','Check: Hang up and call the organisation back using the official number on your card or statement','Protect: If money or details were shared, contact your bank immediately and call IDCARE on 1800 595 160'],['Report scams at scamwatch.gov.au to help protect others'])],
  ['edu-10','Plain-English Medical / Legal Jargon Translator','Worksheet to record plain-English meanings during complex meetings',['plain english','jargon','advocacy','questions','appointments'],
   buildGuide('Jargon-to-Plain-English Notes Sheet','Use during specialist, NDIS, legal, or financial appointments',['Term or Acronym Heard: Write down unfamiliar terms without hesitation','Ask: "Could you explain what that means for us day-to-day in plain English?"','What Do We Need to Do Next, and By When?','Who Can We Call ({{PHONE}} / {{EMAIL}}) If Questions Come Up Later?'],['You always have the right to clear, understandable information'])],
  ['edu-11','Science / Practical Lab Report','Aim, hypothesis, materials, method, results, and discussion',['science','lab report','stem','experiment','school','uni'],
   buildGuide('Practical Investigation & Lab Report','Experiment: [Title] · Researcher: {{FULL_NAME}} · Date: {{DATE_AU}}',['Aim & Testable Hypothesis: Predict relationship between independent and dependent variables','Materials, Risk Check & Method: Numbered reproducible steps','Results Table & Observations: Record units clearly','Discussion & Conclusion: Explain patterns, sources of error, and whether hypothesis was supported'],['Use SI metric units throughout'])],
  ['edu-12','Speech & Presentation Cue Sheet','Opening hook, 3 key messages, signposts, and calm delivery cues',['speech','presentation','public speaking','toast','keynote'],
   buildGuide('Presentation & Speech Cue Sheet','Topic: [Title] · Time Limit: [5 minutes]',['Opening (45s): Warm greeting and 1 story or question that matters to the audience','Point 1, 2 & 3 (3.5 mins): One clear headline + one concrete example each','Close (45s): Memorable takeaway and clear call to action'],['Mark "[PAUSE & BREATHE]" between sections; print in 14pt for easy glancing'])],
  ['edu-13','Family Recipe & Heritage Card','Preserve treasured family recipes in metric Australian measures',['recipe','cooking','family history','baking','metric','kitchen'],
   buildGuide('Family Recipe Sheet — [Dish Name]','From the kitchen of {{FULL_NAME}} · Prep: [15m] · Cook: [30m] · Serves: [4]',['Ingredients (Australian metric: mL, g, 20 mL tablespoon): List in order of use','Step 1: Preparation and oven temperature (°C fan-forced / conventional)','Step 2: Combining and cooking cues','Serving & Storage Notes: Freezer suitability and family story behind this dish'],['Note easy gluten-free / dairy-free swaps at the bottom'])],
  ['edu-14','Onboarding Buddy Guide for New Starters','Warm first-week welcome sheet for new staff or volunteers',['onboarding','new starter','buddy','induction','welcome','workplace'],
   buildGuide('Welcome & First-Week Buddy Guide','Welcoming [New Starter Name] — Buddy: {{FULL_NAME}} ({{EMAIL}})',['Day 1: Workspace setup, amenities tour, emergency exits, and relaxed team coffee','Days 2–3: Shadow core workflows and walk through key folders/templates','Day 5: Informal Friday check-in to answer questions and celebrate week one'],['No question is too small — ask early and often'])],
  ['edu-15','Oral History & Family Interview Guide','Thoughtful prompts to record elders’ life stories',['family history','oral history','grandparents','interview','memoir'],
   buildGuide('Family Story & Oral History Prompts','Interview with [Name] recorded by {{FULL_NAME}} on {{DATE_AU}}',['Childhood & Home: Earliest memories, favourite games, school days, and neighbourhood','Turning Points: First job, travels, moving to Australia / across regions, lifelong friendships','Wisdom & Traditions: Favourite sayings, recipes, and advice for younger generations'],['Tip: Use FileWorks Dictate Note or Read Aloud to review transcripts together'])],
  ['edu-16','Vegetable & Native Garden Seasonal Guide','Planting notes, watering schedule, and soil care for AU climates',['gardening','veggie patch','australian natives','seasonal','compost'],
   buildGuide('Seasonal Garden & Planting Log','Garden at {{ADDRESS}} — Climate Zone: [Temperate / Subtropical / Arid / Cool]',['This Season’s Plantings: Record seed/seedling varieties, bed location, and date planted','Soil & Mulch: Compost, worm castings, and deep mulching before summer heat','Watering & Harvest Notes: Council water-wise times and best-performing crops'],['Include local flowering natives to support Australian pollinators'])],
  ['edu-17','Reading Log & Literacy Tracker','Track books read, favourite moments, and new vocabulary',['reading log','books','literacy','premiers reading challenge','library'],
   buildGuide('Reading Log & Book Notes','Reader: {{FULL_NAME}} · Started {{DATE_AU}}',['Book 1: Title, Author, Date Finished & 5-Star Rating','Favourite Character or Idea Learned','Book 2: Title, Author, Date Finished & 5-Star Rating','Next Books to Borrow from Local Library'],['Great for Premier’s Reading Challenge or personal annual goals'])],
  ['edu-18','First-Time Renting Guide (Young Adults)','Inspection tips, bond lodgement, rights, and budget basics',['first rental','moving out','young adults','bond','tenancy','life skills'],
   buildGuide('First-Time Renter Practical Guide','Essential steps for renting confidently in Australia',['Before Applying: Prepare 100 points of ID, payslips/income proof, and rental budget (<30% income ideal)','Bond & Lease: Ensure bond is lodged with the official State/Territory Rental Bond Authority (never cash without receipt)','Entry Condition Report: Take 50+ dated photos within the statutory window and return signed copy'],['Know your State Tenants’ Union free advice line'])],
  ['edu-19','Accessible Document Publishing Guide','Checklist for readable fonts, headings, alt text, and tagged PDFs',['accessibility','wcag','plain english','headings','screen reader','inclusive'],
   buildGuide('Creating Accessible Documents & PDFs','Make every document easy to read on mobile and screen readers',['Use real Heading 1 / Heading 2 styles rather than just bold text','Keep body text >= 11–12pt with strong colour contrast and generous spacing','Write descriptive link text and plain Australian English sentences','Test in FileWorks Liquid Mode and Read Aloud before sharing'],['Accessible documents help everyone, especially on mobile screens'])],
  ['edu-20','Exam Revision Timetable & Wellbeing Plan','Balanced 4-week study schedule with sleep and practice papers',['exam','hsc','vce','qce','atar','uni exams','study timetable'],
   buildGuide('4-Week Exam Revision Plan','Student: {{FULL_NAME}} · Exam Period: [Dates]',['Week 1–2: Audit syllabus topics (Green = confident, Amber = practise, Red = ask teacher)','Week 3: Timed past-paper sections under exam conditions','Week 4: Light summary review, pack clear pencil case, protect 8 hours sleep'],['Short 45-minute focused blocks beat late-night cramming every time'])]
].forEach(([id,title,sub,tags,html])=>add(id,'education-guides',title,sub,tags,'guide',['fileworks','wattlewrite'],{html}));

/* ==================== 10. AI SPACES & IRIS PROMPTS (20) ==================== */
[
  ['ai-01','Executive Summary Across Selected Files','Concise Australian English bullet summary citing each filename',['summarise','executive summary','spaces','overview','bullets','ai'],
   'Summarise all selected documents in clear Australian English for {{FULL_NAME}} (as at {{DATE_AU}}). Group key takeaways by theme, cite the exact filename for every fact, and list any action items or deadlines at the end.'],
  ['ai-02','Compare Two Contracts or Quotes','Spot differences in price, exclusions, dates, and risks',['compare','contracts','quotes','differences','exclusions','review'],
   'Compare the selected documents side-by-side in Australian English. Highlight shared terms, price/fee differences (in AUD), exclusions, notice periods, warranty terms, and any clauses {{FULL_NAME}} should clarify before signing.'],
  ['ai-03','NDIS Evidence Synthesiser','Combine allied health reports into plan-reassessment evidence',['ndis','allied health','ot','evidence','plan review','functional impact'],
   'Review all selected clinical and NDIS documents for {{FULL_NAME}}. Synthesise functional impacts across daily living domains, map recommended therapy/support hours with filename citations, and flag any gaps before plan reassessment.'],
  ['ai-04','Extract All Dates, Deadlines & Renewal Reminders','Chronological timeline of dates across every file in Space',['dates','deadlines','timeline','calendar','renewals','reminders'],
   'Extract every date, deadline, expiry, and renewal window mentioned across the selected files (relative to {{DATE_AU}}). Present them in chronological Australian date order (DD MMM YYYY) with filename and required action.'],
  ['ai-05','Plain-English Jargon Explainer','Translate dense legal, medical, or government PDFs into plain English',['plain english','simplify','explain','legal','medical','government'],
   'Explain the selected document(s) in calm, plain Australian English suitable for sharing with family. Avoid jargon, define technical terms simply, and list the 5 most important things {{FULL_NAME}} needs to know or do.'],
  ['ai-06','Invoice & Expense Table Extractor','Pull supplier, ABN, date, GST, and AUD totals across receipts',['invoices','receipts','gst','abn','expenses','eofy','tax'],
   'Extract all invoice and receipt figures from the selected files into a clean summary list: Date, Supplier, ABN (if shown), Description, GST (AUD), and Total (AUD), plus a grand total and any duplicate invoice warnings.'],
  ['ai-07','Draft Formal Reply Letter from Space Files','Draft an Australian formal response citing facts from selected PDFs',['reply','draft letter','correspondence','response','iris'],
   'Using the facts, dates, and reference numbers in the selected files, draft a polite, firm Australian English letter from {{FULL_NAME}} ({{ADDRESS}}, {{PHONE}}, {{EMAIL}}) dated {{DATE_AU}} addressing the key issues and requesting written confirmation.'],
  ['ai-08','Action Items & Owner Checklist Extractor','Turn meeting notes and reports into a ticked action list',['action items','tasks','checklist','meetings','owners','follow up'],
   'Scan all selected meeting notes and reports to extract every commitment, task, and open question. Group them by owner, note due dates, and highlight any overdue or unassigned items.'],
  ['ai-09','Lease & Tenancy Clause Reviewer','Check bond, rent increases, repair duties, and break-lease terms',['lease','tenancy','rental','clauses','bond','tenant'],
   'Review the selected residential tenancy document(s) in plain Australian English. Summarise rent amount/frequency, bond, special conditions, maintenance contact rules, and break-lease or renewal notice periods to double-check against state tenancy rules.'],
  ['ai-10','Resume vs Job Ad Alignment Coach','Compare CV against job ad and suggest targeted improvements',['resume','job ad','selection criteria','ats','tailor cv','career'],
   'Compare the selected resume/CV against the job description. List matching strengths, missing keywords or selection criteria, and suggest 5 concrete Australian English bullet improvements using measurable outcomes.'],
  ['ai-11','Insurance PDS Cover & Exclusions Check','Check what is covered, excesses, waiting periods, and caps',['insurance','pds','exclusions','excess','flood','storm','policy'],
   'Examine the selected Product Disclosure Statement (PDS) or policy schedule. Summarise key insured events, dollar sub-limits, standard and special excesses, waiting periods, and major exclusions to verify.'],
  ['ai-12','Medical Results & Appointment Questions Prep','Prepare thoughtful GP/specialist questions from reports',['medical','gp questions','specialist','reports','health literacy'],
   'Based on the selected health letters or reports (without giving medical diagnosis), summarise the stated findings in plain English and draft 6 practical questions {{FULL_NAME}} can ask their GP or specialist at the next appointment.'],
  ['ai-13','Contradictions & Consistency Checker','Find mismatched numbers, dates, or names across multiple drafts',['contradictions','proofread','consistency','audit','numbers','qa'],
   'Audit all selected files for internal inconsistencies: mismatched dates, differing dollar totals, spelling variations of names, broken cross-references, or conflicting statements. Cite exact filenames for each discrepancy.'],
  ['ai-14','Study Flashcards & Quiz Generator','Turn lecture PDFs and notes into active-recall Q&A pairs',['study','flashcards','quiz','exam prep','revision','questions'],
   'Create 12 active-recall study questions and concise model answers in Australian English from the selected study notes/PDFs, progressing from core definitions to applied scenario questions.'],
  ['ai-15','Grant or Tender Compliance Check','Verify draft application against guidelines and word limits',['grant','tender','compliance','criteria','funding','checklist'],
   'Compare our draft application against the selected grant/tender guidelines. Check every mandatory criterion, attachment requirement, budget rule, and eligibility condition, flagging anything incomplete.'],
  ['ai-16','Strata AGM & Minutes Briefing','Summarise levies, special by-laws, capital works, and motions',['strata','body corporate','agm','levies','sinking fund','motions'],
   'Summarise the selected strata / owners corporation AGM notice or minutes. Highlight admin & capital works fund balances, proposed levy changes, capital repairs, and motions requiring owner votes.'],
  ['ai-17','Redaction & Sensitive Data Spotter','Identify TFNs, Medicare numbers, addresses, and bank details before sharing',['redact','pii','tfn','privacy','sensitive data','before sharing'],
   'Scan the selected document text and list every piece of sensitive personal or financial information (e.g. TFN, Medicare/NDIS numbers, DOB, bank BSB/account, phone, address) that {{FULL_NAME}} may want to redact in FileWorks Protect/Redact before sharing externally.'],
  ['ai-18','Meeting Briefing Pack Digest','5-minute pre-meeting briefing from a stack of board/committee papers',['board pack','briefing','pre reading','committee','governance','digest'],
   'Prepare a 5-minute pre-meeting briefing across all selected papers: key decisions required today, financial/risk highlights, and 4 constructive governance questions to ask in the meeting.'],
  ['ai-19','Incident Chronology Builder','Build an objective, date-ordered timeline from scattered notes/emails',['chronology','timeline','incident','dispute','evidence','facts'],
   'Construct a neutral, strictly chronological timeline of events across all selected files. For each entry include Date/Time, Event (factual wording only), and Source Filename.'],
  ['ai-20','Weekly Plan & Priority Synthesiser (Iris Handoff)','Turn notes and open docs into a calm weekly plan',['plan my week','priorities','iris','wellbeing','schedule','focus'],
   'Review the selected notes and lists for {{FULL_NAME}} as at {{DATE_AU}}. Group tasks into Top 3 Must-Dos, Quick 5-Minute Admin Wins, and Items That Can Wait, keeping the schedule realistic and calm.']
].forEach(([id,title,sub,tags,aiPrompt])=>add(id,'ai-spaces',title,sub,tags,'ai-prompt',['fileworks','iris'],{aiPrompt}));

/* Normalise search tokens once for fast instant mobile filtering */
const ITEMS=RAW.map(it=>{
  const hay=[
    it.id,
    it.title,
    it.category,
    it.subtitle,
    (it.tags||[]).join(' '),
    it.aiPrompt||''
  ].join(' ').toLowerCase();
  return Object.assign({},it,{_search:hay});
});

const BY_ID=Object.fromEntries(ITEMS.map(it=>[it.id,it]));

function forApp(appName){
  const target=String(appName||'fileworks').toLowerCase().trim();
  if(!target||target==='all')return ITEMS.slice();
  return ITEMS.filter(it=>!Array.isArray(it.apps)||it.apps.includes(target));
}

function search(query,opts){
  const o=opts||{};
  const app=o.app?String(o.app).toLowerCase().trim():'';
  const cat=o.category?String(o.category).trim():'';
  const pool=app?forApp(app):ITEMS;
  const filtered=(!cat||cat==='All'||cat==='all')
    ?pool
    :pool.filter(it=>it.category===cat||it.categoryId===cat);
  const q=String(query||'').toLowerCase().trim();
  if(!q)return filtered.slice();
  const terms=q.split(/\s+/).filter(Boolean);
  return filtered.filter(it=>terms.every(t=>it._search.includes(t)));
}

function render(id,profile){
  const tpl=BY_ID[id];
  if(!tpl)return null;
  const prof=Object.assign({},getProfile(),profile||{});
  if(!prof.dateAU)prof.dateAU=dateAU();
  const out={
    id:tpl.id,
    title:tpl.title,
    category:tpl.category,
    categoryId:tpl.categoryId,
    subtitle:tpl.subtitle,
    kind:tpl.kind,
    tags:(tpl.tags||[]).slice(),
    accent:tpl.accent,
    bg:tpl.bg,
    printCss:PRINT_CSS
  };
  if(tpl.html){
    out.html=fillTokens(tpl.html,prof,true);
  }
  if(tpl.aiPrompt){
    out.aiPrompt=fillTokens(tpl.aiPrompt,prof,false);
  }
  return out;
}

const WATTLE_TEMPLATES={
  version:'3.0.0',
  profileKey:PROFILE_KEY,
  printCss:PRINT_CSS,
  categories:CATEGORIES,
  items:ITEMS,
  get(id){return BY_ID[id]||null;},
  getProfile,
  saveProfile,
  dateAU,
  forApp,
  search,
  render
};

window.WATTLE_TEMPLATES=WATTLE_TEMPLATES;
})();
