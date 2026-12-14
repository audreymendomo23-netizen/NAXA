// No external request or Vercel bypass: invoke the existing OpenNext handler.
export const EMAIL_CRON = "*/5 * * * *";
const endpoint = "https://naxa-plus.naxa-home.workers.dev/api/cron/validite";
export async function runEmailSchedule(handler, event, env, ctx, logger = console) {
  if (event.cron !== EMAIL_CRON) return { skipped: true };
  // Explicit diagnostic mode takes precedence over dispatch, even if both flags are set.
  const probe = env.NAXA_EMAIL_PROBE_ENABLED === "true";
  if (!probe && env.NAXA_EMAIL_CRON_ENABLED !== "true") return { skipped: true };
  if (typeof env.CRON_SECRET !== "string" || !env.CRON_SECRET.trim()) throw new Error("NAXA email cron: missing runtime secret");
  const request = new Request(probe ? endpoint + "?probe=1" : endpoint, {
    method: "GET",
    headers: { Authorization: "Bearer " + env.CRON_SECRET },
    redirect: "manual",
  });
  const response = await handler.fetch(request, env, ctx);
  const body = await response.json().catch(() => null);
  if (probe) {
    const summary = {
      mode: "probe",
      httpStatus: response.status,
      contractReady: body?.contract === "naxa-email-worker-v2" && body?.mode === "probe",
      gatewayReady: body?.gatewayReady === true,
      databaseReady: body?.databaseReady === true,
    };
    logger.log("NAXA email probe", JSON.stringify(summary));
    if (response.status !== 200 || !summary.contractReady || !summary.gatewayReady || !summary.databaseReady || body?.ok !== true) {
      throw new Error("NAXA email probe: readiness failed");
    }
    if (env.NAXA_EMAIL_CANARY_ENABLED === "true" && env.NAXA_EMAIL_CRON_ENABLED === "false" &&
        Date.now() < Date.parse("2026-12-16T00:00:00Z")) {
      const canary = await handler.fetch(new Request(endpoint + "?canary=1", {
        method: "GET", headers: { Authorization: "Bearer " + env.CRON_SECRET }, redirect: "manual",
      }), env, ctx);
      const result = await canary.json().catch(() => null);
      const proof = { mode: "canary", httpStatus: canary.status,
        accepted: result?.contract === "naxa-email-worker-v2" && result?.mode === "canary" && result?.ok === true && result?.accepted === true,
        alreadySent: result?.alreadySent === true };
      logger.log("NAXA email canary", JSON.stringify(proof));
      if (canary.status !== 200 || !proof.accepted) throw new Error("NAXA email canary: acceptance failed");
    }
    return summary;
  }
  const counters = ["claimed", "sent", "retried", "dead"];
  if (!body || body.contract !== "naxa-email-worker-v2" ||
      !counters.every(k => Number.isInteger(body[k]) && body[k] >= 0) ||
      !Array.isArray(body.syncErrors) || !Array.isArray(body.deliveryErrors)) {
    throw new Error("NAXA email cron: invalid worker contract, HTTP " + response.status);
  }
  const summary = Object.fromEntries(counters.map(k => [k, body[k]]));
  summary.syncErrors = body.syncErrors.length;
  summary.deliveryErrors = body.deliveryErrors.length;
  logger.log("NAXA email cron", JSON.stringify(summary));
  if (response.status !== 200 || summary.syncErrors || summary.deliveryErrors ||
      summary.claimed !== summary.sent + summary.retried + summary.dead) {
    throw new Error("NAXA email cron: incomplete dispatch");
  }
  return summary;
}
