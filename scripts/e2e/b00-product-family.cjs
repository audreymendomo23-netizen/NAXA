"use strict";
const assert=require("node:assert/strict");
const crypto=require("node:crypto");
const {exchangeFamily,familyServerFetch}=require(process.argv[2]);
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
async function main(){
 const base=new URL(process.env.API_URL);assert.ok(["localhost","127.0.0.1"].includes(base.hostname));
 const email="family-"+crypto.randomUUID()+"@example.invalid",password=crypto.randomBytes(24).toString("hex")+"Aa1!";
 const created=await fetch(new URL("/auth/v1/admin/users",base),{method:"POST",headers:{apikey:process.env.SERVICE_ROLE_KEY,Authorization:"Bearer "+process.env.SERVICE_ROLE_KEY,"Content-Type":"application/json"},body:JSON.stringify({email,password,email_confirm:true})});
 assert.ok(created.ok,"Synthetic user creation HTTP "+created.status);
 const httpBase=process.env.NAXA_B00_HTTP_BASE;
 if(httpBase)assert.equal(new URL(httpBase).origin,"http://127.0.0.1:3000");
 const gateway=(op,payload,auth)=>httpBase?fetch(httpBase+"/api/v1/auth/family?operation="+encodeURIComponent(op),{
   method:"POST",headers:{"Content-Type":"application/json",...(auth?{Authorization:auth}:{})},body:JSON.stringify(payload),redirect:"error"
 }):exchangeFamily(op,JSON.stringify(payload),auth);
 const call=async(op,payload)=>{const r=await gateway(op,payload);return {status:r.status,data:await r.json()}};
 const login=()=>call("password",{email,password});
 const refresh=token=>call("refresh_token",{refresh_token:token});
 const gate=async token=>{const r=await fetch(new URL("/rest/v1/rpc/naxa_family_active",base),{method:"POST",headers:{apikey:process.env.ANON_KEY,Authorization:"Bearer "+token,"Content-Type":"application/json"},body:"{}"});if(r.status===401){assert.equal((await r.json()).code,"PT401");return false;}assert.equal(r.status,200);return r.json()};
 const rest=async(path,token,method="GET",body)=>fetch(new URL("/rest/v1/"+path,base),{method,headers:{apikey:process.env.ANON_KEY,Authorization:"Bearer "+token,"Content-Type":"application/json"},...(body===undefined?{}:{body:JSON.stringify(body)})});
 // Wait only for configuration reload; require the explicit denial before running scenarios.
 const direct=await fetch(new URL("/auth/v1/token?grant_type=password",base),{method:"POST",headers:{apikey:process.env.ANON_KEY,"Content-Type":"application/json"},body:JSON.stringify({email,password})});
 assert.equal(direct.status,200);const unregistered=(await direct.json()).access_token;
 let ready=false;
 for(let i=0;i<30;i++){
   const r=await rest("rpc/naxa_family_active",unregistered,"POST",{});
   if(r.status===401 && (await r.json()).code==="PT401"){ready=true;break;}
   await sleep(500);
 }
 assert.ok(ready,"PostgREST hook must be active before proof");
 const anon=await rest("naxa_b00_public_probe?select=id",process.env.ANON_KEY);
 assert.equal(anon.status,200,"public access preserved");
 assert.deepEqual(await anon.json(),[{id:1}]);
 const a=await login(),b=await login();assert.equal(a.status,200,"gateway login A: "+a.data.error_code);assert.equal(b.status,200,"gateway login B: "+b.data.error_code);
 assert.match(a.data.refresh_token,/^naxa_[0-9a-f]{64}$/);assert.equal(await gate(a.data.access_token),true);
 const privatePath="naxa_b00_private_probe?select=id";
 const initialRead=await rest(privatePath,a.data.access_token);
 assert.equal(initialRead.status,200,"legitimate data access");assert.deepEqual(await initialRead.json(),[{id:1}]);
 const storage=async(token,method,path,body)=>fetch(new URL("/storage/v1/"+path,base),{method,headers:{apikey:process.env.ANON_KEY,Authorization:"Bearer "+token,"Content-Type":"text/plain"},...(body===undefined?{}:{body})});
 const objectPath="naxa-b00-private/"+crypto.randomUUID()+".txt";
 const upload=await storage(a.data.access_token,"POST","object/"+objectPath,"synthetic");
 assert.ok(upload.ok,"valid private Storage upload HTTP "+upload.status);
 const read=await storage(a.data.access_token,"GET","object/authenticated/"+objectPath);
 assert.ok(read.ok,"valid private Storage read HTTP "+read.status);
 assert.equal(await read.text(),"synthetic");
 const race=await Promise.all([refresh(a.data.refresh_token),refresh(a.data.refresh_token)]);
 assert.deepEqual(race.map(x=>x.status).sort(),[200,409]);
 const winner=race.find(x=>x.status===200).data;
 assert.match(winner.refresh_token,/^naxa_[0-9a-f]{64}$/);
 const next=await refresh(winner.refresh_token);assert.equal(next.status,200,"gateway second rotation: "+next.data.error_code);
 await sleep(11000);
 assert.equal((await refresh(a.data.refresh_token)).status,400);
 assert.equal((await refresh(next.data.refresh_token)).status,400);
 assert.equal(await gate(a.data.access_token),false);assert.equal(await gate(next.data.access_token),false);
 assert.equal(await gate(b.data.access_token),true);
 const sdkUser=token=>familyServerFetch(new URL("/auth/v1/user",base),{headers:{apikey:process.env.ANON_KEY,Authorization:"Bearer "+token}});
 assert.equal((await sdkUser(next.data.access_token)).status,401,"revoked SDK getUser must fail");
 assert.equal((await sdkUser(b.data.access_token)).status,200,"independent SDK getUser remains valid");
 const denied=await rest(privatePath,next.data.access_token);assert.equal(denied.status,401);assert.equal((await denied.json()).code,"PT401");
 const allowed=await rest(privatePath,b.data.access_token);assert.equal(allowed.status,200);assert.deepEqual(await allowed.json(),[{id:1}]);
 const deniedRead=await storage(next.data.access_token,"GET","object/authenticated/"+objectPath);
 assert.ok([400,401,403,404].includes(deniedRead.status),"revoked Storage read must fail, HTTP "+deniedRead.status);
 const allowedRead=await storage(b.data.access_token,"GET","object/authenticated/"+objectPath);
 assert.ok(allowedRead.ok,"independent session retains Storage access");
 assert.equal(await allowedRead.text(),"synthetic");
 // Direct provider login cannot register a family.
 assert.equal(await gate(unregistered),false);
 // Distinguish a real pre-request denial from a false result of the gate RPC.
 const directRest=await fetch(new URL("/rest/v1/rpc/naxa_family_active",base),{method:"POST",headers:{apikey:process.env.ANON_KEY,Authorization:"Bearer "+unregistered,"Content-Type":"application/json"},body:"{}"});
 assert.equal(directRest.status,401,"direct PostgREST must enforce the pre-request hook");
 assert.equal((await directRest.json()).code,"PT401");
 const logout=await gateway("logout:local",{}, "Bearer "+b.data.access_token);
 assert.ok(logout.ok);assert.equal(await gate(b.data.access_token),false);
 if(httpBase){
   // Existing ip_login RPC enforces the sixth attempt (two legitimate logins,
   // followed by four invalid requests). Never weaken the gate for the proof.
   const statuses=[];
   for(let i=0;i<4;i++)statuses.push((await call("password",{email,password:"wrong-password"})).status);
   assert.equal(statuses[3],429,"sixth attempt must be rate limited");
   assert.ok(statuses.slice(0,3).every(s=>s===400||s===401),"first rejected passwords must reach Auth");
   console.log("NAXA_B00_HTTP_ROUTE_PASS — actual Next endpoint, real rate limiter, complete family lifecycle");
 }
 console.log("NAXA_B00_PRODUCT_GATEWAY_PASS — opaque issuance, real Auth rotation, concurrency, replay, sibling and direct unregistered denial");
}
main().catch(e=>{console.error("B00 product proof:",e.message);console.error(String(e.stack??"").split("\n").filter(x=>x.includes("b00-product-family.cjs")).slice(0,2).join("\n"));process.exitCode=1});
