// A separate opt-in: never changes the email scheduler or enables production dispatch.
export async function runServiceAiSchedule(handler,event,env,ctx){
 if(event.cron!=="*/5 * * * *"||env.NAXA_SERVICE_AI_CRON_ENABLED!=="true")return {skipped:true};
 if(typeof env.CRON_SECRET!=="string"||!env.CRON_SECRET.trim())throw Error("NAXA service AI scheduler: missing cron secret");
 const response=await handler.fetch(new Request("https://naxa-plus.naxa-home.workers.dev/api/cron/ai/service-reports",{
  method:"GET",headers:{Authorization:"Bearer "+env.CRON_SECRET},redirect:"manual"
 }),env,ctx);
 const body=await response.json().catch(()=>null);
 if(response.status!==200||body?.contract!=="naxa-service-ai-v1"||![0,1].includes(body.processed)||!["empty","local","disponible"].includes(body.status))throw Error("NAXA service AI scheduler: incomplete dispatch");
 return {processed:body.processed,status:body.status};
}
