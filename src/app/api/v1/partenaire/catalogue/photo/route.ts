import {revalidatePath} from "next/cache";
import {authenticateSupabaseBearer} from "@/lib/supabase/bearer-auth";
import {refused,reply,uuid} from "@/lib/supabase/android-finance";

const bucket="partner-catalogue-photos";
function belongs(path:string|null,partner:string,product:string) {
  const prefix=partner+"/"+product+"/";
  return !!path && path.startsWith(prefix) && path.endsWith(".webp") && uuid.test(path.slice(prefix.length,-5));
}
function source(value:unknown):string|null {
  if(typeof value!=="string" || value.trim().length>1000) return null;
  try {const input=value.trim();return new URL(input).protocol==="https:"?input:null} catch {return null}
}

export async function POST(request:Request) {
  try {
    const auth=await authenticateSupabaseBearer(request);
    if(!auth.ok) return refused(auth.status);
    const sb=auth.supabase;
    const params=new URL(request.url).searchParams;
    const partner=params.get("partner_id"),product=params.get("product_id");
    if(!partner || !product || !uuid.test(partner) || !uuid.test(product)) return refused(400);
    const selected=await sb.rpc("naxa_active_role_partner");
    if(selected.error || selected.data!==partner) return refused();
    const [allowed,member,association,read]=await Promise.all([
      sb.rpc("naxa_can_partner",{p_privilege:"EDIT_PRODUCT",p_partner_id:partner}),
      sb.from("partner_members").select("partner_id,partners!inner(status,partner_type)")
        .eq("user_id",auth.user.id).eq("partner_id",partner).eq("partners.status","active")
        .eq("partners.partner_type","parapharmacie").maybeSingle(),
      sb.from("partner_universes").select("enabled").eq("partner_id",partner).eq("universe_slug","parapharmacie").maybeSingle(),
      sb.from("partner_products").select("id,status,photo_path").eq("id",product).eq("partner_id",partner)
        .eq("universe_slug","parapharmacie").maybeSingle(),
    ]);
    if(allowed.error || allowed.data!==true || member.error || member.data?.partner_id!==partner ||
      association.error || association.data?.enabled!==true || read.error || read.data?.id!==product) return refused();
    const appStorage=sb.storage.from(bucket);
    let newPath:string|null=null;
    if(params.get("action")==="remove") {
      if(request.body) {
        const reader=request.body.getReader();
        try { const {done,value}=await reader.read(); if(!done && value.byteLength>0) return refused(400) }
        finally { await reader.cancel().catch(()=>undefined);reader.releaseLock(); }
      }
      const result=await sb.rpc("partner_unlink_catalogue_photo",{p_partner_id:partner,p_product_id:product});
      if(result.error || result.data!==true) return refused(409);
    } else if(params.get("action")==="attach") {
      if(read.data.status==="archived" || !request.body || request.headers.get("content-type")?.split(";")[0].trim()!=="application/json") return refused(400);
      const reader=request.body.getReader();
      const decoder=new TextDecoder("utf-8",{fatal:true});let raw="",size=0;
      try {
        for(;;) {
          const {done,value}=await reader.read();if(done)break;
          size+=value.byteLength;
          if(size>2_800_000){await reader.cancel();return refused(413)}
          raw+=decoder.decode(value,{stream:true});
        }
        raw+=decoder.decode();
      } catch {return refused(400)}
      finally {reader.releaseLock()}
      let body;
      try {body=JSON.parse(raw)} catch {return refused(400)}
      if(!body || typeof body!=="object" || Array.isArray(body) ||
        Object.keys(body).some(key=>!["webp","source_url","licence","rights_confirmed"].includes(key))) return refused(400);
      const sourceUrl=source(body.source_url), licence=typeof body.licence==="string"?body.licence.trim():"";
      if(!sourceUrl || licence.length<5 || licence.length>500 || body.rights_confirmed!==true ||
        typeof body.webp!=="string" || !/^[A-Za-z0-9+/]+={0,2}$/.test(body.webp)) return refused(400);
      let image;
      try {image=Uint8Array.from(atob(body.webp),c=>c.charCodeAt(0))} catch {return refused(400)}
      if(image.byteLength<20 || image.byteLength>2*1024*1024 ||
        String.fromCharCode(...image.subarray(0,4))!=="RIFF" ||
        String.fromCharCode(...image.subarray(8,12))!=="WEBP" ||
        new DataView(image.buffer,image.byteOffset,image.byteLength).getUint32(4,true)!==image.byteLength-8) return refused(400);
      newPath=partner+"/"+product+"/"+crypto.randomUUID()+".webp";
      const uploaded=await appStorage.upload(newPath,image,{contentType:"image/webp",upsert:false});
      if(uploaded.error) return refused(409);
      const result=await sb.rpc("partner_link_catalogue_photo",{
        p_partner_id:partner,p_product_id:product,p_photo_path:newPath,p_photo_url:appStorage.getPublicUrl(newPath).data.publicUrl,
        p_source_url:sourceUrl,p_licence:licence,
      });
      if(result.error || result.data!==true) {
        const state=await sb.from("partner_products").select("photo_path").eq("id",product).eq("partner_id",partner).maybeSingle();
        if(!state.error && state.data && state.data.photo_path!==newPath) await appStorage.remove([newPath]).catch(()=>undefined);
        return refused(409);
      }
    } else return refused(400);
    const final=await sb.from("partner_products").select("id,photo_path").eq("id",product).eq("partner_id",partner).maybeSingle();
    if(final.error || final.data?.id!==product || final.data.photo_path!==newPath) return refused(503);
    if(read.data.photo_path && read.data.photo_path!==newPath && belongs(read.data.photo_path,partner,product))
      await appStorage.remove([read.data.photo_path]).catch(()=>undefined);
    revalidatePath("/partenaire/catalogue");
    revalidatePath("/parapharmacie");
    return reply({ok:true,partner_id:partner,product_id:product,attached:newPath!==null});
  } catch {return refused(503)}
}
