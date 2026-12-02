"use strict";
const assert=require("node:assert/strict");
const {randomUUID,randomBytes}=require("node:crypto");
const {execFileSync}=require("node:child_process");
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
function local(v,protocol){const u=new URL(v);assert.equal(u.protocol,protocol);assert.ok(["localhost","127.0.0.1"].includes(u.hostname),"local stack only");return v;}
const base=local(process.env.API_URL,"http:").replace(/\/$/,""),db=local(process.env.DB_URL,"postgresql:");
const anon=process.env.ANON_KEY,service=process.env.SERVICE_ROLE_KEY;assert.ok(anon&&service);
function sql(q){return execFileSync("psql",[db,"-X","-At","-v","ON_ERROR_STOP=1","-c",q],{encoding:"utf8",stdio:["ignore","pipe","pipe"]}).trim();}
const quote=v=>"'"+String(v).replace(/'/g,"''")+"'";
async function req(path,body,token=anon,key=anon,method="POST"){const r=await fetch(base+path,{method,redirect:"error",headers:{apikey:key,Authorization:"Bearer "+token,"Content-Type":"application/json"},...(body===undefined?{}:{body:JSON.stringify(body)})});const raw=await r.text();let data;try{data=JSON.parse(raw)}catch{data=null}return {ok:r.ok,status:r.status,data};}
const rpc=(name,args,token)=>req("/rest/v1/rpc/"+name,args,token);
let passed=0;const failures=[];
async function check(name,fn){try{await fn();passed++;console.log("SM01_LOCAL "+name+" PASS");}catch(e){failures.push(name);console.error("SM01_LOCAL "+name+" FAIL — "+String(e.message).split("\n")[0].slice(0,220));}}
function success(r,label){assert.ok(r.ok,label+" HTTP "+r.status+" code="+(r.data?.code??"none"));return r.data;}
function denied(r,regex){assert.equal(r.ok,false,"unexpected success");assert.ok(!["PGRST202","42883"].includes(r.data?.code),"missing RPC");assert.match(String(r.data?.message),regex);}
async function identity(role,active=true,pharmacy=null,internal=null){
 const email="sm01-"+randomUUID()+"@example.invalid",password=randomBytes(24).toString("hex")+"!Aa1";
 const created=success(await req("/auth/v1/admin/users",{email,password,email_confirm:true},service,service),"create user");
 assert.match(created.id,/^[a-f0-9-]{36}$/);
 sql("insert into public.profiles(id,role,actif,username,pharmacie_id,fonction_interne) values("+[quote(created.id),quote(role),active?"true":"false",quote(role+"-"+created.id.slice(0,8)),pharmacy?quote(pharmacy):"null",internal?quote(internal):"null"].join(",")+")");
 const logged=success(await req("/auth/v1/token?grant_type=password",{email,password}),"login");
 assert.equal(logged.user.id,created.id);return{id:created.id,token:logged.access_token};
}
async function main(){
 const ph=randomUUID(),other=randomUUID(),product=randomUUID();
 sql("insert into public.pharmacies(id,nom) values("+quote(ph)+",'SM01 Pharmacy'),("+quote(other)+",'SM01 Other');insert into public.produits(id,nom,code_barre) values("+quote(product)+",'SM01 Product','SM01001');insert into public.stocks(pharmacie_id,produit_id,prix,quantite) values("+quote(ph)+","+quote(product)+",100,20),("+quote(other)+","+quote(product)+",100,20)");
 const admin=await identity("admin"),inactiveAdmin=await identity("admin",false),promoter=await identity("promoteur",true,ph),client=await identity("client"),accountant=await identity("client",true,ph,"comptable"),courier=await identity("client",true,ph,"livreur"),cashier=await identity("pharmacie",true,ph,"caisse"),otherPromoter=await identity("promoteur",true,other);
 sql("insert into public.promoteur_pharmacies values("+quote(promoter.id)+","+quote(ph)+",true),("+quote(otherPromoter.id)+","+quote(other)+",true)");
 const suspend=(token,id=promoter.id)=>rpc("admin_suspendre_promoteur_disciplinaire",{p_promoteur:id,p_observations:null},token);
 const lift=(token,id)=>rpc("admin_lever_suspension_promoteur",{p_suspension:id,p_motif:"SM01 lab"},token);
 const allowed=async()=>success(await rpc("marketplace_pharmacies_disciplinairement_autorisees",{p_pharmacies:[ph,other]},anon),"marketplace filter");
 const offers=async id=>success(await rpc("marketplace_offre_stock_disponible",{p_pharmacie:id,p_produit:product},anon),"marketplace offer");
 const reserve=(id=ph)=>rpc("reserve_stock",{p_pharmacie:id,p_items:[{produit_id:product,quantite:1}]},client.token);
 const count=(table,where="true")=>Number(sql("select count(*) from public."+table+" where "+where));
 let ready=false;for(let i=0;i<30;i++){const r=await rpc("marketplace_pharmacies_disciplinairement_autorisees",{p_pharmacies:[]},anon);if(r.ok){ready=true;break}await sleep(500)}assert.ok(ready,"PostgREST schema not ready");
 for(const [label,user] of [["CLIENT",client],["PROMOTEUR",promoter],["OTHER_PROMOTEUR",otherPromoter],["COMPTABLE",accountant],["LIVREUR",courier],["CAISSE",cashier],["INACTIVE_ADMIN",inactiveAdmin]]){
  await check("SUSPEND_DENIAL_"+label,async()=>denied(await suspend(user.token),/administrateur actif requis/i));
  await check("LIFT_DENIAL_"+label,async()=>denied(await lift(user.token,randomUUID()),/administrateur actif requis/i));
 }
 for(const name of ["admin_suspendre_promoteur_disciplinaire","admin_lever_suspension_promoteur"])await check("ANON_"+name,async()=>{
  const r=await rpc(name,name.includes("suspendre")?{p_promoteur:promoter.id,p_observations:null}:{p_suspension:randomUUID(),p_motif:null},anon);assert.ok([401,403].includes(r.status)&&r.data?.code==="42501","anon must be denied, HTTP "+r.status+" / "+r.data?.code);
 });
 await check("NO_UNAUTHORIZED_SIDE_EFFECT",()=>{assert.equal(count("promoteur_suspensions_disciplinaires"),0);assert.equal(count("promoteur_suspensions_disciplinaires_audit"),0);assert.equal(count("journal_admin"),0)});
 await check("ADMIN_INVALID_TARGET",async()=>denied(await suspend(admin.token,randomUUID()),/promoteur introuvable/i));
 await check("PRE_SUSPENSION_MARKETPLACE",async()=>{assert.deepEqual((await allowed()).sort(),[ph,other].sort());assert.equal((await offers(ph))[0].quantite,20)});
 // Create a real reservation with a client JWT, then prepare synthetic
 // historical states to test the actual cancellation trigger.
 const pending=success(await reserve(),"reservation before sanction");
 const ids={pending};
 for(const [label,state,prep,decremented,consumed] of [["preparing","confirmee","en_preparation",true,false],["ready","confirmee","prete_au_retrait",false,false],["paid","payee","en_preparation",false,false],["collected","retiree","prete_au_retrait",false,true],["unknown","confirmee",null,false,false]]){
  const id=randomUUID();ids[label]=id;sql("insert into public.reservations(id,client_id,pharmacie_id,statut,preparation_statut,expires_at,stock_decremented,consumed_at) values("+[quote(id),quote(client.id),quote(ph),quote(state),prep?quote(prep):"null","now()+interval '1 hour'",decremented?"true":"false",consumed?"now()":"null"].join(",")+");insert into public.reservation_items values("+quote(id)+","+quote(product)+",1,100)");
 }
 sql("update public.stocks set quantite=19 where pharmacie_id="+quote(ph)+" and produit_id="+quote(product));
 let suspension;
 await check("ADMIN_SUSPENDS",async()=>{suspension=success(await suspend(admin.token),"suspension");assert.match(suspension,/^[a-f0-9-]{36}$/);assert.equal(count("promoteur_suspensions_disciplinaires","statut='active'"),1)});
 assert.ok(suspension,"positive suspension prerequisite failed");
 await check("DUPLICATE_DENIED",async()=>denied(await suspend(admin.token),/déjà active/i));
 await check("MARKETPLACE_FILTER",async()=>{assert.deepEqual(await allowed(),[other]);assert.deepEqual(await offers(ph),[]);assert.equal((await offers(other))[0].quantite,20)});
 await check("NEW_RESERVATION_DENIED",async()=>denied(await reserve(),/suspendue.*disciplinaire/i));
 await check("OTHER_PHARMACY_RESERVATION_ALLOWED",async()=>assert.match(success(await reserve(other),"other pharmacy"),/^[a-f0-9-]{36}$/));
 await check("ERP_POS_PRESERVED",async()=>{const rows=success(await rpc("caisse_rechercher_produit",{p_pharmacie:ph,p_code_barre:"SM01001",p_recherche:null},cashier.token),"POS");assert.equal(rows.length,1);assert.equal(rows[0].quantite,20)});
 await check("IDENTITIES_AND_LINKS_PRESERVED",()=>{assert.equal(count("profiles","id="+quote(promoter.id)+" and actif and role='promoteur'"),1);assert.equal(count("pharmacies","id="+quote(ph)+" and actif and visible_recherche"),1);assert.equal(count("promoteur_pharmacies","promoteur_id="+quote(promoter.id)+" and pharmacie_id="+quote(ph)+" and actif"),1)});
 await check("RESERVATION_CANCELLATION_AND_RESTORE",()=>{for(const label of ["pending","preparing"])assert.equal(sql("select statut::text||':'||preparation_statut from public.reservations where id="+quote(ids[label])),"annulee:annulee");assert.equal(sql("select quantite from public.stocks where pharmacie_id="+quote(ph)+" and produit_id="+quote(product)),"20");assert.equal(sql("select stock_restored::text from public.reservations where id="+quote(ids.preparing)),"true");assert.equal(count("reservation_suspension_disciplinaire_audit","action='annulee'"),2)});
 await check("READY_PAID_COLLECTED_PRESERVED",()=>{for(const [label,status] of [["ready","confirmee"],["paid","payee"],["collected","retiree"],["unknown","confirmee"]])assert.equal(sql("select statut::text from public.reservations where id="+quote(ids[label])),status);assert.equal(count("reservation_suspension_disciplinaire_audit","action='echec_annulation' and reservation_id="+quote(ids.unknown)),1)});
 await check("AUDIT_AND_NOTIFICATIONS",()=>{assert.equal(count("promoteur_suspensions_disciplinaires_audit","action='suspension_creee' and acteur_id="+quote(admin.id)),1);assert.equal(count("journal_admin","action='promoteur_suspension_disciplinaire'"),1);assert.equal(count("notifications","type='suspension_disciplinaire' and user_id="+quote(promoter.id)),1);assert.equal(count("notifications","type='reservation_annulee_disciplinaire' and user_id="+quote(client.id)),2)});
 await check("DIRECT_TABLE_WRITE_DENIED",async()=>{for(const table of ["promoteur_suspensions_disciplinaires","promoteur_suspensions_disciplinaires_audit","reservation_suspension_disciplinaire_audit"]){const r=await req("/rest/v1/"+table,undefined,client.token,anon,"GET");assert.ok(!r.ok||Array.isArray(r.data)&&r.data.length===0,"private audit exposed");const w=await req("/rest/v1/"+table,{id:randomUUID()},client.token);assert.ok(!w.ok,"direct write accepted");}});
 await check("ADMIN_LIFTS",async()=>{assert.equal(success(await lift(admin.token,suspension),"lift"),true);assert.equal(count("promoteur_suspensions_disciplinaires","statut='levee' and leve_par="+quote(admin.id)),1)});
 await check("DUPLICATE_LIFT_DENIED",async()=>denied(await lift(admin.token,suspension),/déjà levée/i));
 await check("AFTER_LIFT_MARKETPLACE",async()=>{assert.deepEqual((await allowed()).sort(),[ph,other].sort());assert.equal((await offers(ph))[0].quantite,20);assert.match(success(await reserve(),"reserve after lift"),/^[a-f0-9-]{36}$/)});
 await check("LIFT_AUDIT_AND_NOTIFICATIONS",()=>{assert.equal(count("promoteur_suspensions_disciplinaires_audit","action='suspension_levee' and acteur_id="+quote(admin.id)),1);assert.equal(count("notifications","type='suspension_disciplinaire_levee' and user_id="+quote(promoter.id)),1);assert.equal(count("journal_admin","action='promoteur_suspension_disciplinaire_levee'"),1)});
 console.log("SM01_LOCAL_SUMMARY "+passed+"/"+(passed+failures.length)+" — actual migrations on scoped fixture, real JWT/PostgREST, not Replay or production");
 assert.equal(failures.length,0,failures.join(", "));
}
main().catch(e=>{console.error("SM01_LOCAL_FATAL "+String(e.message).split("\n")[0].slice(0,300));process.exitCode=1});
