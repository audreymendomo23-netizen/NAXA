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
 assert.equal(p.exerciceClos.value,"2026-12-31");assert.equal(p.dureeMois.value,"12");assert.equal(p.desigEntite.value,"Entité synthétique");assert.equal(p["achatsDansLaRegion.anneeN"].value,"150");assert.equal(p["achatsDansLaRegion.anneeN"].provisional,true);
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
 assert.equal(p.fields.find(f=>f.path==="achatsDansLaRegion.anneeN").status,"provisional");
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

const {dsfClosureEvidence}=load("src/lib/dsf/snapshot.ts");
test("DSF imports scoped annual accounting closure evidence without inferring opening balances",()=>{
 const codes=["dotations","paie","tva","stock","rapprochements","regularisations","a_nouveaux"];
 const periods=[{id:"p",date_debut:"2026-01-01",date_fin:"2026-12-31",statut:"cloturee"}];
 const controls=codes.map(code=>({periodId:"p",code,status:"valide",reference:"LAB-"+code,reason:null,actor:"actor",checkedAt:"2027-01-01T00:00:00Z"}));
 assert.equal(dsfClosureEvidence(controls,periods,2026).attested,true);
 assert.deepEqual(dsfClosureEvidence(controls.slice(0,6),periods,2026).missing,["a_nouveaux"]);
 assert.equal(dsfClosureEvidence(undefined,periods,2026).attested,false);
 assert.throws(()=>dsfClosureEvidence([{...controls[0],periodId:"other"}],periods,2026));
 assert.throws(()=>dsfClosureEvidence([controls[0],controls[0]],periods,2026));
 const current={...sampleYear(2026,"150"),periods,closureControls:controls};
 const result=validateDsfSnapshot({pharmacy:pfOffice,year:2026,years:[current,sampleYear(2025,"90"),sampleYear(2024,"70")]},pfOffice,2026);
 assert.equal(result.summary.closureEvidence.attested,true);
 assert(result.summary.blockers.includes("OPENING_BALANCES_AND_ANNEXES_UNVERIFIED"));
 assert.equal(result.snapshot.years[0].closureEvidence.controls.length,7);
});
test("DSF HTTP handler completes delegated accountant preparation, correction, review and export; denies scope and remote writes",async()=>{
 const office="10000000-0000-4000-8000-000000000001",other="10000000-0000-4000-8000-000000000002",id="30000000-0000-4000-8000-000000000001";
 let delegated=true,role="comptable",authenticated=true;const data={profiles:[{id:"actor",actif:true,age_verified:true}],naxa_dsf_preparations:[],naxa_dsf_page_versions:[],naxa_dsf_prefill_rules:[]};
 function query(table){
  const rows=data[table];assert(rows,"unexpected table "+table);
  let predicates=[],limit=Infinity,ordering=null,inserted=null,conflict=false;
  const q={select(){return q},eq(k,v){predicates.push(row=>row[k]===v);return q},in(k,v){predicates.push(row=>v.includes(row[k]));return q},limit(n){limit=n;return q},order(k,o){ordering=[k,o];return q},insert(value){if(table==="naxa_dsf_preparations")value={...value,id};if(table==="naxa_dsf_page_versions"&&rows.some(x=>x.preparation_id===value.preparation_id&&x.page_code===value.page_code&&x.model_version===value.model_version&&x.revision===value.revision))conflict=true;else{rows.push(value);inserted=value}return q},
   result(){let v=inserted?[inserted]:rows.filter(x=>predicates.every(p=>p(x)));if(ordering)v=v.slice().sort((a,b)=>(a[ordering[0]]-b[ordering[0]])*(ordering[1].ascending?1:-1));return v.slice(0,limit)},
   async maybeSingle(){return {data:q.result()[0]??null,error:null}},async single(){return {data:q.result()[0]??null,error:null}},then(resolve,reject){return Promise.resolve({data:q.result(),error:conflict?{code:"23505"}:null}).then(resolve,reject)}};
  return q;
 }
 const sb={from:query,async rpc(name,args){switch(name){case "naxa_business_function":return {data:role};case "naxa_active_role_pharmacy":return {data:office};case "compta_scope_autorise":return {data:args.p_pharmacie===office};case "compta_ecriture_autorisee":return {data:delegated&&args.p_pharmacie===office};case "naxa_dsf_accounting_snapshot":return {data:{pharmacy:office,year:2026,years:[sampleYear(2026,"150"),sampleYear(2025,"90"),sampleYear(2024,"70")]}};default:throw Error(name)}}};
 const file="src/app/api/v1/fiscal/dsf/route.ts",api={};
 const compiled=ts.transpileModule(fs.readFileSync(file,"utf8"),{compilerOptions:{module:ts.ModuleKind.CommonJS,target:ts.ScriptTarget.ES2022}}).outputText;
 const authFile="src/lib/dsf/request-auth.ts",authAdapter={};
 const authCode=ts.transpileModule(fs.readFileSync(authFile,"utf8"),{compilerOptions:{module:ts.ModuleKind.CommonJS,target:ts.ScriptTarget.ES2022}}).outputText;
 const user=()=>authenticated?{id:"actor",email_confirmed_at:"2026-01-01"}:null;
 new Function("exports","require",authCode)(authAdapter,x=>{
  if(x==="@/lib/supabase/bearer-auth")return {authenticateSupabaseBearer:async()=>authenticated?{ok:true,supabase:sb,user:user()}:{ok:false,code:"UNAUTHENTICATED",status:401}};
  if(x==="@/lib/supabase/server")return {supabaseServer:()=>({...sb,auth:{getUser:async()=>({data:{user:user()},error:null})}})};
  throw Error(x);
 });
 new Function("exports","require",compiled)(api,x=>{
  if(x==="next/server")return {NextResponse:{json:(body,opts)=>Response.json(body,opts)}};
  if(x==="@/lib/dsf/request-auth")return authAdapter;
  if(x==="@/lib/supabase/server")return {supabaseAdmin:()=>({from:query})};
  if(x.startsWith("@/lib/dsf/"))return load("src/"+x.slice(2)+".ts");
  throw Error(x);
 });
 async function call(body,status=200,pharmacy=office,headers={authorization:"Bearer fixture"}){const res=await api.POST(new Request("http://test/api?pharmacy="+pharmacy,{method:"POST",headers,body:JSON.stringify(body)}));const json=await res.json();assert.equal(res.status,status,JSON.stringify(json));return json}
 authenticated=false;await call({action:"prepare",year:2026,type:"dsf"},401);authenticated=true;
 await call({action:"prepare",year:2026,type:"dsf"},403,other);
 delegated=false;await call({action:"prepare",year:2026,type:"dsf"},403);delegated=true;
 const cookie={origin:"http://test"};
 await call({action:"prepare",year:2026,type:"dsf"},403,office,{origin:"http://wrong.invalid"});
 await call({action:"prepare",year:2026,type:"dsf"},403,other,cookie);
 awaitedDsfNoWrites();
 const prep=await call({action:"prepare",year:2026,type:"dsf"},201,office,cookie);
 function awaitedDsfNoWrites(){assert.equal(data.naxa_dsf_preparations.length,0)}assert.equal(prep.id,id);
 const page={preparationId:id,page:"note2",version:2020};
 let loaded=await call({...page,action:"load_page"},200,office,cookie);assert.equal(loaded.values.exerciceClos,"2026-12-31");
 const values={...Object.fromEntries(Object.entries(loaded.values).map(([k,v])=>[k,String(v)])),numerodIdent:"SYNTHETIC"};
 let saved=await call({...page,action:"save_page",revision:0,proposalToken:loaded.proposalToken,values},201);
 await call({...page,action:"review_page",revision:1,confirm:true},422);
 await call({...page,action:"save_page",revision:0,proposalToken:loaded.proposalToken,values},409);
 saved=await call({...page,action:"save_page",revision:1,proposalToken:saved.proposalToken,values,documentReferences:{numerodIdent:"LAB-IDENTITY"}},201);
 assert.equal(saved.revision,2);assert.equal(saved.evidenceMissing.length,0);
 delegated=false;await call({...page,action:"review_page",revision:2,confirm:true},403);delegated=true;
 let reviewed=await call({...page,action:"review_page",revision:2,confirm:true},201);assert.equal(reviewed.locallyReviewed,true);
 const exported=await call({preparationId:id,action:"export_local"});assert.equal(exported.official,false);assert.equal(exported.submitted,false);assert.equal(exported.closure.allKnownPagesReviewed,false);assert.equal(exported.pages[0].revision,3);
 await call({action:"submit",preparationId:id},409);
 await call({action:"submit",preparationId:id},409,office,cookie);
 await call({action:"configure",username:"invalid"},400,office,cookie);
 const revised=await call({...page,action:"save_page",revision:3,proposalToken:reviewed.proposalToken,values:{...values,numerodIdent:"OTHER"},documentReferences:{numerodIdent:"LAB-OTHER"}},201);assert.equal(revised.locallyReviewed,false);
 assert.equal(data.naxa_dsf_page_versions.length,4);
});

const {dsfMappingGuide,dsfMappingInventory}=load("src/lib/dsf/mapping.ts");
test("DSF mapping inventory reconciles all 92 indexed contracts and 820 known fields",()=>{
 const normal=dsfMappingInventory("dsf"),smt=dsfMappingInventory("dsfstp");
 assert.equal(normal.expectedPages,68);assert.equal(smt.expectedPages,24);
 assert.equal(normal.documentedPages,8);assert.equal(smt.documentedPages,2);
 assert.equal(normal.missingContracts.length+smt.missingContracts.length,82);
 assert.equal(normal.documentedFields+smt.documentedFields,820);
 assert.equal(normal.complete,false);assert.equal(smt.official,false);
});
test("DSF SYSCOHADA candidates never guess totals, opaque rows, absent accounts or percentages",()=>{
 const guide=dsfMappingGuide(pfModel,["6011","6051","6013"]);
 assert.equal(guide.length,74);
 assert.equal(guide.filter(x=>x.sourceKind==="syscohada_candidate").length,34);
 assert.deepEqual(guide.find(x=>x.path==="eau.anneeN").candidateCodes,["6051"]);
 assert.equal(guide.find(x=>x.path==="achatsGroupe.anneeN").allCodesAvailable,false);
 assert.equal(guide.find(x=>x.path==="eau.anneeN-1").offset,1);
 assert.equal(guide.find(x=>x.path==="eau.variation").sourceKind,"documentary");
 assert.deepEqual(guide.find(x=>x.path==="achatsEmballage.anneeN").candidateCodes,["608"]);
 assert.deepEqual(guide.find(x=>x.path==="fraisSurAchats.anneeN").candidateCodes,["6015","6045","6085"]);
 assert.equal(guide.find(x=>x.path==="remiseRabaisRemisesEtRistournes.anneeN").suggestedMeasure,"netCredit");
 assert.equal(guide.find(x=>x.path==="totalAutresAchats.anneeN").sourceKind,"documentary");
 assert(dsfMappingGuide(getDsfModel("dsf",2020,"note82"),["6011"]).every(x=>x.sourceKind!=="syscohada_candidate"));
});
test("DSF closing entries cannot silently certify a zero annual movement",()=>{
 const s=pfSnapshot(),c=s.years[0].exerciseCalendar;
 s.years[0].accounts[0].creditFcfa="150";
 const p=dsfProposals(pfModel,c,s,pfOffice,pfRules),key="achatsDansLaRegion.anneeN";
 assert.equal(p[key].value,"0");assert.equal(p[key].provisional,true);
 const values={[key]:0},trace={[key]:{origin:"automatic",value:0,proposal:{...p[key],provisional:false}}};
 assert(dsfEvidenceMissing(pfModel,values,trace).includes(key));
 const verified=dsfDocumentedTrace(pfModel,values,trace,{[key]:"Balance avant clôture vérifiée"});
 assert(!dsfEvidenceMissing(pfModel,values,verified).includes(key));
});

const {dsfMovementAllowed,dsfArithmeticChecks,dsfDocumentarySource}=load("src/lib/dsf/mapping.ts");
test("DSF source semantics reject movement rules for balance, maturity, ratios and opaque rows",()=>{
 const rule=pfRules[1].rule;
 for(const [page,field] of [["note82","r1.anneen"],["note17","r1.anneen"],["note34","r1.n"],["c1note25","r1.anneen"],["note16BBis","actions.rendementAttendu1"],["note22","totalAchatsDeMarchandises.anneeN"],["note22","eau.variation"]]){
  const model=getDsfModel("dsf",2020,page);
  assert.equal(dsfMovementAllowed(model,field),false);assert.throws(()=>validateDsfRule(model,field,rule));
 }
 assert.equal(dsfMovementAllowed(pfModel,"eau.anneeN"),true);
 assert.equal(dsfDocumentarySource(getDsfModel("dsf",2020,"note34"),"r1.n").unit,"thousands_fcfa_or_ratio");
 assert.equal(dsfDocumentarySource(getDsfModel("dsf",2020,"note17"),"r1.variation").unit,"percent");
});
test("DSF note22 merchandise subtotal checks exact components, never substitutes missing or unsafe totals",()=>{
 const values={"achatsDansLaRegion.anneeN":100,"achatsHorsRegions.anneeN":20,"achatsGroupe.anneeN":0,"totalAchatsDeMarchandises.anneeN":119};
 const checks=dsfArithmeticChecks(pfModel,values);assert.equal(checks[0].expected,"120");assert.equal(checks[0].status,"mismatch");assert.equal(checks[1].status,"inputs_missing");
 assert.equal(dsfArithmeticChecks(pfModel,{...values,"totalAchatsDeMarchandises.anneeN":120})[0].status,"matched");
 assert.equal(dsfArithmeticChecks(pfModel,{...values,"achatsDansLaRegion.anneeN":Number.MAX_SAFE_INTEGER})[0].expected,null);
 const missing={...values};delete missing["achatsGroupe.anneeN"];assert.equal(dsfArithmeticChecks(pfModel,missing)[0].status,"inputs_missing");
 assert.deepEqual(dsfArithmeticChecks(getDsfModel("dsf",2020,"note17"),values),[]);
});

const {dsfBalanceOptions,dsfBalanceRows,dsfBalanceImport,dsfRetainBalanceTrace}=load("src/lib/dsf/balance.ts");
test("DSF documented supplier balance reconciles actual scoped journal movements, opening, closing and maturity without overwriting",()=>{
 const model=getDsfModel("dsf",2020,"note17"),s=pfSnapshot();
 const row={row:"r1",labelKey:"ordinary",bindingEvidence:"LAB portal row checked",documentReference:"LAB supplier balance",previousBalance:"20",accounts:[{code:"B",openingDebit:"0",openingCredit:"20",closingDebit:"0",closingCredit:"170"}],maturities:["100","50","20"]};
 const packet={year:2026,confirmed:true,openingExcludedFromMovements:true,rows:[row]};
 assert.equal(dsfBalanceOptions(model).length,5);assert.equal(dsfBalanceRows(model).length,10);
 const x=dsfBalanceImport(model,pfOffice,2026,s,packet,{numerodIdent:"SYNTHETIC"},{});
 assert.equal(x.values["r1.anneen"],170);assert.equal(x.values["r1.anneenmin1"],20);assert.equal(x.values["r1.dettesaunauplus"],100);assert.equal(x.values["r1.variation"],undefined);assert.equal(x.values.numerodIdent,"SYNTHETIC");
 assert.equal(x.trace["r1.anneen"].balanceEvidence.accounts[0].movementCredit,"150");
 assert.throws(()=>dsfBalanceImport(model,pfOffice,2026,s,packet,{"r1.anneen":5},{}),{message:"DSF_BALANCE_EXISTING_VALUE"});
 assert.throws(()=>dsfBalanceImport(model,pfOffice,2026,s,{...packet,rows:[{...row,maturities:["100","50","19"]}]},{},{}),{message:"DSF_BALANCE_MATURITY_MISMATCH"});
 assert.throws(()=>dsfBalanceImport(model,pfOffice,2026,s,{...packet,rows:[{...row,accounts:[{...row.accounts[0],closingCredit:"171"}]}]},{},{}),{message:"DSF_BALANCE_RECONCILIATION"});
 assert.throws(()=>dsfBalanceImport(model,"other",2026,s,packet,{},{}),{message:"DSF_BALANCE_SOURCE_UNAVAILABLE"});
 assert.throws(()=>dsfBalanceImport(model,pfOffice,2026,s,{...packet,rows:[{...row,row:"r2",labelKey:"bills"}]},x.values,x.trace),{message:"DSF_BALANCE_BINDING_CONFLICT"});
 assert.equal(dsfRetainBalanceTrace(x.trace,x.trace)["r1.anneen"].balanceEvidence.labelKey,"ordinary");
 assert.equal(dsfRetainBalanceTrace({...x.trace,"r1.dettesaunauplus":{...x.trace["r1.dettesaunauplus"],value:101}},x.trace)["r1.anneen"].balanceEvidence,undefined);
 assert.throws(()=>dsfBalanceImport(model,pfOffice,2026,s,{...packet,openingExcludedFromMovements:false},{},{}));
 assert.equal(dsfRetainBalanceTrace({"r1.anneen":{value:171,documentReference:row.documentReference}},x.trace)["r1.anneen"].balanceEvidence,undefined);
});
test("DSF receivable balance imports debit side only with documented binding and closure",()=>{
 const model=getDsfModel("dsf",2020,"note82"),s=pfSnapshot();
 const row={row:"r4",labelKey:"other",bindingEvidence:"LAB portal",documentReference:"LAB schedule",previousBalance:"10",accounts:[{code:"A",openingDebit:"10",openingCredit:"0",closingDebit:"160",closingCredit:"0"}],maturities:["80","50","30"]};
 const packet={year:2026,confirmed:true,openingExcludedFromMovements:true,rows:[row]};
 const x=dsfBalanceImport(model,pfOffice,2026,s,packet,{},{});assert.equal(x.values["r4.anneen"],160);assert.equal(dsfBalanceOptions(model).length,8);
 s.years[0].exerciseCalendar.periodsClosed=false;assert.throws(()=>dsfBalanceImport(model,pfOffice,2026,s,packet,{},{}),{message:"DSF_BALANCE_SOURCE_UNAVAILABLE"});
});
