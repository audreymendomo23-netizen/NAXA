"use strict";
const {performance}=require("node:perf_hooks");
const {setTimeout:sleep}=require("node:timers/promises");
const positive=value=>typeof value==="number"&&Number.isFinite(value)&&value>0;
const audioValid=value=>!!value&&value.connection==="connected"&&positive(value.inbound)&&positive(value.outbound);
const videoValid=value=>!!value&&value.connection==="connected"&&value.ready===true&&["width","height","packets","bytes","frames"].every(key=>positive(value[key]));
// page.evaluate awaits browser promises. Every sample is resolved and validated in Node.
async function waitForEvidence(sample,valid,{label="media",timeoutMs=45000,intervalMs=250}={}){
 const deadline=performance.now()+timeoutMs;
 while(performance.now()<deadline){
  const remaining=deadline-performance.now();
  let timer;
  const value=await Promise.race([
   Promise.resolve().then(sample),
   new Promise((_,reject)=>{timer=setTimeout(()=>reject(new Error(label+" sample timeout")),Math.max(1,Math.ceil(remaining)));})
  ]).finally(()=>clearTimeout(timer));
  if(performance.now()>=deadline)break;
  if(valid(value))return value;
  await sleep(Math.max(0,Math.min(intervalMs,deadline-performance.now())));
 }
 throw new Error(label+" evidence timeout");
}
module.exports={waitForEvidence,audioValid,videoValid};
