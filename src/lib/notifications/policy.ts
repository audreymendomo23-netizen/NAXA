/** Shared privacy and priority rules for remote notifications. No clinical details in push. */
export function isNotificationProduction(env: NodeJS.ProcessEnv = process.env): boolean {
  return env.VERCEL_ENV === "production" ||
    env.NEXT_PUBLIC_SUPABASE_URL?.replace(/\/$/, "") === "https://eouwtuusnsuxaejsxknf.supabase.co";
}

export function notificationPolicy(type: string) {
  const kind = type.toLowerCase();
  let title = "Notification NAXA";
  let body = "Une opération nécessite votre attention. Ouvrez NAXA pour consulter les détails.";
  let category = "general";
  let priority: "HIGH" | "NORMAL" = "NORMAL";
  if (/call|appel/.test(kind)) {
    title = "Appel NAXA"; category = "call"; priority = "HIGH";
    body = "Un appel vous attend. Ouvrez NAXA.";
  } else if (/message|reponse|nouvelle_demande/.test(kind)) {
    title = "Nouveau message NAXA"; category = "message"; priority = "HIGH";
    body = "Vous avez reçu une notification. Ouvrez NAXA pour la consulter.";
  } else if (/rappel|reminder|appointment|expiry/.test(kind)) {
    title = "Rappel NAXA"; category = "reminder"; priority = "HIGH";
    body = "Un rappel est arrivé à échéance. Ouvrez NAXA pour le consulter.";
  } else if (/^delivery_/.test(kind)) {
    title = "Livraison NAXA"; category = "delivery"; priority = "HIGH";
    body = "Une livraison nécessite votre attention. Ouvrez NAXA.";
  } else if (/^reservation/.test(kind)) {
    title = "Réservation NAXA"; category = "reservation";
    body = "Une réservation a été mise à jour. Ouvrez NAXA.";
  } else if (/^abonnement|paiement|reglement/.test(kind)) {
    title = "Notification NAXA"; category = "billing";
  } else if (kind === "product_availability") {
    title = "Disponibilité NAXA"; category = "availability";
    body = "Une disponibilité a été mise à jour. Ouvrez NAXA.";
  }
  return { title, body, category, priority, ttlSeconds: category === "call" ? 60 : 300 };
}
