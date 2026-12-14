const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const test = require("node:test");

const source = fs.readFileSync(
  path.join(process.cwd(), "src/app/api/auth/forgot-password/route.ts"),
  "utf8",
);

const resolver = fs.readFileSync(path.join(process.cwd(), "src/lib/auth/recovery-identity.ts"), "utf8");

test("password reset does not disclose whether an identity exists", () => {
  assert.match(source, /function genericResponse\(\)/);
  assert.match(source, /if \(!email\) return genericResponse\(\)/);
  assert.match(resolver, /if \(!profile\) return null/);
  assert.match(resolver, /isFinalizedNaxaProfile\(profile, data\.user\)/);
  assert.match(resolver, /isFinalizedNaxaProfile\(profile, user\)/);
  assert.match(source, /shouldCreateUser: false/);
  assert.doesNotMatch(source, /NOT_FOUND|status:\s*404/);
});

test("password reset is rate-limited before profile lookup", () => {
  const limit = source.indexOf('rateLimit("ip_password_reset"');
  const lookup = source.indexOf('await resolveRecoveryEmail(identity)');
  const identityLimit = source.indexOf('rateLimit("password_user"');
  assert.ok(identityLimit > limit && lookup > identityLimit);
  assert.ok(limit >= 0 && lookup > limit);
  assert.match(source, /tooManyAttempts\(ipGate\.retryAfter\)/);
});

test("password reset responses are not cacheable", () => {
  assert.match(source, /"Cache-Control": "no-store"/);
});
