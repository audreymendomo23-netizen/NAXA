const test=require("node:test");
const assert=require("node:assert/strict");
const fs=require("node:fs");
const ts=require("typescript");
const read=p=>fs.readFileSync(p,"utf8");
const load=(p,resolve)=>{const e={};new Function("exports","require",ts.transpileModule(read(p),{compilerOptions:{module:ts.ModuleKind.CommonJS,target:ts.ScriptTarget.ES2022}}).outputText)(e,resolve);return e};
const finalized=load("src/lib/auth/finalized-profile.ts",require);
const recovery=load("src/lib/auth/recovery-identity.ts",name=>name==="@/lib/auth/finalized-profile"?finalized:{});
const api=load("src/lib/auth/professional-target.ts",name=>name==="./finalized-profile"?finalized:name==="./recovery-identity"?recovery:{});
function fixture(options={}){
 const user={id:"synthetic-a",email:"client@example.invalid",email_confirmed_at:"2026-01-01T00:00:00Z"};
 const profile={id:user.id,username:"fixture_alias",actif:true,age_verified:true,first_name:"Jean",last_name:"Test",phone:"+237600000001",date_of_birth:"1990-01-01",consent_accepted_at:"2026-01-01",...options.profile};
 const calls=[];
 return {calls,db:{
  from(){const q={select(){return q},eq(key,value){calls.push([key,value]);return q},async maybeSingle(){return {data:profile,error:null}}};return q},
  auth:{admin:{async listUsers(){return {data:{users:[user]},error:null}},async getUserById(){return {data:{user:{...user,...options.user}},error:null}}}}
 }};
}
test("existing professional attachment resolves email or exact historical alias, never changes account",async()=>{
 for(const identity of ["client@example.invalid","FIXTURE_ALIAS"]){
  const f=fixture(),target=await api.resolveProfessionalTarget(f.db,identity);
  assert.equal(target.id,"synthetic-a");
  assert.equal(target.username,"fixture_alias");
  assert.ok(f.calls.some(([k,v])=>k==="id"&&v==="synthetic-a"));
  if(!identity.includes("@"))assert.deepEqual(f.calls[0],["username","fixture_alias"]);
 }
 assert.equal(api.normalizeProfessionalTarget("x%"),null);
});
test("unconfirmed, pending, suspended and incomplete profiles cannot be attached",async()=>{
 for(const options of [{user:{email_confirmed_at:null}},{user:{user_metadata:{naxa_signup_pending:true}}},{profile:{actif:false}},{profile:{date_of_birth:null}},{profile:{age_verified:false}}])
  assert.equal(await api.resolveProfessionalTarget(fixture(options).db,"client@example.invalid"),null);
});
test("business assignment routes retain their caller-scoped RPCs",()=>{
 for(const [path,rpc] of [["src/app/pharmacie/actions.ts","naxa_provision_caisse"],["src/app/pharmacie/affectations/actions.ts","naxa_grant_professional_assignment"],["src/app/partenaire/affectations/actions.ts","naxa_grant_partner_professional_assignment"]]){
  const source=read(path);
  assert.match(source,/await resolveProfessionalTarget\(/);
  assert.ok(source.includes(rpc));
  assert.doesNotMatch(source,/admin\.rpc\("naxa_grant_professional_assignment"/);
 }
});
test("exam staffing shares the verified target resolver and caller-scoped RPC on Web and Android",()=>{
 const web=read("src/app/centre-examens/actions.ts");
 const mobile=read("src/app/api/examens/professional-action/route.ts");
 const shared=read("src/lib/examens/professional-actions.ts");
 assert.match(web,/shared\.assignExamStaff\(sb,auth\.user,form\)/);
 assert.match(mobile,/"assign-staff": actions\.assignExamStaff/);
 assert.match(mobile,/supported\[key as keyof typeof supported\]\(sb,auth\.user,form\)/);
 assert.match(shared,/await resolveProfessionalTarget\(supabaseAdmin\(\),identifier\)/);
 assert.match(shared,/await sb\.rpc\("exam_assign_existing_staff"/);
 assert.doesNotMatch(shared,/(?:admin|supabaseAdmin\(\))\.rpc\("exam_assign_existing_staff"/);
});
