import { supabaseAdmin } from "@/lib/supabase/server";
import type { SupabaseClient } from "@supabase/supabase-js";

/**
 * Resolve the professional workspace through the verified caller's current
 * business function, never a client-supplied role or pharmacy ID.
 * Legacy pharmacy accounts retain access; an assigned cashier can enroll
 * only in the active pharmacy where that cashier is already authorized.
 * Device ownership, token and explicit SMS consent are checked by callers.
 */
export async function resolvePaymentPharmacyReader(
  userDb: SupabaseClient, userId: string
): Promise<string | null> {
  const db = supabaseAdmin();
  const [role, profile] = await Promise.all([
    userDb.rpc("naxa_business_function"),
    db.from("profiles").select("role,actif,pharmacie_id").eq("id", userId).maybeSingle(),
  ]);
  if (role.error || profile.error) throw new Error("Professional scope unavailable");
  if (!profile.data?.actif) return null;
  let pharmacyId: string | null = null;
  if (role.data === "pharmacie" && profile.data.role === "pharmacie") {
    pharmacyId = profile.data.pharmacie_id ?? null;
  } else if (role.data === "caisse") {
    const active = await db.from("naxa_profile_active_roles")
      .select("pharmacie_id").eq("profile_id", userId).eq("role_code", "caisse").maybeSingle();
    if (active.error) throw new Error("Active workspace unavailable");
    pharmacyId = active.data?.pharmacie_id ?? null;
    if (!pharmacyId) return null;
    const now = new Date().toISOString();
    const assignment = await db.from("naxa_professional_assignments").select("id")
      .eq("profile_id", userId).eq("pharmacie_id", pharmacyId).eq("role_code", "caisse")
      .eq("statut", "active").lte("commence_at", now)
      .or("expire_at.is.null,expire_at.gt." + now).limit(1).maybeSingle();
    if (assignment.error) throw new Error("Professional assignment unavailable");
    if (!assignment.data) return null;
  }
  if (!pharmacyId) return null;
  const pharmacy = await db.from("pharmacies").select("id").eq("id", pharmacyId)
    .eq("actif", true).is("archivee_le", null).maybeSingle();
  if (pharmacy.error) throw new Error("Pharmacy unavailable");
  return pharmacy.data?.id ?? null;
}
