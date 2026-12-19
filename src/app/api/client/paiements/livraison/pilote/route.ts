import { NextRequest,NextResponse } from "next/server";
import { supabaseServer } from "@/lib/supabase/server";
import { deliveryPilotConfigured,pilotBody,pilotId,pilotTicket } from "@/lib/delivery-pilot-web";

export const dynamic="force-dynamic";
export const runtime="nodejs";
const json=(data:unknown,status=200)=>NextResponse.json(data,{status,headers:{"Cache-Control":"private, no-store"}});
async function call(action:string,reservationId:string|null,data:Record<string,unknown>){
  const sb=supabaseServer();
  const {data:session,error:authError}=await sb.auth.getUser();
  if(authError||!session.user) return json({error:"Connectez-vous pour consulter ce dossier."},401);
  // Use only the caller cookie JWT. The SQL bridge derives auth.uid() and checks the active role and site.
  const {data:result,error}=await sb.rpc("naxa_delivery_authorization_web_pilot",{p_action:action,p_reservation:reservationId,p_data:data});
  if(error){
    if(error.code==="42501")return json({error:"Dossier indisponible pour ce compte."},403);
    if(["22023","23505","55000"].includes(error.code))return json({error:"Demande expirée, déjà traitée ou modifiée. Actualisez le dossier."},409);
    return json({error:"Parcours de qualification indisponible."},503);
  }
  if(!result||typeof result!=="object"||Array.isArray(result))return json({error:"Réponse indisponible."},503);
  return json(result);
}
export async function GET(req:NextRequest){
  if(!deliveryPilotConfigured())return json({eligible:false});
  const q=req.nextUrl.searchParams;
  try {
    if(q.get("view")==="queue")return await call("queue",null,{});
    if(q.has("ticket")){const ticket=q.get("ticket");return pilotTicket(ticket)?await call("ticket",null,{ticket}):json({error:"Ticket invalide."},400);}
    const id=q.get("reservation");
    return pilotId(id)?await call("read",id,{}):json({error:"Dossier invalide."},400);
  }catch{return json({error:"Lecture indisponible."},503);}
}
export async function POST(req:NextRequest){
  if(!deliveryPilotConfigured())return json({error:"Actions pilote désactivées."},404);
  if(req.headers.get("origin")!==req.nextUrl.origin)return json({error:"Action non autorisée."},403);
  if(!req.headers.get("content-type")?.startsWith("application/json"))return json({error:"Format invalide."},415);
  try{
    const raw=await req.text();
    if(raw.length>3000)return json({error:"Demande trop longue."},413);
    const parsed=pilotBody(JSON.parse(raw));
    if(!parsed)return json({error:"Demande invalide."},400);
    return await call(parsed.action,parsed.reservationId,parsed.data);
  }catch{return json({error:"Demande indisponible."},400);}
}
