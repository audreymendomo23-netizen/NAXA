"use strict";

// Independent Replay-only probe. No existing account is reset, no token is printed.
const { randomBytes } = require("node:crypto");
const { PROJECT_URL } = require("./replay-auth-config.cjs");
const { hasUsableRefreshTokenPair, readAuthErrorCode, isTerminalRefreshRejection } = require("./refresh-session-check.cjs");
const assert = require("node:assert/strict");

async function run(env = process.env) {
  assert.equal(env.NAXA_STORAGE_E2E_URL, PROJECT_URL, "Replay only");
  const anon = env.NAXA_STORAGE_E2E_ANON_KEY;
  const admin = env.NAXA_STORAGE_E2E_ADMIN_KEY;
  assert.ok(anon && admin, "Replay credentials absent");
  const suffix = randomBytes(12).toString("hex");
  const email = "naxa.e2e.iam." + suffix + "@example.invalid";
  const password = randomBytes(32).toString("base64url") + "Aa!9";
  let fixtureId;
  async function request(path, key, method, body, bearer = key) {
    const r = await fetch(PROJECT_URL + path, {
      method, redirect: "error", cache: "no-store", signal: AbortSignal.timeout(30000),
      headers: { apikey: key, Authorization: "Bearer " + bearer, "Content-Type": "application/json" },
      ...(body ? { body: JSON.stringify(body) } : {})
    });
    let data = null;
    try { data = await r.json(); } catch {}
    return { ok: r.ok, status: r.status, data };
  }
  function requirePair(result, stage) {
    if (!hasUsableRefreshTokenPair(result)) throw Error(stage + " HTTP " + result.status + " " + readAuthErrorCode(result.data));
    return result.data;
  }
  function claims(token) {
    const payload = JSON.parse(Buffer.from(token.split(".")[1], "base64url").toString("utf8"));
    assert.ok(payload.session_id && payload.sub === fixtureId, "Invalid fixture claims");
    return payload.session_id;
  }
  const login = () => request("/auth/v1/token?grant_type=password", anon, "POST", { email, password });
  const refresh = token => request("/auth/v1/token?grant_type=refresh_token", anon, "POST", { refresh_token: token });
  const globalLogout = token => request("/auth/v1/logout?scope=global", anon, "POST", undefined, token);
  try {
    const created = await request("/auth/v1/admin/users", admin, "POST", {
      email, password, email_confirm: true,
      // Use the existing Auth-only pending identity path; no NAXA profile or business access is created.
      user_metadata: { naxa_e2e_iam_isolated: true, naxa_signup_pending: true }
    });
    const user = created.data?.user || created.data;
    if (!created.ok || !user?.id || user.email !== email) throw Error("Fixture create HTTP " + created.status);
    fixtureId = user.id;
    const independent = requirePair(await login(), "Independent login");
    const first = requirePair(await login(), "Primary login");
    const session = claims(first.access_token);
    assert.notEqual(claims(independent.access_token), session, "Separate sessions required");
    const second = requirePair(await refresh(first.refresh_token), "First rotation");
    const third = requirePair(await refresh(second.refresh_token), "Second rotation");
    assert.equal(claims(second.access_token), session);
    assert.equal(claims(third.access_token), session);
    assert.notEqual(first.refresh_token === second.refresh_token, true, "First rotation did not change token");
    assert.notEqual(second.refresh_token === third.refresh_token, true, "Second rotation did not change token");
    console.log("IAM_ROTATION_AND_SESSION_ID_PASS");
    await new Promise(resolve => setTimeout(resolve, 16000));
    const ancestor = await refresh(first.refresh_token);
    const descendant = await refresh(third.refresh_token);
    console.log("IAM_ANCESTOR_HTTP=" + ancestor.status + " CODE=" + readAuthErrorCode(ancestor.data));
    console.log("IAM_DESCENDANT_HTTP=" + descendant.status + " CODE=" + readAuthErrorCode(descendant.data));
    const ancestorRejected = ancestor.status === 400 && readAuthErrorCode(ancestor.data) === "refresh_token_already_used";
    const familyRevoked = isTerminalRefreshRejection(descendant) && !hasUsableRefreshTokenPair(descendant);
    const unrelated = requirePair(await refresh(independent.refresh_token), "Unrelated session");
    assert.equal(claims(unrelated.access_token), claims(independent.access_token), "Unrelated session changed");
    console.log("IAM_UNRELATED_SESSION_PASS");
    const logout = await globalLogout(unrelated.access_token);
    assert.ok(logout.ok, "Global logout refused");
    const afterLogout = await refresh(unrelated.refresh_token);
    assert.ok(isTerminalRefreshRejection(afterLogout), "Global logout refresh still usable");
    console.log("IAM_GLOBAL_LOGOUT_PASS");
    assert.ok(ancestorRejected, "Ancestor replay not rejected with expected code");
    assert.ok(familyRevoked, "Descendant remained usable before any cleanup or global logout");
    console.log("IAM_B00_PROVIDER_FAMILY_REVOCATION_PASS");
  } finally {
    if (fixtureId) {
      const deleted = await request("/auth/v1/admin/users/" + encodeURIComponent(fixtureId), admin, "DELETE");
      if (!deleted.ok) throw Error("Synthetic fixture cleanup failed HTTP " + deleted.status);
      console.log("IAM_SYNTHETIC_FIXTURE_CLEANUP_PASS");
    }
  }
}
if (require.main === module) run().catch(error => {
  // Only our fixed error labels, never response bodies, credential strings or assertion payloads.
  console.error("IAM_B00_ISOLATED_FAIL " + (error.code === "ERR_ASSERTION" ? "assertion" : error.message));
  process.exitCode = 1;
});
module.exports = { run };
