// Same selected-role authority for stock pages and server actions.
import { supabaseServer } from "@/lib/supabase/server";
import { redirect } from "next/navigation";

export async function loadStockWorkflowScope(retour: string) {
 const sb=supabaseServer();
 const {data:auth}=await sb.auth.getUser();
 if(!auth.user) redirect("/connexion?retour="+encodeURIComponent(retour));
 const [profile,role,pharmacy]=await Promise.all([
  sb.from("profiles").select("actif").eq("id",auth.user.id).maybeSingle(),
  sb.rpc("naxa_business_function"),sb.rpc("naxa_active_role_pharmacy"),
 ]);
 if(profile.error||profile.data?.actif!==true||role.error||pharmacy.error||
    typeof role.data!=="string"||!["admin","promoteur","pharmacien","pharmacien_assistant","responsable","gestionnaire_stock","magasinier"].includes(role.data)) redirect("/");
 let ids:string[]=[];
 if(role.data==="admin"||role.data==="promoteur"){
  const result=await sb.rpc("my_pharmacies");
  if(!result.error&&Array.isArray(result.data))ids=result.data.filter((id):id is string=>typeof id==="string"&&id.length>0);
 }else if(typeof pharmacy.data==="string"&&pharmacy.data)ids=[pharmacy.data];
 return {sb,uid:auth.user.id,ids:[...new Set(ids)]};
}
