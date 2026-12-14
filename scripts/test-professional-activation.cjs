const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const vm = require("node:vm");
const ts = require("typescript");
const source = fs.readFileSync(path.join(__dirname, "../src/lib/auth/professional-activation.ts"), "utf8");
const js = ts.transpileModule(source, { compilerOptions: { module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2022 } }).outputText;
const mod = { exports: {} };
vm.runInNewContext(js, { module: mod, exports: mod.exports, require, Buffer }, { filename: "professional-activation.js" });
const p = mod.exports;
test("initial professional alias is short, normalized and accepts collision suffix", () => {
  assert.equal(p.professionalInitialAlias("Jean"), "NXJEAN");
  assert.equal(p.professionalInitialAlias("Audrey"), "NXAUDREY");
  assert.equal(p.professionalInitialAlias("Jean", 2), "NXJEAN2");
  assert.equal(p.professionalInitialAlias("Élise"), "NXELISE");
  assert.throws(() => p.professionalInitialAlias("!", 1));
  assert.throws(() => p.professionalInitialAlias("Jean", 0));
  assert.equal(p.canonicalProfessionalAlias(" Jean237 "), "jean237");
});
test("activation code format and grant entropy", () => {
  assert.equal(p.validActivationCode("000123"), true);
  assert.equal(p.validActivationCode(123456), false);
  assert.equal(p.validActivationCode("12345"), false);
  assert.equal(p.validActivationCode("1234567"), false);
  for (let i = 0; i < 100; i++) assert.match(p.newProfessionalCode(), /^[0-9]{6}$/);
  assert.match(p.newSetupGrant(), /^[A-Za-z0-9_-]{43}$/);
});
test("code and setup digests bind account, challenge and purpose", () => {
  const key = "synthetic-unit-test-key-not-for-production-123456";
  const a = p.activationCodeDigest(key, "synthetic-a", "challenge-1", "000123");
  assert.equal(p.sameActivationDigest(a, p.activationCodeDigest(key, "synthetic-a", "challenge-1", "000123")), true);
  assert.equal(p.sameActivationDigest(a, p.activationCodeDigest(key, "synthetic-b", "challenge-1", "000123")), false);
  assert.equal(p.sameActivationDigest(a, p.activationCodeDigest(key, "synthetic-a", "challenge-2", "000123")), false);
  assert.equal(p.sameActivationDigest(a, p.setupGrantDigest(key, "synthetic-a", "challenge-1", p.newSetupGrant())), false);
  assert.equal(p.sameActivationDigest(a, "bad"), false);
  assert.throws(() => p.activationCodeDigest("short", "a", "b", "000123"));
});
test("setup only accepts the three personal fields, never old code or arbitrary role", () => {
  const setup = { identifier: "Jean237", password: "syntheticPassphrase", confirmation: "syntheticPassphrase" };
  assert.equal(p.validateProfessionalSetup(setup).ok, true);
  assert.equal(p.validateProfessionalSetup(setup).identifier, "jean237");
  assert.equal(p.validateProfessionalSetup({ ...setup, code: "123456" }).ok, false);
  assert.equal(p.validateProfessionalSetup({ ...setup, role: "admin" }).ok, false);
  assert.equal(p.validateProfessionalSetup({ ...setup, confirmation: "different" }).ok, false);
  assert.equal(p.validProfessionalPassword("123456"), false);
  assert.equal(p.validProfessionalPassword("x".repeat(65)), false);
  assert.equal(p.validProfessionalPassword("😀".repeat(20)), false);
  assert.equal(p.PROFESSIONAL_ACTIVATION.codeTtlSeconds, 600);
  assert.equal(p.PROFESSIONAL_ACTIVATION.setupTtlSeconds, 300);
  assert.equal(p.PROFESSIONAL_ACTIVATION.maxAttempts, 5);
});

test("expired, exhausted and consumed activation records cannot produce another setup grant", () => {
  const key = "synthetic-unit-test-key-not-for-production-123456";
  const now = 1000000;
  const record = { accountId: "synthetic-account", challengeId: "synthetic-challenge", revision: 1,
    state: "issued", attempts: 0, codeExpiresAt: now + 600000, invitationExpiresAt: now + 259200000,
    grantDigest: null, grantExpiresAt: null,
    codeDigest: p.activationCodeDigest(key, "synthetic-account", "synthetic-challenge", "000123") };
  assert.equal(p.decideCodeExchange(record, "000123", key, record.codeExpiresAt).ok, false);
  let current = record;
  for (let i=0;i<5;i++) {
    const failure = p.decideCodeExchange(current, "000124", key, now);
    assert.equal(failure.ok, false);
    current = failure.next;
  }
  assert.equal(current.state, "locked");
  assert.equal(current.codeDigest, null);
  assert.equal(p.decideCodeExchange(current, "000123", key, now).ok, false);
  const exchanged = p.decideCodeExchange(record, "000123", key, now);
  assert.equal(exchanged.ok, true);
  assert.equal(exchanged.next.codeDigest, null);
  assert.equal(exchanged.next.state, "setup");
  assert.equal(p.decideCodeExchange(exchanged.next, "000123", key, now).ok, false);
  const fields = { identifier: "Jean237", password: "syntheticPassphrase", confirmation: "syntheticPassphrase" };
  assert.equal(p.decideSetup(exchanged.next, exchanged.grant, fields, key, now+300000).ok, false);
  const setup = p.decideSetup(exchanged.next, exchanged.grant, fields, key, now);
  assert.equal(setup.ok, true);
  assert.equal(setup.next.state, "applying");
  assert.equal(setup.next.grantDigest, null);
  assert.equal(p.decideSetup(setup.next, exchanged.grant, fields, key, now).ok, false);
});
