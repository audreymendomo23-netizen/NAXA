import type { SupabaseClient } from "@supabase/supabase-js";

// Exception limitée aux pages de préparation, jamais aux routes publiques.
export function isExamDraftSetupPath(path: string): boolean {
  return path === "/centre-examens" || path === "/centre-examens/personnel";
}

// Le client Supabase doit être celui du titulaire authentifié, jamais service_role.
// Le SELECT RLS d'un centre draft exige notamment private.exam_has_capability(id,'staff_manage').
export async function hasExamDraftSetupAccess(sb: SupabaseClient, userId: string, requestedCenter: string | null): Promise<boolean> {
  try {
    const { data: assignments, error: assignmentError } = await sb.from("exam_staff_assignments")
      .select("center_id,role_key").eq("user_id", userId)
      .eq("is_active", true).eq("active_role", true).is("revoked_at", null);
    if (assignmentError || !assignments?.length) return false;
    const selected = requestedCenter ? assignments.filter(row => row.center_id === requestedCenter) : assignments;
    if (selected.length !== 1 || selected[0].role_key !== "directeur") return false;
    const { data: center, error: centerError } = await sb.from("exam_centers")
      .select("id,status").eq("id", selected[0].center_id).eq("status", "draft").maybeSingle();
    return !centerError && center?.id === selected[0].center_id && center?.status === "draft";
  } catch { return false; }
}

export function examCenterStatusAllows(status: string | null | undefined, role: string, capabilities: readonly string[]): boolean {
  return status === "active" || (status === "draft" && role === "directeur" &&
    capabilities.length > 0 && capabilities.every(capability => capability === "staff_manage"));
}
