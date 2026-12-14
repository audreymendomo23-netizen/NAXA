import { NextResponse } from "next/server";
import { supabaseAdmin } from "@/lib/supabase/server";
import { welcomeEmail } from "@/lib/email/welcome-content";

export const runtime = "nodejs";
export const dynamic = "force-dynamic";

type LegacyOutboxItem = {
  outbox_id: string;
  email: string | null;
  title: string;
  body: string;
  attempt_count: number;
};

type UniversalOutboxItem = {
  outbox_id: string;
  event_key: string;
  event_type: string;
  universe: string;
  recipient_email: string;
  subject: string;
  text_body: string;
  attempt_count: number;
};

type DeliveryResult = "sent" | "retried" | "dead";

const escapeHtml = (value: unknown) =>
  String(value ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");

const renderEmailHtml = (value: string) => {
  const escaped = escapeHtml(value);
  const linked = escaped.replace(
    /(https:\/\/[^\s<]+)/g,
    '<a href="$1" style="color:#176b45;text-decoration:underline">$1</a>'
  );
  return `<div style="font-family:Arial,sans-serif;line-height:1.6;color:#1f2937">
    <h2 style="color:#176b45">NAXA</h2>
    <p>${linked.replace(/\n/g, "<br>")}</p>
  </div>`;
};

// Google ContentService redirects the response to a one-time googleusercontent
// URL. Never forward the POST body or credentials to a redirected origin.
async function callGoogle(googleUrl: string, body: Record<string, unknown>) {
  const signal = AbortSignal.timeout(25000);
  let response = await fetch(googleUrl, {
    method: "POST", headers: { "Content-Type": "application/json" },
    body: JSON.stringify(body), redirect: "manual", signal,
  });
  if (response.status === 302 || response.status === 303) {
    const location = response.headers.get("location");
    if (!location) throw new Error("Redirection Google absente.");
    const next = new URL(location);
    if (next.protocol !== "https:" || next.hostname !== "script.googleusercontent.com" ||
        next.port || next.username || next.password) {
      throw new Error("Redirection Google non autorisée.");
    }
    response = await fetch(next.toString(), { method: "GET", redirect: "manual", signal });
  }
  if (response.status >= 300 && response.status < 400) throw new Error("Redirection Google inattendue.");
  const payload = await response.json().catch(() => null);
  return { response, payload };
}

const CONTRACT = "naxa-email-worker-v2";
const NO_STORE = { "Cache-Control": "no-store" };
// The deployed Apps Script checks the secret before validating the request.
// Missing destination and idempotency key guarantee no send in that contract.
async function probeGateway(googleUrl: string, googleSecret: string): Promise<boolean> {
  try {
    const { response, payload } = await callGoogle(googleUrl, { secret: googleSecret });
    return response.ok && payload?.sent === false && payload?.error === "invalid_request";
  } catch { return false; }
}

async function deliverEmail(
  googleUrl: string,
  googleSecret: string,
  item: {
    outboxId: string;
    idempotencyKey: string;
    email: string | null;
    subject: string;
    text: string;
    html?: string;
  }
): Promise<{ success: boolean; error: string }> {
  try {
    if (!item.email || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(item.email)) {
      throw new Error("Adresse e-mail destinataire absente ou invalide.");
    }

    const safeSubject = item.subject.slice(0, 180);
    const safeText = item.text.slice(0, 10000);
    const { response, payload } = await callGoogle(googleUrl, {
      secret: googleSecret,
      idempotencyKey: item.idempotencyKey,
      to: item.email,
      subject: safeSubject,
      text: safeText,
      html: item.html ?? renderEmailHtml(safeText),
    });
    if (!response.ok || payload?.sent !== true || typeof payload?.alreadySent !== "boolean") {
      throw new Error(`Google Apps Script HTTP ${response.status}: réponse invalide ou envoi non confirmé.`);
    }
    return { success: true, error: "" };
  } catch (error) {
    return {
      success: false,
      error: error instanceof Error ? error.message : "Erreur inconnue de délivrance Google.",
    };
  }
}

async function deliverUniversal(
  sb: ReturnType<typeof supabaseAdmin>, googleUrl: string, googleSecret: string, item: UniversalOutboxItem
): Promise<{ success: boolean; error: string }> {
  if (item.event_type === "account.activated") {
    // Same persistent Apps Script key and legal message as the interactive welcome route.
    const match = /^account-activated:([0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12})$/i.exec(item.event_key);
    if (!match) return { success: false, error: "Clé d’activation invalide." };
    try {
      const { data, error } = await sb.auth.admin.getUserById(match[1]);
      const user = data?.user;
      if (error || !user || !user.email_confirmed_at || !user.email ||
          user.email.trim().toLowerCase() !== item.recipient_email.trim().toLowerCase()) {
        return { success: false, error: "Destinataire d’activation non confirmé." };
      }
      if (user.app_metadata?.naxa_welcome_email_sent_at) return { success: true, error: "" };
      return await deliverEmail(googleUrl, googleSecret, {
        ...welcomeEmail(user.id, user.user_metadata?.first_name), outboxId: item.outbox_id, email: user.email,
      });
    } catch { return { success: false, error: "Vérification d’activation indisponible." }; }
  }
  return deliverEmail(googleUrl, googleSecret, {
    outboxId: item.outbox_id, idempotencyKey: `naxa-email-event-${item.outbox_id}`,
    email: item.recipient_email, subject: item.subject,
    text: item.text_body.replace(/https:\/\/(?:nnaxa|naxa-naxa3|naxa-opal)\.vercel\.app(?=\/|\s|$)/g, "https://naxa-plus.naxa-home.workers.dev"),
  });
}

async function finishLegacy(
  sb: ReturnType<typeof supabaseAdmin>,
  item: LegacyOutboxItem,
  success: boolean,
  error: string
): Promise<DeliveryResult | null> {
  const { data, error: finishError } = await sb.rpc("finish_notification_email_outbox", {
    p_outbox_id: item.outbox_id,
    p_success: success,
    p_provider_message_id: null,
    p_error: error || null,
  });
  if (finishError || data !== true) return null;
  if (success) return "sent";
  return item.attempt_count >= 5 ? "dead" : "retried";
}

async function finishUniversal(
  sb: ReturnType<typeof supabaseAdmin>,
  item: UniversalOutboxItem,
  success: boolean,
  error: string
): Promise<DeliveryResult | null> {
  const { data, error: finishError } = await sb.rpc("finish_naxa_email_event", {
    p_outbox_id: item.outbox_id,
    p_success: success,
    p_provider_message_id: null,
    p_error: error || null,
  });
  if (finishError || data !== true) return null;
  if (success) return "sent";
  return item.attempt_count >= 5 ? "dead" : "retried";
}

export async function GET(req: Request) {
  const cronSecret = process.env.CRON_SECRET;
  if (!cronSecret || req.headers.get("authorization") !== `Bearer ${cronSecret}`) {
    return NextResponse.json({ error: "Unauthorized", contract: CONTRACT }, { status: 401, headers: NO_STORE });
  }

  const googleUrl = process.env.GOOGLE_APPS_SCRIPT_URL;
  const googleSecret = process.env.GOOGLE_APPS_SCRIPT_SECRET;
  if (!googleUrl || !googleSecret) {
    return NextResponse.json(
      { error: "GOOGLE_APPS_SCRIPT_URL et GOOGLE_APPS_SCRIPT_SECRET doivent être configurés." },
      { status: 503 }
    );
  }

  let parsedUrl: URL;
  try {
    parsedUrl = new URL(googleUrl);
  } catch {
    return NextResponse.json({ error: "URL Google Apps Script invalide." }, { status: 503 });
  }
  if (parsedUrl.protocol !== "https:" || parsedUrl.hostname !== "script.google.com" ||
      parsedUrl.port || parsedUrl.username || parsedUrl.password || parsedUrl.search || parsedUrl.hash ||
      !/^\/macros\/s\/[^/]+\/exec$/.test(parsedUrl.pathname)) {
    return NextResponse.json({ error: "L'URL doit être une URL HTTPS Google Apps Script officielle." }, { status: 503 });
  }

  // One controlled, idempotent acceptance test; never drains either business queue.
  if (new URL(req.url).searchParams.get("canary") === "1") {
    if (process.env.NAXA_EMAIL_CANARY_ENABLED !== "true" ||
        process.env.NAXA_EMAIL_PROBE_ENABLED !== "true" ||
        process.env.NAXA_EMAIL_CRON_ENABLED !== "false" ||
        Date.now() >= Date.parse("2026-12-16T00:00:00Z")) {
      return NextResponse.json({ contract: CONTRACT, mode: "canary", ok: false }, { status: 403, headers: NO_STORE });
    }
    try {
      const { response, payload } = await callGoogle(googleUrl, {
        secret: googleSecret,
        idempotencyKey: "naxa-canary-20261214-cloudflare-v1",
        to: "naxa.home@gmail.com",
        subject: "NAXA+ — recette Cloudflare 2026-12-14",
        text: "Message unique de recette technique NAXA+. Aucun dossier client ni paiement concerne. Reference NAXA-CF-20261214-V1.",
        html: "<p>Message unique de recette technique NAXA+.</p><p>Reference NAXA-CF-20261214-V1.</p>",
      });
      const accepted = response.ok && payload?.sent === true && typeof payload?.alreadySent === "boolean";
      return NextResponse.json({ contract: CONTRACT, mode: "canary", ok: accepted, accepted,
        alreadySent: accepted && payload.alreadySent === true }, { status: accepted ? 200 : 503, headers: NO_STORE });
    } catch {
      return NextResponse.json({ contract: CONTRACT, mode: "canary", ok: false, accepted: false, alreadySent: false },
        { status: 503, headers: NO_STORE });
    }
  }

  const gatewayReady = await probeGateway(googleUrl, googleSecret);
  if (new URL(req.url).searchParams.get("probe") === "1") {
    let databaseReady = false;
    try {
      const sb = supabaseAdmin();
      // A read-only RPC verifies the server database connection without claiming mail.
      const { error } = await sb.rpc("naxa_verify_posology_cron_secret", { p_candidate: "" });
      databaseReady = !error;
    } catch { /* report only readiness */ }
    const ok = gatewayReady && databaseReady;
    return NextResponse.json({ contract: CONTRACT, mode: "probe", ok, gatewayReady, databaseReady },
      { status: ok ? 200 : 503, headers: NO_STORE });
  }
  if (!gatewayReady) {
    return NextResponse.json({ contract: CONTRACT, error: "Passerelle Google indisponible ou non authentifiée." },
      { status: 503, headers: NO_STORE });
  }

  if (process.env.NAXA_EMAIL_CRON_ENABLED !== "true") {
    return NextResponse.json({ contract: CONTRACT, error: "Ordonnanceur e-mail désactivé." }, { status: 503, headers: NO_STORE });
  }
  const sb = supabaseAdmin();
  const syncErrors: string[] = [];
  let partnerExpired = 0;
  let partnerReminders = 0;
  let invitationReminders = 0;
  let agreementReminders = 0;

  // Les synchronisations métier sont indépendantes : une panne d'un univers
  // ne doit pas empêcher la distribution des e-mails déjà mis en file.
  const syncJobs = [
    "synchroniser_validite_pharmacies",
    "synchroniser_validite_abonnements_partenaires",
    "emettre_rappels_abonnements_partenaires_5j",
    "emettre_rappels_invitations_email",
    "emettre_rappels_conventions_prestations_email",
  ] as const;

  for (const jobName of syncJobs) {
    const { data, error } = await sb.rpc(jobName);
    if (error) {
      syncErrors.push(jobName);
      continue;
    }
    if (jobName === "synchroniser_validite_abonnements_partenaires") {
      partnerExpired = Number(data ?? 0);
    } else if (jobName === "emettre_rappels_abonnements_partenaires_5j") {
      partnerReminders = Number(data ?? 0);
    } else if (jobName === "emettre_rappels_invitations_email") {
      invitationReminders = Number(data ?? 0);
    } else if (jobName === "emettre_rappels_conventions_prestations_email") {
      agreementReminders = Number(data ?? 0);
    }
  }

  let claimed = 0;
  let sent = 0;
  let retried = 0;
  let dead = 0;
  const deliveryErrors: string[] = [];

  // Compatibilité : l'outbox historique Promoteur/Admin continue d'être vidée.
  const { data: legacyData, error: legacyClaimError } = await sb.rpc(
    "claim_notification_email_outbox", { p_limit: 4 }
  );
  if (legacyClaimError) {
    deliveryErrors.push("legacy_outbox_claim");
  } else {
    const legacyItems = (legacyData ?? []) as LegacyOutboxItem[];
    claimed += legacyItems.length;
    for (const item of legacyItems) {
      const result = await deliverEmail(googleUrl, googleSecret, {
        outboxId: item.outbox_id,
        idempotencyKey: `naxa-notification-${item.outbox_id}`,
        email: item.email,
        subject: `NAXA — ${item.title}`,
        text: item.body,
      });
      const final = await finishLegacy(sb, item, result.success, result.error);
      if (final === null) deliveryErrors.push(`legacy_finish:${item.outbox_id}`);
      else if (final === "sent") sent++;
      else if (final === "dead") dead++;
      else retried++;
    }
  }

  // Nouvelle outbox : destinataires avec ou sans compte NAXA.
  const { data: universalData, error: universalClaimError } = await sb.rpc(
    "claim_naxa_email_events", { p_limit: 4 }
  );
  if (universalClaimError) {
    deliveryErrors.push("universal_outbox_claim");
  } else {
    const universalItems = (universalData ?? []) as UniversalOutboxItem[];
    claimed += universalItems.length;
    for (const item of universalItems) {
      const result = await deliverUniversal(sb, googleUrl, googleSecret, item);
      const final = await finishUniversal(sb, item, result.success, result.error);
      if (final === null) deliveryErrors.push(`universal_finish:${item.outbox_id}`);
      else if (final === "sent") sent++;
      else if (final === "dead") dead++;
      else retried++;
    }
  }

  const hasErrors = syncErrors.length > 0 || deliveryErrors.length > 0;
  return NextResponse.json({
    contract: CONTRACT,
    partnerExpired,
    partnerReminders,
    invitationReminders,
    agreementReminders,
    claimed,
    sent,
    retried,
    dead,
    syncErrors,
    deliveryErrors,
  }, { status: hasErrors ? 207 : 200, headers: NO_STORE });
}
