import { randomBytes, randomUUID } from "node:crypto";
import { professionalActivationAvailable, issueSupportActivation } from "@/lib/auth/professional-activation-supabase";
import { professionalInitialAlias } from "@/lib/auth/professional-activation";
import { NextResponse } from "next/server";
import { supabaseAdmin, supabaseServer } from "@/lib/supabase/server";

const USERNAME = /^[a-z0-9][a-z0-9._-]{2,29}$/;
const EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const ALLOWED_PERMISSIONS = new Set([
  "queue_view","ticket_view_assigned","ticket_reply","ticket_internal_note","attachments_read","audio_call",
]);

async function requireActiveAdmin() {
  const session = supabaseServer();
  const { data: auth, error: authError } = await session.auth.getUser();
  if (authError || !auth.user) {
    return { ok: false as const, response: NextResponse.json({ error: "Connexion requise." }, { status: 401 }) };
  }

  const [{ data: profile, error: profileError }, { data: role, error: roleError }] = await Promise.all([
    session.from("profiles").select("role,actif").eq("id", auth.user.id).maybeSingle(),
    session.rpc("naxa_business_function"),
  ]);

  if (profileError || roleError || profile?.role !== "admin" || profile.actif !== true || role !== "admin") {
    return { ok: false as const, response: NextResponse.json({ error: "Action réservée à l’Administrateur NAXA actif." }, { status: 403 }) };
  }

  return { ok: true as const, user: auth.user, db: supabaseAdmin() };
}

export async function GET() {
  const admin = await requireActiveAdmin();
  if (!admin.ok) return admin.response;

  const { data: agents, error } = await admin.db.from("support_agents")
    .select("user_id,username,first_name,last_name,display_name,status,presence,must_change_password,created_at,last_seen_at")
    .order("created_at", { ascending: false });
  if (error) return NextResponse.json({ error: "La liste des Agents est indisponible." }, { status: 500 });

  const ids = (agents ?? []).map((agent) => agent.user_id);
  const { data: permissions, error: permissionError } = ids.length
    ? await admin.db.from("support_agent_permissions")
        .select("agent_user_id,permission_code,granted_at")
        .in("agent_user_id", ids)
        .is("revoked_at", null)
    : { data: [], error: null };

  if (permissionError) return NextResponse.json({ error: "Les permissions Agent sont indisponibles." }, { status: 500 });

  const grants = new Map<string, string[]>();
  (permissions ?? []).forEach((permission) => {
    const list = grants.get(permission.agent_user_id) ?? [];
    list.push(permission.permission_code);
    grants.set(permission.agent_user_id, list);
  });

  return NextResponse.json({
    agents: (agents ?? []).map((agent) => ({
      ...agent,
      permissions: grants.get(agent.user_id) ?? [],
    })),
  }, { headers: { "Cache-Control": "private, no-store" } });
}

export async function POST(request: Request) {
  const admin = await requireActiveAdmin();
  if (!admin.ok) return admin.response;

  let body: {
    username?: string;
    email?: string;
    first_name?: string;
    last_name?: string;
    date_of_birth?: string;
    permissions?: string[];
    activation_protocol?: string;
  };
  try { body = await request.json(); } catch {
    return NextResponse.json({ error: "Données Agent invalides." }, { status: 400 });
  }

  const v2 = body.activation_protocol === "v2";
  if (v2 && !await professionalActivationAvailable()) return NextResponse.json({error:"Activation professionnelle indisponible."},{status:503});
  let username = String(body.username ?? "").trim().toLowerCase();
  const email = String(body.email ?? "").trim().toLowerCase();
  const firstName = String(body.first_name ?? "").trim();
  const lastName = String(body.last_name ?? "").trim();
  const dateOfBirth = String(body.date_of_birth ?? "").trim();
  const birthDate = /^\d{4}-\d{2}-\d{2}$/.test(dateOfBirth) ? new Date(dateOfBirth + "T00:00:00Z") : null;
  let age = -1;
  if (birthDate && !Number.isNaN(birthDate.getTime()) && birthDate.toISOString().slice(0,10) === dateOfBirth) {
    const localParts = new Intl.DateTimeFormat("en", {
      timeZone: "Africa/Douala", year: "numeric", month: "2-digit", day: "2-digit",
    }).formatToParts(new Date());
    const localValue = (type: string) => Number(localParts.find((part) => part.type === type)?.value ?? 0);
    const today = new Date(Date.UTC(localValue("year"), localValue("month") - 1, localValue("day")));
    age = today.getUTCFullYear() - birthDate.getUTCFullYear();
    if (today.getUTCMonth() < birthDate.getUTCMonth()
      || (today.getUTCMonth() === birthDate.getUTCMonth() && today.getUTCDate() < birthDate.getUTCDate())) age -= 1;
  }
  const requestedPermissions = Array.isArray(body.permissions) ? [...new Set(body.permissions)] : [
    "queue_view","ticket_view_assigned","ticket_reply",
  ];

  if (v2) {
    try {
      let selected=false;
      for (let sequence=1;sequence<=100;sequence++) {
        const candidate=professionalInitialAlias(firstName.split(/\s+/)[0] || lastName,sequence).toLowerCase();
        const {data,error}=await admin.db.rpc("naxa_iam_alias_available",{p_alias:candidate});
        if(error)throw Error("ALIAS_REGISTRY_UNAVAILABLE");
        if(data===true){username=candidate;selected=true;break;}
      }
      if(!selected)return NextResponse.json({error:"Identifiant indisponible."},{status:409});
    }catch{return NextResponse.json({error:"Génération des accès indisponible."},{status:503});}
  }
  if (!USERNAME.test(username) || !EMAIL.test(email)
    || firstName.length < 2 || firstName.length > 80
    || lastName.length < 2 || lastName.length > 80
    || !birthDate || age < 18
    || requestedPermissions.some((permission) => typeof permission !== "string" || !ALLOWED_PERMISSIONS.has(permission))
    || !requestedPermissions.includes("ticket_view_assigned")) {
    return NextResponse.json({ error: "Identité, email ou permissions invalides." }, { status: 400 });
  }

  const [{ data: existingProfile, error: profileError }, { data: existingAgent, error: agentError }] = await Promise.all([
    admin.db.from("profiles").select("id").eq("username", username).maybeSingle(),
    admin.db.from("support_agents").select("user_id").eq("username", username).maybeSingle(),
  ]);
  if (profileError || agentError) return NextResponse.json({ error: "Vérification d’unicité impossible." }, { status: 503 });
  if (existingProfile || existingAgent) return NextResponse.json({ error: "Ce nom d’utilisateur existe déjà." }, { status: 409 });

  const temporaryPassword = randomBytes(24).toString("base64url") + "Aa1";
  const challengeId = v2 ? randomUUID() : null;
  const { data: created, error: authCreateError } = await admin.db.auth.admin.createUser({
    email,
    password: temporaryPassword,
    email_confirm: true,
    user_metadata: { naxa_signup_pending: true, username },
    ...(challengeId ? {app_metadata:{naxa_professional_activation_v2:challengeId}} : {}),
  });
  if (authCreateError || !created.user) {
    return NextResponse.json({ error: "Le compte Auth Agent n’a pas pu être créé." }, { status: 400 });
  }

  const userId = created.user.id;
  const { error: insertError } = await admin.db.from("support_agents").insert({
    user_id: userId,
    username,
    first_name: firstName,
    last_name: lastName,
    date_of_birth: dateOfBirth,
    age_attested_at: new Date().toISOString(),
    consent_accepted_at: null,
    status: "active",
    presence: "unavailable",
    must_change_password: true,
    created_by: admin.user.id,
    updated_by: admin.user.id,
  });

  if (insertError) {
    await admin.db.auth.admin.deleteUser(userId);
    return NextResponse.json({ error: "Le profil Agent n’a pas pu être enregistré." }, { status: 500 });
  }

  if (requestedPermissions.length) {
    const { error: permissionInsertError } = await admin.db.from("support_agent_permissions").insert(
      requestedPermissions.map((permission_code) => ({
        agent_user_id: userId,
        permission_code,
        granted_by: admin.user.id,
      })),
    );
    if (permissionInsertError) {
      await admin.db.from("support_agents").delete().eq("user_id", userId);
      await admin.db.auth.admin.deleteUser(userId);
      return NextResponse.json({ error: "Les permissions initiales n’ont pas pu être attribuées." }, { status: 500 });
    }
  }

  const { error: eventError } = await admin.db.from("support_agent_events").insert({
    actor_user_id: admin.user.id,
    agent_user_id: userId,
    event_code: "agent_created",
    details: { username, permissions: requestedPermissions },
  });
  if (eventError) {
    await admin.db.from("support_agent_permissions").delete().eq("agent_user_id", userId);
    await admin.db.from("support_agents").delete().eq("user_id", userId);
    await admin.db.auth.admin.deleteUser(userId);
    return NextResponse.json({ error: "Le journal de création Agent n’a pas été enregistré." }, { status: 500 });
  }

  if (challengeId) {
    try {
      const code=await issueSupportActivation(admin.db,userId,challengeId,username);
      return NextResponse.json({success:true,agent:{user_id:userId,username,first_name:firstName,last_name:lastName,status:"active"},
        activation_protocol:"v2",activation_code:code,must_share_password_securely:true},
        {status:201,headers:{"Cache-Control":"private, no-store"}});
    } catch {
      // Never fall back to a legacy password for a V2 identity.
      await admin.db.from("support_agent_permissions").delete().eq("agent_user_id",userId);
      await admin.db.from("support_agents").delete().eq("user_id",userId);
      await admin.db.auth.admin.deleteUser(userId);
      return NextResponse.json({error:"Création des accès non confirmée."},{status:503,headers:{"Cache-Control":"private, no-store"}});
    }
  }
  return NextResponse.json({
    success: true,
    agent: { user_id: userId, username, first_name: firstName, last_name: lastName, status: "active" },
    temporary_password: temporaryPassword,
    must_share_password_securely: true,
  }, { status: 201, headers: { "Cache-Control": "no-store" } });
}


export async function PATCH(request: Request) {
  const admin = await requireActiveAdmin();
  if (!admin.ok) return admin.response;

  let body: {
    user_id?: string;
    status?: string;
    presence?: string;
    permissions?: string[];
  };
  try { body = await request.json(); } catch {
    return NextResponse.json({ error: "Données de mise à jour invalides." }, { status: 400 });
  }

  const userId = String(body.user_id ?? "").trim();
  if (!/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(userId)) {
    return NextResponse.json({ error: "Identifiant Agent invalide." }, { status: 400 });
  }

  const { data: current, error: currentError } = await admin.db.from("support_agents")
    .select("status,presence")
    .eq("user_id", userId)
    .maybeSingle();
  if (currentError || !current) return NextResponse.json({ error: "Agent introuvable." }, { status: 404 });

  const status = body.status ?? current.status;
  const presence = body.presence ?? current.presence;
  const permissions = body.permissions === undefined ? null : [...new Set(body.permissions)];

  if (!["active","suspended","revoked"].includes(status)
    || !["available","unavailable"].includes(presence)
    || (permissions && (
      permissions.some((permission) => !ALLOWED_PERMISSIONS.has(permission))
      || (permissions.length > 0 && !permissions.includes("ticket_view_assigned"))
    ))) {
    return NextResponse.json({ error: "Statut, présence ou permissions invalides." }, { status: 400 });
  }

  const { error } = await admin.db.rpc("support_agent_admin_update", {
    p_agent_user_id: userId,
    p_actor_user_id: admin.user.id,
    p_status: status,
    p_presence: presence,
    p_permissions: permissions,
  });

  if (error) {
    const statusCode = error.code === "42501" ? 403 : error.code === "P0002" ? 404 : 400;
    return NextResponse.json({ error: "La mise à jour Agent a été refusée : " + error.message }, { status: statusCode });
  }

  return NextResponse.json({ success: true, user_id: userId, status, presence: status === "active" ? presence : "unavailable" });
}
