import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {spawnSync} from "node:child_process";
import {makePilot} from "../../cloudflare/invitations-micro-pilot.mjs";
const local=new URL(process.env.PILOT_LOCAL_AUTH), db=new URL(process.env.PILOT_LOCAL_DB);
for(const u of [local,db])assert.ok(["127.0.0.1","localhost"].includes(u.hostname));
const service=process.env.PILOT_LOCAL_SERVICE, anon=process.env.PILOT_LOCAL_ANON;
const origin="https://pilot.example.test", replay="https://bonszyroouophbyfhyqe.supabase.co", site="33333333-3333-4333-8333-333333333333";
const provider="https://script.google.com/macros/s/fake_deployment/exec";
const password="Test-fixture-only!9654321";
async function account(email){
 const r=await fetch(new URL("/auth/v1/admin/users",local),{method:"POST",headers:{apikey:service,authorization:"Bearer "+service,"content-type":"application/json"},
 body:JSON.stringify({email,password,email_confirm:true})}); assert.equal(r.status,200);
 return (await r.json()).id;
}
const issuerEmail="issuer@example.test",recipientEmail="recipient@example.test";
const [issuer,recipient,outsider]=await Promise.all([account(issuerEmail),account(recipientEmail),account("outsider@example.test")]);
function psql(args){
 const r=spawnSync("psql",[db.toString(),"-v","ON_ERROR_STOP=1",...args],{encoding:"utf8"});
 if(r.status!==0)throw Error((r.stderr||"fixture initialization failed").trim());
}
psql(["-v","issuer="+issuer,"-v","recipient="+recipient,"-f","scripts/e2e/naxa-invitation-pilot-integrated-setup.sql"]);
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
await sleep(1500);
const env={NAXA_INVITATION_PILOT_ENABLED:"true",NEXT_PUBLIC_SUPABASE_URL:replay,NEXT_PUBLIC_SITE_URL:origin,NEXT_PUBLIC_SUPABASE_ANON_KEY:anon,
 GOOGLE_APPS_SCRIPT_URL:provider,GOOGLE_APPS_SCRIPT_SECRET:"provider-fixture",NAXA_INVITATION_PILOT_ATTEST_SECRET:"a".repeat(48),
 PILOT_ISSUER_ID:issuer,PILOT_RECIPIENT_ID:recipient,PILOT_ISSUER_EMAIL:issuerEmail,NAXA_INVITATION_PILOT_RECIPIENT:recipientEmail,
 NAXA_INVITATION_PILOT_ESTABLISHMENT:site,PILOT_END_EPOCH_MS:String(Date.now()+600000)};
let sends=0,lookup=0,key,token;
const app=makePilot(async(input,init)=>{
 const u=new URL(input);
 if(u.origin===replay){assert.equal(init.headers.apikey,anon);return fetch(new URL(u.pathname+u.search,local),init);}
 assert.equal(u.href,provider);
 const p=JSON.parse(init.body);
 if(p.action==="status"){lookup++;assert.equal(p.idempotencyKey,key);assert.equal(p.to,undefined);return Response.json({status:"accepted",idempotencyKey:key});}
 sends++;assert.equal(sends,1);assert.equal(p.to,recipientEmail);key=p.idempotencyKey;token=p.text.match(/#token=([0-9a-f]{64})$/)?.[1];assert.ok(token);
 throw Error("fixture provider accepted then acknowledgement lost");
});
function req(path,data,cookie){
 return app.fetch(new Request(origin+path,{method:data===undefined?"GET":"POST",headers:{origin,"Content-Type":"application/json",...(cookie?{cookie}:{})},
 body:data===undefined?undefined:JSON.stringify(data)}),env);
}
async function login(email){
 const r=await req("/api/pilot/login",{email,password});assert.equal(r.status,200);return r.headers.get("Set-Cookie").split(";")[0];
}
async function direct(email,path,body){
 const login=await fetch(new URL("/auth/v1/token?grant_type=password",local),{method:"POST",headers:{apikey:anon,"content-type":"application/json"},
  body:JSON.stringify({email,password})});assert.equal(login.status,200);
 const jwt=(await login.json()).access_token; return fetch(new URL("/rest/v1/rpc/"+path,local),{method:"POST",
 headers:{apikey:anon,authorization:"Bearer "+jwt,"content-type":"application/json"},body:JSON.stringify(body)});
}
assert.ok(outsider);
const landing = new Request(origin+"/invitation/acces");
for (const override of [
 {NAXA_INVITATION_PILOT_ENABLED:"false"},
 {NEXT_PUBLIC_SUPABASE_URL:"https://pwfftcsjyeibxxqhwysw.supabase.co"},
 {NEXT_PUBLIC_SUPABASE_URL:replay+"/"},
 {NEXT_PUBLIC_SUPABASE_URL:"https://production.example.test"}
]) {
 const rejected = makePilot(()=>{throw Error("wrong project must never trigger fetch");});
 assert.equal((await rejected.fetch(landing,{...env,...override})).status,503);
}
const config = JSON.parse(readFileSync("wrangler.invitations-micro-pilot.jsonc","utf8"));
assert.equal(config.name,"naxa-invitations-bonszy-pilot");
assert.equal(config.vars.NAXA_INVITATION_PILOT_ENABLED,"false");
assert.equal(config.vars.NEXT_PUBLIC_SUPABASE_URL,replay);
assert.equal(config.workers_dev,false);assert.equal(config.preview_urls,false);
assert.deepEqual(config.routes,[]);
assert.equal(config.triggers,undefined);
assert.equal((await app.fetch(landing,env)).status,200);
console.log("DEDICATED_TARGET_ONLY_AND_OFF_BY_DEFAULT_PASS");
const a=await login(issuerEmail),b=await login(recipientEmail);
assert.equal((await direct("outsider@example.test","naxa_invitation_pilot_status",{})).status,403);
assert.equal((await req("/api/pilot/create",{},b)).status,403);
psql(["-c","update public.profiles set consent_accepted_at=null where id='"+recipient+"'"]);
assert.equal((await req("/api/pilot/create",{},a)).status,403);assert.equal(sends,0);
psql(["-c","update public.profiles set consent_accepted_at=now() where id='"+recipient+"'"]);
const creation=await req("/api/pilot/create",{},a);
assert.equal(creation.status,201);assert.deepEqual(await creation.json(),{status:"pending"});assert.equal(sends,1);
assert.equal((await req("/api/pilot/accept",{token},b)).status,403);
assert.equal((await direct(recipientEmail,"naxa_invitation_command",{p_action:"accept",p_payload:{token}})).status,403);
assert.equal((await req("/api/pilot/recover",{},b)).status,403);
assert.deepEqual(await (await req("/api/pilot/recover",{},a)).json(),{status:"provider_accepted"});assert.equal(lookup,1);assert.equal(sends,1);
assert.equal((await req("/api/pilot/accept",{token:"b".repeat(64)},b)).status,403);
const accepted=await req("/api/pilot/accept",{token},b);
assert.equal(accepted.status,200);assert.deepEqual(await accepted.json(),{status:"accepted",role:"Agent d’accueil"});
assert.equal((await direct(recipientEmail,"naxa_invitation_command",{p_action:"accept",p_payload:{token}})).status,403);
assert.equal((await req("/api/pilot/create",{},a)).status,409);assert.equal(sends,1);
console.log("PILOT_WORKER_REAL_AUTH_POSTGREST_GUARD_FAKE_PROVIDER_PASS");
