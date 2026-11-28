import { NextResponse } from "next/server";
import { supabaseAdmin,supabaseServer } from "@/lib/supabase/server";
import { authorizeSupportAgent } from "@/lib/support/agent-auth";
import { ADMIN_ACTIONS,agentPermission,signBridge,TARGET,UUID } from "@/lib/widemeet/bridge-contract";
export const dynamic="force-dynamic";
export const runtime="nodejs";
const noStore={"Cache-Control":"private, no-store"};
const result=(status:number,body:unknown)=>NextResponse.json(body,{status,headers:noStore});
export async function POST(request:Request){
 try{
  const secret=process.env.NAXA_WIDEMEET_BRIDGE_SECRET??"",origin=process.env.NAXA_WIDEMEET_ORIGIN??"";
  if(process.env.NAXA_WIDEMEET_BRIDGE_ENABLED!=="true"||secret.length<32||!origin)return result(503,{error:"Le raccordement WideMeet n’est pas activé."});
  if(request.headers.get("origin")!==origin||request.headers.get("content-type")?.split(";")[0]!=="application/json")return result(403,{error:"Requête refusée."});
  const reader=request.body?.getReader();if(!reader)return result(400,{error:"Requête invalide."});
  let raw="",size=0;const decoder=new TextDecoder();
  for(;;){const {value,done}=await reader.read();if(done)break;size+=value.length;if(size>12000){await reader.cancel();return result(413,{error:"Requête trop volumineuse."})}raw+=decoder.decode(value,{stream:true})}raw+=decoder.decode();
  const b=JSON.parse(raw) as {role?:unknown;action?:unknown;data?:unknown};
  if((b.role!=="admin"&&b.role!=="agent")||typeof b.action!=="string"||!b.data||typeof b.data!=="object"||Array.isArray(b.data))return result(400,{error:"Requête invalide."});
  const permission=b.role==="agent"?agentPermission(b.action):null;
  if(b.role==="admin"?!ADMIN_ACTIONS.has(b.action):!permission)return result(403,{error:"Action non autorisée."});
  const sb=supabaseServer();
  const {data:sessionData,error:sessionError}=await sb.auth.getSession();
  const token=sessionData.session?.access_token;
  if(sessionError||!token)return result(401,{error:"Connexion NAXA requise."});
  const {data:auth,error:authError}=await sb.auth.getUser(token);
  if(authError||!auth.user)return result(401,{error:"Connexion NAXA requise."});
  const claims=JSON.parse(Buffer.from(token.split(".")[1],"base64url").toString("utf8"));
  if(claims.sub!==auth.user.id||claims.iss!==process.env.NEXT_PUBLIC_SUPABASE_URL?.replace(/\/$/,"")+"/auth/v1"||claims.role!=="authenticated"||claims.aal!=="aal2"||!UUID.test(claims.session_id??"")||!Number.isSafeInteger(claims.exp)||claims.exp*1000<=Date.now())return result(403,{error:"Authentification renforcée NAXA requise."});
  if(b.role==="admin"){
   const [p,r]=await Promise.all([sb.from("profiles").select("role,actif,age_verified").eq("id",auth.user.id).maybeSingle(),sb.rpc("naxa_business_function")]);
   if(p.error||r.error||p.data?.role!=="admin"||p.data.actif!==true||p.data.age_verified!==true||r.data!=="admin")return result(403,{error:"Droits administrateur requis."});
  }else{
   if(!permission)return result(403,{error:"Permission requise."});
   const a=await authorizeSupportAgent(permission);
   if(!a.ok||a.user.id!==auth.user.id)return result(403,{error:"Droits service client insuffisants."});
  }
  const {data:live,error:liveError}=await supabaseAdmin().rpc("naxa_widemeet_session_live",{p_user:auth.user.id,p_session:claims.session_id});
  if(liveError||live!==true)return result(403,{error:"Session administrative révoquée ou indisponible."});
  const proof=signBridge(secret,b.role,auth.user.id,claims.session_id,claims.exp*1000,b.action,b.data as Record<string,unknown>);
  const response=await fetch(TARGET,{method:"POST",headers:{"Content-Type":"application/json","X-NAXA-Signature":proof.signature},body:proof.body,cache:"no-store",redirect:"error",signal:AbortSignal.timeout(10000)});
  if(!response.ok)return result(response.status===403?403:503,{error:"WideMeet : accès refusé ou service indisponible."});
  return result(200,await response.json());
 }catch{return result(503,{error:"WideMeet : opération non confirmée."})}
}
