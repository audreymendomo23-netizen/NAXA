import type { SupabaseClient } from "@supabase/supabase-js";
import { isMedicationProduct } from "@/lib/universe-product-rules";

const idPattern=/^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;
export const catalogueStates=["draft","active","archived"] as const;
export type CatalogueState=(typeof catalogueStates)[number];

export async function setParapharmacyCatalogueState(sb:SupabaseClient, partnerId:string, productId:string, status:CatalogueState) {
  if(!idPattern.test(partnerId) || !idPattern.test(productId) || !catalogueStates.includes(status)) return "produit";
  const {data:product,error}=await sb.from("partner_products").select("id,universe_slug,name,brand,category,description")
    .eq("id",productId).eq("partner_id",partnerId).eq("universe_slug","parapharmacie").maybeSingle();
  if(error || product?.id!==productId) return "produit";
  if(status==="active") {
    if(isMedicationProduct(product)) return "produit";
    const [association,universe,flag]=await Promise.all([
      sb.from("partner_universes").select("enabled").eq("partner_id",partnerId).eq("universe_slug","parapharmacie").maybeSingle(),
      sb.from("universes").select("enabled").eq("slug","parapharmacie").maybeSingle(),
      sb.from("feature_flags").select("enabled").eq("flag_key","universe.parapharmacie").maybeSingle(),
    ]);
    if([association,universe,flag].some(item=>item.error || item.data?.enabled!==true)) return "univers";
  }
  const {data,error:writeError}=await sb.from("partner_products").update({status,updated_at:new Date().toISOString()})
    .eq("id",productId).eq("partner_id",partnerId).eq("universe_slug","parapharmacie").select("id,status").maybeSingle();
  return writeError || data?.id!==productId || data?.status!==status ? "produit" : null;
}
export function parseParapharmacyDraft(body:Record<string,unknown>) {
  const {name,brand,category,description,price_fcfa,unit_label,low_stock_threshold}=body;
  if(typeof name!=="string" || name.trim().length<2 || name.trim().length>180 ||
    typeof price_fcfa!=="number" || !Number.isSafeInteger(price_fcfa) || price_fcfa<0 || price_fcfa>999999999999 ||
    (low_stock_threshold!=null && (typeof low_stock_threshold!=="number" || !Number.isFinite(low_stock_threshold) ||
      low_stock_threshold<0 || low_stock_threshold>1000000))) return null;
  const values=[brand,category,description,unit_label],limits=[120,100,600,30];
  if(values.some((value,i)=>value!=null && (typeof value!=="string" || value.trim().length>limits[i]))) return null;
  const input={name:name.trim(),brand:typeof brand==="string"?brand.trim()||null:null,
    category:typeof category==="string"?category.trim()||"Autres":"Autres",
    description:typeof description==="string"?description.trim()||null:null};
  if(isMedicationProduct(input)) return null;
  return {...input,price_fcfa,low_stock_threshold:low_stock_threshold??3,unit_label:typeof unit_label==="string"?unit_label.trim()||"unité":"unité"};
}
