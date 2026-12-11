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
  console.log("BULK02_EPHEMERAL_PATIENT_READY");
}
async function cleanup(){
  if(!fs.existsSync(file))return;
  const record=JSON.parse(fs.readFileSync(file,"utf8"));
  assert.match(record.email,/^naxa-bulk02-[0-9a-f-]{36}@example\.invalid$/);
  const user=await req("/auth/v1/admin/users/"+record.id,"GET",admin);
  assert.equal(user.email,record.email,"Refusing to delete unrelated user");
  await req("/auth/v1/admin/users/"+record.id,"DELETE",admin);
  fs.unlinkSync(file);
  console.log("BULK02_EPHEMERAL_PATIENT_DELETED");
}
(async()=>{if(process.argv[2]==="setup")await setup();else if(process.argv[2]==="cleanup")await cleanup();else throw new Error("Invalid command")})().catch(e=>{console.error("Replay fixture operation failed:",e.message);process.exitCode=1;});
