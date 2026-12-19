import {revalidatePath} from "next/cache";
import {authenticateSupabaseBearer} from "@/lib/supabase/bearer-auth";
import {refused,reply,uuid} from "@/lib/supabase/android-finance";
import {parsePartnerCatalogueCsv} from "@/lib/partner-catalogue-csv";

export async function POST(request:Request) {
  try {
    const auth=await authenticateSupabaseBearer(request);
    if(!auth.ok) return refused(auth.status);
    const sb=auth.supabase;
    const partner=new URL(request.url).searchParams.get("partner_id");
    if(!partner || !uuid.test(partner)) return refused(400);
    const active=await sb.rpc("naxa_active_role_partner");
    if(active.error || active.data!==partner) return refused();
    const [allowed,member,association]=await Promise.all([
      sb.rpc("naxa_can_partner",{p_privilege:"IMPORT_PRODUCTS",p_partner_id:partner}),
      sb.from("partner_members").select("partner_id,partners!inner(status,partner_type)")
        .eq("user_id",auth.user.id).eq("partner_id",partner).eq("partners.status","active")
        .eq("partners.partner_type","parapharmacie").maybeSingle(),
      sb.from("partner_universes").select("enabled").eq("partner_id",partner)
        .eq("universe_slug","parapharmacie").maybeSingle(),
    ]);
    if(allowed.error || allowed.data!==true || member.error || member.data?.partner_id!==partner ||
      association.error || association.data?.enabled!==true) return refused();
    if(request.headers.get("content-type")?.split(";")[0].trim()!=="text/csv") return refused(415);
    if(!request.body || Number(request.headers.get("content-length"))>2000000) return refused(413);
    const stream=request.body.getReader();
    const decoder=new TextDecoder("utf-8",{fatal:true});
    let bytes=0, csv="";
    try {
      for (;;) {
        const {done,value}=await stream.read(); if(done) break;
        bytes+=value.byteLength;
        if(bytes>2000000){await stream.cancel();return refused(413)}
        csv+=decoder.decode(value,{stream:true});
      }
      csv+=decoder.decode();
    } catch {return refused(400)}
    finally {stream.releaseLock()}
    const parsed=parsePartnerCatalogueCsv(csv,"parapharmacie");
    if(!parsed.payload) return refused(400);
    const result=await sb.rpc("partner_import_universe_products",{
      p_partner_id:partner,p_universe_slug:"parapharmacie",p_rows:parsed.payload,
    });
    if(result.error || result.data!==parsed.payload.length) return refused(409);
    revalidatePath("/partenaire/catalogue");
    revalidatePath("/parapharmacie");
    return reply({ok:true,partner_id:partner,imported:result.data});
  } catch {return refused(503)}
}
