import {NextResponse} from "next/server";
import {authenticateSupabaseBearer} from "@/lib/supabase/bearer-auth";
import {supabaseAdmin} from "@/lib/supabase/server";
import {summarizeFiscalEvidence} from "@/lib/fiscal/engine";
export const dynamic="force-dynamic";
const response=(body:unknown,status=200)=>NextResponse.json(body,{status,headers:{"Cache-Control":"private, no-store"}});
const uuid=/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
// Existing administrative document metadata, not the original file or an inferred NIU.
export async function GET(request:Request){
 try{
  const auth=await authenticateSupabaseBearer(request);
  if(!auth.ok)return response({code:auth.code},auth.status);
  const pharmacy=new URL(request.url).searchParams.get("pharmacy");
  if(!pharmacy||!uuid.test(pharmacy))return response({code:"REQUEST_INVALID"},400);
  const sb=auth.supabase,actor=auth.user.id;
  const {data:profile,error:p}=await sb.from("profiles").select("actif,age_verified").eq("id",actor).maybeSingle();
  if(p||profile?.actif!==true||profile.age_verified!==true||!auth.user.email_confirmed_at)return response({code:"ACCESS_DENIED"},403);
  async function allowed(){
    const {data:role,error}=await sb.rpc("naxa_business_function");
    if(error)return false;
    if(role==="promoteur"){
      const {data,error:e}=await sb.rpc("my_pharmacies");
      return !e&&Array.isArray(data)&&data.includes(pharmacy);
    }
    if(role!=="comptable")return false;
    const {data:active,error:a}=await sb.rpc("naxa_active_role_pharmacy");
    const {data:granted,error:b}=await sb.rpc("compta_scope_autorise",{p_pharmacie:pharmacy});
    return !a&&!b&&active===pharmacy&&granted===true;
  }
  if(!await allowed())return response({code:"ACCESS_DENIED"},403);
  // Existing source is admin-only by RLS. Narrow server adapter after role/scope checks;
  // no original, CNI, file path, NIU value or third-party data returned.
  const db=supabaseAdmin();
  const {data:docs,error}=await db.from("pharmacie_documents").select("id,type_document,statut_validation,recu_le,valide_le,version").eq("pharmacie_id",pharmacy).in("type_document",["existence_legale","registre_commerce","niu","attestation_non_redevance","plan_localisation"]).order("recu_le",{ascending:false}).limit(101);
  if(error||!Array.isArray(docs))return response({code:"FISCAL_SOURCE_UNAVAILABLE"},503);
  if(!await allowed())return response({code:"ACCESS_DENIED"},403);
  const summary=summarizeFiscalEvidence(docs,docs.length<=100);
  return response({pharmacy,documents:docs.slice(0,100),mode:"existing_document_metadata",...summary});
 }catch{return response({code:"FISCAL_SOURCE_UNAVAILABLE"},503)}
}
