import { revalidatePath } from "next/cache";
import { finance, refused, reply, uuid } from "@/lib/supabase/android-finance";
import { authenticateSupabaseBearer } from "@/lib/supabase/bearer-auth";
import { setPartnerUniverse } from "@/lib/admin/partner-universe";

export async function POST(request:Request) {
  return finance(request,"admin",async ({user,body})=>{
    const {partner_id,universe_slug,enabled}=body;
    if(Object.keys(body).some(key=>!["partner_id","universe_slug","enabled"].includes(key)) ||
       typeof partner_id!=="string" || !uuid.test(partner_id) || typeof universe_slug!=="string" ||
       typeof enabled!=="boolean") return refused(400);
    const auth=await authenticateSupabaseBearer(request);
    if(!auth.ok) return refused(auth.status);
    if(auth.user.id!==user) return refused();
    const error=await setPartnerUniverse(auth.supabase,user,partner_id,universe_slug,enabled);
    if(error) return refused(error==="parametres"?400:error==="schema"||error==="association_verification"||error==="journal"?503:409);
    revalidatePath("/admin/univers");
    revalidatePath("/"+universe_slug);
    return reply({ok:true,partner_id,universe_slug,enabled});
  });
}
