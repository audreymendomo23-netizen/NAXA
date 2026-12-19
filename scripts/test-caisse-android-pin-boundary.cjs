const assert=require("node:assert/strict"),{test}=require("node:test"),fs=require("node:fs"),ts=require("typescript");
const code=ts.transpileModule(fs.readFileSync("src/app/api/caisse/security/route.ts","utf8"),{
 compilerOptions:{module:ts.ModuleKind.CommonJS,target:ts.ScriptTarget.ES2022}}).outputText;
function fixture({site="S", owner="U", businessRole="caisse", accepts=true}={}){
 let grants=0;const auth={
  async getUser(token){return {data:{user:accepts && (token===undefined||token==="fixture-token")?{id:"U"}:null}};}
 };
 function query(data){
  const values={};const x={select(){return x;},eq(k,v){values[k]=v;return x;},
   async maybeSingle(){return {data:data(values)};}};
  return x;
 }
 const sb={auth,from(){return query(()=>({actif:true,pharmacie_id:"S"}));},async rpc(){return {data:businessRole};}};
 const db={from(table){
  if(table==="caisses_sessions")return query(v=>v.ouvert_par===owner&&v.statut==="ouverte"&&v["caisses.actif"]===true?{caisses:{pharmacie_id:site}}:null);
  if(table==="caisse_security_credentials")return query(()=>({pin_salt:"fixture",pin_hash:require("node:crypto").scryptSync("123456","fixture",64).toString("hex")}));
  if(table==="caisse_decaissement_auth_grants")return {insert(row){
   assert.deepEqual([row.user_id,row.session_id,row.method],["U","session","pin"]);
   assert.ok(Date.parse(row.expires_at)-Date.now()<=90_000);
   grants++;return {select(){return {async single(){return {data:{id:"grant-fixture"}}}}}};
  }};
  throw Error(table);
 },async rpc(op){assert.equal(op,"caisse_pin_reset_failures");return {};}};
 const exported={};new Function("require","exports",code)(name=>{
  if(name==="next/server")return {NextResponse:Response};
  if(name==="@supabase/supabase-js")return {createClient:()=>sb};
  if(name==="@/lib/appareil-token")return {deviceTokenFromRequest:r=>r.headers.get("authorization").replace(/^Bearer /,"")};
  if(name==="@/lib/supabase/server")return {supabaseAdmin:()=>db,supabaseServer:()=>sb};
  if(name==="@simplewebauthn/server")return {};
  return require(name);
 },exported);return {run:exported.POST,grants:()=>grants};
}
function req(action="authorize-pin",bearer=true){return new Request("https://local.invalid/api/caisse/security",
 {method:"POST",...(bearer?{headers:{authorization:"Bearer fixture-token"}}:{}),body:JSON.stringify({action,sessionId:"session",pin:"123456"})});}
test("same PIN gate grants only the personal open cashier session under both transports",async()=>{
 const f=fixture();
 for(const mode of [true,false]){const r=await f.run(req("authorize-pin",mode));assert.equal(r.status,200);
  assert.deepEqual(await r.json(),{method:"pin",grantId:"grant-fixture"});assert.equal(r.headers.get("cache-control"),"no-store");}
 assert.equal(f.grants(),2);
});
test("bearer cannot configure PIN, simulate WebAuthn or fall back to cookie",async()=>{
 const f=fixture();
 for(const action of ["configure-pin","registration-options","authentication-verify"])assert.equal((await f.run(req(action))).status,403);
 assert.equal((await fixture({accepts:false}).run(req())).status,401);
 assert.equal(f.grants(),0);
});
test("different owner, site or effective role cannot receive a grant",async()=>{
 for(const opts of [{owner:"OTHER"},{site:"OTHER"},{businessRole:"promoteur"}]){
  const f=fixture(opts);assert.equal((await f.run(req())).status,403);assert.equal(f.grants(),0);
 }
});
