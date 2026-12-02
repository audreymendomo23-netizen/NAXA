"use strict";
const test=require("node:test"), assert=require("node:assert/strict");
const {retryFixtureUpsert,denialIsProof}=require("./e2e/storage-qualification.cjs");
test("upsert 544 retries exactly once, only the same callback",async()=>{
 let calls=0,waits=0;
 const result=await retryFixtureUpsert(async()=>({status:++calls===1?544:200}),async ms=>{assert.equal(ms,2000);waits++},()=>{});
 assert.equal(result.status,200);assert.equal(calls,2);assert.equal(waits,1);
});
test("persistent 544 remains a failure; permission errors are not retried",async()=>{
 for(const status of [544,400,401,403,409,500]){
  let calls=0;
  const result=await retryFixtureUpsert(async()=>{calls++;return {status}},async()=>{},()=>{});
  assert.equal(result.status,status);assert.equal(calls,status===544?2:1);
 }
});
test("service outages, duplicates and generic errors never count as security denial",()=>{
 for(const status of [200,409,429,500,544,570])assert.equal(denialIsProof(status,{message:"permission denied"},true),false);
 assert.equal(denialIsProof(400,{message:"duplicate key"}),false);
 assert.equal(denialIsProof(400,{message:"new row violates row-level security policy"}),true);
 assert.equal(denialIsProof(404,{message:"Object not found"},false),false);
 assert.equal(denialIsProof(404,{message:"Object not found"},true),true);
 assert.equal(denialIsProof(400,{error:"Object not found"},true),true);
 assert.equal(denialIsProof(400,{error:"Object not found"},false),false);
 assert.equal(denialIsProof(403,{}),true);
});
