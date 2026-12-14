import { NextResponse } from "next/server";
import { supabaseServer } from "@/lib/supabase/server";
import { recoveryIdentity, resolveRecoveryEmail } from "@/lib/auth/recovery-identity";
import { rateLimit, tooManyAttempts, trustedRequestIp } from "@/lib/pharmacie-rate-limit";

export async function POST(request: Request) {
  try {
    const body = await request.json();
    const identity = recoveryIdentity(body);
    const code = String(body?.token ?? "").trim();

    if (!identity || !/^\d{6}$/.test(code)) {
      return NextResponse.json({ error: "Code incorrect ou expiré." }, { status: 400 });
    }

    const ipGate = await rateLimit("ip_password_reset_verify", trustedRequestIp(request), "attempt", 15, 600, 30, 900);
    if (!ipGate.allowed) return tooManyAttempts(ipGate.retryAfter);
    const accountGate = await rateLimit("password_reset_verify_identity", identity, "attempt", 5, 600, 60, 900);
    if (!accountGate.allowed) return tooManyAttempts(accountGate.retryAfter);
    const email = await resolveRecoveryEmail(identity);
    if (!email) return NextResponse.json({ error: "Code incorrect ou expiré." }, { status: 400 });

    const response = NextResponse.json({ ok: true });
    const supabase = supabaseServer(response);
    const { data, error } = await supabase.auth.verifyOtp({ email, token: code, type: "email" });

    if (error || !data.session) {
      if (error) console.error("password reset OTP verification failed", { code: error.code, status: error.status, message: error.message });
      return NextResponse.json({ error: "Code incorrect ou expiré." }, { status: 400 });
    }

    return response;
  } catch {
    return NextResponse.json({ error: "Code incorrect ou expiré." }, { status: 400 });
  }
}
