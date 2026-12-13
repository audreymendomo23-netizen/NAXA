import { supabaseAdmin } from "@/lib/supabase/server";
import { GET as session } from "@/app/api/v1/auth/session/route";

export const uuid = /^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;
export const channel = (v: unknown) => v === "mtn_momo" || v === "orange_money";
export const textField = (v:unknown) => typeof v === "string" ? v.trim() : "";
export function reply(data:unknown,status=200) {
  return Response.json(data,{status,headers:{"Cache-Control":"private, no-store","Vary":"Authorization"}});
}
export function refused(status=403) { return reply({ok:false},status); }
type Db = ReturnType<typeof supabaseAdmin>;
type Actor = {db:Db, user:string, partner:string|null, body:Record<string,unknown>};

// Reuse the exact native bootstrap, including conflicts, membership and expiration.
// Never accept an actor ID from the request. Service credentials stay server-side.
export async function finance(request:Request, scope:"admin"|"promoteur"|"partner",
    run:(actor:Actor)=>Promise<Response>):Promise<Response> {
  try {
    const auth = await session(request);
    if (!auth.ok) return refused(auth.status);
    const {user,profile:p} = await auth.json();
    if (!p?.active || p.ageVerified!==true || !uuid.test(user?.id)) return refused();
    const allowed = scope==="partner" ? p.activeWorkspace==="partner" &&
      ["owner","manager"].includes(p.activeRole) && uuid.test(p.activePartnerId) &&
      p.activePartnerId===new URL(request.url).searchParams.get("partner_id")
      : p.role===scope && p.activeRole===scope && p.activeWorkspace===(scope==="admin"?"admin":"pharmacy");
    if (!allowed) return refused();
    let body:Record<string,unknown>={};
    if (request.method!=="GET") {
      if (request.headers.get("content-type")?.split(";")[0].trim()!=="application/json") return refused(415);
      const raw=await request.text();
      if (raw.length>4096) return refused(413);
      try { body=JSON.parse(raw); } catch { return refused(400); }
      if (!body || Array.isArray(body) || typeof body!=="object") return refused(400);
    }
    return await run({db:supabaseAdmin(),user:user.id,partner:p.activePartnerId,body});
  } catch { return refused(503); }
}

// Batch the authorized network. Never confirm an incomplete or truncated dossier.
export async function networks(db:Db, ids:string[]) {
  const result = new Map<string,{promoteur_nom:string,pharmacies:string[]}>();
  if (!ids.length) return result;
  const [profiles,links] = await Promise.all([
    db.from("profiles").select("id,first_name,last_name,username").eq("role","promoteur").in("id",ids),
    db.from("promoteur_pharmacies").select("promoteur_id,pharmacie_id",{count:"exact"}).in("promoteur_id",ids)
  ]);
  if (profiles.error || links.error || links.count!==links.data.length) throw new Error("network");
  const offices=[...new Set(links.data.map(l=>l.pharmacie_id))];
  if (!offices.length) return result;
  const rows=await db.from("pharmacies").select("id,nom").in("id",offices);
  if (rows.error) throw new Error("offices");
  const names = new Map(rows.data.map(o=>[o.id,textField(o.nom)]));
  for (const p of profiles.data) {
    const name=[p.first_name,p.last_name].filter(Boolean).join(" ").trim() || textField(p.username);
    const sites=links.data.filter(l=>l.promoteur_id===p.id).map(l=>names.get(l.pharmacie_id) || "");
    if (name && sites.length && sites.every(Boolean)) result.set(p.id,{promoteur_nom:name,pharmacies:sites});
  }
  return result;
}
