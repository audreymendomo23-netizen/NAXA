import handler from "../.open-next/worker.js";
import { runEmailSchedule } from "./email-scheduler.mjs";
import { runServiceAiSchedule } from "./service-ai-scheduler.mjs";

export * from "../.open-next/worker.js";
export default {
  ...handler,
  async scheduled(event, env, ctx) {
    ctx.waitUntil(runServiceAiSchedule(handler,event,env,ctx).catch(()=>console.error("NAXA service AI cron incomplete")));
    await runEmailSchedule(handler, event, env, ctx);
  },
};
