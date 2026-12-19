import { redirect } from "next/navigation";
import { supabaseServer } from "@/lib/supabase/server";
import { ComptableDsfWorkspace } from "@/components/pharmacie/ComptableDsfWorkspace";
export const dynamic="force-dynamic";
export default async function ComptableDsfPage() {
  const sb=supabaseServer();
  const {data}=await sb.auth.getUser();
  if(!data.user) redirect("/connexion?retour=/pharmacie/comptable/dsf");
  const [current,role,profile]=await Promise.all([
    sb.rpc("naxa_active_role_pharmacy"),sb.rpc("naxa_business_function"),
    sb.from("profiles").select("actif,age_verified").eq("id",data.user.id).maybeSingle(),
  ]);
  if(current.error || role.error || profile.error || typeof current.data!=="string" ||
    role.data!=="comptable" || profile.data?.actif!==true || profile.data?.age_verified!==true ||
    !data.user.email_confirmed_at) redirect("/pharmacie");
  const permitted=await sb.rpc("compta_scope_autorise",{p_pharmacie:current.data});
  if(permitted.error || permitted.data!==true) redirect("/pharmacie");
  return <ComptableDsfWorkspace key={data.user.id+":"+current.data} pharmacy={current.data}/>;
}
