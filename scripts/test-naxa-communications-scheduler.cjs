"use strict";

const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const vm = require("node:vm");
const test = require("node:test");

const gasSource = fs.readFileSync(path.join(__dirname, "google-welcome-email.gs"), "utf8");
const posologieRoute = fs.readFileSync(path.join(__dirname, "../src/app/api/cron/posologie/route.ts"), "utf8");

function gatewayFixture() {
  const triggers = [
    { getHandlerFunction: () => "processNaxaNotificationQueue" },
    { getHandlerFunction: () => "otherUnrelatedJob" },
  ];
  const props = new Map([["NAXA_WELCOME_SECRET", "test-secret"]]);
  const deleted = [], emails = [];
  const context = {
    ScriptApp: {
      getProjectTriggers: () => triggers.filter(x => !deleted.includes(x)),
      deleteTrigger: x => deleted.push(x),
      newTrigger: () => { throw Error("legacy scheduler must not be reinstalled"); },
    },
    UrlFetchApp: { fetch: () => { throw Error("legacy external call is forbidden"); } },
    LockService: { getScriptLock: () => ({ waitLock() {}, releaseLock() {} }) },
    PropertiesService: { getScriptProperties: () => ({
      getProperty: key => props.get(key) ?? null,
      setProperty: (key, value) => props.set(key, value),
      getProperties: () => Object.fromEntries(props),
      deleteProperty: key => props.delete(key),
    }) },
    MailApp: { sendEmail: (...args) => emails.push(args) },
    ContentService: { MimeType: { JSON: "json" }, createTextOutput: text => ({ setMimeType: () => text }) },
    console: { log() {}, error() {} },
  };
  vm.createContext(context);
  vm.runInContext(gasSource, context, { filename: "google-welcome-email.gs" });
  return { context, deleted, emails, props };
}
test("Apps Script retire uniquement le déclencheur e-mail historique", () => {
  const { context, deleted } = gatewayFixture();
  assert.match(context.processNaxaNotificationQueue(), /1$/);
  assert.equal(deleted.length, 1);
  assert.equal(deleted[0].getHandlerFunction(), "processNaxaNotificationQueue");
  assert.match(context.installNaxaNotificationTrigger(), /0$/);
  assert.equal(deleted.length, 1);
});
test("Google refuse le secret invalide, valide la sonde et déduplique le courrier réel simulé", () => {
  const { context, emails } = gatewayFixture();
  const send = payload => JSON.parse(context.doPost({ postData: { contents: JSON.stringify(payload) } }));
  const base = { secret: "test-secret", to: "fixture@example.invalid", subject: "Bienvenue sur NAXA", html: "<p>Bienvenue</p>", text: "Bienvenue", idempotencyKey: "naxa-welcome-fixture" };
  assert.deepEqual(send({ ...base, secret: "incorrect" }), { sent: false, error: "unauthorized" });
  assert.deepEqual(send({ secret: "test-secret" }), { sent: false, error: "invalid_request" });
  for (const char of ["\r", "\n", "\u0000"]) {
    assert.deepEqual(send({ ...base, subject: "Titre" + char + "invalide" }), { sent: false, error: "invalid_request" });
  }
  assert.equal(emails.length, 0);
  assert.deepEqual(send(base), { sent: true, alreadySent: false });
  assert.deepEqual(send(base), { sent: true, alreadySent: true });
  assert.equal(emails.length, 1);
});

test("le worker Push vérifie le jeton Vault en Production et CRON_SECRET hors Production", () => {
  assert.match(posologieRoute, /import \{ supabaseAdmin \} from "@\/lib\/supabase\/server";/);
  assert.match(posologieRoute, /if \(isNotificationProduction\(\)\)/);
  assert.match(posologieRoute, /rpc\(\s*"naxa_verify_posology_cron_secret"/);
  assert.match(posologieRoute, /p_candidate:\s*bearer/);
  assert.match(posologieRoute, /const secret = process\.env\.CRON_SECRET/);
  assert.doesNotMatch(posologieRoute, /SUPABASE_SERVICE_ROLE_KEY/);
  assert.doesNotMatch(posologieRoute, /createClient\(/);
});

test("Google Apps Script ne dispatche ni le worker e-mail ni les rappels Push", () => {
  assert.doesNotMatch(gasSource, /UrlFetchApp\.fetch|ScriptApp\.newTrigger|vercel\.app|x-vercel-protection-bypass/);
  assert.doesNotMatch(gasSource, /posologie|Web Push|pg_cron/i);
  assert.match(gasSource, /function doPost\(e\)/);
});

test("le worker Push ne renvoie pas un faux vert lorsqu'un sous-traitement échoue", () => {
  assert.match(posologieRoute, /const hasFailures = failed > 0 \|\| suiviFailed > 0 \|\| favorisRappelsEchecs > 0/);
  assert.match(posologieRoute, /status: hasFailures \? 503 : 200/);
});
