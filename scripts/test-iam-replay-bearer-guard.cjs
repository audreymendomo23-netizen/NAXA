const test=require("node:test");
const assert=require("node:assert/strict");
const fs=require("node:fs");
const {stripTypeScriptTypes}=require("node:module");
const replay="https://pwfftcsjyeibxxqhwysw.supabase.co";
const request={headers:new Headers({authorization:"Bearer synthetic-jwt"})};
function fixture({enabled="1",url=replay,decision=true,error=null,verified=true}={}){
 const seen=[];
 const js=stripTypeScriptTypes(fs.readFileSync("src/lib/supabase/bearer-auth.ts","utf8")).split("\n")
   .filter(line=>!line.startsWith("import ")).join("\n").replace(/^export /gm,"");
 const env={NEXT_PUBLIC_SUPABASE_URL:url,NEXT_PUBLIC_SUPABASE_ANON_KEY:"synthetic_anon",NAXA_IAM_SESSION_GUARD:enabled};
 const client={auth:{getUser:async(token)=>{seen.push(["verify",token]);return {data:{user:verified?{id:"test-session-owner"}:null},error:null};}},
    rpc:async(name)=>{seen.push(["guard",name]);return {data:decision,error};}};
 const createClient=(base,key,options)=>{
   assert.equal(base,url);assert.equal(key,"synthetic_anon");
   assert.equal(options.global.headers.Authorization,"Bearer synthetic-jwt");return client;
 };
 const fn=new Function("createClient","process",js+"\nreturn authenticateSupabaseBearer;")(createClient,{env});
 return {fn,seen};
}
test("pilot checks only verified Replay sessions and denies only the revoked session",async()=>{
 const denied=fixture({decision:false});
 assert.deepEqual(await denied.fn(request),{ok:false,status:401,code:"AUTH_INVALID"});
 assert.deepEqual(denied.seen,[["verify","synthetic-jwt"],["guard","naxa_iam_current_session_allowed"]]);
 assert.equal((await fixture().fn(request)).ok,true);
 const unavailable=fixture({decision:null,error:{message:"unavailable"}});
 assert.deepEqual(await unavailable.fn(request),{ok:false,status:503,code:"AUTH_UNAVAILABLE"});
 const unauthorized=fixture({verified:false});
 assert.equal((await unauthorized.fn(request)).ok,false);
 assert.equal(unauthorized.seen.length,1);
});
test("pilot cannot invoke the new gate on production or with the flag unset",async()=>{
 for(const cfg of [{enabled:"0"},{url:"https://eouwtuusnsuxaejsxknf.supabase.co"}]){
  const sample=fixture({...cfg,decision:false});
  assert.equal((await sample.fn(request)).ok,true);
  assert.deepEqual(sample.seen,[["verify","synthetic-jwt"]]);
 }
});
