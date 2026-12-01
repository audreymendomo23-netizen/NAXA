import { exchangeFamily } from "@/lib/auth/family-gateway";
import { rateLimit, trustedRequestIp } from "@/lib/pharmacie-rate-limit";
export const runtime="nodejs";
export const dynamic="force-dynamic";
export async function POST(request:Request){
  if(process.env.NAXA_FAMILY_AUTH_ENABLED!=="true")return Response.json({error_code:"FAMILY_DISABLED"},{status:503,headers:{"Cache-Control":"no-store"}});
  const operation=new URL(request.url).searchParams.get("operation")??"";
  try{
    if(["password","signup","verify","pkce"].includes(operation)){
      const gate=await rateLimit("family_auth_ip",trustedRequestIp(request),"attempt",20,600,30,900);
      if(!gate.allowed)return Response.json({error_code:"over_request_rate_limit"},{status:429,headers:{"Cache-Control":"no-store","Retry-After":String(gate.retryAfter)}});
    }
    return exchangeFamily(operation,await request.text(),request.headers.get("authorization"));
  }catch{return Response.json({error_code:"AUTH_UNAVAILABLE"},{status:503,headers:{"Cache-Control":"no-store"}});}
}
