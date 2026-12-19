const {test}=require("node:test"),assert=require("node:assert/strict"),fs=require("node:fs"),ts=require("typescript");
const invitationId="11111111-1111-4111-8111-111111111111";
const establishmentId="22222222-2222-4222-8222-222222222222";
const generation="33333333-3333-4333-8333-333333333333";
const token="a".repeat(64);
const email="fixture@example.test";
const base="https://naxa.example.test";
function moduleFor(file,imports) {
 const code=ts.transpileModule(fs.readFileSync(file,"utf8"),{compilerOptions:{module:ts.ModuleKind.CommonJS,target:ts.ScriptTarget.ES2022}}).outputText;
 const exports={};new Function("exports","require",code)(exports,key=>{assert.ok(Object.hasOwn(imports,key));return imports[key];});return exports;
}
const actualDelivery=moduleFor("src/lib/access-invitations/delivery.ts",{});
function fixture({provider=async()=>Response.json({sent:true}),mark={data:true,error:null}}={}) {
 const marks=[],delivered=[],actions=[];
 const sb={auth:{getUser:async()=>({data:{user:{id:"fixture"}}})},rpc:async(name,args)=>{
   assert.equal(name,"naxa_invitation_command");actions.push(args);
   if(args.p_action==="whatsapp")return {data:{phone:"237699123456",token}};
   return {data:{invitation:{id:invitationId,email,status:"pending",token,nested:{token}},
    delivery:{email,token,generation}}};
 }};
 const handler=moduleFor("src/lib/invitations/http.ts",{
  "next/server":{NextResponse:Response},
  "@/lib/supabase/bearer-auth":{authenticateSupabaseBearer:async()=>({ok:true,supabase:sb})},
  "@/lib/supabase/server":{supabaseServer:()=>sb,supabaseAdmin:()=>({rpc:async(name,args)=>{
   assert.equal(name,"naxa_invitation_sent");marks.push(args);return mark;
  }})},
  "@/lib/access-invitations/delivery":{
   buildInvitationWhatsApp:(input)=>actualDelivery.buildInvitationWhatsApp(input,base),
   dispatchInvitationEmail:(input)=>actualDelivery.dispatchInvitationEmail(input,{origin:base,provider:"https://script.google.com/macros/s/fake/exec",secret:"fixture",
    fetcher:async(url,init)=>{delivered.push(JSON.parse(init.body));return provider(url,init);}})
  }
 }).invitationApi;
 return {handler,marks,delivered,actions};
}
function req(action){return new Request(base+"/api/invitations",{method:"POST",headers:{origin:base,"content-type":"application/json"},
 ...(action==="create"?{body:JSON.stringify({kind:"holder",workspace:"pharmacy",establishmentId,email})}:{})});}
test("email sent only when provider and generation recording confirm, without leaking token",async()=>{
 const f=fixture();
 const response=await f.handler(req("create"),"create");const raw=await response.text();
 assert.equal(response.status,201);assert.equal(response.headers.get("cache-control"),"no-store");
 assert.deepEqual(JSON.parse(raw),{invitation:{id:invitationId,email,status:"sent"},emailStatus:"sent"});
 assert.ok(!raw.includes(token));assert.deepEqual(f.marks,[{p_id:invitationId,p_generation:generation}]);
 assert.match(f.delivered[0].text,/\/invitation\/acces#token=/);
});
test("error, lost response and failed attestation keep invitation pending; no client token",async()=>{
 for(const f of [fixture({provider:async()=>Response.json({sent:false})}),fixture({provider:async()=>{throw Error("fake transport lost");}}),
   fixture({mark:{data:false,error:null}})]){
  const response=await f.handler(req("resend"),"resend",invitationId);const raw=await response.text();
  assert.equal(response.status,200);
  assert.deepEqual(JSON.parse(raw),{invitation:{id:invitationId,email,status:"pending"},emailStatus:"unconfirmed"});
  assert.ok(!raw.includes(token));assert.equal(f.delivered.length,1);
  assert.match(f.delivered[0].idempotencyKey,new RegExp(invitationId+"-"+generation+"$"));
 }
});
test("WhatsApp derives handoff only from stored number without delivery or status mutation",async()=>{
 const f=fixture();
 const response=await f.handler(req("whatsapp"),"whatsapp",invitationId);const result=await response.json();
 assert.deepEqual(Object.keys(result).sort(),["maskedPhone","whatsappUrl"]);
 assert.ok(result.whatsappUrl.startsWith("https://wa.me/237699123456?text="));
 assert.ok(new URL(result.whatsappUrl).searchParams.get("text").includes(base+"/invitation/acces#token="+token));
 assert.equal(f.delivered.length,0);assert.equal(f.marks.length,0);assert.deepEqual(f.actions[0].p_payload,{id:invitationId});
});
