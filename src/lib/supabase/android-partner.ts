import type { SupabaseClient } from "@supabase/supabase-js";

// Only the selected paid workspace may supply the operator's membership.
export async function androidPartner(sb: SupabaseClient, user: string, role: string) {
  const {data:id,error} = await sb.rpc("naxa_active_role_partner");
  if (error) throw new Error("PARTNER_SCOPE_UNAVAILABLE");
  if (!id) return null;
  const {data:member,error:readError} = await sb.from("partner_members")
    .select("member_role,partner_id,partners!inner(id,status,partner_type)")
    .eq("user_id",user).eq("partner_id",id).eq("partners.status","active").maybeSingle();
  if (readError) throw new Error("PARTNER_SCOPE_UNAVAILABLE");
  const partner = Array.isArray(member?.partners) ? member.partners[0] : member?.partners;
  const type = partner?.partner_type;
  if (!member || !partner || member.partner_id !== id || partner.id !== id || partner.status !== "active" ||
      !["owner","manager","operator"].includes(member.member_role) ||
      !((type === "professionnel_domicile" && role === "prestations") ||
        (type === "parapharmacie" && role === "promoteur" && member.member_role === "owner"))) {
    return {denied:true} as const;
  }
  return {denied:false,id,type,role:member.member_role} as const;
}
