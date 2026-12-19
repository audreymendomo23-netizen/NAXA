import { revalidatePath } from "next/cache";
import { authenticateSupabaseBearer } from "@/lib/supabase/bearer-auth";
import { refused, reply, uuid, textField } from "@/lib/supabase/android-finance";
import { supabaseAdmin } from "@/lib/supabase/server";
import { normalizeProfessionalTarget, resolveProfessionalTarget } from "@/lib/auth/professional-target";

async function manager(request:Request) {
  const auth=await authenticateSupabaseBearer(request);
    if(!auth.ok) return {error:refused(auth.status)} as const;
    const sb=auth.supabase;
    const [partner,role]=await Promise.all([sb.rpc("naxa_active_role_partner"),sb.rpc("naxa_business_function")]);
    if(partner.error || role.error || typeof partner.data!=="string" || !uuid.test(partner.data) ||
       !["promoteur","responsable"].includes(role.data)) return {error:refused()} as const;
    const id=partner.data;
    const [allowed,structure]=await Promise.all([
      sb.rpc("naxa_can_partner",{p_privilege:"VIEW_TEAM",p_partner_id:id}),
      sb.from("partners").select("id").eq("id",id).eq("status","active").eq("partner_type","parapharmacie").maybeSingle()
    ]);
    if(allowed.error || allowed.data!==true || structure.error || structure.data?.id!==id) return {error:refused()} as const;
  return {sb,id,role:role.data} as const;
}

export async function GET(request:Request) {
  try {
    const ctx=await manager(request);
    if("error" in ctx && ctx.error) return ctx.error;
    const {sb,id,role}=ctx;
    if(!sb || !id) return refused();
    const q=new URL(request.url).searchParams;
    const offset=Number(q.get("offset")??"0");
    if(q.get("partner_id")!==id || !Number.isSafeInteger(offset) || offset<0 || offset>20000) return refused(400);
    const {data,error}=await sb.from("naxa_partner_professional_assignments")
      .select("id,profile_id,role_code,statut,commence_at,expire_at")
      .eq("partner_id",id).order("accorde_at",{ascending:false}).order("id").range(offset,offset+25);
    if(error || !data) return refused(503);
    const ids=[...new Set(data.map(row=>row.profile_id))];
    const members=ids.length ? await supabaseAdmin().from("profiles")
      .select("id,username,first_name,last_name").in("id",ids) : {data:[],error:null};
    if(members.error || !members.data || members.data.length!==ids.length) return refused(503);
    const can=role==="responsable" ? await sb.rpc("naxa_can_partner",{p_privilege:"SUSPEND_CAISSE",p_partner_id:id}) : null;
    if(can?.error) return refused(503);
    const now=Date.now();
    return reply({ok:true,partner_id:id,rows:data.map(({profile_id,...row})=>{
      const member=members.data.find(p=>p.id===profile_id);
      const label=[member?.first_name,member?.last_name].filter(Boolean).join(" ").trim() || member?.username || "Collaborateur";
      const current=row.statut==="active" && Date.parse(row.commence_at)<=now && (!row.expire_at || Date.parse(row.expire_at)>now);
      return {...row,name:label,current,may_revoke:current && (role==="promoteur" || (can?.data===true && row.role_code==="caisse"))};
    })});
  } catch {return refused(503)}
}

export async function POST(request:Request) {
  try {
    const ctx=await manager(request);
    if("error" in ctx && ctx.error) return ctx.error;
    const {sb,id,role}=ctx;
    if(!sb || !id) return refused();
    if(request.headers.get("content-type")?.split(";")[0].trim()!=="application/json") return refused(415);
    const raw=await request.text();
    if(raw.length>4096) return refused(413);
    let b;
    try {b=JSON.parse(raw)}catch{return refused(400)}
    if(!b || Array.isArray(b) || typeof b!=="object" || b.partner_id!==id) return refused();
    const reason=textField(b.reason);
    if(reason.length<5 || reason.length>500) return refused(400);
    if(b.action==="grant") {
      if(Object.keys(b).some(k=>!["partner_id","action","reason","username","function_code"].includes(k))) return refused(400);
      const username=textField(b.username).toLowerCase(), fn=textField(b.function_code);
      if(username.length>254 || !normalizeProfessionalTarget(username) ||
        !["caisse","gestionnaire_stock","magasinier","pharmacien","responsable","comptable"].includes(fn) ||
        (role==="responsable" && fn!=="caisse")) return refused(400);
      const target=await resolveProfessionalTarget(supabaseAdmin(),username);
      if(!target) return refused(409);
      const {error}=await sb.rpc("naxa_grant_partner_professional_assignment",{
        p_target:target.id,p_partner_id:id,p_fonction:fn,p_commence_at:new Date().toISOString(),p_expire_at:null,p_motif:reason
      });
      if(error) return refused(409);
      const check=await sb.from("naxa_partner_professional_assignments").select("id")
        .eq("partner_id",id).eq("profile_id",target.id).eq("role_code",fn).eq("statut","active")
        .lte("commence_at",new Date().toISOString()).is("expire_at",null).limit(1).maybeSingle();
      if(check.error || !check.data?.id) return refused(503);
    } else if (b.action==="revoke") {
      if(Object.keys(b).some(k=>!["partner_id","action","reason","assignment_id"].includes(k)) ||
         typeof b.assignment_id!=="string" || !uuid.test(b.assignment_id)) return refused(400);
      const assignment=await sb.from("naxa_partner_professional_assignments").select("id,role_code,statut")
        .eq("partner_id",id).eq("id",b.assignment_id).maybeSingle();
      if(assignment.error || assignment.data?.id!==b.assignment_id || assignment.data?.statut!=="active") return refused();
      if(role==="responsable") {
        const can=await sb.rpc("naxa_can_partner",{p_privilege:"SUSPEND_CAISSE",p_partner_id:id});
        if(can.error || can.data!==true || assignment.data.role_code!=="caisse") return refused();
      }
      const {error}=await sb.rpc("naxa_revoke_partner_professional_assignment",{p_assignment:b.assignment_id,p_motif:reason});
      if(error) return refused(409);
      const check=await sb.from("naxa_partner_professional_assignments").select("statut")
        .eq("partner_id",id).eq("id",b.assignment_id).maybeSingle();
      if(check.error || check.data?.statut!=="revoked") return refused(503);
    } else return refused(400);
    revalidatePath("/partenaire/affectations");
    revalidatePath("/partenaire/catalogue");
    return reply({ok:true,partner_id:id,action:b.action});
  } catch { return refused(503); }
}
