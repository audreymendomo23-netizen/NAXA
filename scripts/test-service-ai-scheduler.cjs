const test=require("node:test"),assert=require("node:assert/strict");
test("service AI scheduler disabled by default, authenticates and invokes only one internal route",async()=>{
 const {runServiceAiSchedule}=await import("../cloudflare/service-ai-scheduler.mjs");
 let calls=0;const handler={fetch:async request=>{calls++;assert.equal(new URL(request.url).pathname,"/api/cron/ai/service-reports");assert.equal(request.headers.get("authorization"),"Bearer fixture");return Response.json({contract:"naxa-service-ai-v1",processed:1,status:"local"});}};
 assert.deepEqual(await runServiceAiSchedule(handler,{cron:"*/5 * * * *"},{},{}),{skipped:true});assert.equal(calls,0);
 assert.deepEqual(await runServiceAiSchedule(handler,{cron:"*/5 * * * *"},{NAXA_SERVICE_AI_CRON_ENABLED:"true",CRON_SECRET:"fixture"},{}),{processed:1,status:"local"});assert.equal(calls,1);
});
test("service AI scheduler rejects invalid contracts",async()=>{
 const {runServiceAiSchedule}=await import("../cloudflare/service-ai-scheduler.mjs");
 await assert.rejects(runServiceAiSchedule({fetch:async()=>Response.json({processed:1})},{cron:"*/5 * * * *"},{NAXA_SERVICE_AI_CRON_ENABLED:"true",CRON_SECRET:"fixture"},{}));
});
