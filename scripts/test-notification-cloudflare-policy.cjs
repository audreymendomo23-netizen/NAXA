const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const ts = require("typescript");
const load = path => {
  const code = ts.transpileModule(fs.readFileSync(path, "utf8"), {
    compilerOptions: { module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2022 }
  }).outputText;
  const api = {};
  new Function("exports", "require", code)(api, require);
  return api;
};
const { isNotificationProduction, notificationPolicy, notificationAllowed } = load("src/lib/notifications/policy.ts");

test("Cloudflare production uses Vault; Replay and missing env do not", () => {
  assert.equal(isNotificationProduction({ NEXT_PUBLIC_SUPABASE_URL: "https://eouwtuusnsuxaejsxknf.supabase.co" }), true);
  assert.equal(isNotificationProduction({ NEXT_PUBLIC_SUPABASE_URL: "https://eouwtuusnsuxaejsxknf.supabase.co/" }), true);
  assert.equal(isNotificationProduction({ VERCEL_ENV: "production" }), true);
  assert.equal(isNotificationProduction({ NEXT_PUBLIC_SUPABASE_URL: "https://pwfftcsjyeibxxqhwysw.supabase.co" }), false);
  assert.equal(isNotificationProduction({ NEXT_PUBLIC_SUPABASE_URL: "https://eouwtuusnsuxaejsxknf.supabase.co.evil.test" }), false);
  assert.equal(isNotificationProduction({}), false);
});
test("Remote notification policy is generic, classified and bounded", () => {
  assert.equal(notificationPolicy("incoming_call").ttlSeconds, 60);
  assert.equal(notificationPolicy("message").priority, "HIGH");
  assert.equal(notificationPolicy("lot_expiry_reminder").category, "reminder");
  assert.equal(notificationPolicy("delivery_mission").category, "delivery");
  assert.equal(notificationPolicy("reservation_status").category, "reservation");
  assert.equal(notificationPolicy("abonnement_reglement").category, "billing");
  assert.equal(notificationPolicy("product_availability").priority, "NORMAL");
  assert.equal(notificationPolicy("unknown").category, "general");
  assert.equal(notificationPolicy("unknown").ttlSeconds, 300);
  assert.doesNotMatch(JSON.stringify(notificationPolicy("unknown_secret_patient")), /secret_patient/);
});
test("Probe follows auth and precedes queue claim; Android defaults to Cloudflare", () => {
  const source = fs.readFileSync("src/app/api/cron/notifications/push/route.ts", "utf8");
  assert.ok(source.indexOf('db.rpc("naxa_verify_posology_cron_secret"') < source.indexOf('url.searchParams.get("probe")'));
  assert.ok(source.indexOf('url.searchParams.get("probe")') < source.indexOf('db.rpc("claim_notification_push_outbox"'));
  assert.match(source, /priority: policy.priority/);
  assert.match(fs.readFileSync("android/app/build.gradle.kts","utf8"), /getOrElse\("https:\/\/naxa-plus\.naxa-home\.workers\.dev"\)/);
});

test("Existing preferences suppress optional push only, never critical or unrelated alerts", () => {
  const prefs = { notif_messages: false, notif_reservations: false };
  for (const type of ["message", "reservation", "reservation_status", "reservation_expiry_30m"]) assert.equal(notificationAllowed(type,prefs),false);
  for (const type of ["incoming_call", "delivery_mission", "lot_expiry_reminder", "suivi_rappel", "support_naxa_reponse"]) assert.equal(notificationAllowed(type,prefs),true);
  assert.equal(notificationAllowed("message",null),true);
  assert.equal(notificationAllowed("reservation",{notif_reservations:true}),true);
});

test("Legacy Web queue delegates only when the scoped phone queue covers the same event", () => {
  const route = fs.readFileSync("src/app/api/cron/posologie/route.ts","utf8");
  const migration = fs.readFileSync("supabase/migrations/20261214040000_naxa_notification_phone_canonical_coverage.sql","utf8");
  assert.match(route, /coveredIds\.has\(item\.outbox_id\)/);
  assert.match(route, /delegated_to_phone_outbox/);
  assert.match(migration, /p\.recipient_user_id=l\.recipient_id/);
  assert.match(migration, /p\.notification_id=case/);
  assert.match(migration, /from public,anon,authenticated/);
  const message = fs.readFileSync("src/app/api/messages/push/route.ts","utf8");
  assert.match(message, /mode: "scheduled"/);
  assert.doesNotMatch(message, /sendFcmToUser|sendNotification\(/);
});
