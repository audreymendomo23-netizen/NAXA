"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const { hasUsableRefreshTokenPair, readAuthErrorCode } = require("./e2e/refresh-session-check.cjs");
const { readAccessTokenFromCookies } = require("./e2e/read-ssr-access-token.cjs");

test("a successful refresh response with both tokens is a usable session", () => {
  assert.equal(hasUsableRefreshTokenPair({
    ok: true,
    status: 200,
    data: { access_token: "access", refresh_token: "refresh" },
  }), true);
});

test("HTTP 200 without a token pair is not a usable refresh session", () => {
  assert.equal(hasUsableRefreshTokenPair({ ok: true, status: 200, data: {} }), false);
  assert.equal(hasUsableRefreshTokenPair({ ok: true, status: 200, data: { msg: "revoked" } }), false);
});

test("partial token responses cannot be mistaken for a usable session", () => {
  assert.equal(hasUsableRefreshTokenPair({
    ok: true, status: 200, data: { access_token: "access" },
  }), false);
  assert.equal(hasUsableRefreshTokenPair({
    ok: true, status: 200, data: { refresh_token: "refresh" },
  }), false);
});

test("rejected refresh requests are never considered usable", () => {
  assert.equal(hasUsableRefreshTokenPair({
    ok: false, status: 400, data: { error_code: "refresh_token_already_used" },
  }), false);
});

test("SSR cookie reader extracts an access token from a single base64 cookie", () => {
  const value = "base64-" + Buffer.from(JSON.stringify({ access_token: "browser-access" })).toString("base64url");
  assert.equal(readAccessTokenFromCookies([
    { name: "sb-replay-auth-token", value },
  ]), "browser-access");
});

test("SSR cookie reader reassembles numbered cookie chunks in order", () => {
  const value = "base64-" + Buffer.from(JSON.stringify({ access_token: "chunked-access" })).toString("base64url");
  const split = Math.floor(value.length / 2);
  assert.equal(readAccessTokenFromCookies([
    { name: "sb-replay-auth-token.1", value: value.slice(split) },
    { name: "sb-replay-auth-token.0", value: value.slice(0, split) },
  ]), "chunked-access");
});

test("SSR cookie reader rejects absent or malformed authentication cookies", () => {
  assert.throws(() => readAccessTokenFromCookies([]), /Cookie Auth absent/);
  assert.throws(() => readAccessTokenFromCookies([
    { name: "sb-replay-auth-token", value: "base64-not-json" },
  ]), /Impossible de lire/);
});


test("Supabase Auth semantic error_code wins over a numeric response code", () => {
  assert.equal(readAuthErrorCode({ code: 400, error_code: "refresh_token_already_used" }), "refresh_token_already_used");
});

test("Auth error code falls back to a string code and ignores numeric-only codes", () => {
  assert.equal(readAuthErrorCode({ code: "session_not_found" }), "session_not_found");
  assert.equal(readAuthErrorCode({ code: 400, msg: "Possible abuse attempt" }), "non fourni");
});


const { isTerminalRefreshRejection } = require("./e2e/refresh-session-check.cjs");
test("B00 : 429/5xx, HTTP 200 vide et erreur générique ne prouvent jamais une révocation", () => {
  for (const status of [200, 429, 500, 503]) assert.equal(isTerminalRefreshRejection({ok:status===200,status,data:{error_code:"refresh_token_not_found"}}),false);
  assert.equal(isTerminalRefreshRejection({ok:false,status:400,data:{error_code:"unknown"}}),false);
  assert.equal(isTerminalRefreshRejection({ok:false,status:400,data:{error_code:"refresh_token_not_found"}}),true);
});
const { run: configRun, PROJECT_URL } = require("./e2e/replay-auth-config.cjs");
test("B00 : la configuration Management refuse tout projet non Replay avant requête", async () => {
  await assert.rejects(configRun({env:{NAXA_STORAGE_E2E_URL:"https://other.supabase.co"},fetchImpl:()=>assert.fail("network"),log:()=>{}}),/refusé/);
});
test("B00 : sans accès Management, lecture NOT RUN, correction explicitement refusée", async () => {
  const env={NAXA_STORAGE_E2E_URL:PROJECT_URL};
  assert.equal((await configRun({env,log:()=>{}})).state,"not_run");
  await assert.rejects(configRun({env,apply:true,log:()=>{}}),/absent/);
});
test("B00 : correction Management épinglée, PATCH limité, relecture et aucune sortie de secret", async () => {
  let count=0; const logs=[];
  const env={NAXA_STORAGE_E2E_URL:PROJECT_URL,NAXA_REPLAY_AUTH_MANAGEMENT_TOKEN:"fixture-token"};
  const result=await configRun({env,apply:true,log:x=>logs.push(x),fetchImpl:async(url,opt)=>{
    assert.equal(url,"https://api.supabase.com/v1/projects/pwfftcsjyeibxxqhwysw/config/auth");
    assert.equal(opt.redirect,"error");
    count++;
    if(count===2){assert.equal(opt.method,"PATCH");assert.deepEqual(JSON.parse(opt.body),{refresh_token_rotation_enabled:true});return {ok:true};}
    assert.equal(opt.method,"GET");
    return {ok:true,json:async()=>({refresh_token_rotation_enabled:count===3,security_refresh_token_reuse_interval:10,private_secret:"NEVER_LOG"})};
  }});
  assert.equal(count,3);assert.equal(result.state,"corrected");assert.doesNotMatch(logs.join(" "),/NEVER_LOG|fixture-token/);
});
const fs = require("node:fs");
const path = require("node:path");
const source = p => fs.readFileSync(path.join(__dirname,"..",p),"utf8");
test("B00 : Android sérialise connexion, renouvellement et déconnexion, conserve le jeton renouvelé et choisit logout local",()=>{
  const s=source("android/app/src/main/java/cm/naxa/app/AuthRepository.kt");
  assert.match(s,/sessionMutex = Mutex\(\)/);
  assert.equal((s.match(/sessionMutex\.withLock/g)||[]).length,4);
  assert.match(s,/tokenStore\.save\(access, refresh\)\s+val profile = try/);
  assert.match(s,/familyEndpoint\("logout%3Alocal"\)/);
  assert.match(s,/familyEndpoint\("password"\)/);
  assert.match(s,/familyEndpoint\("refresh_token"\)/);
  assert.doesNotMatch(s,/auth\/v1\/token\?grant_type=refresh_token/);
  assert.match(source("src/lib/auth/family-gateway.ts"),/operation\.startsWith\("logout:"\)/);
  assert.match(source("src/lib/auth/family-gateway.ts"),/p_scope:scope/);
  assert.match(s,/optString\("error_code"\)/);
  assert.match(source("android/payment-companion/app/src/main/java/cm/naxa/paymentcompanion/SupabaseSession.kt"),/@Synchronized fun login/);
});
test("B00 : API native distingue panne Auth et refus de jeton, middleware conserve les cookies de rotation",()=>{
  assert.match(source("src/lib/supabase/bearer-auth.ts"),/error\.status === 429 \|\| error\.status >= 500/);
  const s=source("src/middleware.ts");
  assert.match(s,/res\.cookies\.getAll\(\)\.forEach\(cookie => response\.cookies\.set\(cookie\)\)/);
  assert.match(s,/private, no-store/);
  assert.match(s,/return redirectWithSession\(target\)/);
});
