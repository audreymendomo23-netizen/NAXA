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
  for(const model of dsfModels){const checked=dsfPageWithExercise(model,{exerciceClos:"2020-12-31",dureeMois:"99"},c);assert.equal(checked.values.exerciceClos,year+"-12-31");assert.equal(checked.values.dureeMois,12);assert([2020,2022].includes(model.version))}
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
