/**
 * NAXA — passerelle e-mail commune (Google Apps Script / Gmail).
 *
 * Déploiement : Web App exécutée en tant que propriétaire, URL /exec.
 * Script Properties requises :
 *   NAXA_WELCOME_SECRET       secret partagé avec GOOGLE_APPS_SCRIPT_SECRET
 *   NAXA_WELCOME_FROM_NAME    facultatif, valeur conseillée : NAXA
 *   Le Worker Cloudflare est l'unique ordonnanceur. Aucun secret cron côté Google.
 *
 * Les e-mails OTP Supabase restent hors de cette passerelle.
 */

function doPost(e) {
  const lock = LockService.getScriptLock();
  let locked = false;
  try {
    lock.waitLock(15000);
    locked = true;
    const payload = JSON.parse((e && e.postData && e.postData.contents) || "{}");
    const props = PropertiesService.getScriptProperties();
    const expectedSecret = props.getProperty("NAXA_WELCOME_SECRET");

    if (!expectedSecret || !payload.secret ||
        !constantTimeEquals_(String(payload.secret), expectedSecret)) {
      return json_({ sent: false, error: "unauthorized" });
    }

    const idempotencyKey = String(payload.idempotencyKey || "");
    if (!validEmail_(payload.to) ||
        typeof payload.subject !== "string" ||
        typeof payload.html !== "string" ||
        !/^[a-zA-Z0-9_-]{8,160}$/.test(idempotencyKey) ||
        payload.subject.trim().length < 1 ||
        payload.subject.length > 180 ||
        /[\\r\\n\\u0000]/.test(payload.subject) ||
        payload.html.length > 30000) {
      return json_({ sent: false, error: "invalid_request" });
    }

    const propertyKey = "sent_" + idempotencyKey;
    if (props.getProperty(propertyKey)) {
      return json_({ sent: true, alreadySent: true });
    }

    const plainText = typeof payload.text === "string" && payload.text.trim()
      ? payload.text.slice(0, 10000)
      : "Votre compte NAXA est prêt. Ouvrez ce message dans un client compatible HTML.";
    const fromName = props.getProperty("NAXA_WELCOME_FROM_NAME") || "NAXA";

    MailApp.sendEmail(String(payload.to), payload.subject.trim(), plainText, {
      htmlBody: payload.html,
      name: fromName,
      replyTo: "naxa.home@gmail.com"
    });

    // Enregistrer seulement après que MailApp a accepté l'envoi.
    props.setProperty(propertyKey, new Date().toISOString());
    pruneNotificationKeys_(props);
    return json_({ sent: true, alreadySent: false });
  } catch (error) {
    console.error("NAXA email gateway failure: " + String(error));
    return json_({ sent: false, error: "send_failed" });
  } finally {
    if (locked) lock.releaseLock();
  }
}

function validEmail_(value) {
  return typeof value === "string" &&
    value.length <= 254 &&
    /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(value);
}

function constantTimeEquals_(a, b) {
  if (a.length !== b.length) return false;
  let result = 0;
  for (let i = 0; i < a.length; i++) {
    result |= a.charCodeAt(i) ^ b.charCodeAt(i);
  }
  return result === 0;
}

function json_(data) {
  return ContentService.createTextOutput(JSON.stringify(data))
    .setMimeType(ContentService.MimeType.JSON);
}

/**
 * Purge les clés d'événements/notifications de plus de 30 jours.
 * Les clés de bienvenue sont conservées afin de préserver leur anti-doublon.
 */
function pruneNotificationKeys_(props) {
  const cutoff = Date.now() - 30 * 24 * 60 * 60 * 1000;
  const all = props.getProperties();
  Object.keys(all).forEach(function(key) {
    if (key.indexOf("sent_naxa-notification-") !== 0 &&
        key.indexOf("sent_naxa-email-event-") !== 0) return;
    const sentAt = Date.parse(all[key]);
    if (!sentAt || sentAt < cutoff) props.deleteProperty(key);
  });
}

/** Compatibilité avec les déclencheurs historiques : aucun appel distant. */
function processNaxaNotificationQueue() {
  return removeNaxaNotificationTrigger();
}

/** Ancienne fonction d'installation : Cloudflare est désormais seul ordonnanceur. */
function installNaxaNotificationTrigger() {
  return removeNaxaNotificationTrigger();
}

/** Arrêt d'urgence du déclencheur e-mail. */
function removeNaxaNotificationTrigger() {
  const handler = "processNaxaNotificationQueue";
  let removed = 0;
  ScriptApp.getProjectTriggers().forEach(function(trigger) {
    if (trigger.getHandlerFunction() === handler) {
      ScriptApp.deleteTrigger(trigger);
      removed++;
    }
  });
  return "Déclencheurs NAXA supprimés : " + removed;
}
