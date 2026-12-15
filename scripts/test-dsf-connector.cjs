const test=require("node:test"),assert=require("node:assert/strict"),fs=require("node:fs"),ts=require("typescript"),path=require("node:path");
const cache=new Map();
function load(file){file=path.resolve(file);if(cache.has(file))return cache.get(file);const api={};cache.set(file,api);const src=ts.transpileModule(fs.readFileSync(file,"utf8"),{compilerOptions:{module:ts.ModuleKind.CommonJS,target:ts.ScriptTarget.ES2022}}).outputText;new Function("exports","require",src)(api,x=>x.startsWith(".")?load(path.resolve(path.dirname(file),x+".ts")):require(x));return api}
const {DsfTransport,validateSelection}=load("src/lib/dsf/transport.ts"),{sealDsf,openDsf}=load("src/lib/dsf/vault.ts"),{prepareDsfAccounting}=load("src/lib/dsf/accounting.ts");
const token="abc.def.ghi",credentials={username:"test",password:"test"},response=x=>new Response(JSON.stringify(x));
test("DSF documented auth, listing, create, patch and delete use fixed HTTPS without redirects",async()=>{
 const calls=[];const queue=[{token},{total:1,records:[{}]},{action:"CREATE_DECLARATION",status:"OK",id:"draft1"},{action:"UPDATE_PAGE_DATA",status:"OK"},{action:"DELETE_PROCESS",status:"OK"}];
 const t=new DsfTransport(async(u,o)=>{calls.push([u,o]);return response(queue.shift())});
 assert.equal(await t.login(credentials),token);assert.equal((await t.list(token,2026,"dsf")).total,1);const draft=await t.create(token,2026,"dsf");await t.patchPage(token,draft.id,"note2",{value:42});await t.deleteDraft(token,draft.id);
 assert.deepEqual(calls.map(c=>[c[0].replace("https://tasserver.dgi.cm/api/v1",""),c[1].method]),[["/auth","POST"],["/process/2026/dsf","GET"],["/process/2026/dsf","POST"],["/process/draft1/note2","PATCH"],["/process","DELETE"]]);
 assert(calls.every(c=>c[0].startsWith("https://tasserver.dgi.cm/api/v1/")&&c[1].redirect==="error"));assert.equal(calls[0][1].headers.Authorization,undefined);assert.equal(calls[1][1].headers.Authorization,"Bearer "+token);
});
test("DSF invalid selection and paths never reach upstream",async()=>{const t=new DsfTransport(()=>{throw Error("should not call")});assert.throws(()=>validateSelection(2026,"../auth"));await assert.rejects(t.patchPage(token,"../auth","note2",{x:1}),{message:"DSF_ID_INVALID"})});
test("DSF conflict and uncertain mutation require reconciliation without retry",async()=>{let n=0;const t=new DsfTransport(async()=>{n++;return new Response("secret body",{status:409})});await assert.rejects(t.create(token,2026,"dsf"),{message:"DSF_ALREADY_EXISTS"});assert.equal(n,1);const offline=new DsfTransport(async()=>{throw Error("secret")});await assert.rejects(offline.create(token,2026,"dsf"),{message:"DSF_MUTATION_UNKNOWN_RECONCILE"})});
test("DSF authentication errors and malformed record responses are refused",async()=>{const t=new DsfTransport(async()=>new Response("secret body",{status:401}));await assert.rejects(t.login(credentials),{message:"DSF_AUTH_REJECTED"});const malformed=new DsfTransport(async()=>response({total:0,records:[{}]}));await assert.rejects(malformed.list(token),{message:"DSF_RESPONSE_INVALID"})});
test("DSF vault ciphertext bound to office and tamper rejected",async()=>{const key="ab".repeat(32),v=await sealDsf("office-a",credentials,key);assert.deepEqual(await openDsf("office-a",v,key),credentials);assert(!v.includes("test"));assert.notEqual(v,await sealDsf("office-a",credentials,key));await assert.rejects(openDsf("office-b",v,key));const end=v.endsWith("00")?"01":"00";await assert.rejects(openDsf("office-a",v.slice(0,-2)+end,key));await assert.rejects(sealDsf("office-a",credentials,undefined))});
const data={pharmacy:"office-a",year:2026,periods:[{id:"p",date_debut:"2026-01-01",date_fin:"2026-12-31",statut:"cloturee"}],events:[],entries:[{id:"e",pharmacieId:"office-a",dateEcriture:"2026-12-15",journalCode:"J",libelle:"fixture",lignes:[{compteId:"a",libelle:"d",debitFcfa:"2000",creditFcfa:0},{compteId:"b",libelle:"c",debitFcfa:0,creditFcfa:"2000"}]}],accounts:[{id:"a",code:"A",libelle:"fixture",statut:"valide"},{id:"b",code:"B",libelle:"fixture",statut:"valide"}],complete:true};
test("DSF reuse accounting engine without inventing official mappings",()=>{const r=prepareDsfAccounting(data);assert.equal(r.totalDebitFcfa,"2000");assert.equal(r.totalCreditFcfa,"2000");assert.equal(r.periodsClosed,true);assert.equal(r.official,false);assert.equal(r.submitted,false);assert(r.blockers.includes("OFFICIAL_MAPPING_UNVERIFIED"));assert.throws(()=>prepareDsfAccounting({...data,complete:false}));assert.throws(()=>prepareDsfAccounting({...data,pharmacy:"other"}));assert(prepareDsfAccounting({...data,periods:[],events:[{statut:"erreur"}]}).blockers.includes("ACCOUNTING_EVENTS_PENDING"))});
test("DSF server preserves scope and remote mutation lock, SQL denies direct authenticated access",()=>{const r=fs.readFileSync("src/app/api/v1/fiscal/dsf/route.ts","utf8"),s=fs.readFileSync("supabase/qualification/naxa_dsf_registry.sql","utf8");assert.match(r,/my_pharmacies/);assert.match(r,/compta_ecriture_autorisee/);assert.match(r,/DSF_REMOTE_WRITES_LOCKED/);assert.doesNotMatch(r,/transport\.(create|patchPage|deleteDraft)\(/);assert.match(s,/enable row level security/g);assert.match(s,/from public,anon,authenticated,service_role/);});

const {dsfModels,getDsfModel,validateDsfPage,nestedDsfBody}=load("src/lib/dsf/models.ts");
test("DSF ten historical schemas retain exact source counts and separate type/version",()=>{
 assert.equal(dsfModels.length,10);assert.equal(dsfModels.reduce((n,m)=>n+m.fields.length,0),820);assert.equal(dsfModels.reduce((n,m)=>n+m.fields.filter(f=>f.required).length,0),773);
 assert.throws(()=>getDsfModel("dsf",2026,"note2"));assert.throws(()=>getDsfModel("dsfstp",2020,"note2"));assert.throws(()=>validateSelection(2026,["dsf"]));
});
test("DSF page editor distinguishes missing, explicit zero, invalid paths and nested serialization",()=>{
 const m=getDsfModel("dsf",2020,"note82");const draft=validateDsfPage(m,{"r1.anneen":"0","numerodIdent":"synthetic"});
 assert.equal(draft.values["r1.anneen"],0);assert(!draft.missing.includes("r1.anneen"));assert(draft.missing.includes("r1.anneenmin1"));
 assert.deepEqual(nestedDsfBody(draft.values),{r1:{anneen:0},numerodIdent:"synthetic"});
 for(const input of [{"r1.anneen":"1.2"},{"r1.anneen":"9007199254740992"},{"__proto__.evil":"x"},{"r1.anneen":0}])assert.throws(()=>validateDsfPage(m,input));
 const complete=validateDsfPage(m,Object.fromEntries(m.fields.filter(f=>f.required).map(f=>[f.path,f.kind==="number"?"0":"synthetic"])));assert.equal(complete.missing.length,0);
});
test("DSF local revisions, review and export do not enable real DGI mutation",()=>{
 const r=fs.readFileSync("src/app/api/v1/fiscal/dsf/route.ts","utf8");
 assert.match(r,/DSF_STALE_REVISION/);assert.match(r,/review&&checked.missing.length/);assert.match(r,/LOCAL_PREPARATION_ONLY/);assert.match(r,/official:false,submitted:false,complete:false/);assert.match(r,/initial!=="comptable"/);
});

const {dsfExercise,storedDsfExercise}=load("src/lib/dsf/exercise.ts"),{dsfAutomaticFields,dsfPageWithExercise}=load("src/lib/dsf/models.ts");
test("DSF published schemas apply to selected years, source versions stay unchanged",()=>{
 for(const year of [2024,2025,2026,2027,2030]){
  const c=dsfExercise(year,[{date_debut:year+"-01-01",date_fin:year+"-12-31",statut:"cloturee"}]);
  assert.equal(c.previousYear,year-1);assert.equal(c.previousPreviousYear,year-2);assert.equal(c.calendarVerified,true);
  for(const model of dsfModels){const checked=dsfPageWithExercise(model,{},c);assert.equal(checked.values.exerciceClos,year+"-12-31");assert.equal(checked.values.dureeMois,12);assert([2020,2022].includes(model.version))}
 }
});
test("DSF accounting calendar detects gaps, overlap, leap day and noncalendar periods",()=>{
 const p=(a,b,statut="cloturee")=>({date_debut:a,date_fin:b,statut});
 const ok=dsfExercise(2024,[p("2024-03-01","2024-12-31","ouverte"),p("2024-01-01","2024-02-29")]);
 assert.equal(ok.calendarVerified,true);assert.equal(ok.periodsClosed,false);assert.equal(ok.durationMonths,12);
 for(const periods of [[],[p("2024-01-01","2024-02-28"),p("2024-03-01","2024-12-31")],[p("2024-01-01","2024-02-29"),p("2024-02-29","2024-12-31")],[p("2024-02-30","2024-12-31")],[p("2024-07-01","2024-12-31")],[p("2023-07-01","2024-06-30")]]){
 const c=dsfExercise(2024,periods);assert.equal(c.calendarVerified,false);assert.equal(c.closingDate,null);assert.deepEqual(dsfAutomaticFields(dsfModels[0],c),{})}
 assert.equal(storedDsfExercise(2025,{exerciseCalendar:ok}).calendarVerified,false);
 assert.equal(storedDsfExercise(2024,{exerciseCalendar:ok}).calendarVerified,true);
 assert.equal(storedDsfExercise(2024,{}).calendarVerified,false);
});

const {validateDsfSnapshot}=load("src/lib/dsf/snapshot.ts");
const sampleYear=(year,amount)=>({year,entryCount:1,invalidEntries:0,totalDebitFcfa:amount,totalCreditFcfa:amount,pendingEvents:0,periods:[{date_debut:year+"-01-01",date_fin:year+"-12-31",statut:"cloturee"}],accounts:[{accountId:"a",code:"A",debitFcfa:amount,creditFcfa:"0"},{accountId:"b",code:"B",debitFcfa:"0",creditFcfa:amount}]});
test("DSF comparative snapshot preserves exact amounts and three fiscal years",()=>{
 const input={pharmacy:"a",year:2026,years:[sampleYear(2026,"9007199254740993"),sampleYear(2025,"5"),sampleYear(2024,"10")]};
 const {summary,snapshot}=validateDsfSnapshot(input,"a",2026);
 assert.equal(summary.totalDebitFcfa,"9007199254740993");assert.equal(snapshot.years[0].accounts[1].movementNetFcfa,"-9007199254740993");assert.deepEqual(summary.comparatives.map(x=>x.year),[2026,2025,2024]);assert.equal(summary.official,false);
 for(const alter of [x=>x.pharmacy="b",x=>x.years[1].year=2023,x=>x.years[0].invalidEntries=1,x=>x.years[0].accounts[0].debitFcfa=9007199254740992,x=>x.years[0].accounts[0].debitFcfa="1",x=>x.years[0].accounts[1].accountId="a"]){const copy=structuredClone(input);alter(copy);assert.throws(()=>validateDsfSnapshot(copy,"a",2026))}
});
test("DSF prepare requires scoped delegated accountant and consistent read-only RPC",()=>{
 const r=fs.readFileSync("src/app/api/v1/fiscal/dsf/route.ts","utf8"),s=fs.readFileSync("supabase/qualification/naxa_dsf_accounting_snapshot.sql","utf8");
 assert.match(r,/DSF_ACCOUNTANT_REQUIRED/);assert.match(r,/compta_ecriture_autorisee/);assert.match(r,/sb.rpc\("naxa_dsf_accounting_snapshot"/);assert.doesNotMatch(r,/\.limit\(5000\)/);assert.match(s,/stable security invoker/);assert.match(s,/naxa_active_role_pharmacy/);assert.match(s,/d::text/);
});

const {validateDsfRule,dsfProposals,dsfDraftValues,dsfProposalToken,dsfEditableRevision,availableDsfAccounts}=load("src/lib/dsf/prefill.ts");
const pfModel=getDsfModel("dsf",2020,"note22");
const pfYear=2026,pfOffice="office-a";
const pfSnapshot=()=>validateDsfSnapshot({pharmacy:pfOffice,year:pfYear,years:[sampleYear(2026,"150"),sampleYear(2025,"90"),sampleYear(2024,"70")]},pfOffice,pfYear).snapshot;
const pfRules=[
 {field_path:"desigEntite",page_code:"identity",rule_id:"identity-rule",rule:{kind:"identity",value:"Entité synthétique",evidence:"Justificatif synthétique"}},
 {field_path:"achatsDansLaRegion.anneeN",page_code:"note22",rule_id:"movement-rule",rule:{kind:"movement",codes:["A"],offset:0,measure:"netDebit",evidence:"Correspondance synthétique"}}
];
test("DSF default proposals from verified calendar, identity and comparative accounting mapping",()=>{
 const s=pfSnapshot(),c=s.years[0].exerciseCalendar;
 const p=dsfProposals(pfModel,c,s,pfOffice,pfRules);
 assert.equal(p.exerciceClos.value,"2026-12-31");assert.equal(p.dureeMois.value,"12");assert.equal(p.desigEntite.value,"Entité synthétique");assert.equal(p["achatsDansLaRegion.anneeN"].value,"150");assert.equal(p["achatsDansLaRegion.anneeN"].provisional,false);
 assert.equal(dsfDraftValues(pfModel,p,null).values["achatsDansLaRegion.anneeN"],150);
 assert.equal(dsfDraftValues(pfModel,p,{"achatsDansLaRegion.anneeN":22}).values["achatsDansLaRegion.anneeN"],22);
 assert.deepEqual(dsfDraftValues(pfModel,p,{}).values,{});assert.deepEqual(availableDsfAccounts(s,pfOffice,pfYear),["A","B"]);
 assert.equal(dsfProposals(getDsfModel("dsf",2020,"note2"),c,s,pfOffice,pfRules).desigEntite.value,"Entité synthétique");
});
test("DSF automatic values are editable, traced, and never reinsert cleared fields on reopening",async()=>{
 const s=pfSnapshot(),c=s.years[0].exerciseCalendar,p=dsfProposals(pfModel,c,s,pfOffice,pfRules);
 const input={...Object.fromEntries(Object.entries(p).map(([k,v])=>[k,v.value])),exerciceClos:"2026-11-30",dureeMois:"11","achatsDansLaRegion.anneeN":"120",desigEntite:""};
 assert.throws(()=>dsfEditableRevision(pfModel,c,p,input,""),{message:"DSF_OVERRIDE_REASON_REQUIRED"});
 const checked=dsfEditableRevision(pfModel,c,p,input,"Correction justifiée");
 assert.equal(checked.values.exerciceClos,"2026-11-30");assert.equal(checked.values.dureeMois,11);assert.equal(checked.values["achatsDansLaRegion.anneeN"],120);
 assert.equal(checked.trace["achatsDansLaRegion.anneeN"].proposal.value,"150");assert.equal(checked.trace["achatsDansLaRegion.anneeN"].origin,"manual_override");assert.equal(checked.trace.desigEntite.value,null);assert.equal(checked.trace.desigEntite.reason,"Correction justifiée");
 assert.equal(dsfDraftValues(pfModel,p,checked.values).values.desigEntite,undefined);
 assert.throws(()=>dsfEditableRevision(pfModel,c,p,{exerciceClos:"2025-12-31"},"test"),{message:"DSF_DATE_INVALID"});
 assert.throws(()=>dsfEditableRevision(pfModel,c,p,{dureeMois:"13"},"test"),{message:"DSF_DURATION_INVALID"});
 assert.notEqual(await dsfProposalToken(p),await dsfProposalToken({...p,exerciceClos:{...p.exerciceClos,value:"2026-11-30"}}));
});
test("DSF missing account, invalid mapping, wrong office and incomplete calendar never invent amounts",()=>{
 const s=pfSnapshot(),c=s.years[0].exerciseCalendar;
 const rule={...pfRules[1],rule:{...pfRules[1].rule,codes:["absent"]}};
 assert.equal(dsfProposals(pfModel,c,s,pfOffice,[rule])["achatsDansLaRegion.anneeN"],undefined);
 assert.equal(dsfProposals(pfModel,c,s,"other",pfRules)["achatsDansLaRegion.anneeN"],undefined);
 assert.throws(()=>validateDsfRule(pfModel,"dureeMois",pfRules[1].rule));assert.throws(()=>validateDsfRule(pfModel,"achatsDansLaRegion.anneeN",{...pfRules[1].rule,codes:["A","A"]}));
 const provisional=structuredClone(s);provisional.years[0].exerciseCalendar.periodsClosed=false;provisional.years[0].pendingEvents=1;
 assert.equal(dsfProposals(pfModel,c,provisional,pfOffice,pfRules)["achatsDansLaRegion.anneeN"].provisional,true);
 provisional.years[0].exerciseCalendar.calendarVerified=false;assert.equal(dsfProposals(pfModel,c,provisional,pfOffice,pfRules)["achatsDansLaRegion.anneeN"],undefined);
});
test("DSF reviewed revision keeps stored values and provenance; stale proposals cannot replace edits",()=>{
 const r=fs.readFileSync("src/app/api/v1/fiscal/dsf/route.ts","utf8");
 assert.match(r,/body.proposalToken!==proposalToken/);assert.match(r,/review\?previous!\.prefill_trace/);assert.match(r,/override_reason:overrideReason/);assert.match(r,/initial!=="comptable"\|\|body.confirm!==true/);
});

const {dsfRuleBatch,dsfPageCoverage}=load("src/lib/dsf/prefill.ts");
test("DSF comparative rule explicitly applies identical verified movement to the matching annual fields only",()=>{
 const rule=pfRules[1].rule, batch=dsfRuleBatch(pfModel,"achatsDansLaRegion.anneeN",rule,true);
 assert.deepEqual(batch.map(x=>[x.field,x.rule.offset]),[["achatsDansLaRegion.anneeN",0],["achatsDansLaRegion.anneeN-1",1]]);
 assert.throws(()=>dsfRuleBatch(pfModel,"achatsDansLaRegion.variation",rule,true));
 assert.throws(()=>dsfRuleBatch(pfModel,"achatsDansLaRegion.anneeN",{...rule,offset:1},true));
 const s=pfSnapshot(),p=dsfProposals(pfModel,s.years[0].exerciseCalendar,s,pfOffice,batch.map(x=>({field_path:x.field,page_code:pfModel.page,rule_id:x.field,rule:x.rule})));
 assert.equal(p["achatsDansLaRegion.anneeN"].value,"150");assert.equal(p["achatsDansLaRegion.anneeN-1"].value,"90");
 assert.equal(p["achatsDansLaRegion.variation"],undefined);
});
test("DSF coverage accounts for all 820 documented fields and never certifies missing pages",()=>{
 const s=pfSnapshot(),c=s.years[0].exerciseCalendar;
 const pages=dsfModels.map(m=>dsfPageCoverage(m,c,s,pfOffice,[],null));
 assert.equal(pages.reduce((n,p)=>n+p.fieldCount,0),820);
 assert.equal(pages.reduce((n,p)=>n+p.required,0),773);
 for(const p of pages){assert.equal(p.fieldCount,p.automatic+p.provisional+p.sourceUnavailable+p.mappingRequired+p.manual);assert.equal(p.locallyReviewed,false);}
 const p=dsfPageCoverage(pfModel,c,s,pfOffice,pfRules,null);
 assert.equal(p.fields.find(f=>f.path==="achatsDansLaRegion.anneeN").status,"automatic");
 assert.equal(p.fields.find(f=>f.path==="achatsDansLaRegion.variation").status,"mapping_required");
 const saved=dsfPageCoverage(pfModel,c,s,pfOffice,pfRules,{field_values:{},locally_reviewed:true,revision:1});
 assert.equal(saved.locallyReviewed,false);assert.equal(saved.fields.find(f=>f.path==="achatsDansLaRegion.anneeN").filled,false);
});

const {dsfDocumentedTrace,dsfEvidenceMissing,dsfLocalClosure}=load("src/lib/dsf/prefill.ts");
test("DSF evidence follows exact saved value and never becomes a recurring mapping",()=>{
 const s=pfSnapshot(),c=s.years[0].exerciseCalendar,p=dsfProposals(pfModel,c,s,pfOffice,pfRules);
 const key="achatsDansLaRegion.anneeN",checked=dsfEditableRevision(pfModel,c,p,{[key]:"42"},"Correction");
 assert(dsfEvidenceMissing(pfModel,checked.values,checked.trace).includes(key));
 const trace=dsfDocumentedTrace(pfModel,checked.values,checked.trace,{[key]:"Balance de clôture vérifiée, pièce synthétique"});
 assert(!dsfEvidenceMissing(pfModel,checked.values,trace).includes(key));
 assert(dsfEvidenceMissing(pfModel,{[key]:43},trace).includes(key));
 assert.throws(()=>dsfDocumentedTrace(pfModel,checked.values,checked.trace,{"unknown":"x"}));
 assert.throws(()=>dsfDocumentedTrace(pfModel,checked.values,checked.trace,{[key]:" "}));
});
test("DSF local closure rejects absent and unverified pages, never claims official submission",()=>{
 const model=getDsfModel("dsf",2020,"note2");
 const values={numerodIdent:"synthetic"},trace={numerodIdent:{origin:"manual",value:"synthetic",documentReference:"Synthetic fiscal identity document"}};
 const row={page:model.page,version:model.version,revision:1,locallyReviewed:true,values,trace};
 assert.equal(dsfLocalClosure([model],[row]).allKnownPagesReviewed,true);
 assert.equal(dsfLocalClosure([model],[{...row,trace:{}}]).allKnownPagesReviewed,false);
 assert.equal(dsfLocalClosure([model,pfModel],[row]).allKnownPagesReviewed,false);
 const result=dsfLocalClosure([model],[row]);assert.equal(result.submissionEnabled,false);assert.equal(result.official,false);
 assert(result.blockers.includes("DGI_SUBMISSION_CONTRACT_UNVERIFIED"));
});
