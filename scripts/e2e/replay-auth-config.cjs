"use strict";

// Management API only. Never send a management credential to the project Data/Auth API.
const PROJECT_REF = "pwfftcsjyeibxxqhwysw";
const PROJECT_URL = "https://" + PROJECT_REF + ".supabase.co";
const CONFIG_URL = "https://api.supabase.com/v1/projects/" + PROJECT_REF + "/config/auth";
const EXPECTED = { refresh_token_rotation_enabled: true, security_refresh_token_reuse_interval: 10 };
function selectConfig(raw) {
  const rotation = raw?.refresh_token_rotation_enabled;
  const interval = raw?.security_refresh_token_reuse_interval;
  if (typeof rotation !== "boolean" || !Number.isInteger(interval) || interval < 0) throw new Error("Champs Auth non vérifiables.");
  return { refresh_token_rotation_enabled: rotation, security_refresh_token_reuse_interval: interval };
}
async function run({ env = process.env, apply = false, fetchImpl = fetch, log = console.log } = {}) {
  if (env.NAXA_STORAGE_E2E_URL !== PROJECT_URL) throw new Error("Configuration Auth : projet autre que Replay refusé.");
  const token = env.NAXA_REPLAY_AUTH_MANAGEMENT_TOKEN;
  if (!token) {
    if (apply) throw new Error("Accès Management Replay absent : correction impossible.");
    log("NOT RUN — configuration Auth Management : jeton dédié indisponible.");
    return { state: "not_run" };
  }
  async function request(method, body) {
    const res = await fetchImpl(CONFIG_URL, { method, redirect: "error", headers: { Authorization: "Bearer " + token, "Content-Type": "application/json" }, ...(body ? { body: JSON.stringify(body) } : {}) });
    if (!res.ok) throw new Error("Management Auth " + method + " HTTP " + res.status + ".");
    // The complete response may contain secrets: never log it.
    if (method === "GET") return selectConfig(await res.json());
  }
  const before = await request("GET");
  const compliant = Object.keys(EXPECTED).every(k => before[k] === EXPECTED[k]);
  log("AUTH_CONFIG_REPLAY — " + JSON.stringify(before) + " ; " + (compliant ? "conforme" : "écart"));
  if (!compliant && apply) {
    const patch = Object.fromEntries(Object.entries(EXPECTED).filter(([k,v]) => before[k] !== v));
    await request("PATCH", patch);
    const after = await request("GET");
    if (!Object.keys(EXPECTED).every(k => after[k] === EXPECTED[k])) throw new Error("Correction Auth non confirmée par relecture.");
    log("AUTH_CONFIG_REPLAY — correction confirmée par relecture ; preuve runtime encore requise.");
    return { state: "corrected", before, after };
  }
  return { state: compliant ? "compliant" : "noncompliant", before };
}
if (require.main === module) run({ apply: process.argv.includes("--apply") }).catch(error => {
  console.error("AUTH_CONFIG_REPLAY — " + error.message);
  process.exitCode = 1;
});
module.exports = { run, PROJECT_URL };
