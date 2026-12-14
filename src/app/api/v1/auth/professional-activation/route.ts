import { NextResponse } from "next/server";
import { canonicalProfessionalAlias, validActivationCode } from "@/lib/auth/professional-activation";
import { createProfessionalActivationCoordinator, professionalActivationAvailable } from "@/lib/auth/professional-activation-supabase";
import { rateLimit, trustedRequestIp, tooManyAttempts } from "@/lib/pharmacie-rate-limit";

export const dynamic="force-dynamic";
const headers={"Cache-Control":"private, no-store"};
const invalid=()=>NextResponse.json({ok:false,code:"INVALID_ACTIVATION",message:"Accès provisoires incorrects ou expirés."},{status:400,headers});
const unavailable=()=>NextResponse.json({ok:false,code:"UNAVAILABLE",message:"Activation momentanément indisponible."},{status:503,headers});
const UUID=/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

export async function GET() {
  return NextResponse.json({available:await professionalActivationAvailable()},{headers});
}
export async function POST(request:Request) {
  try {
    if (!await professionalActivationAvailable()) return unavailable();
    const raw=await request.text();
    if (raw.length>4096) return invalid();
    const body=JSON.parse(raw);
    if (!body||typeof body!=="object"||Array.isArray(body)) return invalid();
    const ip=trustedRequestIp(request);
    const ipGate=await rateLimit("ip_login","professional:"+ip,"attempt",10,600,60,900);
    if(!ipGate.allowed) return tooManyAttempts(ipGate.retryAfter);
    const coordinator=createProfessionalActivationCoordinator();
    if(body.action==="exchange"){
      const alias=canonicalProfessionalAlias(body.identifier);
      if(!alias||!validActivationCode(body.code))return invalid();
      const gate=await rateLimit("login_user","professional:"+alias,"attempt",10,3600,60,900);
      if(!gate.allowed)return tooManyAttempts(gate.retryAfter);
      const result=await coordinator.exchange(alias,body.code);
      if(!result.ok)return result.code==="UNAVAILABLE"?unavailable():invalid();
      return NextResponse.json(result,{headers});
    }
    if(body.action==="complete"){
      if(typeof body.challengeId!=="string"||!UUID.test(body.challengeId)||
         typeof body.setupGrant!=="string"||body.consent_accepted!==true) return invalid();
      const gate=await rateLimit("password_user","professional:"+body.challengeId,"attempt",10,600,60,900);
      if(!gate.allowed)return tooManyAttempts(gate.retryAfter);
      const result=await coordinator.complete(body.challengeId,body.setupGrant,body.fields);
      if(result.ok)return NextResponse.json(result,{headers});
      const messages={
        INVALID_ACTIVATION:"Accès provisoires incorrects ou expirés.",
        INVALID_SETUP:"Vérifiez votre identifiant et votre mot de passe.",
        ALIAS_UNAVAILABLE:"Cet identifiant est indisponible.",
        PASSWORD_COMPROMISED:"Choisissez un mot de passe différent.",
        UNAVAILABLE:"Activation momentanément indisponible.",
        FINALIZATION_UNCONFIRMED:"Finalisation non confirmée. Contactez l’administration.",
      };
      return NextResponse.json({ok:false,code:result.code,message:messages[result.code]},
        {status:["UNAVAILABLE","FINALIZATION_UNCONFIRMED"].includes(result.code)?503:400,headers});
    }
    return invalid();
  }catch{return unavailable();}
}
