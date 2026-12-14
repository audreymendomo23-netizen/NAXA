import { queueConfirmedWelcome } from "@/lib/email/queue-welcome";
import { androidPartner } from "@/lib/supabase/android-partner";
import { NextResponse } from "next/server";
import { authenticateSupabaseBearer } from "@/lib/supabase/bearer-auth";
import { isFinalizedNaxaProfile } from "@/lib/auth/finalized-profile";

const NO_STORE_HEADERS = {
  "Cache-Control": "no-store, no-cache, must-revalidate",
  Pragma: "no-cache",
};

const PHARMACY_ROLE_CODES = new Set([
  "promoteur",
  "pharmacie",
  "caisse",
  "responsable",
  "comptable",
  "pharmacien",
  "gestionnaire_stock",
  "magasinier",
  "livreur",
]);

export const dynamic = "force-dynamic";
export const revalidate = 0;

/**
 * Native/API session bootstrap.
 *
 * Web and native channels share the same auth.uid()-scoped business-role and
 * pharmacy-scope resolvers. No direct read of protected active-role tables
 * and no service-role bypass are used.
 */
export async function GET(request: Request) {
  const auth = await authenticateSupabaseBearer(request);

  if (!auth.ok) {
    return NextResponse.json(
      { ok: false, code: auth.code },
      { status: auth.status, headers: NO_STORE_HEADERS }
    );
  }

  const { data: profile, error: profileError } = await auth.supabase
    .from("profiles")
    .select("id,role,actif,age_verified,username,first_name,last_name,phone,date_of_birth,consent_accepted_at")
    .eq("id", auth.user.id)
    .maybeSingle();

  if (profileError) {
    return NextResponse.json(
      { ok: false, code: "PROFILE_LOOKUP_UNAVAILABLE" },
      { status: 503, headers: NO_STORE_HEADERS }
    );
  }

  if (!profile || profile.actif !== true) {
    return NextResponse.json(
      { ok: false, code: "PROFILE_INACTIVE" },
      { status: 403, headers: NO_STORE_HEADERS }
    );
  }

  // A restored session must not bypass the eligibility checks of native login.
  // Client identity fields are required only for the client root profile; do
  // not impose the client onboarding fields on existing professional roots.
  if (!auth.user.email_confirmed_at || profile.age_verified !== true ||
      (profile.role === "client" && (!isFinalizedNaxaProfile(profile, auth.user) ||
        !profile.username || !profile.first_name || !profile.last_name || !profile.phone ||
        !profile.date_of_birth || !profile.consent_accepted_at))) {
    return NextResponse.json({ ok: false, code: "PROFILE_INCOMPLETE" },
      { status: 403, headers: NO_STORE_HEADERS });
  }

  // No argument is passed: the database default resolves auth.uid().
  const { data: resolvedRole, error: roleError } =
    await auth.supabase.rpc("naxa_business_function");

  if (roleError) {
    return NextResponse.json(
      { ok: false, code: "PROFILE_CONTEXT_UNAVAILABLE" },
      { status: 503, headers: NO_STORE_HEADERS }
    );
  }

  let activeRole =
    typeof resolvedRole === "string" && resolvedRole.trim()
      ? resolvedRole.trim()
      : "active_role_unresolved";
  let activeWorkspace = "unresolved";
  let activePharmacyId: string | null = null;
  let activePartnerId: string | null = null;
  let activePartnerType: string | null = null;
  let activeCenterId: string | null = null;

  if (profile.role === "admin" && activeRole === "admin") {
    activeWorkspace = "admin";
  } else if (profile.role === "client") {
    // exam_staff_assignments has an explicit self-read policy. Query only the
    // caller's own active assignments; the table is separate from pharmacy
    // staff assignments and its role keys must remain scoped to this domain.
    const [{ data: examAssignments, error: examError }, { data: memberships, error: membershipError }] =
      await Promise.all([
        auth.supabase
          .from("exam_staff_assignments")
          .select("id,center_id,role_key,active_role")
          .eq("user_id", auth.user.id)
          .eq("is_active", true)
          .is("revoked_at", null),
        auth.supabase
          .from("partner_members")
          .select("partner_id")
          .eq("user_id", auth.user.id),
      ]);

    if (examError || membershipError) {
      return NextResponse.json(
        { ok: false, code: "PROFILE_CONTEXT_UNAVAILABLE" },
        { status: 503, headers: NO_STORE_HEADERS }
      );
    }

    // A selected assignment is not an authorized workspace by itself. The
    // Centre staff provisioner can prepare assignments before the partner is
    // paid and opened. Read the corresponding centres with the caller's JWT:
    // RLS enforces public/staff/partner eligibility, including the narrow draft
    // director setup exception. Never let an inaccessible pending centre
    // override the independent Client or Pharmacy context.
    const selectedExamAssignments = (examAssignments ?? []).filter(
      (assignment) => assignment.active_role === true
    );
    let activeExamAssignments: typeof selectedExamAssignments = [];
    if (selectedExamAssignments.length > 0) {
      const centerIds = [...new Set(selectedExamAssignments.map((assignment) => assignment.center_id))];
      const { data: accessibleCenters, error: centerError } = await auth.supabase
        .from("exam_centers")
        .select("id,status")
        .in("id", centerIds);
      if (centerError) {
        return NextResponse.json(
          { ok: false, code: "PROFILE_CONTEXT_UNAVAILABLE" },
          { status: 503, headers: NO_STORE_HEADERS }
        );
      }
      const centerStatus = new Map((accessibleCenters ?? []).map((center) => [center.id, center.status]));
      activeExamAssignments = selectedExamAssignments.filter((assignment) => {
        const status = centerStatus.get(assignment.center_id);
        return status === "active" || (status === "draft" && assignment.role_key === "directeur");
      });
    }

    if (activeExamAssignments.length > 1) {
      // More than one active centre role conflicts with NAXA's single active
      // workspace rule. Do not pick the first database row arbitrarily.
      activeRole = "exam_scope_ambiguous";
    } else if (activeExamAssignments.length === 1) {
      if (activeRole !== "client" && activeRole !== "active_role_unresolved") {
        activeRole = "active_role_conflict";
      } else {
        const assignment = activeExamAssignments[0];
        activeRole = assignment.role_key;
        activeCenterId = assignment.center_id;
        activeWorkspace = "medical_exams";
      }
    } else if (activeRole === "client" && memberships?.length) {
      // Membership without selection never activates a professional workspace.
      activeRole = "partner_context_unresolved";
    }
  }

  if (activeWorkspace === "unresolved" && !["admin", "client", "livreur", "active_role_conflict",
      "active_role_unresolved", "exam_scope_ambiguous", "partner_context_unresolved"].includes(activeRole)) {
    try {
      const partner = await androidPartner(auth.supabase, auth.user.id, activeRole);
      if (partner?.denied) activeRole = "partner_context_unresolved";
      else if (partner) {
        activePartnerId = partner.id;
        activePartnerType = partner.type;
        activeRole = partner.role;
        activeWorkspace = "partner";
      }
    } catch {
      return NextResponse.json({ok:false,code:"PROFILE_CONTEXT_UNAVAILABLE"}, {status:503,headers:NO_STORE_HEADERS});
    }
  }

  if (activeWorkspace === "unresolved") {
    if (activeRole === "client" && profile.role === "client") {
      activeWorkspace = "client";
    } else if (activeRole === "livreur") {
      activeWorkspace = "livreur";
    } else if (PHARMACY_ROLE_CODES.has(activeRole)) {
      activeWorkspace = "pharmacy";
    }
  }

  if ((activeWorkspace === "pharmacy" || activeWorkspace === "livreur") && activeRole !== "promoteur") {
    const { data: pharmacyId, error: pharmacyScopeError } =
      await auth.supabase.rpc("naxa_active_role_pharmacy");
    if (pharmacyScopeError) {
      return NextResponse.json(
        { ok: false, code: "PROFILE_CONTEXT_UNAVAILABLE" },
        { status: 503, headers: NO_STORE_HEADERS }
      );
    }
    if (typeof pharmacyId !== "string" || !pharmacyId) {
      return NextResponse.json(
        { ok: false, code: "PHARMACY_SCOPE_UNRESOLVED" },
        { status: 403, headers: NO_STORE_HEADERS }
      );
    }
    activePharmacyId = pharmacyId;
  }

  // Verified bearer user, recent confirmation only; durable server-side idempotency.
  if (profile.age_verified === true) await queueConfirmedWelcome(auth.user);

  return NextResponse.json(
    {
      ok: true,
      apiVersion: "v1",
      user: { id: auth.user.id },
      profile: {
        role: profile.role,
        activeRole,
        activeWorkspace,
        activePharmacyId,
        activePartnerId,
        activePartnerType,
        activeCenterId,
        active: true,
        ageVerified: profile.age_verified === true,
      },
    },
    { status: 200, headers: NO_STORE_HEADERS }
  );
}
