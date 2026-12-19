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
    const matrixResult=role==="promoteur" ? await sb.from("naxa_partner_architectures").select("architecture_code")
      .eq("partner_id",id).eq("active",true).maybeSingle() : {data:null,error:null};
    if(matrixResult.error) return refused(503);
    const matrix=matrixResult.data?.architecture_code ? await sb.from("naxa_architecture_privileges").select("role_key,privilege_code")
      .eq("architecture_code",matrixResult.data.architecture_code) : {data:[],error:null};
    if(matrix.error || !matrix.data) return refused(503);
    const codes=[...new Set(matrix.data.map(row=>row.privilege_code))];
    const permissions=codes.length ? await sb.from("naxa_privileges").select("code,libelle")
      .in("code",codes).eq("delegable",true).eq("governance_only",false).eq("active",true) : {data:[],error:null};
    const grants=ids.length && codes.length ? await supabaseAdmin().from("naxa_profile_privileges").select("profile_id,privilege_code")
      .eq("partner_id",id).eq("scope_type","PARTENAIRE").eq("active",true).is("revoked_at",null)
      .in("profile_id",ids).in("privilege_code",codes) : {data:[],error:null};
    if(permissions.error || !permissions.data || grants.error || !grants.data) return refused(503);
    const allowedMatrix=matrix.data, allowedPermissions=permissions.data, enabledGrants=grants.data;
    const now=Date.now();
    return reply({ok:true,partner_id:id,rows:data.map(({profile_id,...row})=>{
      const member=members.data.find(p=>p.id===profile_id);
      const label=[member?.first_name,member?.last_name].filter(Boolean).join(" ").trim() || member?.username || "Collaborateur";
      const current=row.statut==="active" && Date.parse(row.commence_at)<=now && (!row.expire_at || Date.parse(row.expire_at)>now);
      const privileges=current && role==="promoteur" ? allowedPermissions.filter(permission=>
        allowedMatrix.some(entry=>entry.role_key===row.role_code && entry.privilege_code===permission.code)).map(permission=>({
          code:permission.code,label:permission.libelle,enabled:enabledGrants.some(grant=>grant.profile_id===profile_id && grant.privilege_code===permission.code)
        })) : [];
      return {...row,name:label,current,privileges,may_revoke:current && (role==="promoteur" || (can?.data===true && row.role_code==="caisse"))};
    })});
  } catch {return refused(503)}
}

function doualaDate(value:unknown):Date|null {
  if(typeof value!=="string" || !/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}$/.test(value)) return null;
  const date=new Date(value+":00+01:00");
  if(!Number.isFinite(date.getTime()) || new Date(date.getTime()+3600000).toISOString().slice(0,16)!==value) return null;
  return date;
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
    if((b.action==="grant" || b.action==="revoke") && (reason.length<5 || reason.length>500)) return refused(400);
    if(b.action==="grant") {
      if(Object.keys(b).some(k=>!["partner_id","action","reason","username","function_code","starts_at","expires_at"].includes(k))) return refused(400);
      const username=textField(b.username).toLowerCase(), fn=textField(b.function_code);
      if(username.length>254 || !normalizeProfessionalTarget(username) ||
        !["caisse","gestionnaire_stock","magasinier","pharmacien","responsable","comptable"].includes(fn) ||
        (role==="responsable" && fn!=="caisse")) return refused(400);
      const start=b.starts_at==null?new Date():doualaDate(b.starts_at);
      const expiry=b.expires_at==null?null:doualaDate(b.expires_at);
      if(!start || (b.expires_at!=null && !expiry) || (expiry && expiry<=start)) return refused(400);
      const target=await resolveProfessionalTarget(supabaseAdmin(),username);
      if(!target) return refused(409);
      const {error}=await sb.rpc("naxa_grant_partner_professional_assignment",{
        p_target:target.id,p_partner_id:id,p_fonction:fn,p_commence_at:start.toISOString(),p_expire_at:expiry?.toISOString()??null,p_motif:reason
      });
      if(error) return refused(409);
      const query=sb.from("naxa_partner_professional_assignments").select("id")
        .eq("partner_id",id).eq("profile_id",target.id).eq("role_code",fn).eq("statut","active")
        .eq("commence_at",start.toISOString());
      const check=await (expiry?query.eq("expire_at",expiry.toISOString()):query.is("expire_at",null)).limit(1).maybeSingle();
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
    } else if (b.action==="privilege") {
      if(role!=="promoteur" || Object.keys(b).some(k=>!["partner_id","action","assignment_id","privilege_code","enabled"].includes(k)) ||
         typeof b.assignment_id!=="string" || !uuid.test(b.assignment_id) || typeof b.privilege_code!=="string" ||
         !/^[A-Z_0-9]{1,80}$/.test(b.privilege_code) || typeof b.enabled!=="boolean") return refused(400);
      const {data:assignment,error}=await sb.from("naxa_partner_professional_assignments")
        .select("profile_id,statut,commence_at,expire_at")
        .eq("partner_id",id).eq("id",b.assignment_id).maybeSingle();
      const now=Date.now();
      if(error || !assignment || !uuid.test(assignment.profile_id) || assignment.statut!=="active" ||
         !(Date.parse(assignment.commence_at)<=now) || (assignment.expire_at && !(Date.parse(assignment.expire_at)>now))) return refused();
      const result=await sb.rpc(b.enabled?"naxa_grant_partner_privilege":"naxa_revoke_partner_privilege",{
        p_target:assignment.profile_id,p_partner_id:id,p_privilege:b.privilege_code
      });
      if(result.error) return refused(409);
      const read=await supabaseAdmin().from("naxa_profile_privileges").select("privilege_code")
        .eq("scope_type","PARTENAIRE").eq("partner_id",id).eq("profile_id",assignment.profile_id).eq("privilege_code",b.privilege_code)
        .eq("active",true).is("revoked_at",null).limit(1).maybeSingle();
      if(read.error || Boolean(read.data)!==b.enabled) return refused(503);
    } else return refused(400);
    revalidatePath("/partenaire/affectations");
    revalidatePath("/partenaire/catalogue");
    return reply({ok:true,partner_id:id,action:b.action});
  } catch { return refused(503); }
}
