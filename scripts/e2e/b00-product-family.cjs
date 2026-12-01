"use strict";
const assert=require("node:assert/strict");
const crypto=require("node:crypto");
const {exchangeFamily}=require(process.argv[2]);
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
async function main(){
 const base=new URL(process.env.API_URL);assert.ok(["localhost","127.0.0.1"].includes(base.hostname));
 const email="family-"+crypto.randomUUID()+"@example.invalid",password=crypto.randomBytes(24).toString("hex")+"Aa1!";
 const created=await fetch(new URL("/auth/v1/admin/users",base),{method:"POST",headers:{apikey:process.env.SERVICE_ROLE_KEY,Authorization:"Bearer "+process.env.SERVICE_ROLE_KEY,"Content-Type":"application/json"},body:JSON.stringify({email,password,email_confirm:true})});
 assert.ok(created.ok,"Synthetic user creation HTTP "+created.status);
 const call=async(op,payload)=>{const r=await exchangeFamily(op,JSON.stringify(payload));return {status:r.status,data:await r.json()}};
 const login=()=>call("password",{email,password});
 const refresh=token=>call("refresh_token",{refresh_token:token});
 const gate=async token=>{const r=await fetch(new URL("/rest/v1/rpc/naxa_family_active",base),{method:"POST",headers:{apikey:process.env.ANON_KEY,Authorization:"Bearer "+token,"Content-Type":"application/json"},body:"{}"});if(r.status===401){assert.equal((await r.json()).code,"PT401");return false;}assert.equal(r.status,200);return r.json()};
 const a=await login(),b=await login();assert.equal(a.status,200);assert.equal(b.status,200);
 assert.match(a.data.refresh_token,/^naxa_[0-9a-f]{64}$/);assert.equal(await gate(a.data.access_token),true);
 const race=await Promise.all([refresh(a.data.refresh_token),refresh(a.data.refresh_token)]);
 assert.deepEqual(race.map(x=>x.status).sort(),[200,409]);
 const winner=race.find(x=>x.status===200).data;
 assert.match(winner.refresh_token,/^naxa_[0-9a-f]{64}$/);
 const next=await refresh(winner.refresh_token);assert.equal(next.status,200);
 await sleep(11000);
 assert.equal((await refresh(a.data.refresh_token)).status,400);
 assert.equal((await refresh(next.data.refresh_token)).status,400);
 assert.equal(await gate(a.data.access_token),false);assert.equal(await gate(next.data.access_token),false);
 assert.equal(await gate(b.data.access_token),true);
 // Direct provider login cannot register a family.
 const direct=await fetch(new URL("/auth/v1/token?grant_type=password",base),{method:"POST",headers:{apikey:process.env.ANON_KEY,"Content-Type":"application/json"},body:JSON.stringify({email,password})});
 assert.equal(direct.status,200);const unregistered=(await direct.json()).access_token;assert.equal(await gate(unregistered),false);
 // Distinguish a real pre-request denial from a false result of the gate RPC.
 const directRest=await fetch(new URL("/rest/v1/rpc/naxa_family_active",base),{method:"POST",headers:{apikey:process.env.ANON_KEY,Authorization:"Bearer "+unregistered,"Content-Type":"application/json"},body:"{}"});
 assert.equal(directRest.status,401,"direct PostgREST must enforce the pre-request hook");
 assert.equal((await directRest.json()).code,"PT401");
 const logout=await exchangeFamily("logout:local","", "Bearer "+b.data.access_token);
 assert.ok(logout.ok);assert.equal(await gate(b.data.access_token),false);
 console.log("NAXA_B00_PRODUCT_GATEWAY_PASS — opaque issuance, real Auth rotation, concurrency, replay, sibling and direct unregistered denial");
}
main().catch(e=>{console.error("B00 product proof:",e.message);process.exitCode=1});
