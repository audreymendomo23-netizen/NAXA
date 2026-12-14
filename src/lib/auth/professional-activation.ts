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
  // Decode validated, fixed-length hex into ordinary typed arrays. This also
  // avoids the incompatible Buffer/ArrayBufferView declarations in this build.
  const bytes = (hex: string): Uint8Array => {
    const result = new Uint8Array(32);
    for (let i = 0; i < result.length; i++) result[i] = Number.parseInt(hex.slice(i * 2, i * 2 + 2), 16);
    return result;
  };
  return timingSafeEqual(bytes(a), bytes(b));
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


export type ActivationRecord = {
  accountId: string;
  challengeId: string;
  revision: number;
  state: "issued" | "setup" | "applying" | "completed" | "locked";
  attempts: number;
  codeDigest: string | null;
  codeExpiresAt: number;
  invitationExpiresAt: number;
  grantDigest: string | null;
  grantExpiresAt: number | null;
};

// The persistence adapter MUST lock the challenge row and compare revision,
// then commit next before any grant is returned. Never use these decisions
// as an in-memory, multi-process authentication store.
export function decideCodeExchange(record: ActivationRecord, code: string, key: string, now: number):
  { ok: true; grant: string; next: ActivationRecord } | { ok: false; next: ActivationRecord } {
  if (record.state !== "issued" || record.attempts >= PROFESSIONAL_ACTIVATION.maxAttempts ||
    now >= record.codeExpiresAt || now >= record.invitationExpiresAt || !record.codeDigest) {
    return { ok: false, next: record };
  }
  const attempts = record.attempts + 1;
  const matches = validActivationCode(code) &&
    sameActivationDigest(record.codeDigest, activationCodeDigest(key, record.accountId, record.challengeId, code));
  if (!matches) return { ok: false, next: { ...record, attempts, revision: record.revision + 1,
    state: attempts >= PROFESSIONAL_ACTIVATION.maxAttempts ? "locked" : "issued",
    codeDigest: attempts >= PROFESSIONAL_ACTIVATION.maxAttempts ? null : record.codeDigest } };
  const grant = newSetupGrant();
  return { ok: true, grant, next: { ...record, revision: record.revision + 1, attempts,
    state: "setup", codeDigest: null,
    grantDigest: setupGrantDigest(key, record.accountId, record.challengeId, grant),
    grantExpiresAt: Math.min(record.invitationExpiresAt, now + PROFESSIONAL_ACTIVATION.setupTtlSeconds * 1000) } };
}

// A successful transition is only a reservation of the finalization operation.
// Before committing it, the adapter must atomically reserve the new alias
// across all account types and confirm the account is still in activation-only
// state. No Auth password, role or profile can be changed from this function.
export function decideSetup(record: ActivationRecord, grant: string, fields: unknown, key: string, now: number):
  { ok: true; identifier: string; next: ActivationRecord } | { ok: false; error: string } {
  if (record.state !== "setup" || !record.grantDigest || record.grantExpiresAt === null ||
    now >= record.grantExpiresAt || now >= record.invitationExpiresAt ||
    !/^[A-Za-z0-9_-]{43}$/.test(grant) ||
    !sameActivationDigest(record.grantDigest, setupGrantDigest(key, record.accountId, record.challengeId, grant)))
    return { ok: false, error: "ACTIVATION_EXPIRED_OR_INVALID" };
  const validated = validateProfessionalSetup(fields);
  if (!validated.ok) return validated;
  return { ok: true, identifier: validated.identifier, next: { ...record,
    revision: record.revision + 1, state: "applying", grantDigest: null, grantExpiresAt: null } };
}
