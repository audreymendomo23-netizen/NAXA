#!/usr/bin/env node
"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");

const root = path.resolve(__dirname, "..");
function source(relativePath) {
  return fs.readFileSync(path.join(root, relativePath), "utf8");
}

test("les parcours et le résolveur partagé résolvent le nom d'utilisateur par égalité exacte", () => {
  const routes = [
    "src/app/api/auth/login/route.ts",
    "src/app/api/auth/username-recognition/route.ts",
    "src/app/api/auth/username-availability/route.ts",
    "src/lib/auth/recovery-identity.ts",

  ];
  for (const route of routes) {
    const content = source(route);
    assert.match(content, /\.eq\(["']username["'],\s*(?:username|normalized|identity)\)/, route);
    assert.doesNotMatch(content, /\.ilike\(["']username["']/, route);
  }
});

test("un refus métier après authentification ne révoque que la session locale créée", () => {
  const login = source("src/app/api/auth/login/route.ts");
  const signOutCalls = login.match(/supabase\.auth\.signOut\([^)]*\)/g) || [];
  assert.ok(signOutCalls.length > 0, "les chemins de refus doivent nettoyer leur session");
  assert.ok(
    signOutCalls.every(call => /scope:\s*["']local["']/.test(call)),
    "un refus de contexte ne doit pas déconnecter les autres appareils",
  );
});

test("le scope OTP de récupération est aligné entre route, RPC et contrainte SQL", () => {
  const route = source("src/app/api/auth/forgot-password/route.ts");
  const rpc = source("supabase/migrations/20261117224500_naxa_rate_limit_allow_password_reset_scope.sql");
  const constraint = source("supabase/migrations/20261117224600_naxa_rate_limit_password_reset_scope_constraint.sql");
  assert.match(route, /rateLimit\(["']ip_password_reset["']/);
  assert.match(rpc, /'ip_password_reset'/);
  assert.match(constraint, /'ip_password_reset'/);
});

test("les vérifications OTP déposent la session dans les cookies de la réponse", () => {
  const signup = source("src/app/api/auth/signup-otp/verify/route.ts");
  const recovery = source("src/app/api/auth/forgot-password/verify/route.ts");
  for (const route of [signup, recovery]) {
    assert.match(route, /supabaseServer\(response\)/);
    assert.match(route, /verifyOtp\(/);
    assert.match(route, /type:\s*["']email["']/);
  }
});

test("la recette de rejeu corrèle chaque rotation au même utilisateur et session_id", () => {
  const script = source("scripts/e2e/verify-auth-session-lifecycle.cjs");
  assert.match(script, /assertSameAuthSession\(firstClaims,\s*readAccessTokenClaims\(rotated\.data\.access_token/);
  assert.match(script, /assertSameAuthSession\(firstClaims,\s*readAccessTokenClaims\(current\.data\.access_token/);
  assert.match(script, /sb-auth-refresh-token-rotated/);
  assert.match(script, /afterReuseDetection/);
});

test("le choix se souvenir de moi contrôle la durée des cookies de session", () => {
  const server = source("src/lib/supabase/server.ts");
  const login = source("src/app/api/auth/login/route.ts");
  assert.match(login, /const remember = body\.remember !== false/);
  assert.match(login, /supabaseServer\(undefined, \{ remember \}\)/);
  assert.match(server, /sessionOptions\?\.remember === false/);
  assert.match(server, /delete effectiveOptions\.maxAge/);
  assert.match(server, /delete effectiveOptions\.expires/);
});

test("la récupération révoque globalement les sessions depuis la route serveur", () => {
  const update = source("src/app/api/auth/update-user-password/route.ts");
  assert.match(update, /server\.auth\.signOut\(\{\s*scope:\s*["']global["']\s*\}\)/);
});

test("le changement du mot de passe révoque globalement les sessions côté serveur avant succès", () => {
  const update = source("src/app/api/auth/update-user-password/route.ts");
  const ui = source("src/app/(auth)/mot-de-passe-oublie/page.tsx");
  const updateIndex = update.indexOf("server.auth.updateUser({ password })");
  const revokeIndex = update.indexOf('server.auth.signOut({ scope: "global" })');
  const successIndex = update.indexOf("sessionsRevoked: true");
  assert.ok(updateIndex >= 0 && revokeIndex > updateIndex && successIndex > revokeIndex);
  assert.match(update, /sessionsRevoked:\s*false/);
  assert.doesNotMatch(ui, /supabaseBrowser\(\)\.auth\.signOut/);
  assert.match(ui, /result\?\.sessionsRevoked === false/);
});

test("les deux voies de récupération partagent le résolveur privé et limitent les essais", () => {
  for (const route of ["src/app/api/auth/forgot-password/route.ts","src/app/api/auth/forgot-password/verify/route.ts"]) {
    const content=source(route);
    assert.match(content,/recoveryIdentity\(body\)/);
    assert.match(content,/await resolveRecoveryEmail\(identity\)/);
    assert.ok(content.indexOf('rateLimit("ip_password_reset"')>=0);
    assert.ok(content.indexOf('rateLimit("password_user"')<content.indexOf("await resolveRecoveryEmail(identity)"));
  }
  const verify=source("src/app/api/auth/forgot-password/verify/route.ts");
  assert.match(verify,/\\d\{6\}/);
  assert.match(verify,/data\.user\.email\?\.trim\(\)\.toLowerCase\(\)/);
  assert.match(verify,/data\.user\?\.email_confirmed_at/);
  assert.match(verify,/"Cache-Control":"no-store"/);
  assert.doesNotMatch(verify,/console\.(log|error)/);
});
