"use strict";
const {test}=require("node:test");
const assert=require("node:assert/strict");
const {setTimeout:sleep}=require("node:timers/promises");
const {waitForEvidence,audioValid,videoValid}=require("./naxa-media-evidence.cjs");
const settings={timeoutMs:1000,intervalMs:1,label:"RTP"};
test("awaits actual sample and rejects incomplete audio until positive bidirectional RTP",async()=>{
 const good={connection:"connected",inbound:2,outbound:3};let n=0;
 const result=await waitForEvidence(async()=>{await sleep(3);return ++n===1?false:n===2?{...good,outbound:0}:good;},audioValid,settings);
 assert.equal(n,3);assert.equal(result,good);
});
test("rejects zero decoded frames, closed peer and stale preview before valid video",async()=>{
 const good={connection:"connected",ready:true,width:720,height:1280,packets:3,bytes:100,frames:1};let n=0;
 const samples=[{...good,frames:0},{...good,connection:"closed"},{...good,ready:false},good];
 assert.equal(await waitForEvidence(async()=>samples[n++],videoValid,settings),good);assert.equal(n,4);
});
test("permanent false evidence expires",async()=>{
 await assert.rejects(waitForEvidence(async()=>false,audioValid,{timeoutMs:25,intervalMs:2,label:"audio"}),/timeout/);
});
test("unresolved sample expires and late success cannot pass",async()=>{
 await assert.rejects(waitForEvidence(()=>new Promise(()=>{}),audioValid,{timeoutMs:25,label:"audio"}),/timeout/);
 await assert.rejects(waitForEvidence(async()=>{await sleep(60);return {connection:"connected",inbound:1,outbound:1};},audioValid,{timeoutMs:10,label:"audio"}),/timeout/);
});
test("sample errors are not converted to a pass",async()=>{
 await assert.rejects(waitForEvidence(async()=>{throw Error("browser closed");},audioValid,settings),/browser closed/);
});
test("strict validation rejects invalid numeric types",()=>{
 assert.equal(audioValid({connection:"connected",inbound:"1",outbound:1}),false);
 assert.equal(videoValid({connection:"connected",ready:true,width:1,height:1,packets:1,bytes:1,frames:Infinity}),false);
});
