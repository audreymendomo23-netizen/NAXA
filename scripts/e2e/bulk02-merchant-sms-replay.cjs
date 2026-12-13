"use strict";
const assert = require("node:assert/strict");
const fs = require("node:fs");
const { randomUUID } = require("node:crypto");
const base = "https://pwfftcsjyeibxxqhwysw.supabase.co";
const anon = process.env.NAXA_REPLAY_ANON_KEY, admin = process.env.NAXA_REPLAY_ADMIN_KEY;
const pharmacy = "1a4f1ce5-cccf-477e-9a5b-474c8c9fc713";
assert.equal(process.env.NEXT_PUBLIC_SUPABASE_URL, base);
assert.ok(anon && admin && process.env.RUNNER_TEMP);
const patientFile = process.env.RUNNER_TEMP + "/naxa-bulk02-session.json";
const stateFile = process.env.RUNNER_TEMP + "/naxa-bulk02-reader.json";
function save(s) { fs.writeFileSync(stateFile, JSON.stringify(s), {mode:0o600}); }
async function request(url,method,key,token,body,expected=200) {
  const headers = {"Content-Type":"application/json"};
  if(key) headers.apikey=key;
  if(token) headers.Authorization="Bearer "+token;
  else if(key && !key.startsWith("sb_")) headers.Authorization="Bearer "+key;
  const r=await fetch(url,{method,headers,body:body===undefined?undefined:JSON.stringify(body),redirect:"error",signal:AbortSignal.timeout(30000)});
  assert.ok((Array.isArray(expected)?expected:[expected]).includes(r.status),method+" "+new URL(url).pathname.replace(/\/users\/.+/,"/users/[fixture]")+" HTTP "+r.status);
  const t=await r.text();return t?JSON.parse(t):null;
}
const db=(path,method="GET",body)=>request(base+"/rest/v1/"+path,method,admin,null,body,method==="POST"?[200,201,204]:[200,204]);
const authAdmin=(path,method="GET",body)=>request(base+"/auth/v1/admin/users"+path,method,admin,null,body,[200,201,204]);
const login=(email,password)=>request(base+"/auth/v1/token?grant_type=password","POST",anon,null,{email,password});
const rpc=(name,token,body)=>request(base+"/rest/v1/rpc/"+name,"POST",anon,token,body,[200,204]);
const api=(path,token,body,status=200)=>request("http://127.0.0.1:3000"+path,body===undefined?"GET":"POST",null,token,body,status);
const normalize=v=>String(v).toUpperCase().replace(/[^A-Z0-9]/g,"");
async function logout(token){if(token)await request(base+"/auth/v1/logout?scope=local","POST",anon,token,undefined,[200,204]);}
async function run(){
  const p=JSON.parse(fs.readFileSync(patientFile,"utf8"));
  assert.match(p.email,/^naxa-bulk02-[0-9a-f-]{36}@example\.invalid$/);
  const ph=await db("pharmacies?select=id,nom,visible_recherche,actif&id=eq."+pharmacy);
  assert.equal(ph.length,1);assert.equal(ph[0].nom,"NAXA E2E — Pharmacie de recette (non commerciale)");assert.equal(ph[0].visible_recherche,false);
  // Replay-only fixture seed by CI service role; never log in as or modify the existing promoter.
  const sponsor="b5b79627-46ac-4dea-8ea9-6f0464cb3404";
  const sponsorAuth=await authAdmin("/"+sponsor);
  assert.equal(sponsorAuth.email,"naxa.e2e.promoteur@example.invalid");
  const links=await db("promoteur_pharmacies?select=pharmacie_id&actif=eq.true&promoteur_id=eq."+sponsor+"&pharmacie_id=eq."+pharmacy);
  assert.equal(links.length,1);
  const profiles=await db("profiles?select=role,actif&id=eq."+sponsor);
  assert.equal(profiles.length,1);assert.equal(profiles[0].role,"promoteur");assert.equal(profiles[0].actif,true);
  let cashier, patient;
  try{
    const email="naxa-bulk02-reader-"+randomUUID()+"@example.invalid", password=randomUUID()+"Aa!9";
    const user=await authAdmin("","POST",{email,password,email_confirm:true,user_metadata:{username:"reader"+randomUUID().replaceAll("-","").slice(0,18),first_name:"Recette",last_name:"Lecteur",phone:"+237000000000",phone_country:"CM",date_of_birth:"1990-01-01",consent_accepted:true,naxa_storage_e2e:true}});
    const s={id:user.id,email,orderId:p.orderId,patientId:p.id,reference:p.reference,installation:randomUUID()};
    save(s);
    const reader=await db("profiles?select=id,role,actif,age_verified&id=eq."+user.id);
    assert.equal(reader.length,1);assert.equal(reader[0].role,"client");assert.equal(reader[0].actif,true);assert.equal(reader[0].age_verified,true);
    s.assignment=randomUUID();save(s);
    await db("naxa_professional_assignments","POST",{id:s.assignment,profile_id:user.id,pharmacie_id:pharmacy,fonction:"caisse",role_code:"caisse",statut:"active",nature_affectation:"urgence",commence_at:new Date(Date.now()-1000).toISOString(),expire_at:new Date(Date.now()+3600000).toISOString(),accorde_par:sponsor,motif:"Fixture CI service_role Replay BULK02, sponsor de recette, aucun acte du promoteur"});
    const seeded=await db("naxa_professional_assignments?select=id,profile_id,pharmacie_id,role_code,statut&id=eq."+s.assignment);
    assert.equal(seeded.length,1);assert.equal(seeded[0].profile_id,user.id);assert.equal(seeded[0].pharmacie_id,pharmacy);assert.equal(seeded[0].role_code,"caisse");assert.equal(seeded[0].statut,"active");
    console.log("BULK02_READER_FIXTURE_ASSIGNED");
    cashier=await login(email,password);
    await rpc("naxa_select_active_role",cashier.access_token,{p_role_code:"caisse",p_pharmacie_id:pharmacy});
    assert.equal(await rpc("naxa_business_function",cashier.access_token,{}),"caisse");
    const registration=await api("/api/paiements/android-device",cashier.access_token,{workspace:"pharmacie",installationId:s.installation,deviceName:"BULK02 SYNTHETIC READER",notificationConsent:false});
    assert.equal(registration.workspaceId,pharmacy);
    s.deviceId=registration.deviceId;save(s);
    const credentials={deviceId:registration.deviceId,deviceToken:registration.deviceToken};
    const smsDate=new Date().toISOString().slice(0,19).replace("T"," ");
    const message={...credentials,canal:"mtn_momo",senderOriginAddress:"MobileMoney",smsReceivedAt:new Date().toISOString(),smsText:"Vous avez reçu 2 500 FCFA de Client Test (237000000001) sur votre compte Mobile Money à "+smsDate+". Identifiant de transaction financière : "+p.reference};
    await api("/api/paiements/android-sms",cashier.access_token,message,403);
    await api("/api/paiements/android-device/sms-consent",cashier.access_token,{...credentials,enabled:true});
    await api("/api/paiements/android-sms",cashier.access_token,{...message,deviceToken:"wrong-synthetic-token-000000000000000000000"},403);
    await api("/api/paiements/android-sms",cashier.access_token,{...message,senderOriginAddress:"Unknown"},400);
    patient=await login(p.email,p.password);
    const confirmationPath="/api/client/paiements/livraison/confirmation/"+p.orderId;
    assert.equal((await api(confirmationPath,patient.access_token)).status,"awaiting_merchant_sms");
    const event=await api("/api/paiements/android-sms",cashier.access_token,message,202);
    assert.equal(event.direction,"merchant_credit");assert.equal(event.amount,2500);assert.equal(normalize(event.reference),normalize(p.reference));s.eventId=event.eventId;save(s);
    const after=await api(confirmationPath,patient.access_token);
    assert.equal(after.status,"financially_confirmed_waiting_pos");
    assert.equal(after.confirmation.amount,2500);assert.equal(normalize(after.confirmation.transactionReference),normalize(p.reference));
    const duplicate=await api("/api/paiements/android-sms",cashier.access_token,message,200);
    assert.equal(duplicate.status,"duplicate");
    assert.equal((await api(confirmationPath,patient.access_token)).confirmation.receiptNumber,after.confirmation.receiptNumber);
    const orders=await db("reservations?select=paiement_statut&id=eq."+p.orderId+"&client_id=eq."+p.id);
    assert.equal(orders[0].paiement_statut,"a_verifier");
    await api("/api/paiements/android-device/sms-consent",cashier.access_token,{...credentials,enabled:false});
    await api("/api/paiements/android-sms",cashier.access_token,message,403);
    await api("/api/paiements/android-device/sms-consent",cashier.access_token,{...credentials,enabled:true});
    await db("naxa_professional_assignments?id=eq."+s.assignment+"&profile_id=eq."+s.id+"&pharmacie_id=eq."+pharmacy,"PATCH",{statut:"revoked",revoque_par:sponsor,revoque_at:new Date().toISOString(),motif_revocation:"Révocation fixture CI Replay, sans acte du promoteur"});
    const revoked=await db("naxa_professional_assignments?select=statut&id=eq."+s.assignment);
    assert.equal(revoked[0].statut,"revoked");
    await api("/api/paiements/android-sms",cashier.access_token,message,403);
    console.log("BULK02_MERCHANT_HTTP_PAIR_CONSENT_REVOKE_PASS");
  }finally{await logout(patient?.access_token);await logout(cashier?.access_token);}
}
async function cleanup(){
  if(!fs.existsSync(stateFile))return;
  const s=JSON.parse(fs.readFileSync(stateFile,"utf8"));
  assert.match(s.email,/^naxa-bulk02-reader-[0-9a-f-]{36}@example\.invalid$/);
  const reader=await authAdmin("/"+s.id);
  assert.equal(reader.email,s.email);
  assert.equal(reader.user_metadata?.naxa_storage_e2e,true);
  const order=(await db("reservations?select=id,client_id,pharmacie_id,paiement_statut&id=eq."+s.orderId))[0];
  if(order){
    assert.equal(order.client_id,s.patientId);assert.equal(order.pharmacie_id,pharmacy);assert.equal(order.paiement_statut,"a_verifier");
    const f="reservation_id=eq."+s.orderId+"&client_id=eq."+s.patientId;
    const confirmations=await db("naxa_delivery_payment_confirmations?select=id,transaction_reference,merchant_evidence_id&"+f);
    for(const c of confirmations){
      assert.equal(normalize(c.transaction_reference),normalize(s.reference));
      const e=(await db("naxa_payment_evidence_intake?select=id,actor_id,device_id&id=eq."+c.merchant_evidence_id))[0];
      assert.equal(e.actor_id,s.id);assert.equal(e.device_id,s.deviceId);
      await db("naxa_delivery_payment_confirmations?id=eq."+c.id+"&"+f,"DELETE");
    }
    await db("naxa_delivery_payment_records?"+f,"DELETE");
    await db("naxa_delivery_payment_intents?"+f,"DELETE");
  }
  const devices=await db("naxa_payment_notification_devices?select=id&user_id=eq."+s.id+"&installation_id=eq."+s.installation+"&workspace_id=eq."+pharmacy);
  for(const d of devices){
    await db("naxa_payment_evidence_intake?device_id=eq."+d.id+"&actor_id=eq."+s.id,"DELETE");
    await db("naxa_payment_notification_devices?id=eq."+d.id+"&user_id=eq."+s.id,"DELETE");
  }
  if(s.assignment) await db("naxa_professional_assignments?id=eq."+s.assignment+"&profile_id=eq."+s.id+"&pharmacie_id=eq."+pharmacy,"DELETE");
  await db("naxa_profile_active_roles?profile_id=eq."+s.id,"DELETE");

  // The assignment trigger also creates a domain row with ON DELETE RESTRICT.
  const scope="profile_id=eq."+s.id;
  assert.deepEqual(await db("naxa_professional_assignments?select=id&"+scope),[]);
  await db("naxa_professional_account_domains?"+scope+"&domain_code=eq.PHARMACIE","DELETE");
  assert.deepEqual(await db("naxa_professional_account_domains?select=profile_id&"+scope),[]);
  await authAdmin("/"+s.id,"DELETE");
  fs.unlinkSync(stateFile);
  console.log("BULK02_MERCHANT_FIXTURE_CLEANUP_PASS");
}
(async()=>{if(process.argv[2]==="cleanup")await cleanup();else if(process.argv[2]==="run")await run();else throw Error("bad command");})().catch(e=>{console.error("Merchant SMS Replay qualification failed:",String(e.message).split("\n")[0]);process.exitCode=1;});
