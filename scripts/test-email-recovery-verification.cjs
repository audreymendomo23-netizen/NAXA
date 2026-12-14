const test=require("node:test");
const assert=require("node:assert/strict");
const fs=require("node:fs");
const path=require("node:path");
const ts=require("typescript");
const read=file=>fs.readFileSync(path.join(__dirname,"..",file),"utf8");
function compile(file,load){
 const js=ts.transpileModule(read(file),{compilerOptions:{module:ts.ModuleKind.CommonJS,target:ts.ScriptTarget.ES2022}}).outputText;
 const exports={};new Function("require","exports",js)(load,exports);return exports;
}
function fixture(options={}){
 const calls=[];
 const resolver=compile("src/lib/auth/recovery-identity.ts",name=>{
   if(name==="@/lib/supabase/server")return {supabaseAdmin(){throw Error("Lookup not expected in parser")}};
   if(name==="@/lib/auth/finalized-profile")return {};
   throw Error(name);
 });
 const route=compile("src/app/api/auth/forgot-password/verify/route.ts",name=>{
   if(name==="next/server")return {NextResponse:{json:(body,init={})=>({body,status:init.status??200,headers:init.headers??{}})}};
   if(name==="@/lib/auth/recovery-identity")return {
     recoveryIdentity:resolver.recoveryIdentity,
     resolveRecoveryEmail:async id=>{calls.push(["resolve",id]);return options.missing?null:"fixture@example.invalid";}
   };
   if(name==="@/lib/pharmacie-rate-limit")return {
     trustedRequestIp:()=>"synthetic-ip",
     rateLimit:async(scope,key)=>{calls.push(["limit",scope,key]);return {allowed:!options.block,retryAfter:60}},
     tooManyAttempts:()=>({status:429})
   };
   if(name==="@/lib/supabase/server")return {supabaseServer:response=>{
     calls.push(["response-session",response]);
     return {auth:{verifyOtp:async args=>{
       calls.push(["verify",args]);
       return options.badCode?{error:{code:"otp_expired"},data:{}}:{error:null,data:{session:{},user:{
         email:options.mismatch?"other@example.invalid":"fixture@example.invalid",email_confirmed_at:"2026-01-01T00:00:00Z"
       }}};
     }}};
   }};
   throw Error(name);
 });
 return {calls,send:body=>route.POST(new Request("https://example.invalid/api/auth/forgot-password/verify",{method:"POST",body:JSON.stringify(body)}))};
}
test("email and legacy alias verify only provider-issued six-digit OTP, with limits before identity lookup",async()=>{
 for(const body of [{email:"fixture@example.invalid",token:"000123"},{username:"Fixture",token:"000123"}]){
   const f=fixture(),r=await f.send(body);assert.equal(r.status,200);assert.equal(r.body.ok,true);
   assert.deepEqual(f.calls.slice(0,2).map(c=>c[1]),["ip_password_reset","password_user"]);
   assert.equal(f.calls[2][0],"resolve");
   assert.deepEqual(f.calls.find(c=>c[0]==="verify")[1],{email:"fixture@example.invalid",token:"000123",type:"email"});
   assert.equal(f.calls.find(c=>c[0]==="response-session")[1],r);
 }
});
test("malformed, mixed identity, limited, unknown, expired or mismatched verification fails closed",async()=>{
 for(const [body,options,status] of [
  [{email:"fixture@example.invalid",token:"12345"},{},400],
  [{email:"fixture@example.invalid",username:"fixture",token:"000123"},{},400],
  [{email:"fixture@example.invalid",token:"000123"},{block:true},429],
  [{email:"fixture@example.invalid",token:"000123"},{missing:true},400],
  [{email:"fixture@example.invalid",token:"000123"},{badCode:true},400],
  [{email:"fixture@example.invalid",token:"000123"},{mismatch:true},400],
 ]){
   const f=fixture(options),r=await f.send(body);assert.equal(r.status,status);
   if(options.block||options.missing||body.token.length!==6||body.username)assert.equal(f.calls.some(c=>c[0]==="verify"),false);
   if(status===400){assert.equal(r.body.error,"Code incorrect ou expiré.");assert.equal(r.headers["Cache-Control"],"no-store");}
 }
});
