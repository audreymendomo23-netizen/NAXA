import {channel,finance,refused,reply,textField} from "@/lib/supabase/android-finance";
const fields="canal,beneficiaire,reference_destination,instructions,actif,updated_at";

export async function GET(request:Request) {
  return finance(request,"admin",async ({db})=>{
    const rows=await db.from("naxa_payment_destinations").select(fields).in("canal",["mtn_momo","orange_money"]);
    return rows.error ? refused(503) : reply({items:rows.data});
  });
}

export async function POST(request:Request) {
  return finance(request,"admin",async ({db,user,body:b})=>{
    const name=textField(b.beneficiaire), ref=textField(b.reference_destination), notes=textField(b.instructions);
    if (!channel(b.canal) || typeof b.actif!=="boolean" || name.length<2 || name.length>160 ||
        ref.length<3 || ref.length>160 || typeof b.instructions!=="string" || notes.length>500 ||
        (b.expected_updated_at!==null && !textField(b.expected_updated_at))) return refused(400);
    const data={canal:b.canal,beneficiaire:name,reference_destination:ref,instructions:notes || null,
      actif:b.actif,updated_at:new Date().toISOString(),updated_by:user};
    const table=db.from("naxa_payment_destinations");
    const mutation=b.expected_updated_at===null ? table.insert(data)
      : table.update(data).eq("canal",b.canal).eq("updated_at",b.expected_updated_at);
    const saved=await mutation.select(fields).single();
    return saved.error || !saved.data ? refused(409) : reply(saved.data);
  });
}
