import { revalidatePath } from "next/cache";
import { authenticateSupabaseBearer } from "@/lib/supabase/bearer-auth";
import { refused, reply, uuid } from "@/lib/supabase/android-finance";
import { catalogueStates, parseParapharmacyDraft, setParapharmacyCatalogueState, type CatalogueState } from "@/lib/partner-catalogue-state";

export async function POST(request:Request) {
  try {
    const auth=await authenticateSupabaseBearer(request);
    if(!auth.ok) return refused(auth.status);
    const sb=auth.supabase;
    const selected=await sb.rpc("naxa_active_role_partner");
    if(selected.error || typeof selected.data!=="string" || !uuid.test(selected.data)) return refused();
    const id=selected.data;
    if(request.headers.get("content-type")?.split(";")[0].trim()!=="application/json") return refused(415);
    const raw=await request.text();
    if(raw.length>4096) return refused(413);
    let b;
    try { b=JSON.parse(raw) } catch { return refused(400) }
    if(!b || typeof b!=="object" || Array.isArray(b) || b.partner_id!==id) return refused();
    const isCreate=b.action==="create";
    const state=b.action==="state" && catalogueStates.includes(b.status) && typeof b.product_id==="string" && uuid.test(b.product_id);
    if(!isCreate && !state) return refused(400);
    const privilege=isCreate?"CREATE_PRODUCT":b.status==="archived"?"ARCHIVE_PRODUCT":"EDIT_PRODUCT";
    const [allowed,member]=await Promise.all([
      sb.rpc("naxa_can_partner",{p_privilege:privilege,p_partner_id:id}),
      sb.from("partner_members").select("partner_id,partners!inner(status,partner_type)")
        .eq("user_id",auth.user.id).eq("partner_id",id)
        .eq("partners.status","active").eq("partners.partner_type","parapharmacie").maybeSingle(),
    ]);
    if(allowed.error || allowed.data!==true || member.error || member.data?.partner_id!==id) return refused();
    let productId:string;
    if(isCreate) {
      if(Object.keys(b).some(key=>!["action","partner_id","name","brand","category","description","price_fcfa","low_stock_threshold","unit_label"].includes(key))) return refused(400);
      const draft=parseParapharmacyDraft(b);
      if(!draft) return refused(400);
      const association=await sb.from("partner_universes").select("enabled").eq("partner_id",id).eq("universe_slug","parapharmacie").maybeSingle();
      if(association.error || association.data?.enabled!==true) return refused(409);
      const result=await sb.from("partner_products").insert({
        ...draft,partner_id:id,universe_slug:"parapharmacie",stock_quantity:0,status:"draft",created_by:auth.user.id,
      }).select("id,partner_id,status").single();
      if(result.error || result.data?.partner_id!==id || result.data?.status!=="draft" || !uuid.test(result.data.id)) return refused(409);
      productId=result.data.id;
    } else {
      if(Object.keys(b).some(key=>!["action","partner_id","product_id","status"].includes(key))) return refused(400);
      productId=b.product_id;
      if(await setParapharmacyCatalogueState(sb,id,productId,b.status as CatalogueState)) return refused(409);
    }
    revalidatePath("/partenaire/catalogue");
    revalidatePath("/parapharmacie");
    return reply({ok:true,partner_id:id,product_id:productId,status:isCreate?"draft":b.status});
  } catch {return refused(503)}
}
