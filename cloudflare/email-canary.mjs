import { timingSafeEqual } from "node:crypto";

// Temporary single-purpose acceptance route. Never forwards caller input or
// authorizes the ordinary dispatcher. The CI token is distinct from CRON_SECRET.
export const CANARY_PATH = "/__naxa-email-canary";
const deadline = Date.parse("2026-12-16T00:00:00Z");
const target = "https://naxa-plus.naxa-home.workers.dev/api/cron/validite?canary=1";
const response = (body, status) => Response.json(body, { status, headers: {"Cache-Control":"no-store"} });
export async function runDirectEmailCanary(handler, req, env, ctx) {
  const url = new URL(req.url);
  if (url.pathname !== CANARY_PATH || req.method !== "POST" || url.search) return response({ok:false},404);
  const expected = env.NAXA_EMAIL_CANARY_TEST_TOKEN;
  const offered = req.headers.get("Authorization") ?? "";
  if (typeof expected !== "string" || !/^[a-f0-9]{64}$/.test(expected) ||
      !/^Bearer [a-f0-9]{64}$/.test(offered) ||
      !timingSafeEqual(Buffer.from(offered.slice(7)), Buffer.from(expected))) return response({ok:false},401);
  if (Date.now() >= deadline || env.NAXA_EMAIL_CANARY_ENABLED !== "true" ||
      env.NAXA_EMAIL_PROBE_ENABLED !== "true" || env.NAXA_EMAIL_CRON_ENABLED !== "false" ||
      typeof env.CRON_SECRET !== "string" || !env.CRON_SECRET) return response({ok:false},403);
  try {
    const res = await handler.fetch(new Request(target, {
      method:"GET", headers:{Authorization:"Bearer "+env.CRON_SECRET}, redirect:"manual",
    }), env, ctx);
    const payload = await res.json().catch(()=>null);
    const accepted = res.status === 200 && payload?.contract === "naxa-email-worker-v2" &&
      payload?.mode === "canary" && payload?.ok === true && payload?.accepted === true;
    return response({ok:accepted,accepted,alreadySent:accepted && payload.alreadySent === true,
      upstreamStatus:res.status}, accepted ? 200 : 503);
  } catch { return response({ok:false,accepted:false},503); }
}
