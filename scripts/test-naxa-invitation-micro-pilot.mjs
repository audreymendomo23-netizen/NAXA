import {test} from "node:test";
import assert from "node:assert/strict";
import {makePilot} from "../cloudflare/invitations-micro-pilot.mjs";
const issuer={id:"11111111-1111-4111-8111-111111111111",email:"issuer@example.test",email_confirmed_at:"2026-12-01"};
const recipient={id:"22222222-2222-4222-8222-222222222222",email:"recipient@example.test",email_confirmed_at:"2026-12-01"};
const outsider={id:"99999999-9999-4999-8999-999999999999",email:"outsider@example.test",email_confirmed_at:"2026-12-01"};
const site="33333333-3333-4333-8333-333333333333", id="44444444-4444-4444-8444-444444444444", generation="55555555-5555-4555-8555-555555555555";
const token="a".repeat(64);
const origin="https://pilot.example.test", replay="https://pwfftcsjyeibxxqhwysw.supabase.co";
const users=[issuer,recipient,outsider], jwt=user=>"jwt."+user.id+".mock", pwd="Test-only!12345678";
const env={NAXA_INVITATION_PILOT_ENABLED:"true",NEXT_PUBLIC_SUPABASE_URL:replay,NEXT_PUBLIC_SITE_URL:origin,
 NEXT_PUBLIC_SUPABASE_ANON_KEY:"fixture",NAXA_INVITATION_PILOT_ATTEST_SECRET:"a_dedicated_test_token_value_min32",GOOGLE_APPS_SCRIPT_URL:"https://script.google.com/macros/s/fake_deployment/exec",
 GOOGLE_APPS_SCRIPT_SECRET:"fixture",PILOT_ISSUER_ID:issuer.id,PILOT_RECIPIENT_ID:recipient.id,PILOT_ISSUER_EMAIL:issuer.email,
 NAXA_INVITATION_PILOT_RECIPIENT:recipient.email,NAXA_INVITATION_PILOT_ESTABLISHMENT:site,PILOT_END_EPOCH_MS:String(Date.now()+600000)};
const J=(data,status=200)=>Response.json(data,{status});
function fixture({canSend=true,hasRole=true,auth=null,lostProviderAck=false,lostAttestOnce=false,badReceipt=false}={}){
 let row=null,accepted=0,attempts=0,checks=0,attests=0;
 const localJwtUsers=new Map();
 const key="naxa-access-inv-"+id+"-"+generation;
 const app=makePilot(async(input,init)=>{
  const u=new URL(input), p=u.pathname, payload=init.body?JSON.parse(init.body):null;
  if(u.hostname==="script.google.com"){
   assert.equal(init.redirect,"manual"); assert.equal(payload.secret,"fixture");
   assert.equal(payload.idempotencyKey,key);
   if(payload.action==="status"){
    assert.deepEqual(Object.keys(payload).sort(),["action","idempotencyKey","secret"]);
    checks++; return J(canSend&&attempts===1?{status:"accepted",idempotencyKey:badReceipt?key+"wrong":key}:{status:"unknown"});
   }
   assert.equal(payload.to,recipient.email); assert.ok(payload.text.endsWith(origin+"/invitation/acces#token="+token));
   attempts++;
   if(lostProviderAck)throw Error("provider acknowledgement lost");
   return J({sent:canSend});
  }
  assert.equal(u.origin,replay);
  if(p.startsWith("/auth/v1/")&&auth){
   const response=await auth(u,init);
   if(p==="/auth/v1/token"&&response.ok){
    // Keep only in test process memory; do not log signed fixture credentials.
    const signed=await response.clone().json();
    const verified=users.find(x=>x.id===signed.user?.id&&x.email===signed.user?.email);
    if(verified&&typeof signed.access_token==="string")
     localJwtUsers.set("Bearer "+signed.access_token,verified);
   }
   return response;
  }
  const user=auth?localJwtUsers.get(init.headers.Authorization)
    :users.find(x=>init.headers.Authorization==="Bearer "+jwt(x));
  if(p==="/auth/v1/token"){
   const a=users.find(x=>x.email===payload.email);return a&&payload.password===pwd?J({user:a,access_token:jwt(a),expires_in:3600}):J({},400);
  }
  if(p==="/auth/v1/user")return user?J(user):J({},401);
  if(p==="/rest/v1/rpc/naxa_invitation_command"){
   assert.ok(init.headers.Authorization);
   if(payload.p_action==="create"){
    assert.deepEqual(payload.p_payload,{kind:"staff",workspace:"pharmacy",establishmentId:site,role:"agent_accueil",email:recipient.email});
    if(row)return J({},409); row={id,accepted_at:null,sent_at:null,revoked_at:null,expires_at:new Date(Date.now()+60000).toISOString()};
    return J({invitation:{id,kind:"staff",workspace:"pharmacy",establishmentId:site,role:"agent_accueil",email:recipient.email},delivery:{email:recipient.email,token,generation}});
   }
   assert.equal(payload.p_action,"accept");
   if(user!==recipient||payload.p_payload.token!==token||!row?.sent_at||row.accepted_at)return J({},403);
   accepted++; row.accepted_at=new Date().toISOString();row.accepted_by=env.PILOT_RECIPIENT_ID;
   return J({accepted:true,workspace:"pharmacy",establishmentId:site});
  }
  assert.equal(init.headers.apikey,"fixture");assert.ok(user);
  if(p==="/rest/v1/rpc/naxa_invitation_pilot_status"){
   assert.deepEqual(payload,{});
   if(!row)return J({status:"not_created"});
   if(row.accepted_at)return J(hasRole?{status:"accepted",role:"agent_accueil"}:{status:"assignment_unconfirmed"});
   if(row.sent_at)return J({status:"provider_accepted"});
   return J(user===issuer?{status:"pending",invitationId:id,generation}:{status:"pending"});
  }
  if(p==="/rest/v1/rpc/naxa_invitation_pilot_attest"){
   assert.equal(user,issuer);
   assert.deepEqual(payload,{p_id:id,p_generation:generation,p_secret:env.NAXA_INVITATION_PILOT_ATTEST_SECRET});
   attests++;
   if(lostAttestOnce&&attests===1)throw Error("attestation response lost before write");
   row.sent_at=new Date().toISOString();return J(true);
  }
  throw Error(p);
 });
 const req=(path,data,options={})=>app.fetch(new Request(origin+path,{method:data===undefined?"GET":"POST",headers:{
  origin, "content-type":"application/json", ...options.headers
 },body:data===undefined?undefined:JSON.stringify(data)}),{...env,...options.env});
 const login=async(user)=>{
  const q=await req("/api/pilot/login",{email:user.email,password:pwd});
  assert.equal(q.status,200);
  assert.match(q.headers.get("set-cookie"),/HttpOnly; SameSite=Strict/);
  const cookie=q.headers.get("set-cookie").split(";")[0];assert.deepEqual(await q.json(),{ok:true});return {headers:{cookie}};
 };
 return {req,login,attempts:()=>attempts,accepted:()=>accepted,checks:()=>checks,attests:()=>attests};
}
test("default off; public surface no data; private identity and same-origin enforcement",async()=>{
 const f=fixture();
 assert.equal((await f.req("/",undefined,{env:{NAXA_INVITATION_PILOT_ENABLED:"false"}})).status,503);
 assert.equal((await f.req("/",undefined,{env:{NEXT_PUBLIC_SUPABASE_URL:"https://prod.supabase.co"}})).status,503);
 const landing=await f.req("/invitation/acces");
 assert.equal(landing.status,200);assert.doesNotMatch(await landing.text(),/example\.test|sb_secret|https:\/\//);
 assert.equal((await f.req("/connexion")).status,404);
 assert.equal((await f.req("/api/invitations")).status,404);
 assert.equal((await f.req("/api/pilot/status")).status,401);
 assert.equal((await f.req("/api/pilot/status",undefined,{headers:{cookie:"__Host-naxa-invite-pilot="+jwt(outsider)}})).status,403);
 assert.equal((await f.req("/api/pilot/login",{email:outsider.email,password:pwd})).status,403);
 assert.equal((await f.req("/api/pilot/login",{email:recipient.email,password:pwd},{headers:{origin:"https://wrong.example.test"}})).status,403);
});
async function flow(f){
 const a=await f.login(issuer),b=await f.login(recipient);
 assert.equal((await f.req("/api/pilot/create",{},b)).status,403);
 assert.equal((await f.req("/api/pilot/create",{establishmentId:"other"},a)).status,400);
 const made=await f.req("/api/pilot/create",{},a);assert.equal(made.status,201);
 assert.deepEqual(await made.json(),{status:"provider_accepted"});assert.equal(f.attempts(),1);
 assert.equal((await f.req("/api/pilot/create",{},a)).status,409);
 assert.equal((await f.req("/api/pilot/accept",{token},a)).status,403);
 assert.equal((await f.req("/api/pilot/accept",{token:"b".repeat(64)},b)).status,403);assert.equal(f.accepted(),0);
 const q=await f.req("/api/pilot/accept",{token},b);
 assert.equal(q.status,200);assert.deepEqual(await q.json(),{status:"accepted",role:"Agent d’accueil"});assert.equal(f.accepted(),1);
 assert.equal((await f.req("/api/pilot/accept",{token},b)).status,403);
 assert.equal((await f.req("/api/pilot/create",{},a)).status,409);assert.equal(f.attempts(),1);
}
test("only issuer can send once; recipient explicitly accepts exact scope; real role readback required",()=>flow(fixture()));
test("unconfirmed provider and missing assignment never reported accepted",async()=>{
 let f=fixture({canSend:false}),a=await f.login(issuer),b=await f.login(recipient);
 assert.deepEqual(await (await f.req("/api/pilot/create",{},a)).json(),{status:"pending"});
 assert.equal((await f.req("/api/pilot/create",{},a)).status,409);
 assert.equal((await f.req("/api/pilot/accept",{token},b)).status,403);
 assert.equal(f.attempts(),1);
 f=fixture({hasRole:false});a=await f.login(issuer);b=await f.login(recipient);
 await f.req("/api/pilot/create",{},a);
 assert.deepEqual(await (await f.req("/api/pilot/accept",{token},b)).json(),{status:"assignment_unconfirmed"});
});
test("two confirmed password accounts from disposable Supabase Auth", {skip:!process.env.PILOT_LOCAL_AUTH},async()=>{
 const local=new URL(process.env.PILOT_LOCAL_AUTH);
 assert.equal(local.protocol,"http:");assert.ok(["localhost","127.0.0.1"].includes(local.hostname));
 const anon=process.env.PILOT_LOCAL_ANON,service=process.env.PILOT_LOCAL_SERVICE;
 for(const user of [issuer,recipient]){
  const created=await fetch(new URL("/auth/v1/admin/users",local),{method:"POST",headers:{
   apikey:service,Authorization:"Bearer "+service,"Content-Type":"application/json"},
   body:JSON.stringify({email:user.email,password:pwd,email_confirm:true})});
  assert.equal(created.status,200);user.id=(await created.json()).id;
 }
 env.PILOT_ISSUER_ID=issuer.id;env.PILOT_RECIPIENT_ID=recipient.id;
 const f=fixture({auth:(u,init)=>fetch(new URL(u.pathname+u.search,local),{...init,headers:{...init.headers,apikey:anon}})});
 await flow(f);
});

test("lost provider acknowledgement or failed SQL write can recover by reading the exact receipt, without another send",async()=>{
 for(const options of [{lostProviderAck:true},{lostAttestOnce:true}]){
  const f=fixture(options),a=await f.login(issuer),b=await f.login(recipient);
  assert.deepEqual(await (await f.req("/api/pilot/create",{},a)).json(),{status:"pending"});
  const pending=await (await f.req("/api/pilot/status",undefined,a)).json();
  assert.deepEqual(pending,{status:"pending",side:"issuer"});
  assert.equal((await f.req("/api/pilot/recover",{},b)).status,403);
  assert.equal((await f.req("/api/pilot/recover",{generation:"other"},a)).status,400);
  assert.deepEqual(await (await f.req("/api/pilot/recover",{},a)).json(),{status:"provider_accepted"});
  assert.deepEqual(await (await f.req("/api/pilot/recover",{},a)).json(),{status:"provider_accepted"});
  assert.equal(f.attempts(),1);assert.equal(f.checks(),1);
  assert.equal((await f.req("/api/pilot/accept",{token},b)).status,200);
 }
});
test("durably unknown or wrong-generation provider receipt never attests or resends, even on repeats",async()=>{
 for(const options of [{canSend:false},{lostProviderAck:true,badReceipt:true}]){
  const f=fixture(options),a=await f.login(issuer),b=await f.login(recipient);
  await f.req("/api/pilot/create",{},a);
  for(let i=0;i<3;i++)assert.deepEqual(await (await f.req("/api/pilot/recover",{},a)).json(),{status:"pending"});
  assert.equal((await f.req("/api/pilot/accept",{token},b)).status,403);
  assert.equal(f.attempts(),1);assert.equal(f.checks(),3);assert.equal(f.attests(),0);
 }
});
