"use server";

import { revalidatePath } from "next/cache";
import { redirect } from "next/navigation";
import { requireAdminActive } from "@/lib/admin/require-admin-active";
import { supabaseAdmin } from "@/lib/supabase/server";
import { parsePartnerPosition, setPartnerAdminPosition } from "@/lib/admin/partner-position";

async function requireAdmin() {
  const { sb } = await requireAdminActive("/admin/promoteurs");
  return sb;
}

export async function validerDossierPartenaire(formData: FormData) {
  const sb = await requireAdmin();
  const id = String(formData.get("partner_id") ?? "").trim();
  if (!/^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i.test(id)) {
    redirect("/admin/promoteurs?erreur=dossier-partenaire");
  }
  const { error } = await sb.rpc("admin_valider_dossier_partenaire", { p_partner_id: id });
  if (error) {
    const message = (error.message ?? "").toLocaleLowerCase("fr");
    redirect("/admin/promoteurs/partenaires/" + id + "?erreur=" + (message.includes("univers inactif") ? "univers-inactif" : "validation"));
  }
  revalidatePath("/admin/promoteurs");
  revalidatePath("/admin/univers");
  redirect("/admin/promoteurs/partenaires/" + id + "?ok=validation");
}


export async function enregistrerPositionAdminPartenaire(formData: FormData) {
  const { user } = await requireAdminActive("/admin/promoteurs");
  const position = parsePartnerPosition(formData.get("partner_id"),formData.get("latitude"),formData.get("longitude"));
  if (!position) redirect("/admin/promoteurs?erreur=position");
  const { partnerId } = position;
  const { error } = await setPartnerAdminPosition(supabaseAdmin(),user.id,position);
  if (error) {
    console.error("[admin.partner.location] mise à jour refusée", { code: error.code, message: error.message });
    redirect("/admin/promoteurs/partenaires/" + partnerId + "?erreur=position");
  }

  revalidatePath("/admin/promoteurs/partenaires/" + partnerId);
  revalidatePath("/prestations");
  revalidatePath("/suivi");
  redirect("/admin/promoteurs/partenaires/" + partnerId + "?ok=position");
}
