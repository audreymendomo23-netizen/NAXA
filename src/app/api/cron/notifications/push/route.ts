import { NextResponse } from "next/server";
import webpush from "web-push";
import { deliverConfiguredAndroidRelease } from "@/lib/notifications/android-release-delivery";
import { supabaseAdmin } from "@/lib/supabase/server";
import { sendFcmToUser, probeFcmConfiguration, fcmConfigurationReason } from "@/lib/firebase/fcm";
import { isNotificationProduction, notificationPolicy, notificationAllowed, notificationHasPreference } from "@/lib/notifications/policy";

export const runtime = "nodejs";
export const dynamic = "force-dynamic";
export const maxDuration = 60;

type OutboxItem = {
  outbox_id: string;
  notification_id: string;
  user_id: string;
  title: string;
  body: string;
  notification_type: string;
  attempt_count: number;
};

const UUID_RE = /^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;

export async function GET(request: Request) {
  const authorization = request.headers.get("authorization") ?? "";
  const candidate = authorization.startsWith("Bearer ") ? authorization.slice(7).trim() : "";
  if (!candidate) return NextResponse.json({ error: "Non autorisé", contract: "naxa-notification-v3" }, { status: 401, headers: { "Cache-Control": "no-store" } });

  let db: ReturnType<typeof supabaseAdmin>;
  try { db = supabaseAdmin(); }
  catch { return NextResponse.json({ error: "Supabase indisponible" }, { status: 503 }); }

  if (isNotificationProduction()) {
    const { data, error } = await db.rpc("naxa_verify_posology_cron_secret", { p_candidate: candidate });
    if (error || data !== true) return NextResponse.json({ error: "Non autorisé" }, { status: 401 });
  } else if (!process.env.CRON_SECRET || candidate !== process.env.CRON_SECRET) {
    return NextResponse.json({ error: "Non autorisé" }, { status: 401 });
  }

  const url = new URL(request.url);
  // Authenticated diagnostic: never claim a queue item or send a message.
  if (url.searchParams.get("probe") === "1") {
    const [fcm, tokens] = await Promise.all([
      probeFcmConfiguration(),
      db.from("naxa_fcm_tokens").select("token", { count: "exact", head: true }),
    ]);
    let webPushConfigured = false;
    try {
      if (process.env.NAXA_VAPID_PUBLIC_KEY && process.env.NAXA_VAPID_PRIVATE_KEY) {
        webpush.setVapidDetails(process.env.NAXA_VAPID_SUBJECT || "mailto:naxa.home@gmail.com", process.env.NAXA_VAPID_PUBLIC_KEY, process.env.NAXA_VAPID_PRIVATE_KEY);
        webPushConfigured = true;
      }
    } catch { /* separate diagnostic, never block FCM */ }
    const ready = fcm.oauthReady && fcm.validationReady && !tokens.error;
    return NextResponse.json({ ok: ready, mode: "probe", production: isNotificationProduction(),
      fcmConfigured: fcm.configured, fcmOAuthReady: fcm.oauthReady, fcmValidationReady: fcm.validationReady,
      databaseReady: !tokens.error, webPushConfigured, fcmConfigurationReason: fcmConfigurationReason(),
      vapidPublicKeyPresent: Boolean(process.env.NAXA_VAPID_PUBLIC_KEY),
      vapidPrivateKeyPresent: Boolean(process.env.NAXA_VAPID_PRIVATE_KEY) }, { status: ready ? 200 : 503, headers: { "Cache-Control": "no-store" } });
  }
  const notificationId = url.searchParams.get("notification_id");
  if (notificationId && !UUID_RE.test(notificationId)) {
    return NextResponse.json({ error: "Identifiant de notification invalide" }, { status: 400 });
  }

  const publicKey = process.env.NAXA_VAPID_PUBLIC_KEY;
  const privateKey = process.env.NAXA_VAPID_PRIVATE_KEY;
  let webPushReady = Boolean(publicKey && privateKey);
  if (webPushReady) {
    try {
      webpush.setVapidDetails(process.env.NAXA_VAPID_SUBJECT || "mailto:naxa.home@gmail.com", publicKey!, privateKey!);
    } catch {
      // A broken Web Push configuration must not block native Firebase.
      webPushReady = false;
    }
  }

  const { data, error } = notificationId
    ? await db.rpc("claim_notification_push_outbox_for_notification", { p_notification_id: notificationId })
    : await db.rpc("claim_notification_push_outbox", { p_limit: 50 });
  if (error) return NextResponse.json({ error: "File de notifications indisponible" }, { status: 500 });

  const items = (data ?? []) as OutboxItem[];
  let sent = 0, noDevice = 0, retried = 0, failed = 0, fcmSent = 0, webPushSent = 0, webPushFailures = 0, suppressed = 0;
  const webPushErrorCodes = new Set<string>();
  const webPushFailureDetails: Array<{ statusCode: number | string; providerHost: string }> = [];

  for (const item of items) {
    const policy = notificationPolicy(item.notification_type);
    if (notificationHasPreference(item.notification_type)) {
      const { data: prefs, error: prefError } = await db.from("client_preferences")
        .select("notif_messages,notif_reservations").eq("user_id", item.user_id).maybeSingle();
      if (prefError || !notificationAllowed(item.notification_type, prefs)) {
        // The existing RPC has no "suppressed" enum; no_device means no eligible remote channel.
        // The in-app notification remains available and the response counts suppression separately.
        const { data: finished, error: finishError } = await db.rpc("finish_notification_push_outbox", {
          p_outbox_id: item.outbox_id, p_result: prefError ? "retry" : "no_device",
          p_error: prefError ? "Préférences de notification indisponibles." : null,
        });
        if (finishError || finished !== true) failed++;
        else if (prefError) retried++;
        else suppressed++;
        continue;
      }
    }
    let hasDevice = false;
    let delivered = false;
    let retry = false;

    const { data: subscriptions, error: subscriptionsError } = await db
      .from("naxa_push_subscriptions")
      .select("endpoint,subscription")
      .eq("user_id", item.user_id);

    const { data: tokens, error: tokensError } = await db
      .from("naxa_fcm_tokens")
      .select("token")
      .eq("user_id", item.user_id);

    if (subscriptionsError || tokensError) {
      retry = true;
      failed++;
    } else {
      hasDevice = Boolean((subscriptions?.length ?? 0) + (tokens?.length ?? 0));
      let fcmDelivered = false;
      if ((tokens?.length ?? 0) > 0) {
        const result = await sendFcmToUser(db, item.user_id, {
          title: policy.title,
          body: policy.body,
          url: "/notifications",
          tag: "naxa-notification-" + item.notification_id,
          priority: policy.priority, ttlSeconds: policy.ttlSeconds, category: policy.category,
        });
        fcmSent += result.sent;
        if (result.sent > 0) {
          delivered = true;
          fcmDelivered = true;
        }
        if (!result.configured || (result.failed > 0 && result.sent === 0)) retry = true;
      }

      // FCM est prioritaire sur un téléphone Android enregistré. Le Web Push
      // ne sert de repli que si aucun envoi FCM n'a abouti, pour éviter le doublon.
      if (!fcmDelivered && webPushReady) {
        for (const sub of subscriptions ?? []) {
          try {
            await webpush.sendNotification(
              sub.subscription,
              JSON.stringify({
                title: policy.title,
                body: policy.body,
                url: "/notifications",
                tag: "naxa-notification-" + item.notification_id,
                type: item.notification_type,
              }),
              { TTL: policy.ttlSeconds, urgency: policy.priority === "HIGH" ? "high" : "normal" },
            );
            delivered = true;
            webPushSent++;
          } catch (error) {
            const status = (error as { statusCode?: number }).statusCode;
            let providerHost = "invalid_endpoint";
            try { providerHost = new URL(sub.endpoint).hostname; } catch { /* endpoint secret deliberately not logged */ }
            webPushFailures++;
            webPushErrorCodes.add(typeof status === "number" && Number.isInteger(status) ? String(status) : "network_error");
            // Diagnostic non sensible, exposé uniquement hors Production :
            // ne jamais retourner l'endpoint ni les clés d'abonnement.
            if (!isNotificationProduction()) {
              webPushFailureDetails.push({
                statusCode: typeof status === "number" && Number.isInteger(status) ? status : "network_error",
                providerHost,
              });
            }
            if (status === 404 || status === 410) {
              await db.from("naxa_push_subscriptions").delete()
                .eq("endpoint", sub.endpoint).eq("user_id", item.user_id);
            } else {
              retry = true;
            }
          }
        }
      } else if (!fcmDelivered && (subscriptions?.length ?? 0) > 0 && !webPushReady) {
        retry = true;
      }

    }

    const outcome = delivered ? "sent" : retry || hasDevice ? "retry" : "no_device";
    const { data: finished, error: finishError } = await db.rpc("finish_notification_push_outbox", {
      p_outbox_id: item.outbox_id,
      p_result: outcome,
      p_error: outcome === "retry" ? "Aucun canal push n'a accepté l’envoi." : null,
    });
    if (finishError || finished !== true) { failed++; continue; }
    if (outcome === "sent") sent++;
    else if (outcome === "no_device") noDevice++;
    else retried++;
  }

  const androidRelease=notificationId?"not_requested":await deliverConfiguredAndroidRelease(db);
  return NextResponse.json({
    androidRelease, ok: failed === 0, claimed: items.length, sent, noDevice, suppressed, retried, failed, webPushSent, fcmSent,
    webPushFailures, webPushErrorCodes: [...webPushErrorCodes],
    ...(isNotificationProduction() ? {} : { webPushFailureDetails }),
    notificationId: notificationId ?? null,
    at: new Date().toISOString(),
  });
}
