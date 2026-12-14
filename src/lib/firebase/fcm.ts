import { createSign } from "node:crypto";
import type { SupabaseClient } from "@supabase/supabase-js";

type FcmPayload = { title: string; body: string; url: string; tag: string; priority?: "HIGH" | "NORMAL"; ttlSeconds?: number; category?: string; };
type ServiceAccount = { project_id?: string; client_email?: string; private_key?: string; token_uri?: string; };
let cachedAccessToken: { value: string; expiresAt: number } | null = null;

function base64url(value: string | Buffer) {
  return Buffer.from(value).toString("base64").replace(/=/g, "").replace(/\+/g, "-").replace(/\//g, "_");
}

type FcmConfigurationReason = "ready" | "missing_binding" | "invalid_json" | "missing_fields" | "unsupported_token_uri" | "project_mismatch";

function inspectServiceAccount(env: NodeJS.ProcessEnv = process.env): { account: ServiceAccount | null; reason: FcmConfigurationReason } {
  const raw = env.FIREBASE_SERVICE_ACCOUNT_JSON?.trim().replace(/^\uFEFF/, "");
  if (!raw) return { account: null, reason: "missing_binding" };
  let parsed: ServiceAccount;
  try { parsed = JSON.parse(raw) as ServiceAccount; }
  catch { return { account: null, reason: "invalid_json" }; }
  if (!parsed || typeof parsed !== "object" ||
    typeof parsed.project_id !== "string" || !parsed.project_id.trim() ||
    typeof parsed.client_email !== "string" || !parsed.client_email.trim() ||
    typeof parsed.private_key !== "string" || !parsed.private_key.trim()) {
    return { account: null, reason: "missing_fields" };
  }
  if (parsed.token_uri && parsed.token_uri !== "https://oauth2.googleapis.com/token") {
    return { account: null, reason: "unsupported_token_uri" };
  }
  if (env.FIREBASE_PROJECT_ID && env.FIREBASE_PROJECT_ID !== parsed.project_id) {
    return { account: parsed, reason: "project_mismatch" };
  }
  return { account: parsed, reason: "ready" };
}

/** Safe diagnostic: only an enumerated reason, never service-account contents. */
export function fcmConfigurationReason(): FcmConfigurationReason {
  return inspectServiceAccount().reason;
}
function serviceAccount(): ServiceAccount | null {
  return inspectServiceAccount().account;
}

async function accessToken(account: ServiceAccount): Promise<string | null> {
  if (cachedAccessToken && cachedAccessToken.expiresAt > Date.now() + 60_000) return cachedAccessToken.value;
  const now = Math.floor(Date.now() / 1000);
  const header = base64url(JSON.stringify({ alg: "RS256", typ: "JWT" }));
  const claims = base64url(JSON.stringify({
    iss: account.client_email,
    scope: "https://www.googleapis.com/auth/firebase.messaging",
    aud: account.token_uri || "https://oauth2.googleapis.com/token",
    iat: now,
    exp: now + 3600,
  }));
  const unsigned = header + "." + claims;
  const signer = createSign("RSA-SHA256");
  signer.update(unsigned);
  signer.end();
  const assertion = unsigned + "." + signer.sign(account.private_key!).toString("base64url");
  const response = await fetch(account.token_uri || "https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion,
    }),
    cache: "no-store",
  });
  if (!response.ok) return null;
  const data = await response.json() as { access_token?: string; expires_in?: number };
  if (!data.access_token) return null;
  cachedAccessToken = { value: data.access_token, expiresAt: Date.now() + (data.expires_in ?? 3600) * 1000 };
  return data.access_token;
}

/** Checks OAuth and FCM IAM using the official validate_only mode; never delivers a notification. */
export async function probeFcmConfiguration() {
  const account = serviceAccount();
  if (!account || (process.env.FIREBASE_PROJECT_ID && account.project_id !== process.env.FIREBASE_PROJECT_ID)) {
    return { configured: false, oauthReady: false, validationReady: false };
  }
  let bearer: string | null = null;
  try { bearer = await accessToken(account); } catch { /* diagnostic is non-sensitive */ }
  if (!bearer) return { configured: true, oauthReady: false, validationReady: false };
  try {
    const response = await fetch(`https://fcm.googleapis.com/v1/projects/${encodeURIComponent(account.project_id!)}/messages:send`, {
      method: "POST",
      headers: { Authorization: `Bearer ${bearer}`, "Content-Type": "application/json" },
      body: JSON.stringify({ validate_only: true, message: {
        topic: "naxa-qualification-probe",
        data: { type: "qualification_probe" },
        android: { priority: "NORMAL", ttl: "0s" },
      } }),
      cache: "no-store",
    });
    return { configured: true, oauthReady: true, validationReady: response.ok };
  } catch { return { configured: true, oauthReady: true, validationReady: false }; }
}

export async function sendFcmToUser(db: SupabaseClient, userId: string, payload: FcmPayload) {
  const account = serviceAccount();
  if (!account) return { sent: 0, configured: false, failed: 0 };
  const { data: tokens, error } = await db.from("naxa_fcm_tokens").select("token").eq("user_id", userId);
  if (error) return { sent: 0, configured: true, failed: 1 };
  if (!tokens?.length) return { sent: 0, configured: true, failed: 0 };

  // Le projet cible vient de la clé de service : cela évite qu'une variable
  // FIREBASE_PROJECT_ID divergente envoie silencieusement vers un autre projet.
  const configuredProjectId = process.env.FIREBASE_PROJECT_ID;
  if (configuredProjectId && configuredProjectId !== account.project_id) {
    return { sent: 0, configured: true, failed: tokens.length };
  }

  let bearer: string | null;
  try {
    bearer = await accessToken(account);
  } catch {
    // Une erreur de clé privée ou une indisponibilité OAuth doit laisser
    // la notification en échec réessayable, sans faire tomber toute la route.
    return { sent: 0, configured: true, failed: tokens.length };
  }
  if (!bearer) return { sent: 0, configured: true, failed: tokens.length };

  let sent = 0, failed = 0;
  await Promise.all(tokens.map(async (row: { token: string }) => {
    try {
      const response = await fetch(`https://fcm.googleapis.com/v1/projects/${encodeURIComponent(account.project_id!)}/messages:send`, {
        method: "POST",
        headers: { Authorization: `Bearer ${bearer}`, "Content-Type": "application/json" },
        body: JSON.stringify({ message: {
          token: row.token,
          data: { recipient: userId, title: payload.title, body: payload.body, url: payload.url, tag: payload.tag, category: payload.category ?? "general" },
          android: { priority: payload.priority ?? "HIGH", ttl: String(Math.max(0, Math.min(3600, Math.trunc(payload.ttlSeconds ?? 300)))) + "s" },
        } }),
        cache: "no-store",
      });
      if (response.ok) { sent++; return; }
      const detail = await response.text();
      // INVALID_ARGUMENT peut signaler un payload invalide, pas uniquement
      // un jeton expiré : ne jamais supprimer le jeton sur ce seul indice.
      if (detail.includes("UNREGISTERED")) {
        await db.from("naxa_fcm_tokens").delete().eq("token", row.token).eq("user_id", userId);
      }
      failed++;
    } catch { failed++; }
  }));
  return { sent, configured: true, failed };
}


/** Public release hint only; the device fetches canonical metadata and verifies APK. */
export async function sendAndroidReleaseHint(versionCode:number,validateOnly=false):Promise<boolean>{
  if(!Number.isSafeInteger(versionCode)||versionCode<1)return false;
  const account=serviceAccount();
  if(!account||fcmConfigurationReason()!=="ready")return false;
  try{
    const bearer=await accessToken(account);
    if(!bearer)return false;
    const response=await fetch(`https://fcm.googleapis.com/v1/projects/${encodeURIComponent(account.project_id!)}/messages:send`,{
      method:"POST",headers:{Authorization:`Bearer ${bearer}`,"Content-Type":"application/json"},
      body:JSON.stringify({validate_only:validateOnly,message:{
        topic:"naxa_android_release_v1",data:{type:"android_release",versionCode:String(versionCode)},
        android:{priority:"NORMAL",ttl:"86400s",collapse_key:"naxa_android_release"}
      }}),cache:"no-store"
    });
    return response.ok;
  }catch{return false;}
}
