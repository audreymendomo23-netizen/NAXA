import { finance, refused, reply } from "@/lib/supabase/android-finance";
import { parsePartnerPosition, setPartnerAdminPosition } from "@/lib/admin/partner-position";

export async function POST(request:Request) {
  return finance(request,"admin",async ({db,user,body})=>{
    if(Object.keys(body).some(key=>!["partner_id","latitude","longitude"].includes(key))) return refused(400);
    const position=parsePartnerPosition(body.partner_id,body.latitude,body.longitude);
    if(!position) return refused(400);
    const { error }=await setPartnerAdminPosition(db,user,position);
    if(error) return refused(409);
    const { data,error:readError }=await db.from("partners").select("id,partner_type,latitude,longitude")
      .eq("id",position.partnerId).eq("partner_type","professionnel_domicile").single();
    if(readError || !data || data.id!==position.partnerId || data.latitude==null || data.longitude==null ||
        Number(data.latitude)!==position.latitude || Number(data.longitude)!==position.longitude) return refused(503);
    return reply({ok:true,partner_id:data.id});
  });
}
