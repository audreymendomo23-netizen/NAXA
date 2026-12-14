import { NextResponse } from "next/server";
import { loadPromoteurAccess } from "@/lib/promoteur-access";
import { supabaseAdmin } from "@/lib/supabase/server";
import { analyseSecurityEvent } from "@/lib/ai/security-analysis";
export const runtime="nodejs";
export const dynamic="force-dynamic";
const UUID=/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
const reply=(data:unknown,status=200)=>NextResponse.json(data,{status,headers:{"Cache-Control":"no-store"}});
export async function POST(request:Request){
 try{
  const origin=request.headers.get("origin");
  if((origin&&origin!==new URL(request.url).origin)||request.headers.get("sec-fetch-site")==="cross-site")return reply({error:"Origine refusée."},403);
  const raw=await request.text();
  if(!raw||raw.length>1024)return reply({error:"Requête invalide."},400);
  let body:unknown;try{body=JSON.parse(raw);}catch{return reply({error:"JSON invalide."},400);}
  if(!body||typeof body!=="object"||Array.isArray(body))return reply({error:"Requête invalide."},400);
  const {eventId,pharmacyId}=body as Record<string,unknown>;
  if(typeof eventId!=="string"||!UUID.test(eventId)||typeof pharmacyId!=="string"||!UUID.test(pharmacyId))return reply({error:"Identifiants invalides."},400);
  const access=await loadPromoteurAccess();
  if(access.profile.role!=="promoteur"||!access.profile.actif||access.shouldShowAccessStatus||access.linksError||access.pharmaciesError)return reply({error:"Accès indisponible."},403);
  if(!(access.pharmacies??[]).some(p=>p.id===pharmacyId&&access.activeLinkIds.has(p.id)&&p.actif&&p.visible_recherche&&p.archivee_le===null))return reply({error:"Événement inaccessible."},404);
  const {data,error}=await supabaseAdmin().rpc("naxa_security_ai_context",{p_actor:access.profile.id,p_event:eventId,p_pharmacie:pharmacyId});
  if(error||!data)return reply({error:"Analyse indisponible."},503);
  if(data.status==="forbidden")return reply({error:"Événement inaccessible ou installation non validée."},403);
  if(data.status==="limited")return reply({error:"Limite d’analyses atteinte. Réessayez ultérieurement."},429);
  if(data.status!=="ok")return reply({error:"Contexte indisponible."},503);
  return reply(await analyseSecurityEvent(data));
 }catch{return reply({error:"Analyse indisponible."},503);}
}
