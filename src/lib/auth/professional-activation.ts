import { createHmac, randomInt, randomBytes, timingSafeEqual } from "node:crypto";

// Adapted from the existing NAXA Identity V2 candidate:
// FAMILLE-NAXA 3632bdbafc7279c5248c7ca1c999ac96030fbc64.
// Pure server-side primitives: these do not provision a user, issue a grant,
// reserve an alias, or authorize any business action by themselves.
export const PROFESSIONAL_ACTIVATION = Object.freeze({
  codeDigits: 6, codeTtlSeconds: 600, setupTtlSeconds: 300, invitationTtlSeconds: 259200, maxAttempts: 5,
});
const ALIAS = /^[a-z0-9][a-z0-9._-]{2,29}$/;
const CODE = /^[0-9]{6}$/;

export function professionalInitialAlias(name: string, sequence = 1): string {
  if (!Number.isSafeInteger(sequence) || sequence < 1 || sequence > 999999) throw new Error("INVALID_SEQUENCE");
  const normalized = name.normalize("NFKD").replace(/[\u0300-\u036f]/g, "")
    .toUpperCase().replace(/[^A-Z0-9]/g, "");
  if (!normalized) throw new Error("INVALID_NAME");
  const suffix = sequence === 1 ? "" : String(sequence);
  return "NX" + normalized.slice(0, Math.min(12, 28 - suffix.length)) + suffix;
}

export function canonicalProfessionalAlias(value: unknown): string | null {
  if (typeof value !== "string") return null;
  const alias = value.trim().normalize("NFKC").toLowerCase();
  return ALIAS.test(alias) ? alias : null;
}

export function validActivationCode(value: unknown): value is string {
  return typeof value === "string" && CODE.test(value);
}
export function newProfessionalCode(): string {
  return String(randomInt(0, 1000000)).padStart(6, "0");
}
export function newSetupGrant(): string {
  return randomBytes(32).toString("base64url");
}

function digest(key: string, purpose: string, accountId: string, challengeId: string, secret: string): string {
  if (key.length < 32 || !accountId || !challengeId) throw new Error("ACTIVATION_CONFIGURATION_INVALID");
  return createHmac("sha256", key).update(JSON.stringify(["naxa-plus", "activation-v2", purpose, accountId, challengeId, secret])).digest("hex");
}
export function activationCodeDigest(key: string, accountId: string, challengeId: string, code: string): string {
  if (!validActivationCode(code)) throw new Error("INVALID_ACTIVATION_CODE");
  return digest(key, "code", accountId, challengeId, code);
}
export function setupGrantDigest(key: string, accountId: string, challengeId: string, grant: string): string {
  if (!/^[A-Za-z0-9_-]{43}$/.test(grant)) throw new Error("INVALID_SETUP_GRANT");
  return digest(key, "setup", accountId, challengeId, grant);
}
export function sameActivationDigest(a: string, b: string): boolean {
  if (!/^[0-9a-f]{64}$/.test(a) || !/^[0-9a-f]{64}$/.test(b)) return false;
  return timingSafeEqual(Buffer.from(a, "hex"), Buffer.from(b, "hex"));
}

export function validProfessionalPassword(value: unknown): value is string {
  return typeof value === "string" && Array.from(value).length >= 8 &&
    Array.from(value).length <= 64 && Buffer.byteLength(value, "utf8") <= 72 && /\S/u.test(value);
}
export function validateProfessionalSetup(value: unknown):
  { ok: true; identifier: string } | { ok: false; error: string } {
  if (!value || typeof value !== "object" || Array.isArray(value) ||
    Object.keys(value).sort().join(",") !== "confirmation,identifier,password") return { ok: false, error: "INVALID_SETUP_FIELDS" };
  const fields = value as Record<string, unknown>;
  const identifier = canonicalProfessionalAlias(fields.identifier);
  if (!identifier) return { ok: false, error: "INVALID_IDENTIFIER" };
  if (!validProfessionalPassword(fields.password)) return { ok: false, error: "INVALID_PASSWORD" };
  if (fields.password !== fields.confirmation) return { ok: false, error: "PASSWORD_MISMATCH" };
  return { ok: true, identifier };
}
