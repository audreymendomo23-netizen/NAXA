// Both the interactive welcome and the asynchronous activation event use this exact content/key.
function escapeHtml(value: string) {
  return value.replace(/[&<>"']/g, (char) => ({
    "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;",
  })[char] ?? char);
}

export function welcomeEmail(userId: string, name: unknown, env: NodeJS.ProcessEnv = process.env) {
  const fallback = "https://naxa-plus.naxa-home.workers.dev";
  let siteUrl = fallback;
  try {
    const configured = new URL(env.NEXT_PUBLIC_SITE_URL || fallback);
    if (configured.protocol === "https:" && !configured.username && !configured.password &&
        !configured.port && !configured.hostname.endsWith(".vercel.app") && configured.pathname === "/" &&
        !configured.search && !configured.hash) siteUrl = configured.origin;
  } catch { /* use known NAXA Cloudflare origin */ }
  const privacyContact = env.NAXA_PRIVACY_CONTACT_EMAIL || "naxa.home@gmail.com";
    const firstName = escapeHtml(String(name ?? ""));
    const termsUrl = `${siteUrl}/conditions-utilisation`;
    const privacyUrl = `${siteUrl}/politique-confidentialite`;
    const termsVersion = "12 octobre 2026";
    const privacyVersion = "12 octobre 2026";
    const html = `<!doctype html><html lang="fr"><body style="font-family:Arial,sans-serif;color:#102a43;line-height:1.65;max-width:640px;margin:auto;padding:24px"><div style="border-radius:16px;background:#e6fffb;padding:22px"><p style="margin:0;color:#047d78;font-weight:bold;letter-spacing:2px">NAXA</p><h1 style="color:#054a45;margin-bottom:8px">Bienvenue${firstName ? `, ${firstName}` : ""} !</h1><p style="margin-top:0">Votre adresse e-mail est confirmée et votre compte NAXA est prêt.</p></div><p>Merci de rejoindre NAXA. Vous pouvez maintenant accéder aux fonctionnalités disponibles pour votre compte.</p><h2 style="font-size:18px">Vos documents</h2><p><a href="${termsUrl}">Conditions générales d’utilisation</a> — version du ${termsVersion}<br><a href="${privacyUrl}">Politique de confidentialité</a> — version du ${privacyVersion}</p><p>Pour toute question relative à vos données personnelles, écrivez à <a href="mailto:${escapeHtml(privacyContact)}">${escapeHtml(privacyContact)}</a>.</p><p style="font-size:12px;color:#52606d">Ce message est automatique, envoyé à la suite de la confirmation de votre compte NAXA. Il ne s’agit pas d’un message publicitaire.</p><p>À bientôt,<br><strong>L’équipe NAXA</strong></p></body></html>`;
  return {
    idempotencyKey: "naxa-welcome-" + userId,
    subject: "Bienvenue sur NAXA — votre compte est prêt",
    html,
    text: "Bienvenue sur NAXA. Votre adresse e-mail est confirmée. Conditions : " + termsUrl + "\nConfidentialité : " + privacyUrl,
  };
}
