"use strict";
const assert=require("node:assert/strict");
(async()=>{
 const base=new URL(process.env.API_URL);assert.equal(base.hostname,"127.0.0.1");
 const response=await fetch(new URL("/auth/v1/admin/users",base),{method:"POST",headers:{apikey:process.env.SERVICE_ROLE_KEY,Authorization:"Bearer "+process.env.SERVICE_ROLE_KEY,"Content-Type":"application/json"},body:JSON.stringify({email:"b00-runtime@example.invalid",password:"B00LocalFixtureOnly!2026",email_confirm:true})});
 assert.ok(response.ok,"Disposable user creation HTTP "+response.status);
})().catch(e=>{console.error(e.message);process.exitCode=1});
