import { finance, networks, refused, reply } from "@/lib/supabase/android-finance";

export async function GET(request:Request) {
  return finance(request,"promoteur",async ({db,user})=>{
    const result=await db.from("abonnement_promoteur_reglements")
      .select("id,promoteur_id,montant,canal,canal_autre,compte_payeur,reference,paye_le,numero_recu,identifiant_paiement,periode_du,periode_au,confirme_le,statut")
      .eq("promoteur_id",user).eq("statut","confirme").not("numero_recu","is",null)
      .order("confirme_le",{ascending:false}).limit(100);
    if (result.error) return refused(503);
    const network=(await networks(db,[user])).get(user);
    if (!network) return refused(409);
    return reply({promoteur_id:user,nom:network.promoteur_nom,pharmacies:network.pharmacies,recus:result.data});
  });
}
