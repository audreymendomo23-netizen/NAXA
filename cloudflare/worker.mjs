import handler from "../.open-next/worker.js";
import { runEmailSchedule } from "./email-scheduler.mjs";
import { CANARY_PATH, runDirectEmailCanary } from "./email-canary.mjs";
import { runServiceAiSchedule } from "./service-ai-scheduler.mjs";

export * from "../.open-next/worker.js";
export default {
  ...handler,
  async fetch(req, env, ctx) {
    if (new URL(req.url).pathname === CANARY_PATH) return runDirectEmailCanary(handler, req, env, ctx);
    return handler.fetch(req, env, ctx);
  },
  async scheduled(event, env, ctx) {
    ctx.waitUntil(runServiceAiSchedule(handler,event,env,ctx).catch(()=>console.error("NAXA service AI cron incomplete")));
    await runEmailSchedule(handler, event, env, ctx);
  },
};
