import { NextResponse } from "next/server";
import { supabaseAdmin, supabaseServer } from "@/lib/supabase/server";

import { welcomeEmail } from "@/lib/email/welcome-content";

export async function POST() {
  try {
    const auth = await supabaseServer().auth.getUser();
    const user = auth.data.user;
    if (auth.error || !user) {
      return NextResponse.json({ sent: false, error: "Connectez-vous pour confirmer l’envoi du courrier de bienvenue." }, { status: 401 });
    }
    if (!user.email || !user.email_confirmed_at) {
      return NextResponse.json({ sent: false, error: "L’adresse e-mail doit être confirmée avant l’envoi." }, { status: 409 });
    }

    const admin = supabaseAdmin();
    const { data: current, error: lookupError } = await admin.auth.admin.getUserById(user.id);
    if (lookupError || !current.user) {
      console.error("welcome email user lookup failed");
      return NextResponse.json({ sent: false, error: "Impossible de vérifier le compte." }, { status: 503 });
    }
    if (current.user.app_metadata?.naxa_welcome_email_sent_at) {
      return NextResponse.json({ sent: true, alreadySent: true });
    }

    const googleScriptUrl = process.env.GOOGLE_APPS_SCRIPT_URL;
    const googleScriptSecret = process.env.GOOGLE_APPS_SCRIPT_SECRET;
    if (!googleScriptUrl || !googleScriptSecret) {
      return NextResponse.json({ sent: false, error: "Le courrier Google n’est pas encore configuré. L’envoi n’est pas confirmé." }, { status: 503 });
    }

    const message = welcomeEmail(user.id, user.user_metadata?.first_name);

    let scriptUrl: URL;
    try {
      scriptUrl = new URL(googleScriptUrl);
      if (scriptUrl.protocol !== "https:" || scriptUrl.hostname !== "script.google.com" ||
          scriptUrl.port || scriptUrl.username || scriptUrl.password || scriptUrl.search || scriptUrl.hash ||
          !/^\/macros\/s\/[^/]+\/exec$/.test(scriptUrl.pathname)) throw new Error("invalid_url");
    } catch {
      return NextResponse.json({ sent: false, error: "Configuration du courrier Google invalide." }, { status: 503 });
    }
    const signal = AbortSignal.timeout(25000);
    let response = await fetch(scriptUrl.toString(), {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        secret: googleScriptSecret,
        to: user.email,
        ...message,
      }),
      cache: "no-store", redirect: "manual", signal,
    });
    if (response.status === 302 || response.status === 303) {
      const location = response.headers.get("location");
      const target = location ? new URL(location) : null;
      if (!target || target.protocol !== "https:" || target.hostname !== "script.googleusercontent.com" || target.port || target.username || target.password) {
        return NextResponse.json({ sent: false, error: "Redirection Google refusée." }, { status: 502 });
      }
      response = await fetch(target.toString(), { method: "GET", redirect: "manual", signal, cache: "no-store" });
    }

    let result: { sent?: boolean; alreadySent?: boolean } | null = null;
    try { result = await response.json(); } catch { /* Invalid provider response: never claim success. */ }
    if (!response.ok || result?.sent !== true) {
      console.error("Google Apps Script did not confirm welcome email", response.status);
      return NextResponse.json({ sent: false, error: "Google n’a pas confirmé l’envoi. Vous pourrez réessayer." }, { status: 502 });
    }

    const { error: updateError } = await admin.auth.admin.updateUserById(user.id, {
      app_metadata: {
        ...current.user.app_metadata,
        naxa_welcome_email_sent_at: new Date().toISOString(),
      },
    });
    if (updateError) {
      console.error("welcome email sent but Supabase status could not be saved; Google idempotency protects retries");
    }
    return NextResponse.json({ sent: true, alreadySent: result.alreadySent === true });
  } catch {
    return NextResponse.json({ sent: false, error: "Envoi impossible pour le moment. Google n’a pas confirmé l’envoi." }, { status: 500 });
  }
}
