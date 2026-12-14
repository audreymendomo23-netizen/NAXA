import { NextResponse } from "next/server";
import { createClient } from "@supabase/supabase-js";
import { rateLimit, tooManyAttempts, trustedRequestIp } from "@/lib/pharmacie-rate-limit";
import { resolveRecoveryEmail } from "@/lib/auth/recovery-identity";
import { isFinalizedNaxaProfile } from "@/lib/auth/finalized-profile";

const IDENTIFIER = /^[a-z0-9][a-z0-9._-]{2,29}$/;
const EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const headers = { "Cache-Control": "private, no-store" };
const invalid = () => NextResponse.json({ ok: false, code: "AUTH_INVALID", message: "Identifiants incorrects." }, { status: 401, headers });

// Existing, finalized identities only. The six-digit professional activation
// protocol is separate: this endpoint must never convert an activation code
// into a persistent Auth password or create an identity.
export async function POST(request: Request) {
  try {
    const body = await request.json();
    const identity = typeof body?.identity === "string" ? body.identity.trim().toLowerCase() : "";
    const password = typeof body?.password === "string" ? body.password : "";
    if ((!IDENTIFIER.test(identity) && !(EMAIL.test(identity) && identity.length <= 254))
      || !password || password.length > 1024) return invalid();
    const ipGate = await rateLimit("ip_login", trustedRequestIp(request), "attempt", 5, 600, 30, 900);
    if (!ipGate.allowed) return tooManyAttempts(ipGate.retryAfter);
    const key = "login:" + identity;
    const accountGate = await rateLimit("login_user", key, "attempt", 20, 3600, 900, 900);
    if (!accountGate.allowed) return tooManyAttempts(accountGate.retryAfter);

    // Do not expose a username-to-email mapping. Authentication remains with Auth.
    const email = identity.includes("@") ? identity : await resolveRecoveryEmail(identity);
    if (!email) return invalid();
    const supabase = createClient(process.env.NEXT_PUBLIC_SUPABASE_URL!, process.env.NEXT_PUBLIC_SUPABASE_ANON_KEY!, {
      auth: { persistSession: false, autoRefreshToken: false, detectSessionInUrl: false },
    });
    const { data, error } = await supabase.auth.signInWithPassword({ email, password });
    if (error || !data.session || !data.user?.email_confirmed_at) return invalid();
    const { data: profile, error: profileError } = await supabase.from("profiles")
      .select("id,actif,age_verified,role,username,first_name,last_name,phone,date_of_birth,consent_accepted_at")
      .eq("id", data.user.id).maybeSingle();
    if (profileError || !profile || !isFinalizedNaxaProfile(profile, data.user) || profile.actif !== true || profile.age_verified !== true ||
      (profile.role === "client" && !(profile.username && profile.first_name && profile.last_name &&
        profile.phone && profile.date_of_birth && profile.consent_accepted_at))) {
      await supabase.auth.signOut({ scope: "local" });
      return invalid();
    }
    await rateLimit("ip_login", trustedRequestIp(request), "success", 5, 600, 30, 900);
    await rateLimit("login_user", key, "success", 20, 3600, 900, 900);
    return NextResponse.json({ ok: true, access_token: data.session.access_token, refresh_token: data.session.refresh_token }, { headers });
  } catch {
    return NextResponse.json({ ok: false, code: "AUTH_UNAVAILABLE", message: "Connexion momentanément indisponible." }, { status: 503, headers });
  }
}
