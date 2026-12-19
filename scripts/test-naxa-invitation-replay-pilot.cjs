const {test}=require("node:test"),assert=require("node:assert/strict"),fs=require("node:fs"),vm=require("node:vm");
const recipient="approved@example.test", origin="https://private-naxa.example.test";
const key="naxa-access-inv-11111111-1111-4111-8111-111111111111-22222222-2222-4222-8222-222222222222";
const site="33333333-3333-4333-8333-333333333333";
function sender(fails=false){
 const props=new Map([["PILOT_INVITE_SECRET","dummy-secret"],["PILOT_INVITE_RECIPIENT",recipient],["PILOT_INVITE_ORIGIN",origin],["PILOT_INVITE_END_EPOCH_MS",String(Date.now()+60000)]]);
 let attempts=0;
 const ctx=vm.createContext({
  LockService:{getScriptLock:()=>({waitLock(){},releaseLock(){}})},
  PropertiesService:{getScriptProperties:()=>({getProperty:k=>props.get(k),setProperty:(k,v)=>props.set(k,v)})},
  MailApp:{sendEmail:(to,subject,body,options)=>{assert.equal(to,recipient);assert.equal(subject,"Votre invitation NAXA+");assert.equal(options.name,"NAXA+");assert.equal(body,"Bonjour, vous êtes invité(e) à accéder à NAXA+.\n\nConsulter et accepter mon invitation\n"+origin+"/invitation/acces#token="+"a".repeat(64));attempts++;if(fails)throw Error("offline fixture");}},
  ContentService:{MimeType:{JSON:"json"},createTextOutput:raw=>({setMimeType:()=>JSON.parse(raw)})}
 });
 const post=vm.runInContext(fs.readFileSync("scripts/google-invitation-private-pilot.gs","utf8")+"\ndoPost;",ctx);
 return {attempts:()=>attempts,send:(overrides={})=>post({postData:{contents:JSON.stringify({
  secret:"dummy-secret",to:recipient,subject:"Votre invitation NAXA+",text:"Invitation "+origin+"/invitation/acces#token="+"a".repeat(64),idempotencyKey:key,...overrides
 })}}),status:(overrides={})=>post({postData:{contents:JSON.stringify({
  secret:"dummy-secret",action:"status",idempotencyKey:key,...overrides
 })}})};
}
test("dedicated sender allows only one recipient, valid link, and one attempt",()=>{
 const f=sender();
 for(const data of [{to:"other@example.test"},{secret:"invalid"},{text:"https://other.example.test/invitation/acces#token="+"a".repeat(64)},{text:origin+"/invitation/acces?token="+"a".repeat(64)},{text:origin+"/invitation/acces#token="+"a".repeat(65)},{text:origin+"/invitation/acces#token="+"a".repeat(64)+"\n"},{subject:"Autre objet"}])
  assert.equal(f.send(data).sent,false);
 assert.equal(f.attempts(),0);
 assert.equal(f.send().sent,true);
 assert.equal(f.send().alreadySent,true);
 assert.equal(f.send({idempotencyKey:key.slice(0,-1)+"3"}).sent,false);
 assert.equal(f.attempts(),1);
});
test("ambiguous provider failure permanently closes the one-shot gate",()=>{
 const f=sender(true);assert.equal(f.send().error,"provider_unconfirmed");
 assert.equal(f.send().error,"pilot_attempt_closed");assert.equal(f.attempts(),1);
});
test("private worker refuses production project, other roles, site, recipient and resend",async()=>{
 const workerSource=fs.readFileSync("cloudflare/invitations-replay-pilot.mjs","utf8")
    .replace(/^import .*\n/m,"").replace(/^export \*.*\n/m,"").replace("export default {","({");
 const worker=vm.runInNewContext(workerSource.trimEnd().replace(/};$/,"});"),{
   handler:{fetch:async()=>new Response(null,{status:204})},URL,Response,TextDecoder
 });
 const env={NAXA_INVITATION_PILOT_ENABLED:"true",NEXT_PUBLIC_SUPABASE_URL:"https://pwfftcsjyeibxxqhwysw.supabase.co",
  NEXT_PUBLIC_SITE_URL:origin,NAXA_INVITATION_PILOT_ESTABLISHMENT:site,NAXA_INVITATION_PILOT_RECIPIENT:recipient};
 const body={kind:"staff",workspace:"pharmacy",role:"agent_accueil",establishmentId:site,email:recipient};
 const req=(over={},path="/api/invitations",header=true)=>new Request(origin+path,{method:"POST",headers:{
  "content-type":"application/json",...(header?{"CF-Access-Jwt-Assertion":"edge-fixture"}:{})
 },body:JSON.stringify({...body,...over})});
 assert.equal((await worker.fetch(req(),env,{})).status,204);
 for(const x of [{role:"caisse"},{email:"bad@example.test"},{establishmentId:"aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"},{targetUserId:site}])
  assert.equal((await worker.fetch(req(x),env,{})).status,403);
 assert.equal((await worker.fetch(req({},"/api/invitations",false),env,{})).status,403);
 assert.equal((await worker.fetch(req({},"/api/invitations/"+site+"/resend"),env,{})).status,404);
 assert.equal((await worker.fetch(req(),{...env,NEXT_PUBLIC_SUPABASE_URL:"https://other.supabase.co"},{})).status,503);
 const cfg=JSON.parse(fs.readFileSync("wrangler.invitations-replay-pilot.jsonc","utf8"));
 assert.equal(cfg.workers_dev,false);assert.equal(cfg.preview_urls,false);assert.deepEqual(cfg.routes,[]);
 assert.equal(cfg.vars.NAXA_INVITATION_PILOT_ENABLED,"false");assert.equal(cfg.triggers,undefined);
});

test("status reports only identical generation with a durable accepted receipt; does not send",()=>{
 const f=sender();
 assert.deepEqual(f.status(),{status:"unknown"});
 assert.equal(f.send().sent,true);
 assert.deepEqual(f.status(),{status:"accepted",idempotencyKey:key});
 assert.deepEqual(f.status({idempotencyKey:key.slice(0,-1)+"3"}),{status:"unknown"});
 assert.notEqual(f.status({secret:"wrong"}).status,"accepted");
 for(let i=0;i<3;i++)assert.equal(f.status().status,"accepted");
 assert.equal(f.attempts(),1);
 const failed=sender(true);failed.send();
 assert.deepEqual(failed.status(),{status:"unknown"});assert.equal(failed.attempts(),1);
});
