import { createServerClient, type CookieOptions } from "@supabase/ssr";
import { NextResponse, type NextRequest } from "next/server";
import { isExamDraftSetupPath, hasExamDraftSetupAccess } from "@/lib/examens/draft-access";

const onboardingExempt = [
  "/completer-profil",
  "/auth/callback",
  "/connexion",
  "/creation-compte",
  "/conditions-utilisation",
  "/politique-confidentialite",
  "/politique-securite",
];

const protectedPrefixes = [
  "/client",
  "/assistance",
  "/pharmacie",
  "/admin",
  "/equipe-support",
  "/activation-agent",
  "/reservation",
  "/go",
  "/panier",
  "/verification-age",
  "/parapharmacie",
  "/bebe-maman",
  "/examens",
  "/centre-examens",
  "/prestations",
  "/suivi",
];

export async function middleware(req: NextRequest) {
  const path = req.nextUrl.pathname;

  // Ne pas laisser le middleware rafraîchir ou réécrire les cookies pendant
  // les échanges OAuth/OTP : ces routes gèrent elles-mêmes leurs cookies.
  // En particulier, le verifier PKCE doit rester celui émis au démarrage OAuth.
  const authFlow =
    path === "/auth/callback" ||
    path === "/api/auth/google" ||
    path === "/api/auth/signup-otp" ||
    path.startsWith("/api/auth/signup-otp/");
  if (authFlow) return NextResponse.next({ request: req });

  // La déclaration d’âge ne doit pas protéger uniquement l’écran d’accueil :
  // les accès directs aux pages applicatives exigent aussi une déclaration adulte.
  const isPublicStaticAsset = /\.(?:avif|gif|jpe?g|png|svg|webp|ico|woff2?)$/i.test(path);
  const ageExemptPath =
    isPublicStaticAsset ||
    path === "/" ||
    path === "/conditions-utilisation" ||
    path.startsWith("/conditions-utilisation/") ||
    path === "/politique-confidentialite" ||
    path.startsWith("/politique-confidentialite/") ||
    path === "/politique-securite" ||
    path.startsWith("/politique-securite/") ||
    path.startsWith("/api/");
  const ageStatus = req.cookies.get("naxa-age-status-v2")?.value;
  if (!ageExemptPath && ageStatus !== "adult") {
    const target = req.nextUrl.clone();
    target.pathname = "/";
    target.search = "";
    target.searchParams.set("retourAge", path + req.nextUrl.search);
    return NextResponse.redirect(target);
  }

  const isOnboardingExempt = onboardingExempt.some(
    (allowed) => path === allowed || path.startsWith(allowed + "/")
  );
  const protectedPath = protectedPrefixes.some(
    (prefix) => path === prefix || path.startsWith(prefix + "/")
  );

  // Le verrouillage Admin protège aussi les URL directes. La colonne enabled
  // est vérifiée explicitement pour partager la même règle que l’API status.
  const universParcours = [
    { prefix: "/parapharmacie", slug: "parapharmacie" },
    { prefix: "/bebe-maman", slug: "bebe-maman" },
    { prefix: "/suivi", slug: "suivi" },
    { prefix: "/examens", slug: "examens" },
    { prefix: "/centre-examens", slug: "examens" },
    { prefix: "/prestations", slug: "prestations" },
    { prefix: "/partenaire/prestations", slug: "prestations" },
  ];
  let universVerrouillable = universParcours.find(
    (item) => path === item.prefix || path.startsWith(item.prefix + "/")
  );
  if (path === "/partenaire/catalogue" || path.startsWith("/partenaire/catalogue/")) {
    const ecosystemeCatalogue =
      req.nextUrl.searchParams.get("ecosysteme")
      ?? req.cookies.get("naxa-ecosysteme")?.value;
    if (ecosystemeCatalogue === "parapharmacie" || ecosystemeCatalogue === "bebe-maman") {
      universVerrouillable = { prefix: "/partenaire/catalogue", slug: ecosystemeCatalogue };
    }
  }
  let lockedExamDraftSetup = false;
  if (universVerrouillable) {
    const supabaseUrl = process.env.NEXT_PUBLIC_SUPABASE_URL;
    const anonKey = process.env.NEXT_PUBLIC_SUPABASE_ANON_KEY;
    let enabled = false;
    let explicitlyDisabled = false;
    try {
      if (!supabaseUrl || !anonKey) throw new Error("public_supabase_not_configured");
      const statusUrl = new URL("/rest/v1/rpc/get_universe_public_status", supabaseUrl);
      const statusResponse = await fetch(statusUrl.toString(), {
        method: "POST",
        headers: {
          apikey: anonKey,
          Authorization: `Bearer ${anonKey}`,
          Accept: "application/json",
          "Content-Type": "application/json",
        },
        body: "{}",
        cache: "no-store",
      });
      if (!statusResponse.ok) throw new Error("universe_status_unavailable");
      const rows: unknown = await statusResponse.json();
      const matchingRows = Array.isArray(rows) ? rows.filter(
        row => row && typeof row === "object" && "slug" in row && row.slug === universVerrouillable.slug
      ) : [];
      explicitlyDisabled = matchingRows.length === 1 && matchingRows[0].enabled === false;
      enabled = Array.isArray(rows) && rows.some(
        (row) => row && typeof row === "object"
          && "slug" in row && row.slug === universVerrouillable.slug
          && "enabled" in row && row.enabled === true
      );
    } catch {
      // Fail closed : un état Admin inconnu ne doit jamais ouvrir un univers.
      enabled = false;
    }

    if (!enabled && explicitlyDisabled && isExamDraftSetupPath(path)) {
      lockedExamDraftSetup = true;
    } else if (!enabled) {
      const target = req.nextUrl.clone();
      target.pathname = "/";
      target.search = "";
      target.searchParams.set("choisirEcosysteme", "1");
      target.searchParams.set("universVerrouille", universVerrouillable.slug);
      return NextResponse.redirect(target);
    }
  }

  // Les pages publiques et les écrans d'authentification ne doivent pas attendre
  // Supabase : une panne réseau ne doit jamais bloquer l'affichage du site.
  if (isOnboardingExempt || path.startsWith("/api/") || !protectedPath) {
    return NextResponse.next({ request: req });
  }

  let res = NextResponse.next({ request: req });
  const supabase = createServerClient(
    process.env.NEXT_PUBLIC_SUPABASE_URL!,
    process.env.NEXT_PUBLIC_SUPABASE_ANON_KEY!,
    {
      cookies: {
        getAll: () => req.cookies.getAll(),
        setAll: (list: { name: string; value: string; options: CookieOptions }[]) => {
          list.forEach(({ name, value }) => req.cookies.set(name, value));
          res = NextResponse.next({ request: req });
          list.forEach(({ name, value, options }) => res.cookies.set(name, value, options));
        },
      },
    }
  );

  // A redirect after refresh must carry the same cookies as the normal response.
  // Otherwise a browser can retain the old refresh token and retry it.
  const privateResponse = (response: NextResponse) => {
    response.headers.set("Cache-Control", "private, no-store");
    return response;
  };
  const redirectWithSession = (target: URL) => {
    const response = NextResponse.redirect(target);
    res.cookies.getAll().forEach(cookie => response.cookies.set(cookie));
    return privateResponse(response);
  };

  const lockedExamRedirect = () => {
    const target = req.nextUrl.clone();
    target.pathname = "/";
    target.search = "";
    target.searchParams.set("choisirEcosysteme", "1");
    target.searchParams.set("universVerrouille", "examens");
    return redirectWithSession(target);
  };
  const { data } = await supabase.auth.getUser();
  if (!data.user) {
    if (lockedExamDraftSetup) return lockedExamRedirect();
    const target = req.nextUrl.clone();
    target.pathname = "/connexion";
    target.search = "";
    target.searchParams.set("espace", path.startsWith("/pharmacie") ? "pharmacie" : "client");
    target.searchParams.set("retour", path + req.nextUrl.search);
    return redirectWithSession(target);
  }

  // Replay only. Do not accept an Auth user without the SQL verdict when the pilot is enabled.
  if (process.env.NAXA_IAM_SESSION_GUARD === "1" &&
      process.env.NEXT_PUBLIC_SUPABASE_URL?.replace(/\/$/, "") === "https://pwfftcsjyeibxxqhwysw.supabase.co") {
    const guard = await supabase.rpc("naxa_iam_current_session_allowed");
    if (guard.error || typeof guard.data !== "boolean" || !guard.data) {
      const unavailable = !!guard.error || typeof guard.data !== "boolean";
      const response = new NextResponse(
        unavailable ? "Vérification de session temporairement indisponible." : "Session révoquée. Reconnectez-vous.",
        { status: unavailable ? 503 : 401, headers: { "Content-Type": "text/plain; charset=utf-8" } },
      );
      res.cookies.getAll().forEach(cookie => response.cookies.set(cookie));
      return privateResponse(response);
    }
  }

  // L'Agent NAXA possède une identité interne hors profiles et hors rôle métier.
  // Sa session n'ouvre que cet espace, après vérification DB de son statut courant.
  if (
    path === "/equipe-support" || path.startsWith("/equipe-support/") ||
    path === "/activation-agent" || path.startsWith("/activation-agent/")
  ) {
    const { data: supportAgent, error: supportAgentError } = await supabase
      .from("support_agents")
      .select("status,must_change_password,consent_accepted_at")
      .eq("user_id", data.user.id)
      .maybeSingle();

    if (supportAgentError || supportAgent?.status !== "active") {
      const target = req.nextUrl.clone();
      target.pathname = "/connexion";
      target.search = "?erreur=profil";
      return redirectWithSession(target);
    }
    const needsActivation = supportAgent.must_change_password || !supportAgent.consent_accepted_at;
    if (needsActivation && !path.startsWith("/activation-agent")) {
      const target = req.nextUrl.clone();
      target.pathname = "/activation-agent";
      target.search = "";
      return redirectWithSession(target);
    }
    if (!needsActivation && path.startsWith("/activation-agent")) {
      const target = req.nextUrl.clone();
      target.pathname = "/equipe-support";
      target.search = "";
      return redirectWithSession(target);
    }
    return privateResponse(res);
  }

  const { data: profile, error } = await supabase
    .from("profiles")
    .select("role,actif,username,first_name,last_name,phone,date_of_birth,age_verified,consent_accepted_at")
    .eq("id", data.user.id)
    .maybeSingle();

  if (error) {
    const target = req.nextUrl.clone();
    target.pathname = "/connexion";
    target.search = "?erreur=profil";
    return redirectWithSession(target);
  }

  const isGoogleUser = data.user.app_metadata?.provider === "google";
  if (!profile) {
    if (isGoogleUser) {
      const target = req.nextUrl.clone();
      target.pathname = "/completer-profil";
      target.search = "";
      target.searchParams.set("next", path + req.nextUrl.search);
      return redirectWithSession(target);
    }
    const target = req.nextUrl.clone();
    target.pathname = "/connexion";
    target.search = "?erreur=profil";
    return redirectWithSession(target);
  }

  const incompleteClient = profile.role === "client" && (
    !profile.username || !profile.first_name || !profile.last_name || !profile.phone
    || !profile.date_of_birth || !profile.age_verified || !profile.consent_accepted_at
  );
  if (lockedExamDraftSetup) {
    if (profile.role !== "client" || profile.actif !== true || incompleteClient
      || !await hasExamDraftSetupAccess(supabase, data.user.id, req.nextUrl.searchParams.get("centre"))) {
      return lockedExamRedirect();
    }
  }
  if (incompleteClient && isGoogleUser) {
    const target = req.nextUrl.clone();
    target.pathname = "/completer-profil";
    target.search = "";
    target.searchParams.set("next", path + req.nextUrl.search);
    return redirectWithSession(target);
  }

  if (profile.role === "client" && !profile.age_verified && path !== "/verification-age") {
    const target = req.nextUrl.clone();
    target.pathname = "/verification-age";
    target.search = "";
    target.searchParams.set("retour", path + req.nextUrl.search);
    return redirectWithSession(target);
  }

  return privateResponse(res);
}

export const config = {
  matcher: ["/((?!_next/static|_next/image|favicon.ico|icon-.*|manifest.webmanifest|sw.js|naxa-push-sw\\.js|workbox-.*).*)"],
};
