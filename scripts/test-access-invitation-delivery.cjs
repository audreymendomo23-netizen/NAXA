const {test}=require("node:test");
const assert=require("node:assert/strict");
const source="../src/lib/access-invitations/delivery.ts";
const delivery=Number(process.versions.node.split(".")[0])>=24?require(source):(()=>{
  const ts=require("typescript"),exp={};
  const code=ts.transpileModule(require("node:fs").readFileSync(require.resolve(source),"utf8"),{compilerOptions:{module:ts.ModuleKind.CommonJS,target:ts.ScriptTarget.ES2022}}).outputText;
  new Function("exports",code)(exp);return exp;
})();
const {buildInvitationAccessUrl,buildInvitationWhatsApp,normalizeInvitationPhone,dispatchInvitationEmail}=delivery;
const origin="https://naxa.example.test";
const token="fake_token_for_local_testing_123";
const email="fixture@example.test";
const invitationId="11111111-1111-4111-8111-111111111111";
const input={invitationId,generation:"22222222-2222-4222-8222-222222222222",email,token};
const provider="https://script.google.com/macros/s/FAKE_PROOF/exec";
const config={origin,provider,secret:"fixture-secret"};

test("formats international number only; cannot redirect or double-encode WhatsApp message",()=>{
  const p="+237 699-12.34.56";
  assert.equal(normalizeInvitationPhone(p),"237699123456");
  assert.equal(normalizeInvitationPhone("00237 699123456"),"237699123456");
  for(const bad of ["699123456","+000000000","+33 (0)123456789","+237699123456?text=foo",null])
    assert.equal(normalizeInvitationPhone(bad),null);
  const result=buildInvitationWhatsApp({phone:p,token},origin);
  assert.deepEqual(Object.keys(result).sort(),["maskedPhone","url"]);
  assert.equal(result.maskedPhone,"•••• 3456");
  const url=new URL(result.url);
  assert.equal(url.origin,"https://wa.me");
  assert.equal(url.pathname,"/237699123456");
  assert.ok(url.searchParams.get("text").includes(buildInvitationAccessUrl({token},origin)));
  assert.ok(result.url.includes("%C3%AAtes"));
  assert.equal(buildInvitationWhatsApp({phone:null,token},origin),null);
  for(const unsafe of ["https://evil.example/steal","http://naxa.example.test","https://naxa.example.test/@evil.example","https://x@y"])
    assert.equal(buildInvitationAccessUrl({token},unsafe),null);
  assert.equal(buildInvitationAccessUrl({token:"https://evil.example"},origin),null);
});

test("unconfirmed providers never produce an accepted invitation; unsafe provider is never called",async()=>{
  for(const response of [()=>Response.json({sent:false}),()=>new Response("ok"),()=>Response.json({sent:true},{status:500}),()=>Response.redirect("https://bad.example")]) {
    const result=await dispatchInvitationEmail(input,{...config,fetcher:async()=>response()});
    assert.equal(result.status,"unconfirmed");
  }
  const result=await dispatchInvitationEmail(input,{...config,provider:"https://script.google.com.evil.example/macros/s/abc/exec",fetcher:async()=>assert.fail("fetch not allowed")});
  assert.deepEqual(result,{status:"unconfirmed",reason:"unconfigured"});
});

test("a lost response can retry the same generation without another email; explicit generation is a distinct attempt",async()=>{
  const seen=new Set(),keys=[];let deliveries=0;
  const fetcher=async (url,init)=>{
    assert.equal(url,provider);
    assert.equal(init.redirect,"manual");
    const msg=JSON.parse(init.body);keys.push(msg.idempotencyKey);
    assert.equal(msg.to,email);
    assert.ok(msg.text.includes(origin+"/invitation/acces#token="+token));
    if(seen.has(msg.idempotencyKey))return Response.json({sent:true,alreadySent:true});
    seen.add(msg.idempotencyKey);deliveries++;
    if(deliveries===1)throw new Error("fake response lost");
    return Response.json({sent:true,alreadySent:false});
  };
  assert.equal((await dispatchInvitationEmail(input,{...config,fetcher})).status,"unconfirmed");
  assert.deepEqual(await dispatchInvitationEmail(input,{...config,fetcher}),{status:"accepted",alreadyAccepted:true});
  assert.deepEqual(await dispatchInvitationEmail({...input,generation:"33333333-3333-4333-8333-333333333333"},{...config,fetcher}),{status:"accepted",alreadyAccepted:false});
  assert.equal(keys[0],keys[1]);assert.notEqual(keys[1],keys[2]);assert.equal(deliveries,2);
});

test("only Google content response redirect is followed and the GET carries no email body",async()=>{
 const redirect="https://script.googleusercontent.com/macros/echo?user_content_key=fake";
 const visited=[];
 const result=await dispatchInvitationEmail(input,{...config,fetcher:async(url,init)=>{
   visited.push([url,init.method]);
   if(visited.length===1)return Response.redirect(redirect);
   assert.equal(init.body,undefined);
   assert.equal(init.headers,undefined);
   assert.equal(init.redirect,"manual");
   return Response.json({sent:true});
 }});
 assert.deepEqual(visited,[[provider,"POST"],[redirect,"GET"]]);
 assert.deepEqual(result,{status:"accepted",alreadyAccepted:false});
});
