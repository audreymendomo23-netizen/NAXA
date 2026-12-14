import { NextResponse } from "next/server";
import { supabaseServer } from "@/lib/supabase/server";
import { recoveryIdentity, resolveRecoveryEmail } from "@/lib/auth/recovery-identity";
import { rateLimit, tooManyAttempts, trustedRequestIp } from "@/lib/pharmacie-rate-limit";

const headers={"Cache-Control":"no-store"};
const invalid=()=>NextResponse.json({error:"Code incorrect ou expiré."},{status:400,headers});

export async function POST(request: Request) {
  try {
    const raw=await request.text();
    if(raw.length>2048)return invalid();
    const body=JSON.parse(raw);
    const identity=recoveryIdentity(body);
    const code=typeof body?.token==="string"?body.token.trim():"";
    if(!identity||!/^\d{6}$/.test(code))return invalid();

    // Use the existing production-allowlisted scopes. Verification is limited
    // independently from sending, before any identity lookup or Auth call.
    const ipGate=await rateLimit("ip_password_reset","verify:"+trustedRequestIp(request),"attempt",10,600,60,900);
    if(!ipGate.allowed)return tooManyAttempts(ipGate.retryAfter);
    const accountGate=await rateLimit("password_user","reset-verify:"+identity,"attempt",5,600,60,900);
    if(!accountGate.allowed)return tooManyAttempts(accountGate.retryAfter);
    const email=await resolveRecoveryEmail(identity);
    if(!email)return invalid();

    const response = NextResponse.json({ ok: true },{headers});
    const supabase = supabaseServer(response);
    const { data, error } = await supabase.auth.verifyOtp({ email, token: code, type: "email" });
    // No user information, email mapping, token or provider error is exposed.
    if(error||!data.session||!data.user?.email_confirmed_at||
       data.user.email?.trim().toLowerCase()!==email.trim().toLowerCase()) return invalid();
    return response;
  } catch {
    return invalid();
  }
}
