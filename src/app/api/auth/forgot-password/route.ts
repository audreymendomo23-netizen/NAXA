import { NextResponse } from "next/server";
import { supabaseAdmin } from "@/lib/supabase/server";
import { recoveryIdentity, resolveRecoveryEmail } from "@/lib/auth/recovery-identity";
import { rateLimit, tooManyAttempts, trustedRequestIp } from "@/lib/pharmacie-rate-limit";

const GENERIC = "Si un compte correspond à ces informations, un code OTP a été envoyé à l'adresse e-mail associée.";

function genericResponse() {
  return NextResponse.json(
    { ok: true, message: GENERIC },
    { headers: { "Cache-Control": "no-store" } },
  );
}

export async function POST(request: Request) {
  try {
    const contentLength = Number(request.headers.get("content-length") ?? 0);
    if (Number.isFinite(contentLength) && contentLength > 2048) {
      return NextResponse.json({ ok: false, error: "Demande invalide." }, { status: 413 });
    }

    const body = await request.json();
    const identity = recoveryIdentity(body);
    if (!identity) return genericResponse();

    // Limit by source IP before account lookup to reduce account enumeration.
    const ip = trustedRequestIp(request);
    const ipGate = await rateLimit("ip_password_reset", ip, "attempt", 5, 600, 60, 900);
    if (!ipGate.allowed) return tooManyAttempts(ipGate.retryAfter);

    const accountGate = await rateLimit("password_user", "reset-send:" + identity, "attempt", 5, 600, 60, 900);
    if (!accountGate.allowed) return tooManyAttempts(accountGate.retryAfter);
    const email = await resolveRecoveryEmail(identity);
    if (!email) return genericResponse();
    const admin = supabaseAdmin();

    const { error } = await admin.auth.signInWithOtp({
      email,
      options: { shouldCreateUser: false },
    });
    if (error) {
      // Keep the public result identical even when the provider rejects an OTP.
      console.error("NAXA_PASSWORD_RESET_OTP_FAILED", { code: error.code, status: error.status });
    }

    return genericResponse();
  } catch {
    return NextResponse.json(
      { ok: false, error: "Service momentanément indisponible. Réessayez." },
      { status: 503, headers: { "Cache-Control": "no-store" } },
    );
  }
}
