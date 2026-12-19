import { NextResponse } from "next/server";
import { supabaseAdmin } from "@/lib/supabase/server";
import { authenticateSupabaseBearer } from "@/lib/supabase/bearer-auth";

export const dynamic = "force-dynamic";

const reply = (result: string, status = 400) =>
  NextResponse.json({result}, {status, headers: {"Cache-Control": "no-store"}});

export async function POST(request: Request) {
  const auth = await authenticateSupabaseBearer(request);
  if (!auth.ok) return reply(auth.code, auth.status);
  const sb = auth.supabase;
  const { data: profile, error: profileError } = await sb.from("profiles")
    .select("id,actif,pharmacie_id").eq("id", auth.user.id).single();
  if (profileError || !profile || profile.actif !== true) {
    return reply("acces_refuse", 403);
  }
  const [role, office] = await Promise.all([
    sb.rpc("naxa_business_function"),
    sb.rpc("naxa_active_role_pharmacy"),
  ]);
  if (role.error || office.error || role.data !== "comptable" ||
      typeof office.data !== "string" || office.data !== profile.pharmacie_id || !/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(office.data)) return reply("acces_refuse", 403);
  const pharmacieId = office.data;
  const [scope, permission] = await Promise.all([
    sb.rpc("compta_scope_autorise", { p_pharmacie: pharmacieId }),
    sb.rpc("naxa_can", { p_privilege: "MANAGE_ACCOUNTING", p_pharmacie: pharmacieId, p_target: null }),
  ]);
  if (scope.error || permission.error || scope.data !== true || permission.data !== true) return reply("acces_refuse", 403);

  let form: FormData;
  try {
    form = await request.formData();
  } catch {
    return reply("formulaire_invalide");
  }
  // The requested office must match the server-resolved membership.
  if (form.get("pharmacie_id") !== pharmacieId) return reply("acces_refuse", 403);
  const action = String(form.get("action") ?? "");
  const periode = String(form.get("periode") ?? "");
  const admin = supabaseAdmin();

  if (action === "ouvrir") {
    const debut = String(form.get("date_debut") ?? "");
    const fin = String(form.get("date_fin") ?? "");
    const validIsoDate = (value: string) => /^\d{4}-\d{2}-\d{2}$/.test(value)
      && !Number.isNaN(new Date(value + "T00:00:00Z").getTime())
      && new Date(value + "T00:00:00Z").toISOString().slice(0, 10) === value;
    if (!validIsoDate(debut) || !validIsoDate(fin) || debut > fin) {
      return reply("dates_periode_invalides");
    }
    const { error } = await admin.rpc("compta_ouvrir_periode", {
      p_pharmacie: pharmacieId,
      p_date_debut: debut,
      p_date_fin: fin,
      p_acteur: auth.user.id,
    });
    if (error) {
      const overlap = /chevauche/i.test(error.message ?? "");
      return reply(overlap ? "chevauchement_periode" : "ouverture_refusee");
    }
    return reply("periode_ouverte", 200);
  }

  if (!/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(periode)) return reply("periode_invalide");
  if (action === "controle") {
    const code = String(form.get("controle_code") ?? "");
    const statut = String(form.get("statut") ?? "");
    const reference = String(form.get("reference_preuve") ?? "").trim();
    const motif = String(form.get("motif") ?? "").trim();
    const codes = ["dotations", "paie", "tva", "stock", "rapprochements", "regularisations", "a_nouveaux"];
    if (!codes.includes(code) || !["a_controler", "valide", "non_applicable"].includes(statut)) {
      return reply("controle_invalide");
    }
    if ((statut === "valide" && !reference) || (statut === "non_applicable" && !motif)
        || reference.length > 200 || motif.length > 500) return reply("preuve_invalide");
    const { error } = await admin.rpc("compta_enregistrer_controle_cloture", {
      p_pharmacie: pharmacieId,
      p_periode: periode,
      p_controle_code: code,
      p_statut: statut,
      p_reference_preuve: reference || null,
      p_motif: motif || null,
      p_acteur: auth.user.id,
    });
    return error ? reply("enregistrement_refuse", 409) : reply("controle_enregistre", 200);
  }

  if (action === "cloturer") {
    const { error } = await admin.rpc("compta_cloturer_periode", {
      p_pharmacie: pharmacieId,
      p_periode: periode,
      p_acteur: auth.user.id,
    });
    return error ? reply("cloture_refusee", 409) : reply("periode_cloturee", 200);
  }

  return reply("action_inconnue");
}
