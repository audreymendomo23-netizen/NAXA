import { channel, finance, refused, reply, textField } from "@/lib/supabase/android-finance";

async function handle(request:Request) {
  return finance(request,"partner",async ({db,user,partner,body:b})=>{
    if (!partner) return refused();
    if (request.method==="PUT") {
      const name=textField(b.merchant_name), phone=textField(b.merchant_phone), code=textField(b.merchant_code);
      if (b.partner_id!==partner || !channel(b.canal) || name.length<2 || name.length>120 ||
          !/^\+?[0-9 ().-]{8,32}$/.test(phone) || !/^\d{8,15}$/.test(phone.replace(/\D/g,"")) ||
          !/^\d{6}$/.test(code) || typeof b.is_active!=="boolean") return refused(400);
      const saved=await db.rpc("naxa_save_merchant_payment_destination",{
        p_pharmacie_id:null,p_partner_id:partner,p_canal:b.canal,p_merchant_name:name,
        p_merchant_phone:phone,p_merchant_code:code,p_is_active:b.is_active,p_actor_id:user
      });
      if (saved.error) return refused(409);
    }
    const result=await db.from("naxa_merchant_payment_destinations")
      .select("partner_id,canal,merchant_name,merchant_phone,merchant_code,is_active").eq("partner_id",partner);
    return result.error ? refused(503) : reply({ok:true,partner_id:partner,destinations:result.data});
  });
}
export {handle as GET,handle as PUT};
