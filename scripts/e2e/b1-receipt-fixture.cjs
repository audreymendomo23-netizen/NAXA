"use strict";
// Isolated Replay fixture, using the same exact pharmacy/product and paid-history
// seed contract as .github/e2e/naxa-navigation-runtime.cjs. No stock deduction.
const assert=require("node:assert/strict");
const fs=require("node:fs");
const {randomUUID}=require("node:crypto");
const {createClient}=require("@supabase/supabase-js");
const replay="https://pwfftcsjyeibxxqhwysw.supabase.co";
assert.equal(process.env.NAXA_STORAGE_E2E_URL,replay);
assert.ok(process.env.RUNNER_TEMP&&process.env.NAXA_STORAGE_E2E_ADMIN_KEY);
const stateFile=process.env.RUNNER_TEMP+"/naxa-b1-receipt.json";
const db=createClient(replay,process.env.NAXA_STORAGE_E2E_ADMIN_KEY,{auth:{persistSession:false,autoRefreshToken:false,detectSessionInUrl:false}});
const pharmacyId="1a4f1ce5-cccf-477e-9a5b-474c8c9fc713",productId="dfd7313c-46a4-455a-b67d-50f0ce2a3686";
async function result(p){const r=await p;if(r.error)throw Error("Replay fixture DB failure "+(r.error.code||"unknown"));return r.data;}
async function validatePharmacy(){
 const p=await result(db.from("pharmacies").select("id,nom,actif,est_demo,visible_recherche,archivee_le").eq("id",pharmacyId).single());
 assert.equal(p.nom,"NAXA E2E — Pharmacie de recette (non commerciale)");
 assert.equal(p.actif,true);assert.equal(p.est_demo,false);assert.equal(p.archivee_le,null);return p;
}
async function cleanup(){
 if(!fs.existsSync(stateFile))return;
 const s=JSON.parse(fs.readFileSync(stateFile,"utf8"));assert.equal(s.pharmacyId,pharmacyId);
 assert.match(s.reservationId,/^[0-9a-f-]{36}$/);await validatePharmacy();
 const existing=await result(db.from("reservations").select("id,client_id,pharmacie_id").eq("id",s.reservationId).maybeSingle());
 if(existing){assert.equal(existing.client_id,s.clientId);assert.equal(existing.pharmacie_id,pharmacyId);await result(db.from("reservations").delete().eq("id",s.reservationId).eq("client_id",s.clientId).eq("pharmacie_id",pharmacyId));}
 assert.equal(await result(db.from("reservations").select("id").eq("id",s.reservationId).maybeSingle()),null);
 const p=await result(db.from("pharmacies").update({visible_recherche:false}).eq("id",pharmacyId).select("visible_recherche").single());assert.equal(p.visible_recherche,false);
 fs.unlinkSync(stateFile);console.log("B1_RECEIPT_FIXTURE_CLEANUP_PASS");
}
async function prepare(){
 assert.ok(!fs.existsSync(stateFile),"unclean receipt state");
 const p=await validatePharmacy();assert.equal(p.visible_recherche,false);
 const client=await result(db.from("profiles").select("id,username,role,actif").eq("username","naxa_e2e_acheteur").single());
 assert.equal(client.role,"client");assert.equal(client.actif,true);
 const user=await result(db.auth.admin.getUserById(client.id));
 assert.equal(user.user.email,"naxa.e2e.client-acheteur@example.invalid");
 assert.equal(user.user.user_metadata?.naxa_e2e_fixture,"NAXA-E2E-PHARMACY-STAFF-20261115");
 assert.equal(user.user.user_metadata?.naxa_e2e_persona,"client");
 const product=await result(db.from("produits").select("nom").eq("id",productId).single());
 assert.equal(product.nom,"NAXA E2E — Produit crédit comptoir");
 const stock=await result(db.from("stocks").select("prix,quantite").eq("pharmacie_id",pharmacyId).eq("produit_id",productId).single());
 assert.ok(stock.quantite>0&&stock.prix>0);
 const reservationId=randomUUID(), now=new Date().toISOString();
 fs.writeFileSync(stateFile,JSON.stringify({reservationId,pharmacyId,clientId:client.id}),{mode:0o600,flag:"wx"});
 try{
  await result(db.from("pharmacies").update({visible_recherche:true}).eq("id",pharmacyId).eq("visible_recherche",false).select("id").single());
  await result(db.from("reservations").insert({id:reservationId,client_id:client.id,pharmacie_id:pharmacyId,statut:"payee",total:stock.prix,paiement_ref:null,created_at:now,mode:"reservation",paiement_statut:"effectue",paiement_mode:"especes_retrait",paiement_valide_at:now,stock_decremented:false}));
  await result(db.from("reservation_items").insert({reservation_id:reservationId,produit_id:productId,quantite:1,prix_unitaire:stock.prix}));
  await result(db.from("reservation_events").insert({reservation_id:reservationId,client_id:client.id,pharmacie_id:pharmacyId,event_type:"status_changed",from_statut:"confirmee",to_statut:"payee",paiement_ref:null,occurred_at:now,detail:{e2e:true,test:"b1_receipt"}}));
  console.log("B1_RECEIPT_FIXTURE_READY");
 }catch(e){await cleanup();throw e;}
}
(process.argv.includes("--cleanup")?cleanup():prepare()).catch(e=>{console.error("B1_RECEIPT_FIXTURE_FAIL "+String(e.message).split("\n")[0]);process.exitCode=1});
