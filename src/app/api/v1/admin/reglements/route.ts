import {finance,networks,refused,reply,textField,uuid} from "@/lib/supabase/android-finance";
const table="abonnement_promoteur_reglements";
const fields="id,promoteur_id,montant,canal,compte_payeur,reference,paye_le,statut,numero_recu,destination_snapshot,motif_contestation,updated_at";

export async function GET(request:Request) {
  return finance(request,"admin",async ({db})=>{
    const [pending,history]=await Promise.all([
      db.from(table).select(fields).eq("statut","en_attente").order("created_at",{ascending:true}).limit(100),
      db.from(table).select(fields).in("statut",["confirme","conteste"]).order("created_at",{ascending:false}).limit(50)
    ]);
    if (pending.error || history.error) return refused(503);
    const rows=pending.data.concat(history.data);
    const names=await networks(db,[...new Set(rows.map(r=>r.promoteur_id))]);
    return reply({items:rows.map(r=>({...r,...names.get(r.promoteur_id)}))});
  });
}

export async function POST(request:Request) {
  return finance(request,"admin",async ({db,user,body:b})=>{
    const id=textField(b.reglement_id),reason=textField(b.motif),confirm=b.decision==="confirme";
    if (!uuid.test(id) || !textField(b.expected_updated_at) || typeof b.motif!=="string" ||
        (confirm ? b.preuve_verifiee!==true || reason!=="" :
         b.decision!=="conteste" || b.preuve_verifiee!==false || reason.length<5 || reason.length>500)) return refused(400);
    const current=await db.from(table).select(fields).eq("id",id).eq("statut","en_attente")
      .eq("updated_at",b.expected_updated_at).single();
    if (current.error || !current.data) return refused(409);
    const row=current.data;
    if (confirm && (!(row.montant>0) || !row.paye_le || !textField(row.reference) || !textField(row.compte_payeur) ||
        !row.canal || !(await networks(db,[row.promoteur_id])).has(row.promoteur_id))) return refused(409);
    const args={p_reglement:id,p_admin:user};
    const result=confirm ? await db.rpc("admin_confirmer_reglement_promoteur",args)
      : await db.rpc("admin_refuser_reglement_promoteur",{...args,p_motif:reason});
    if (result.error) return refused(409);
    const saved=await db.from(table).update({verification_status:confirm?"confirmed_admin":"invalid",
      updated_at:new Date().toISOString()}).eq("id",id).eq("statut",b.decision).select("id,statut").single();
    return saved.error || !saved.data ? refused(503) : reply(saved.data);
  });
}
