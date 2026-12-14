import {
  type ActivationRecord, canonicalProfessionalAlias, decideCodeExchange, decideSetup,
  validateProfessionalSetup, validActivationCode, sameActivationDigest, setupGrantDigest,
} from "./professional-activation";
import { checkPwnedPassword } from "./pwned-passwords";

// Integration boundary, not an HTTP route. An authorized provisioner must
// create pending identities and the persistence implementation must enforce
// pending-account status, shared alias ownership, expiration and revision in
// one transaction. Nothing here confers a business role or creates an Auth JWT.
export interface ProfessionalActivationPersistence {
  findInitial(alias: string): Promise<ActivationRecord | null>;
  findChallenge(challengeId: string): Promise<ActivationRecord | null>;
  commitCode(before: ActivationRecord, after: ActivationRecord): Promise<boolean>;
  claimSetup(before: ActivationRecord, after: ActivationRecord, alias: string):
    Promise<"claimed" | "alias_unavailable" | "denied">;
  // Must only complete after verified provider change, global session
  // revocation and atomic alias/account finalization. On uncertainty, leave
  // the identity activation-only for authorized reconciliation.
  finishAfterProviderProof(accountId: string, challengeId: string, revision: number):
    Promise<boolean>;
}
export interface PendingProfessionalCredentials {
  // The provider adapter must verify that the identity is still pending and
  // belongs to this challenge, without accepting caller-supplied role or email.
  applyAndVerify(accountId: string, challengeId: string, alias: string, password: string):
    Promise<"verified" | "unconfirmed">;
  requiresStrongerStaffPassword(accountId: string): Promise<boolean>;
}
export type ProfessionalActivationReply =
  | { ok: true; challengeId: string; setupGrant: string }
  | { ok: true; completed: true }
  | { ok: false; code: "INVALID_ACTIVATION" | "INVALID_SETUP" | "ALIAS_UNAVAILABLE" |
      "PASSWORD_COMPROMISED" | "UNAVAILABLE" | "FINALIZATION_UNCONFIRMED" };

export class ProfessionalActivationCoordinator {
  constructor(
    private readonly store: ProfessionalActivationPersistence,
    private readonly credentials: PendingProfessionalCredentials,
    private readonly key: string,
    private readonly passwordCheck: (password: string) => Promise<{ compromised: boolean }> = checkPwnedPassword,
    private readonly clock: () => number = Date.now,
  ) {
    if (key.length < 32) throw new Error("ACTIVATION_CONFIGURATION_INVALID");
  }

  async exchange(aliasInput: unknown, codeInput: unknown): Promise<ProfessionalActivationReply> {
    const alias = canonicalProfessionalAlias(aliasInput);
    if (!alias || !validActivationCode(codeInput)) return { ok: false, code: "INVALID_ACTIVATION" };
    try {
      const record = await this.store.findInitial(alias);
      if (!record) return { ok: false, code: "INVALID_ACTIVATION" };
      const decision = decideCodeExchange(record, codeInput, this.key, this.clock());
      if (decision.next.revision === record.revision) return { ok: false, code: "INVALID_ACTIVATION" };
      // No grant is emitted unless the persistent revision was committed.
      if (!(await this.store.commitCode(record, decision.next)) || !decision.ok)
        return { ok: false, code: "INVALID_ACTIVATION" };
      return { ok: true, challengeId: record.challengeId, setupGrant: decision.grant };
    } catch {
      return { ok: false, code: "UNAVAILABLE" };
    }
  }

  async complete(challengeId: string, grant: string, fields: unknown): Promise<ProfessionalActivationReply> {
    const validated = validateProfessionalSetup(fields);
    if (!validated.ok || !/^[A-Za-z0-9_-]{43}$/.test(grant)) return { ok: false, code: "INVALID_SETUP" };
    const { password } = fields as { password: string };
    let claimed = false;
    try {
      const record = await this.store.findChallenge(challengeId);
      if (!record || record.state !== "setup" || !record.grantDigest ||
        !sameActivationDigest(record.grantDigest, setupGrantDigest(this.key, record.accountId, record.challengeId, grant)))
        return { ok: false, code: "INVALID_ACTIVATION" };
      const initial = decideSetup(record, grant, fields, this.key, this.clock());
      if (!initial.ok) return { ok: false, code: "INVALID_ACTIVATION" };
      if (await this.credentials.requiresStrongerStaffPassword(record.accountId)) {
        if (password.length < 12 || !/[a-z]/.test(password) || !/[A-Z]/.test(password) || !/[0-9]/.test(password))
          return { ok: false, code: "INVALID_SETUP" };
      }
      if ((await this.passwordCheck(password)).compromised) return { ok: false, code: "PASSWORD_COMPROMISED" };
      // Recheck expiry after the external password check, then CAS in storage.
      const decision = decideSetup(record, grant, fields, this.key, this.clock());
      if (!decision.ok) return { ok: false, code: "INVALID_ACTIVATION" };
      const result = await this.store.claimSetup(record, decision.next, decision.identifier);
      if (result === "alias_unavailable") return { ok: false, code: "ALIAS_UNAVAILABLE" };
      if (result !== "claimed") return { ok: false, code: "INVALID_ACTIVATION" };
      claimed = true;
      const proof = await this.credentials.applyAndVerify(record.accountId, record.challengeId, decision.identifier, password);
      if (proof !== "verified" ||
        !(await this.store.finishAfterProviderProof(record.accountId, record.challengeId, decision.next.revision)))
        return { ok: false, code: "FINALIZATION_UNCONFIRMED" };
      return { ok: true, completed: true };
    } catch {
      return { ok: false, code: claimed ? "FINALIZATION_UNCONFIRMED" : "UNAVAILABLE" };
    }
  }
}
