import "server-only";
import { supabaseAdmin } from "@/lib/supabase/server";
import { isFinalizedNaxaProfile } from "./finalized-profile";
import { recoveryIdentity } from "./recovery-identity";

/** Resolve a finalized existing account only inside an already authorized
 * provisioner. Never return the email mapping to the browser; the caller still
 * uses its original caller-scoped business RPC to authorize the assignment.
 */
export function normalizeProfessionalTarget(value:string):string|null{
  return recoveryIdentity(value.includes("@")?{email:value}:{username:value});
}
export async function resolveProfessionalTarget(db:ReturnType<typeof supabaseAdmin>,input:string){
  const identity=normalizeProfessionalTarget(input);
  if(!identity)return null;
  let targetId:string|undefined;
  if(identity.includes("@")){
    for(let page=1;page<=100;page++){
      const {data,error}=await db.auth.admin.listUsers({page,perPage:1000});
      if(error)throw Error("PROFESSIONAL_TARGET_UNAVAILABLE");
      const user=data.users.find(u=>u.email?.trim().toLowerCase()===identity);
      if(user){targetId=user.id;break;}
      if(data.users.length<1000)break;
    }
  }else{
    const {data,error}=await db.from("profiles").select("id").eq("username",identity).maybeSingle();
    if(error)throw Error("PROFESSIONAL_TARGET_UNAVAILABLE");
    targetId=data?.id;
  }
  if(!targetId)return null;
  const [{data:profile,error:profileError},{data:auth,error:authError}]=await Promise.all([
    db.from("profiles").select("id,username,actif,first_name,last_name,phone,date_of_birth,age_verified,consent_accepted_at")
      .eq("id",targetId).maybeSingle(),
    db.auth.admin.getUserById(targetId)
  ]);
  if(profileError||authError)throw Error("PROFESSIONAL_TARGET_UNAVAILABLE");
  if(!profile||profile.actif!==true||profile.age_verified!==true||!profile.first_name||!profile.last_name||
    !profile.phone||!profile.date_of_birth||!profile.consent_accepted_at||!profile.username||
    !isFinalizedNaxaProfile(profile,auth.user))return null;
  if(identity.includes("@")&&auth.user?.email?.trim().toLowerCase()!==identity)return null;
  return profile;
}
