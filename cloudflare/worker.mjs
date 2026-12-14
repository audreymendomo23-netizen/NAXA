import handler from "../.open-next/worker.js";
import { runEmailSchedule } from "./email-scheduler.mjs";

export * from "../.open-next/worker.js";
export default {
  ...handler,
  async scheduled(event, env, ctx) {
    await runEmailSchedule(handler, event, env, ctx);
  },
};
