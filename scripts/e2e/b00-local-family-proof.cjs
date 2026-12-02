"use strict";
const assert = require("node:assert/strict");
const crypto = require("node:crypto");
const { execFileSync, execFile } = require("node:child_process");
const { promisify } = require("node:util");
const execFileAsync = promisify(execFile);
const { isTerminalRefreshRejection, readAuthErrorCode } = require("./refresh-session-check.cjs");
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
const hash=()=>crypto.createHash("sha256").update(crypto.randomBytes(32)).digest("hex");
function localUrl(value,protocol) {
  const u=new URL(value);
  assert.ok(["127.0.0.1","localhost"].includes(u.hostname) && u.protocol===protocol,"Local disposable stack only");
  return value;
}
async function main(){
  const base=localUrl(process.env.API_URL,"http:").replace(/\/$/,"");
  const db=localUrl(process.env.DB_URL,"postgresql:");
  const direct=process.env.B00_DIRECT_AUTH_URL?localUrl(process.env.B00_DIRECT_AUTH_URL,"http:").replace(/\/$/,""):null;
  assert.equal(Boolean(direct),process.env.B00_REQUIRE_V2==="1","direct Auth only for the v2 comparison");
  const anon=process.env.ANON_KEY, admin=process.env.SERVICE_ROLE_KEY;
  assert.ok(anon && admin,"Local keys required");
  const mode=process.argv[2];
  assert.ok(["native","application"].includes(mode),"Explicit independent proof mode required");
  async function call(path, body, token=anon, key=anon,method="POST"){
    const target=direct&&path.startsWith("/auth/v1/")?direct+path.slice("/auth/v1".length):base+path;
    const r=await fetch(target,{method,redirect:"error",headers:{apikey:key,Authorization:"Bearer "+token,"Content-Type":"application/json"},...(body!==undefined?{body:JSON.stringify(body)}:{})});
    const raw=await r.text();let data=null;try{data=raw?JSON.parse(raw):null}catch{}
    return {ok:r.ok,status:r.status,data};
  }
  function sql(q){return execFileSync("psql",[db,"-X","-A","-t","-v","ON_ERROR_STOP=1","-c",q],{encoding:"utf8",stdio:["ignore","pipe","pipe"]}).trim();}
  function claims(token){
    const c=JSON.parse(Buffer.from(token.split(".")[1],"base64url").toString());
    for(const k of ["sub","session_id"])assert.match(c[k],/^[a-f0-9-]{36}$/i);
    return c;
  }
  const email="naxa-b00-"+crypto.randomUUID()+"@example.invalid";
  const password=crypto.randomBytes(24).toString("hex")+"!Aa1";
  const created=await call("/auth/v1/admin/users",{email,password,email_confirm:true},admin,admin);
  assert.ok(created.ok,"Synthetic local user creation HTTP "+created.status);
  async function login(){const r=await call("/auth/v1/token?grant_type=password",{email,password});assert.ok(r.ok && r.data.access_token && r.data.refresh_token,"Local login HTTP "+r.status);return r.data}
  const refresh=token=>call("/auth/v1/token?grant_type=refresh_token",{refresh_token:token});
  if(mode==="native"){
  const initial=await login(), a=claims(initial.access_token);
  const sibling=direct?await login():null;
  if(direct){
    assert.equal(sql("select count(*) from auth.sessions where id='"+a.session_id+"' and refresh_token_counter is not null"),"1","native v2 counter not active");
    assert.notEqual(claims(sibling.access_token).session_id,a.session_id);
    console.log("B00_NATIVE_V2_ACTIVE — verified server-side counter");
  }
  const r1=await refresh(initial.refresh_token);assert.ok(r1.ok);
  const r2=await refresh(r1.data.refresh_token);assert.ok(r2.ok);
  assert.notEqual(initial.refresh_token,r1.data.refresh_token);
  assert.notEqual(r1.data.refresh_token,r2.data.refresh_token);
  for(const t of [r1.data.access_token,r2.data.access_token]){const c=claims(t);assert.equal(c.session_id,a.session_id);assert.equal(c.sub,a.sub)}
  await sleep(15000);
  const ancestor=await refresh(initial.refresh_token);
  assert.equal(ancestor.status,400);
  assert.equal(readAuthErrorCode(ancestor.data),"refresh_token_already_used");
  // Read-only diagnostics, restricted to the synthetic session on the local stack.
  // Never print token values or change the expected verdict.
  function familyState(stage){
    try{
      const state=sql("select json_build_object('session_exists',exists(select 1 from auth.sessions where id='"+a.session_id+"'),'total',count(*),'revoked',count(*) filter(where revoked),'active',count(*) filter(where not revoked)) from auth.refresh_tokens where session_id='"+a.session_id+"';");
      console.log("B00_NATIVE_STATE "+stage+" "+state);
    }catch{console.log("B00_NATIVE_STATE "+stage+" unavailable");}
  }
  familyState("after_ancestor_replay");
  const descendant=await refresh(r2.data.refresh_token);
  familyState("after_descendant_attempt");
  assert.ok(isTerminalRefreshRejection(descendant),"B00 native family still accepted: HTTP "+descendant.status+" / "+readAuthErrorCode(descendant.data));
  if(sibling){const r=await refresh(sibling.refresh_token);assert.ok(r.ok,"independent session must remain active");}
  console.log("NAXA_B00_NATIVE_FAMILY_REVOKED_PASS — real local Auth, both ancestor and descendant refused"+(direct?", v2 and independent session verified":""));
  return;
  }

  // Independent family guard proof: no explicit Supabase logout is performed
  // in this scenario, so denial is attributable to the application registry.
  const s=await login(), sibling=await login(), stranger=await login();
  const c=claims(s.access_token), d=claims(sibling.access_token);
  assert.equal(c.sub,d.sub);assert.notEqual(c.session_id,d.session_id);
  const t1=hash(),t2=hash(),t3=hash(),t4=hash(),other=hash();
  sql("insert into naxa_b00_lab.families(session_id,user_id) values('"+c.session_id+"','"+c.sub+"'),('"+d.session_id+"','"+d.sub+"'); insert into naxa_b00_lab.refresh_history(token_hash,session_id,expires_at) values('"+t1+"','"+c.session_id+"',now()+interval '1 hour'),('"+other+"','"+d.session_id+"',now()+interval '1 hour'); insert into public.naxa_b00_lab_probe values(1,'"+c.sub+"');");
  const claim=(from,to)=>sql("set role service_role; select naxa_b00_lab.claim_refresh('"+from+"','"+to+"');").split("\n").at(-1);
  const read=async token=>{const r=await call("/rest/v1/naxa_b00_lab_probe?select=id",undefined,token,anon,"GET");assert.equal(r.status,200,"RLS probe HTTP "+r.status);return r.data};
  // PostgREST schema reload is asynchronous; retry only setup visibility.
  let ready=false;for(let i=0;i<20;i++){const r=await call("/rest/v1/naxa_b00_lab_probe?select=id",undefined,s.access_token,anon,"GET");if(r.ok&&r.data?.length===1){ready=true;break}await sleep(500)}
  assert.ok(ready,"RLS fixture unavailable");
  assert.deepEqual(await read(stranger.access_token),[],"unregistered session denied");
  assert.equal(claim(hash(),hash()),"DENIED");
  assert.deepEqual(await read(s.access_token),[{id:1}]);
  assert.equal(claim(t1,t2),"ROTATED");
  assert.equal(claim(t1,hash()),"CONFLICT");
  assert.equal(claim(t2,t3),"ROTATED");
  await sleep(11000);
  assert.equal(claim(t1,t4),"REVOKED");
  assert.equal(claim(t3,hash()),"REVOKED");
  assert.deepEqual(await read(s.access_token),[],"revoked family JWT denied at direct REST");
  assert.deepEqual(await read(sibling.access_token),[{id:1}],"independent family remains active");
  // Two independent database connections race on the same active token.
  const claimAsync=async(from,to)=>{const r=await execFileAsync("psql",[db,"-X","-A","-t","-v","ON_ERROR_STOP=1","-c","set role service_role; select naxa_b00_lab.claim_refresh('"+from+"','"+to+"');"],{encoding:"utf8"});return r.stdout.trim().split("\n").at(-1)};
  const candidates=[hash(),hash()];
  const race=await Promise.all(candidates.map(next=>claimAsync(other,next)));
  assert.deepEqual([...race].sort(),["CONFLICT","ROTATED"],"exactly one concurrent claim wins");
  assert.equal(claim(candidates[race.indexOf("ROTATED")],hash()),"ROTATED","winning descendant remains usable");
  assert.equal(claim(candidates[race.indexOf("CONFLICT")],hash()),"DENIED","losing descendant was never issued");
  const authStillValid=await call("/auth/v1/user",undefined,s.access_token,anon,"GET");
  assert.equal(authStillValid.status,200,"separate app denial must not be confused with provider logout");
  assert.equal(sql("select count(*) from naxa_b00_lab.families where revoked_at is not null"),"1");
  console.log("NAXA_B00_APPLICATION_FAMILY_PASS — atomic rotation, grace conflict, ancestor revocation, direct RLS denial and sibling preserved");
}
main().catch(e=>{console.error("B00 local proof failed: "+e.message);process.exitCode=1});
