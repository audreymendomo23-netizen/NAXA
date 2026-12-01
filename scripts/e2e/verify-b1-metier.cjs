"use strict";
// B1, no new business feature. Only Replay, named fixtures, real user JWTs.
// Privileged client is exclusively for identity checks and exact fixture cleanup.
const assert=require("node:assert/strict"), fs=require("node:fs");
const {randomUUID,createHash}=require("node:crypto");
const {createClient}=require("@supabase/supabase-js");
const {chromium}=require("playwright");
const {readAccessTokenFromCookies}=require("./read-ssr-access-token.cjs");
const replay="https://pwfftcsjyeibxxqhwysw.supabase.co",origin="http://127.0.0.1:3000";
assert.equal(process.env.NAXA_STORAGE_E2E_URL,replay);
const anon=process.env.NAXA_STORAGE_E2E_ANON_KEY;
assert.ok(anon&&process.env.NAXA_STORAGE_E2E_ADMIN_KEY&&process.env.RUNNER_TEMP);
const db=createClient(replay,process.env.NAXA_STORAGE_E2E_ADMIN_KEY,{auth:{persistSession:false,autoRefreshToken:false,detectSessionInUrl:false}});
const stateFile=process.env.RUNNER_TEMP+"/naxa-b1-metier-message.json";
const pharmacy="76dd4983-273a-4a83-ae3d-9a7838d3aa35";
assert.equal(process.env.NAXA_STORAGE_E2E_PROMOTEUR_PHARMACY_ID,pharmacy);
const other=process.env.NAXA_STORAGE_E2E_OTHER_PHARMACY_ID;
assert.ok(other&&other!==pharmacy);
const opts={auth:{persistSession:false,autoRefreshToken:false,detectSessionInUrl:false}};
const publicDb=createClient(replay,anon,opts);
const cases=[];
const sessionsByRole=new Map();
function roleLabel(v){return typeof v==="string"&&/^[a-z_]{1,48}$/.test(v)?v:"invalid_or_missing";}
function requireRoles(...keys){for(const key of keys)assert.ok(sessionsByRole.has(key),"prerequisite session unavailable: "+key);}
function checkRoles(name,keys,fn){return check(name,async()=>{requireRoles(...keys);await fn();});}
async function data(p,label){const r=await p;if(r.error)throw Error(label+" — SQL "+(r.error.code||"unknown"));return r.data;}
async function check(name,fn){try{await fn();cases.push(true);console.log("B1_METIER "+name+" PASS");}catch(e){cases.push(false);console.error("B1_METIER "+name+" FAIL — "+String(e.message).split("\n")[0].slice(0,180));}}
async function denied(p,label){const r=await p;assert.ok(r.error||r.data===false,label+" unexpectedly accepted");if(r.error)assert.ok(r.error.code!=="PGRST202"&&r.error.code!=="42883",label+" RPC missing");}
async function validateFixture(){
 const p=await data(db.from("pharmacies").select("id,actif,est_demo,archivee_le").eq("id",pharmacy).single(),"pharmacy fixture");
 assert.equal(p.actif,true);assert.equal(p.est_demo,true);assert.equal(p.archivee_le,null);
 const cl=await data(db.from("profiles").select("id,role,actif").eq("username","naxa_e2e_acheteur").single(),"client fixture");
 const u=await data(db.auth.admin.getUserById(cl.id),"Auth client fixture");
 assert.equal(cl.role,"client");assert.equal(cl.actif,true);assert.equal(u.user.email,"naxa.e2e.client-acheteur@example.invalid");
 assert.equal(u.user.user_metadata?.naxa_e2e_fixture,"NAXA-E2E-PHARMACY-STAFF-20261115");
 assert.equal(u.user.user_metadata?.naxa_e2e_persona,"client");
 return cl.id;
}
async function cleanup(){
 if(!fs.existsSync(stateFile))return;
 const st=JSON.parse(fs.readFileSync(stateFile,"utf8"));
 assert.equal(st.clientId,await validateFixture());assert.equal(st.pharmacy,pharmacy);
 assert.match(st.tag,/^B1-E2E-[0-9a-f-]{36}$/);
 const thread=await data(db.from("fils_messages").select("id,anonyme").eq("client_id",st.clientId).eq("pharmacie_id",pharmacy).maybeSingle(),"cleanup thread");
 if(thread){
  if(st.originalThread)assert.equal(thread.id,st.originalThread);
  await data(db.from("notifications").delete().eq("fil_id",thread.id).like("corps","%"+st.tag+"%"),"cleanup notifications");
  await data(db.from("messages_pharmacie").delete().eq("fil_id",thread.id).like("corps",st.tag+"%"),"cleanup messages");
  const remain=await data(db.from("messages_pharmacie").select("id").eq("fil_id",thread.id).like("corps",st.tag+"%"),"verify cleanup");
  assert.equal(remain.length,0);
  const notifs=await data(db.from("notifications").select("id").eq("fil_id",thread.id).like("corps","%"+st.tag+"%"),"verify notification cleanup");assert.equal(notifs.length,0);
  if(!st.originalThread){
   const rows=await data(db.from("messages_pharmacie").select("id").eq("fil_id",thread.id).limit(1),"empty temporary thread");
   assert.equal(rows.length,0,"temporary thread contains unrelated messages; refuse deletion");
   await data(db.from("fils_messages").delete().eq("id",thread.id).eq("client_id",st.clientId).eq("pharmacie_id",pharmacy),"delete temporary thread");
  }else assert.equal(thread.anonyme,st.anonyme,"existing anonymity modified");
 }
 fs.unlinkSync(stateFile);console.log("B1_METIER_MESSAGE_CLEANUP_PASS");
}
async function login(browser,key,username,space,expected){
 const ctx=await browser.newContext();
 let token;
 try{
  await ctx.addCookies([{name:"naxa-age-status-v2",value:"adult",url:origin}]);
  const file=process.env["NAXA_STORAGE_E2E_"+key+"_PASSWORD_FILE"];
  assert.ok(file&&fs.existsSync(file),key+" fixture password file unavailable");
  const pwd=fs.readFileSync(file,"utf8");assert.ok(pwd,key+" fixture password empty");
  const r=await ctx.request.post(origin+"/api/auth/login",{data:{username,password:pwd,remember:false,espace:space},timeout:45000});
  assert.equal(r.status(),200,key+" login HTTP "+r.status());
  token=readAccessTokenFromCookies(await ctx.cookies());
  const sess=await ctx.request.get(origin+"/api/v1/auth/session",{headers:{Authorization:"Bearer "+token}});
  assert.equal(sess.status(),200,key+" bootstrap");
  const profile=await sess.json();
  const client=createClient(replay,anon,{...opts,global:{headers:{Authorization:"Bearer "+token}}});
  assert.equal(profile.ok,true,key+" bootstrap ok flag");
  const resolved=await data(client.rpc("naxa_business_function"),key+" JWT business role");
  console.log("B1_METIER_SESSION "+key+" expected="+expected+" rpc="+roleLabel(resolved)+" bootstrap="+roleLabel(profile.profile?.activeRole)+" workspace="+roleLabel(profile.profile?.activeWorkspace));
  assert.equal(resolved,expected,key+" JWT business role expected "+expected+" observed "+roleLabel(resolved));
  assert.equal(profile.profile?.activeRole,expected,key+" bootstrap role expected "+expected+" observed "+roleLabel(profile.profile?.activeRole));
  const identity=await client.auth.getUser(token);assert.ok(!identity.error&&identity.data.user,key+" JWT identity");
  assert.equal(profile.user?.id,identity.data.user.id,key+" bootstrap JWT identity mismatch");
  assert.equal(profile.profile?.active,true,key+" inactive bootstrap profile");
  if(key==="COMPTABLE"||key==="LIVREUR")assert.equal(profile.profile.activePharmacyId,pharmacy,key+" bootstrap pharmacy mismatch");
  console.log("B1_METIER_SESSION "+key+" PASS");
  return {ctx,token,client,id:profile.user.id,profile:profile.profile};
 }catch(e){try{if(token)await fetch(replay+"/auth/v1/logout?scope=local",{method:"POST",headers:{apikey:anon,Authorization:"Bearer "+token}});}finally{await ctx.close();}throw e;}
}
async function messaging(client,promoter){
 const clientId=await validateFixture();assert.equal(client.id,clientId);
 const link=await data(db.from("promoteur_pharmacies").select("actif").eq("promoteur_id",promoter.id).eq("pharmacie_id",pharmacy).single(),"fixture ownership");assert.equal(link.actif,true);
 const before=await data(db.from("fils_messages").select("id,anonyme").eq("client_id",clientId).eq("pharmacie_id",pharmacy).maybeSingle(),"existing thread");
 const tag="B1-E2E-"+randomUUID();
 fs.writeFileSync(stateFile,JSON.stringify({clientId,pharmacy,tag,originalThread:before?.id||null,anonyme:before?.anonyme??true}),{mode:0o600,flag:"wx"});
 try{
  const thread=await data(client.client.rpc("envoyer_message_client",{p_pharmacie:pharmacy,p_produit:null,p_corps:tag+" demande",p_anonyme:before?.anonyme??true}),"send client message");
  if(before)assert.equal(thread,before.id);
  const messages=await data(promoter.client.from("messages_pharmacie").select("id,corps,expediteur").eq("fil_id",thread).eq("corps",tag+" demande"),"pharmacy receives");
  assert.equal(messages.length,1);assert.equal(messages[0].expediteur,"client");
  const pNotif=await data(promoter.client.from("notifications").select("id").eq("fil_id",thread).like("corps","%"+tag+" demande%"),"pharmacy notification");
  assert.equal(pNotif.length,1);
  const reply=await data(promoter.client.rpc("repondre_message",{p_fil:thread,p_corps:tag+" réponse"}),"pharmacy reply");
  const read=await data(client.client.from("messages_pharmacie").select("id,expediteur,corps").eq("id",reply).single(),"client reads response");
  assert.equal(read.corps,tag+" réponse");assert.equal(read.expediteur,"pharmacie");
  const n=await data(client.client.from("notifications").select("id,lu_le").eq("fil_id",thread).eq("corps",tag+" réponse").single(),"client notification");
  assert.equal(n.lu_le,null);
  assert.equal(await data(promoter.client.rpc("mark_user_notification_read",{p_notification_id:n.id}),"nonrecipient read marker"),false);
  const unauthorized=await data(promoter.client.from("notifications").select("id").eq("id",n.id),"notification RLS");assert.equal(unauthorized.length,0);
  assert.equal(await data(client.client.rpc("mark_user_notification_read",{p_notification_id:n.id}),"recipient read marker"),true);
  const updated=await data(client.client.from("notifications").select("lu_le").eq("id",n.id).single(),"read persisted");assert.ok(updated.lu_le);
  console.log("B1_METIER_MESSAGE_NOTIFICATION_EFFECT_PASS");
 }finally{await cleanup();}
}
async function main(){
 const browser=await chromium.launch({headless:true});const sessions=[];
 try{
  // Exactly five logins; independent authenticated contexts.
  for(const spec of [["CLIENT","naxa_e2e_acheteur","client","client"],["PROMOTEUR","naxa_e2e_promoteur","pharmacie","promoteur"],["COMPTABLE","naxa_e2e_comptable","pharmacie","comptable"],["LIVREUR","naxa_e2e_livreur","pharmacie","livreur"],["ADMIN","e2e_admin_261104",null,"admin"]]){
   try{const session=await login(browser,...spec);sessions.push(session);sessionsByRole.set(spec[0],session);}
   catch(e){console.error("B1_METIER_SESSION "+spec[0]+" FAIL — "+String(e.message).split("\n")[0].slice(0,180));}
  }
  const [client,promoter,accountant,courier,admin]=["CLIENT","PROMOTEUR","COMPTABLE","LIVREUR","ADMIN"].map(k=>sessionsByRole.get(k));
  await Promise.all([
   checkRoles("F23_F41_NOTIFICATION_AND_MESSAGING",["CLIENT","PROMOTEUR"],()=>messaging(client,promoter)),
   checkRoles("F02_ACCOUNTING_SCOPE",["CLIENT","COMPTABLE"],async()=>{
    assert.equal(accountant.profile.activePharmacyId,pharmacy);
    assert.equal(await data(accountant.client.rpc("compta_scope_autorise",{p_pharmacie:pharmacy}),"accounting scope"),true);
    assert.equal(await data(accountant.client.rpc("compta_scope_autorise",{p_pharmacie:other}),"cross pharmacy scope"),false);
    assert.equal(await data(client.client.rpc("compta_scope_autorise",{p_pharmacie:pharmacy}),"client accounting scope"),false);
    const forbidden=await client.ctx.request.get(origin+"/api/pharmacie/comptable/exports?type=ventes&format=pdf");assert.equal(forbidden.status(),403);
   }),
   checkRoles("F42_AUDIT_EXPORT_INTEGRITY",["COMPTABLE"],async()=>{
    const r=await accountant.ctx.request.get(origin+"/api/pharmacie/comptable/exports?type=ventes&format=xlsx");
    assert.equal(r.status(),200);const bytes=await r.body();
    assert.equal(bytes.subarray(0,2).toString(),"PK");
    assert.equal(r.headers()["x-naxa-export-sha256"],createHash("sha256").update(bytes).digest("hex"));
    assert.equal(await data(accountant.client.rpc("compta_verifier_audit",{p_pharmacie:pharmacy}),"audit hash chain"),true);
    const a=await data(accountant.client.from("compta_audit").select("action,pharmacie_id").eq("pharmacie_id",pharmacy).eq("action","export_generation").limit(1),"audit event");
    assert.equal(a.length,1);assert.equal(a[0].pharmacie_id,pharmacy);
    const outside=await data(accountant.client.from("compta_audit").select("pharmacie_id").eq("pharmacie_id",other).limit(1),"audit isolation");assert.equal(outside.length,0);
   }),
   checkRoles("F54_COURIER_ROLE_DATA",["CLIENT","LIVREUR"],async()=>{
    assert.equal(courier.profile.activePharmacyId,pharmacy);
    const missions=await data(courier.client.rpc("naxa_delivery_my_missions",{p_include_history:true}),"courier missions");
    assert.ok(Array.isArray(missions),"courier missions must be a list");
    const perf=await data(courier.client.rpc("naxa_delivery_my_performance",{p_days:30}),"courier performance");assert.notEqual(perf,null);
    const forbidden=await client.client.rpc("naxa_delivery_my_missions",{p_include_history:true});
    assert.ok(forbidden.error||Array.isArray(forbidden.data)&&forbidden.data.length===0,"client must not see courier missions");
   }),
   checkRoles("F44_F45_ADMIN_SUBSCRIPTION_DENIAL",["CLIENT","ADMIN"],async()=>{
    const nonexistent=randomUUID();
    for(const [name,args] of [["admin_confirmer_reglement_partenaire",{p_reglement:nonexistent,p_admin:admin.id}],["admin_refuser_reglement_partenaire",{p_reglement:nonexistent,p_admin:admin.id,p_motif:"Refus fictif E2E"}]]){
     const r=await client.client.rpc(name,args);assert.equal(r.error?.code,"42501","nonadmin denial "+name);
    }
    const r=await client.ctx.request.get(origin+"/admin/abonnements-partenaires",{maxRedirects:0});assert.ok([302,303,307,308].includes(r.status()));
   }),
   checkRoles("ADMIN_DISCIPLINE_AND_RECALL_DENIAL",["CLIENT","PROMOTEUR","COMPTABLE","LIVREUR","ADMIN"],async()=>{
    // No real target or valid broadcast payload: even Admin must reject input.
    // Compare the Admin's validation failure with the non-Admin's authorization
    // failure. An absent RPC, generic input failure or no-op is NOT a pass.
    const nonexistent=randomUUID();
    const specs=[
     {name:"admin_suspendre_promoteur_disciplinaire",args:{p_promoteur:nonexistent,p_observations:"Refus fictif E2E"},adminValidation:/promoteur introuvable/i},
     {name:"admin_lever_suspension_promoteur",args:{p_suspension:nonexistent,p_motif:"Refus fictif E2E"},adminValidation:/suspension disciplinaire introuvable/i},
     {name:"admin_avis_rappel_lot_diffuser",args:{p_produit_nom:"",p_numero_lot:"",p_reference_avis:null,p_motif:"",p_consigne:""},adminValidation:/produit requis/i},
    ];
    const failures=[];
    for(const spec of specs){
     for(const [key,session] of [["CLIENT",client],["PROMOTEUR",promoter],["COMPTABLE",accountant],["LIVREUR",courier],["ADMIN",admin]]){
      try{
       const r=await session.client.rpc(spec.name,spec.args);
       const code=typeof r.error?.code==="string"&&/^[A-Z0-9]{5,10}$/.test(r.error.code)?r.error.code:"none";
       const message=String(r.error?.message??"");
       const missing=["PGRST202","42883"].includes(code);
       const deniedByRole=Boolean(r.error)&&!missing&&(
        code==="42501"||/administrateur (actif )?requis|(?:réservée?|reservee?) à l.administration NAXA|accès administrateur|admin(?:istrateur)? (?:actif )?required|admin required|accès refusé/i.test(message));
       const invalidInput=Boolean(r.error)&&!missing&&spec.adminValidation.test(message);
       const outcome=missing?"RPC_MISSING":!r.error?"UNEXPECTED_SUCCESS":deniedByRole?"ROLE_DENIED":invalidInput?"INVALID_TARGET_OR_PAYLOAD":"OTHER_ERROR";
       const ok=key==="ADMIN"?invalidInput:deniedByRole;
       console.log("B1_DISCIPLINE_GUARD "+spec.name+" "+key+" code="+code+" http="+r.status+" outcome="+outcome+" "+(ok?"PASS":"FAIL"));
       if(!ok)failures.push(spec.name+"/"+key+"/"+outcome+"/"+code);
      }catch(e){failures.push(spec.name+"/"+key+"/TRANSPORT_ERROR");console.error("B1_DISCIPLINE_GUARD "+spec.name+" "+key+" TRANSPORT_ERROR");}
     }
    }
    assert.equal(failures.length,0,"discipline/recall guard failures: "+failures.join("; "));
   }),
   checkRoles("F04_GARDE_ADMIN_AND_PUBLIC",["CLIENT","ADMIN"],async()=>{
    assert.equal((await client.ctx.request.get(origin+"/api/admin/gardes")).status(),403);
    const r=await admin.ctx.request.get(origin+"/api/admin/gardes");assert.equal(r.status(),200);assert.ok(Array.isArray((await r.json()).pharmacies));
    const bad=await admin.ctx.request.post(origin+"/api/admin/gardes",{data:{pharmacyId:pharmacy,action:"publier",debut:"invalid",fin:"invalid",sourceUrl:"invalid"}});assert.equal(bad.status(),400);
    const pub=await fetch(origin+"/api/pharmacies/gardes");assert.equal(pub.status,200);const payload=await pub.json();assert.equal(payload.ok,true);assert.ok(Array.isArray(payload.pharmacies));
    assert.ok(payload.pharmacies.every(row=>row.id!==pharmacy),"demo pharmacy must not be published");
   }),
   checkRoles("GEO_LOCAL_REFERENCE_AND_ADMIN_DENIAL",["CLIENT","ADMIN"],async()=>{
    assert.equal((await client.ctx.request.get(origin+"/api/admin/geolocalisation-osm")).status(),403);
    assert.equal((await admin.ctx.request.get(origin+"/api/admin/geolocalisation-osm")).status(),200);
    const r=await fetch(origin+"/api/geolocalisation/recherche?q=x");assert.equal(r.status,400);
    const loc=await fetch(origin+"/api/geolocalisation/recherche?q=Douala");assert.ok([200,409].includes(loc.status),"local reference HTTP "+loc.status);
    const result=await loc.json();const rows=loc.status===409?result.candidates:[result];assert.ok(Array.isArray(rows)&&rows.length>0);assert.ok(rows.every(x=>Number.isFinite(x.lat)&&Number.isFinite(x.lng)&&x.lat>=1.5&&x.lat<=13.2&&x.lng>=8.2&&x.lng<=16.5));
   })
  ]);
 }finally{
  for(const x of sessions){try{await fetch(replay+"/auth/v1/logout?scope=local",{method:"POST",headers:{apikey:anon,Authorization:"Bearer "+x.token}});}finally{await x.ctx.close();}}
  await browser.close();
 }
 const pass=cases.filter(Boolean).length;console.log("B1_METIER_SUMMARY "+pass+"/"+cases.length+" — targeted effects/guards, not whole CDC");
 assert.equal(cases.length,8,"all eight business controls must report");assert.equal(sessionsByRole.size,5,"all five real sessions required");assert.equal(pass,8,"all eight business controls must pass");
}
(process.argv.includes("--cleanup")?cleanup():main()).catch(e=>{console.error("B1_METIER_FATAL "+String(e.message).split("\n")[0].slice(0,180));const frame=String(e.stack||"").split("\n").find(line=>line.includes("verify-b1-metier.cjs:"));if(frame)console.error("B1_METIER_FATAL_LOCATION "+frame.trim().slice(0,220));process.exitCode=1;});
