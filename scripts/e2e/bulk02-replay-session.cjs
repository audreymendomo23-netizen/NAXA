"use strict";
// Only a dedicated disposable Replay account, never an existing patient.
// Called in protected CI; no keys, passwords or tokens are printed.
const { randomUUID } = require("node:crypto");
const fs = require("node:fs");
const assert = require("node:assert/strict");
const base = "https://pwfftcsjyeibxxqhwysw.supabase.co";
const anon = process.env.NAXA_REPLAY_ANON_KEY;
const admin = process.env.NAXA_REPLAY_ADMIN_KEY;
const file = process.env.RUNNER_TEMP + "/naxa-bulk02-session.json";
const pharmacy = "1a4f1ce5-cccf-477e-9a5b-474c8c9fc713";
if (process.env.NEXT_PUBLIC_SUPABASE_URL !== base || !anon || !admin)
  throw new Error("Protected Replay configuration missing");
async function req(path, method, key, body, token) {
  const headers = {apikey:key, "Content-Type":"application/json"};
  if (token) headers.Authorization = "Bearer " + token;
  else if (!key.startsWith("sb_")) headers.Authorization = "Bearer " + key;
  const r=await fetch(base+path,{method,headers,body:body===undefined?undefined:JSON.stringify(body),redirect:"error",signal:AbortSignal.timeout(30000)});
  if(!r.ok) throw new Error(method+" "+path.split("?")[0].replace(/\/users\/.+/,"/users/[fixture]")+" HTTP "+r.status);
  const t=await r.text(); return t?JSON.parse(t):{};
}
async function setup(){
  // Other Replay suites briefly expose the same synthetic pharmacy. Never change
  // its visibility or seed an order until the isolated state is restored.
  for(let attempt=0;;attempt++){
    const p=await req("/rest/v1/pharmacies?select=nom,visible_recherche,actif,archivee_le&id=eq."+pharmacy,"GET",admin);
    assert.equal(p.length,1);
    assert.equal(p[0].nom,"NAXA E2E — Pharmacie de recette (non commerciale)");

    assert.equal(p[0].actif,true);
    assert.equal(p[0].archivee_le,null);
    if(p[0].visible_recherche===false) break;
    assert.equal(p[0].visible_recherche,true);
    assert.ok(attempt<24,"Replay pharmacy still in use");
    await new Promise(resolve=>setTimeout(resolve,5000));
  }
  const email="naxa-bulk02-"+randomUUID()+"@example.invalid", password=randomUUID()+"Aa!9";
  const user=await req("/auth/v1/admin/users","POST",admin,{email,password,email_confirm:true,user_metadata:{username:'lab'+randomUUID().replaceAll('-','').slice(0,20),first_name:'Recette',last_name:'BULK02',phone:'+237000000000',phone_country:'CM',date_of_birth:'1990-01-01',consent_accepted:true,naxa_storage_e2e:true}});
  assert.match(user.id,/^[0-9a-f-]{36}$/i);
  fs.writeFileSync(file,JSON.stringify({id:user.id,email,password}),{mode:0o600});
  // Use the regular Auth trigger to create a synthetic Patient profile.
  const rows=await req("/rest/v1/profiles?select=id,role,actif,age_verified&id=eq."+user.id,"GET",admin);
  assert.equal(rows.length,1,"Regular onboarding did not create a fixture profile");
  assert.equal(rows[0].role,"client");
  assert.equal(rows[0].actif,true);
  assert.equal(rows[0].age_verified,true);
  const existing=await req("/rest/v1/naxa_merchant_payment_destinations?select=id&pharmacie_id=eq."+pharmacy,"GET",admin);
  assert.equal(existing.length,0,"Refusing to change existing merchant destinations");
  const orderId=randomUUID(), destinationId=randomUUID(), reference="BULK02-"+randomUUID();
  const record={id:user.id,email,password,orderId,destinationId,reference};
  fs.writeFileSync(file,JSON.stringify(record),{mode:0o600});
  await req("/rest/v1/naxa_merchant_payment_destinations","POST",admin,{id:destinationId,pharmacie_id:pharmacy,canal:"mtn_momo",merchant_name:"BULK02 SYNTHETIC "+destinationId,merchant_phone:"237000000000",merchant_code:"000000",is_active:true});
  await req("/rest/v1/reservations","POST",admin,{id:orderId,client_id:user.id,pharmacie_id:pharmacy,mode:"commande",statut:"confirmee",commande_statut:"acceptee",total:1000,frais_livraison:1500,paiement_mode:"mtn_marchand",paiement_statut:"a_verifier",livraison_confirmee_stock_at:new Date().toISOString(),expires_at:new Date(Date.now()+3600000).toISOString(),stock_decremented:false});
  console.log("BULK02_EPHEMERAL_PATIENT_AND_ORDER_READY");
  await prepareDriveCashier(record);
}
// Reuse the previously qualified merchant Replay assignment contract, without
// registering a payment device, posting SMS or changing the existing sponsor.
async function prepareDriveCashier(record){
  const sponsor="b5b79627-46ac-4dea-8ea9-6f0464cb3404";
  const sponsorAuth=await req("/auth/v1/admin/users/"+sponsor,"GET",admin);
  assert.equal(sponsorAuth.email,"naxa.e2e.promoteur@example.invalid");
  const links=await req("/rest/v1/promoteur_pharmacies?select=pharmacie_id&actif=eq.true&promoteur_id=eq."+sponsor+"&pharmacie_id=eq."+pharmacy,"GET",admin);
  assert.equal(links.length,1);
  const sponsors=await req("/rest/v1/profiles?select=role,actif&id=eq."+sponsor,"GET",admin);
  assert.equal(sponsors.length,1);assert.equal(sponsors[0].role,"promoteur");assert.equal(sponsors[0].actif,true);
  const email="naxa-drive02-cashier-"+randomUUID()+"@example.invalid",password=randomUUID()+"Aa!9";
  const user=await req("/auth/v1/admin/users","POST",admin,{email,password,email_confirm:true,user_metadata:{username:"drive"+randomUUID().replaceAll("-","").slice(0,20),first_name:"Recette",last_name:"DriveCaisse",phone:"+237000000000",phone_country:"CM",date_of_birth:"1990-01-01",consent_accepted:true,naxa_storage_e2e:true}});
  assert.match(user.id,/^[0-9a-f-]{36}$/i);
  const cashier={id:user.id,email,password,assignment:randomUUID(),pharmacy};
  record.driveCashier=cashier;
  fs.writeFileSync(file,JSON.stringify(record),{mode:0o600});
  const profiles=await req("/rest/v1/profiles?select=id,role,actif,age_verified&id=eq."+user.id,"GET",admin);
  assert.equal(profiles.length,1);assert.equal(profiles[0].role,"client");assert.equal(profiles[0].actif,true);assert.equal(profiles[0].age_verified,true);
  await req("/rest/v1/naxa_professional_assignments","POST",admin,{id:cashier.assignment,profile_id:user.id,pharmacie_id:pharmacy,fonction:"caisse",role_code:"caisse",statut:"active",nature_affectation:"urgence",commence_at:new Date(Date.now()-1000).toISOString(),expire_at:new Date(Date.now()+3600000).toISOString(),accorde_par:sponsor,motif:"Fixture CI service_role Replay DRIVE-02, aucun acte du promoteur"});
  const login=await req("/auth/v1/token?grant_type=password","POST",anon,{email,password});
  try{
    await req("/rest/v1/rpc/naxa_select_active_role","POST",anon,{p_role_code:"caisse",p_pharmacie_id:pharmacy},login.access_token);
    assert.equal(await req("/rest/v1/rpc/naxa_business_function","POST",anon,{},login.access_token),"caisse");
  }finally{
    await req("/auth/v1/logout?scope=local","POST",anon,undefined,login.access_token);
  }
  console.log("DRIVE02_EPHEMERAL_CASHIER_READY");
}
async function cleanupDriveCashier(cashier){
  if(!cashier)return;
  assert.match(cashier.email,/^naxa-drive02-cashier-[0-9a-f-]{36}@example\.invalid$/);
  assert.equal(cashier.pharmacy,pharmacy);
  assert.match(cashier.id,/^[0-9a-f-]{36}$/i);
  assert.match(cashier.assignment,/^[0-9a-f-]{36}$/i);
  const user=await req("/auth/v1/admin/users/"+cashier.id,"GET",admin);
  assert.equal(user.email,cashier.email);assert.equal(user.user_metadata?.naxa_storage_e2e,true);
  const scope="profile_id=eq."+cashier.id;
  await req("/rest/v1/naxa_professional_assignments?id=eq."+cashier.assignment+"&"+scope+"&pharmacie_id=eq."+pharmacy,"DELETE",admin);
  await req("/rest/v1/naxa_profile_active_roles?"+scope,"DELETE",admin);
  assert.deepEqual(await req("/rest/v1/naxa_professional_assignments?select=id&"+scope,"GET",admin),[]);
  await req("/rest/v1/naxa_professional_account_domains?"+scope+"&domain_code=eq.PHARMACIE","DELETE",admin);
  assert.deepEqual(await req("/rest/v1/naxa_professional_account_domains?select=profile_id&"+scope,"GET",admin),[]);
  await req("/rest/v1/client_preferences?user_id=eq."+cashier.id,"DELETE",admin);
  await req("/auth/v1/admin/users/"+cashier.id,"DELETE",admin);
  console.log("DRIVE02_EPHEMERAL_CASHIER_DELETED");
}
async function cleanup(){
  if(!fs.existsSync(file))return;
  const record=JSON.parse(fs.readFileSync(file,"utf8"));
  assert.match(record.email,/^naxa-bulk02-[0-9a-f-]{36}@example\.invalid$/);
  const user=await req("/auth/v1/admin/users/"+record.id,"GET",admin);
  assert.equal(user.email,record.email,"Refusing to delete unrelated user");
  await cleanupDriveCashier(record.driveCashier);
  if(record.driveCashier){delete record.driveCashier;fs.writeFileSync(file,JSON.stringify(record),{mode:0o600});}
  if(record.orderId){
    const orderFilter="reservation_id=eq."+record.orderId+"&client_id=eq."+record.id;
    const order=await req("/rest/v1/reservations?select=id,client_id,pharmacie_id&id=eq."+record.orderId,"GET",admin);
    if(order.length){
      assert.equal(order[0].client_id,record.id);assert.equal(order[0].pharmacie_id,pharmacy);
      const confirmations=await req("/rest/v1/naxa_delivery_payment_confirmations?select=id&"+orderFilter,"GET",admin);
      assert.equal(confirmations.length,0,"Unexpected financial confirmation: retain for investigation");
      await req("/rest/v1/naxa_delivery_payment_records?"+orderFilter,"DELETE",admin);
      await req("/rest/v1/naxa_delivery_payment_intents?"+orderFilter,"DELETE",admin);
      await req("/rest/v1/reservations?id=eq."+record.orderId+"&client_id=eq."+record.id+"&pharmacie_id=eq."+pharmacy,"DELETE",admin);
      assert.equal((await req("/rest/v1/reservations?select=id&id=eq."+record.orderId,"GET",admin)).length,0);
    }
    if(record.destinationId){
      const filter="id=eq."+record.destinationId+"&pharmacie_id=eq."+pharmacy;
      const dest=await req("/rest/v1/naxa_merchant_payment_destinations?select=id,merchant_name&"+filter,"GET",admin);
      if(dest.length){assert.equal(dest[0].merchant_name,"BULK02 SYNTHETIC "+record.destinationId);await req("/rest/v1/naxa_merchant_payment_destinations?"+filter,"DELETE",admin);}
      assert.equal((await req("/rest/v1/naxa_merchant_payment_destinations?select=id&"+filter,"GET",admin)).length,0);
    }
    console.log("BULK02_EPHEMERAL_ORDER_AND_DESTINATION_DELETED");
  }
  // Delete only preferences created by the disposable, verified fixture identity.
  await req("/rest/v1/client_preferences?user_id=eq."+record.id,"DELETE",admin);
  assert.equal((await req("/rest/v1/client_preferences?select=user_id&user_id=eq."+record.id,"GET",admin)).length,0);
  await req("/auth/v1/admin/users/"+record.id,"DELETE",admin);
  fs.unlinkSync(file);
  console.log("BULK02_EPHEMERAL_PATIENT_DELETED");
}
(async()=>{if(process.argv[2]==="setup")await setup();else if(process.argv[2]==="cleanup")await cleanup();else throw new Error("Invalid command")})().catch(e=>{console.error("Replay fixture operation failed:",e.message);process.exitCode=1;});
