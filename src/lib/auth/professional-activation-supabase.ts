import "server-only";
import { createClient } from "@supabase/supabase-js";
import { supabaseAdmin } from "@/lib/supabase/server";
import { type ActivationRecord, activationCodeDigest, canonicalProfessionalAlias, newProfessionalCode } from "./professional-activation";
import {
  ProfessionalActivationCoordinator, type ProfessionalActivationPersistence, type PendingProfessionalCredentials,
} from "./professional-activation-coordinator";

type Admin = ReturnType<typeof supabaseAdmin>;
const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
const MARKER = "naxa_professional_activation_v2";

// Deliberately disabled until the candidate SQL, provisioner, and UI are all
// qualified and the deployment is expressly authorized. Legacy accounts retain
// their existing activation contract.
export function professionalActivationEnabled(): boolean {
  return process.env.NAXA_PROFESSIONAL_ACTIVATION_V2 === "true" &&
    (process.env.NAXA_RATE_LIMIT_SECRET?.length ?? 0) >= 32;
}
function key(): string {
  if (!professionalActivationEnabled()) throw new Error("ACTIVATION_UNAVAILABLE");
  return process.env.NAXA_RATE_LIMIT_SECRET!;
}
async function call(db: Admin, name: string, args: Record<string, unknown>) {
  const { data, error } = await db.rpc(name, args);
  if (error) throw new Error("ACTIVATION_STORE_UNAVAILABLE");
  return data;
}
export async function professionalActivationAvailable(): Promise<boolean> {
  if (!professionalActivationEnabled()) return false;
  try {
    const db=supabaseAdmin();
    await call(db, "naxa_iam_support_find", { p_alias: null, p_challenge: null });
    await call(db, "naxa_iam_alias_available", {p_alias:null});
    return true;
  } catch { return false; }
}
function record(raw: unknown): ActivationRecord | null {
  if (!raw || typeof raw !== "object" || Array.isArray(raw)) return null;
  const c = raw as Record<string, unknown>;
  const accountId = String(c.account_id ?? ""), challengeId = String(c.id ?? "");
  const state = c.state as ActivationRecord["state"];
  const revision = Number(c.revision), attempts = Number(c.attempts);
  if (!UUID.test(accountId) || !UUID.test(challengeId) ||
      !["issued","setup","applying","completed","locked"].includes(state) ||
      !Number.isSafeInteger(revision) || revision < 0 || !Number.isSafeInteger(attempts) ||
      attempts < 0 || attempts > 5) throw new Error("ACTIVATION_RECORD_INVALID");
  const codeExpiresAt = Date.parse(String(c.code_expires_at));
  const invitationExpiresAt = Date.parse(String(c.invitation_expires_at));
  const grantExpiresAt = c.grant_expires_at == null ? null : Date.parse(String(c.grant_expires_at));
  if (!Number.isFinite(codeExpiresAt) || !Number.isFinite(invitationExpiresAt) ||
      (grantExpiresAt !== null && !Number.isFinite(grantExpiresAt))) throw new Error("ACTIVATION_RECORD_INVALID");
  return {accountId,challengeId,state,revision,attempts,codeExpiresAt,invitationExpiresAt,grantExpiresAt,
    codeDigest:typeof c.code_digest==="string"?c.code_digest:null,
    grantDigest:typeof c.grant_digest==="string"?c.grant_digest:null};
}

async function pendingAgent(db: Admin, accountId: string, challengeId: string) {
  if (!UUID.test(accountId) || !UUID.test(challengeId)) throw new Error("ACTIVATION_ID_INVALID");
  const [{data: agent,error: agentError},{data: auth,error: authError}] = await Promise.all([
    db.from("support_agents").select("user_id,status,must_change_password,consent_accepted_at")
      .eq("user_id",accountId).maybeSingle(),
    db.auth.admin.getUserById(accountId),
  ]);
  if (agentError || authError) throw new Error("ACTIVATION_PROVIDER_UNAVAILABLE");
  // Trusted server-only app_metadata marker, not caller-controlled user_metadata.
  if (!agent || agent.status!=="active" || agent.must_change_password!==true ||
      agent.consent_accepted_at || auth.user?.id!==accountId ||
      auth.user.app_metadata?.[MARKER]!==challengeId || !auth.user.email ||
      !auth.user.email_confirmed_at) return null;
  return auth.user;
}

// Called only by the existing authorized administrator provisioner, after the
// new Auth identity and activation-only Support row have been created. No
// enrollment of existing client identities or legacy accounts.
export async function issueSupportActivation(db: Admin, accountId: string, challengeId: string, initialAlias: string) {
  const secret = key();
  const alias = canonicalProfessionalAlias(initialAlias);
  if (!alias || !await pendingAgent(db,accountId,challengeId)) throw new Error("ACTIVATION_ISSUE_DENIED");
  const code = newProfessionalCode();
  const ok = await call(db,"naxa_iam_support_issue",{p_id:challengeId,p_account:accountId,p_alias:alias,
    p_digest:activationCodeDigest(secret,accountId,challengeId,code)});
  if (ok !== true) throw new Error("ACTIVATION_ISSUE_DENIED");
  return code; // one-time private delivery only; never persist or log this value
}

export function createProfessionalActivationCoordinator() {
  const secret = key();
  const db = supabaseAdmin();
  async function find(alias: string | null, challenge: string | null) {
    const raw = await call(db,"naxa_iam_support_find",{p_alias:alias,p_challenge:challenge});
    const c = record(raw);
    if (!c || !await pendingAgent(db,c.accountId,c.challengeId)) return null;
    return c;
  }
  const store: ProfessionalActivationPersistence = {
    findInitial: alias => find(alias,null),
    findChallenge: id => UUID.test(id)?find(null,id):Promise.resolve(null),
    async commitCode(before,after) {
      if (!await pendingAgent(db,before.accountId,before.challengeId)) return false;
      const result=await call(db,"naxa_iam_support_exchange",{p_id:before.challengeId,p_revision:before.revision,
        p_digest:after.state==="setup"?before.codeDigest:null,p_grant:after.grantDigest});
      // Only a committed setup state can produce a grant.
      return after.state==="setup"?result==="setup":result==="denied";
    },
    async claimSetup(before,_after,alias) {
      if (!await pendingAgent(db,before.accountId,before.challengeId)) return "denied";
      const result=await call(db,"naxa_iam_support_claim",{p_id:before.challengeId,p_revision:before.revision,
        p_grant:before.grantDigest,p_alias:alias});
      return result==="applying"?"claimed":result==="alias_unavailable"?"alias_unavailable":"denied";
    },
    async finishAfterProviderProof(accountId,challengeId,revision) {
      if (!await pendingAgent(db,accountId,challengeId)) return false;
      return await call(db,"naxa_iam_support_finish",{p_id:challengeId,p_account:accountId,p_revision:revision})===true;
    },
  };
  const credentials: PendingProfessionalCredentials = {
    async requiresStrongerStaffPassword() { return true; },
    async applyAndVerify(accountId,challengeId,alias,password) {
      const user=await pendingAgent(db,accountId,challengeId);
      const raw=await call(db,"naxa_iam_support_find",{p_alias:null,p_challenge:challengeId}) as Record<string,unknown>|null;
      if (!user || !raw || raw.state!=="applying" || raw.account_id!==accountId ||
          raw.personal_alias!==alias || raw.grant_digest!==null) return "unconfirmed";
      // The one-time setup grant has already been consumed in the database.
      // Use the supported Auth admin API only for this bound pending identity.
      const changed=await db.auth.admin.updateUserById(accountId,{password});
      if (changed.error || changed.data.user?.id!==accountId) return "unconfirmed";
      const verifier=createClient(process.env.NEXT_PUBLIC_SUPABASE_URL!,process.env.NEXT_PUBLIC_SUPABASE_ANON_KEY!,
        {auth:{persistSession:false,autoRefreshToken:false,detectSessionInUrl:false}});
      const proof=await verifier.auth.signInWithPassword({email:user.email!,password});
      if (proof.error || !proof.data.session || proof.data.user?.id!==accountId) return "unconfirmed";
      // Neither the access token nor the refresh token is returned to Android.
      const revoked=await verifier.auth.signOut({scope:"global"});
      return revoked.error?"unconfirmed":"verified";
    },
  };
  return new ProfessionalActivationCoordinator(store,credentials,secret);
}
