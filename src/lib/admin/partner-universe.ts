import type { SupabaseClient } from "@supabase/supabase-js";
const uuid = /^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;

const slugs = ["parapharmacie", "bebe-maman", "examens", "suivi", "prestations", "aide"];

export async function setPartnerUniverse(sb:SupabaseClient, actor:string, partnerId:string, universe:string, enabled:boolean) {
  if (!uuid.test(partnerId) || !slugs.includes(universe) || (universe === "suivi" && enabled)) return "parametres" as const;
  if (universe === "bebe-maman" && enabled) return "service_pharmacie" as const;
  const { data: partner, error: partnerError } = await sb.from("partners").select("status").eq("id", partnerId).maybeSingle();
  if (partnerError || !partner) return "schema" as const;
  if (enabled && partner.status !== "active") return "partenaire_inactif" as const;

  // Contrôle de cohérence : une association ne doit pas être ouverte si
  // l'univers lui-même ou son drapeau fonctionnel est désactivé.
  if (enabled) {
    const [{ data: universeRow, error: universeError }, { data: feature, error: featureError }] = await Promise.all([
      sb.from("universes").select("enabled").eq("slug", universe).maybeSingle(),
      universe === "aide"
        ? Promise.resolve({ data: null, error: null })
        : sb.from("feature_flags").select("enabled").eq("flag_key", "universe." + universe).maybeSingle(),
    ]);
    if (universeError || featureError || !universeRow) return "schema" as const;
    if (!universeRow.enabled || (universe !== "aide" && !feature?.enabled)) {
      return "univers_inactif" as const;
    }
  }

  const { error } = await sb.rpc("admin_set_partner_universe", {
    p_partner_id: partnerId, p_universe_slug: universe, p_enabled: enabled,
  });
  if (error) return "association" as const;

  const { data: association, error: associationError } = await sb
    .from("partner_universes")
    .select("enabled")
    .eq("partner_id", partnerId)
    .eq("universe_slug", universe)
    .maybeSingle();
  if (associationError || !association || association.enabled !== enabled) {
    return "association_verification" as const;
  }

  const { error: journalError } = await sb.from("audit_log").insert({
    actor_id: actor,
    action: "partner.universe_association_changed",
    entity_type: "partner",
    entity_id: partnerId,
    metadata: { universe_slug: universe, enabled, verified: true },
  });
  if (journalError) return "journal" as const;
  return null;
}
