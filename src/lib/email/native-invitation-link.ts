// The email always contains a normal HTTPS link. On Android, a user gesture
// can explicitly open the official installed app even when App Links are unverified.
const origin = "https://naxa-plus.naxa-home.workers.dev";
const uuid = /^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;
export function nativeInvitationLink(kind: "livreur" | "personnel-examen", token: string): string | null {
  if ((kind !== "livreur" && kind !== "personnel-examen") || !uuid.test(token)) return null;
  const path = "/invitation/" + kind + "?token=" + encodeURIComponent(token);
  return "intent://naxa-plus.naxa-home.workers.dev" + path +
    "#Intent;scheme=https;package=cm.naxa.app;S.browser_fallback_url=" +
    encodeURIComponent(origin + path) + ";end";
}
