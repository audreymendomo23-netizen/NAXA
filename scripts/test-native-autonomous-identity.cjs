const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const read = file => fs.readFileSync(path.join(__dirname, "..", file), "utf8");
const native = "android/app/src/main/java/cm/naxa/app/";
test("autonomous Android client does not choose a username", () => {
  const flow = read(native + "NativeAccountFlow.kt");
  assert.doesNotMatch(flow, /AccountField\("Nom d’utilisateur"/);
  assert.match(flow, /AccountField\("Prénom"/);
  assert.match(flow, /AccountField\("Adresse e-mail"/);
  assert.match(flow, /code\.length == 6/);
  const signup = read("src/app/api/auth/signup-otp/route.ts");
  assert.match(signup, /username !== ""/);
  const completion = read("src/app/api/auth/complete-signup/route.ts");
  assert.match(completion, /requestedUsername \|\|/);
  assert.match(completion, /user\.email_confirmed_at/);
  assert.match(completion, /body\.consent_accepted !== true/);
});
test("Google completion hides the alias without accepting an unverified identity", () => {
  const profile = read(native + "GoogleProfile.kt");
  assert.doesNotMatch(profile, /field\("Identifiant"/);
  assert.match(profile, /autonomousGoogleAlias\(session\.userId,/);
  assert.match(profile, /userId\.replace\("-",""\)/);
  assert.match(profile, /it!=provisional/);
  const auth = read(native + "AuthRepository.kt");
  assert.match(auth, /GoogleGrant\(access,refresh,info,id\)/);
  assert.match(auth, /val profile=loadProfile\(grant\.access\)/);
});
test("native common password login keeps server rate-limit, finalization and active profile guards", () => {
  const route = read("src/app/api/v1/auth/native-login/route.ts");
  assert.match(route, /rateLimit\("ip_login"/);
  assert.match(route, /rateLimit\("login_user"/);
  assert.match(route, /signInWithPassword/);
  assert.match(route, /isFinalizedNaxaProfile\(profile, data\.user\)/);
  assert.match(route, /profile\.actif !== true/);
  assert.match(route, /profile\.age_verified !== true/);
  assert.match(route, /Cache-Control.*private, no-store/);
  assert.match(read(native + "AuthRepository.kt"), /api\/v1\/auth\/native-login/);
  const root = read(native + "MainActivity.kt");
  assert.match(root, /Adresse e-mail ou identifiant professionnel/);
  assert.match(root, /NativeTermsNotice\(onOpen = \{ showTerms = true \}\)/);
});

test("restored native sessions recheck client finalization before resolving permissions", () => {
  const session = read("src/app/api/v1/auth/session/route.ts");
  const guard = session.indexOf('code: "PROFILE_INCOMPLETE"');
  const resolver = session.indexOf('rpc("naxa_business_function")');
  assert.ok(guard >= 0 && resolver > guard);
  assert.match(session, /!auth\.user\.email_confirmed_at/);
  assert.match(session, /profile\.age_verified !== true/);
  assert.match(session, /profile\.role === "client" && \(!isFinalizedNaxaProfile\(profile, auth\.user\)/);
  for (const field of ["username","first_name","last_name","phone","date_of_birth","consent_accepted_at"])
    assert.ok(session.includes("!profile."+field), field);
  assert.match(session, /authenticateSupabaseBearer\(request\)/);
  assert.doesNotMatch(session, /supabaseAdmin\(/);
});
