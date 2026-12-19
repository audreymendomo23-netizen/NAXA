import { randomUUID } from "node:crypto";
import { normalizeProfessionalTarget,resolveProfessionalTarget } from "@/lib/auth/professional-target";
import { supabaseAdmin,type supabaseServer } from "@/lib/supabase/server";
import { EXAM_ROLE_CAPABILITIES,type ExamCapability,type ExamRole } from "@/lib/examens/access";
import { examCenterStatusAllows } from "@/lib/examens/draft-access";
import type { User } from "@supabase/supabase-js";
type ExamDb=ReturnType<typeof supabaseServer>;
export class ExamActionRefused extends Error {}
function refuse():never { throw new ExamActionRefused(); }
const UUID=/^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;
const ROLE_KEYS=["accueil","caissier","comptable","technicien_laboratoire","biologiste","manipulateur_imagerie","radiologue","responsable_qualite","responsable_securite"] as const;
function textValue(form:FormData,key:string,max=1000){
  return String(form.get(key)??"").trim().slice(0,max);
}
function validUuid(value:string){return UUID.test(value);}

export async function verifyExamActor(sb:ExamDb,user:User,centerId:string,capabilities:ExamCapability[]) {
  if(!validUuid(centerId)) refuse();
  const {data:profile}=await sb.from("profiles").select("actif").eq("id",user.id).maybeSingle();
  if(!profile?.actif) refuse();
  const {data:assignments,error}=await sb.from("exam_staff_assignments")
    .select("id,center_id,role_key,active_role,is_active")
    .eq("center_id",centerId).eq("user_id",user.id)
    .eq("is_active",true).eq("active_role",true).is("revoked_at",null);
  const assignment=(assignments??[]).find((row:any)=>{
    const role=String(row.role_key) as ExamRole;
    const allowed=EXAM_ROLE_CAPABILITIES[role]??[];
    return capabilities.every(cap=>allowed.includes(cap));
  });
  if(error||!assignment) refuse();
  const {data:center,error:centerError}=await sb.from("exam_centers").select("id,status").eq("id",centerId).maybeSingle();
  if(centerError||!center||!examCenterStatusAllows(center.status,assignment.role_key,capabilities))refuse();
  return {sb,user,assignment,centerId};
}
export async function assignExamStaff(sb:ExamDb,user:User,form:FormData){
  const centerId=textValue(form,"center_id",64);
  const identifier=textValue(form,"identifier",254);
  const roleKey=textValue(form,"role_key",80);
  await verifyExamActor(sb,user,centerId,["staff_manage"]);
  if(!normalizeProfessionalTarget(identifier)||!ROLE_KEYS.includes(roleKey as typeof ROLE_KEYS[number])) refuse();
  let target:Awaited<ReturnType<typeof resolveProfessionalTarget>>;
  try{target=await resolveProfessionalTarget(supabaseAdmin(),identifier)}catch{refuse()}
  if(!target)refuse();

  const {data,error}=await sb.rpc("exam_assign_existing_staff",{
    p_center_id:centerId,
    p_identifier:target.username,
    p_role_key:roleKey
  });
  if(error||!data?.assigned||data.center_id!==centerId) refuse();
  return centerId;
}
export async function revokeExamStaff(sb:ExamDb,user:User,form:FormData){
  const centerId=textValue(form,"center_id",64);
  const assignmentId=textValue(form,"assignment_id",64);
  await verifyExamActor(sb,user,centerId,["staff_manage"]);
  if(!validUuid(assignmentId)) refuse();
  const {data,error}=await sb.rpc("exam_revoke_staff_assignment",{
    p_center_id:centerId,
    p_assignment_id:assignmentId
  });
  if(error||data!==true) refuse();
  return centerId;
}
export async function uploadExamResultFile(sb:ExamDb,user:User,form:FormData){
  const centerId=textValue(form,"center_id",64);
  const resultId=textValue(form,"result_id",64);
  const file=form.get("file");
  await verifyExamActor(sb,user,centerId,["results_draft"]);
  if(!validUuid(resultId)||!(file instanceof File)||file.size<1||file.size>10*1024*1024
    ||!["application/pdf","image/jpeg","image/png"].includes(file.type)) refuse();
  const {data:result}=await sb.from("exam_results").select("id,status").eq("id",resultId).eq("center_id",centerId).eq("status","draft").maybeSingle();
  if(!result) refuse();
  const cleanName=file.name.normalize("NFKD").replace(/[^a-zA-Z0-9._-]/g,"_").slice(-120)||"piece";
  const storagePath=centerId+"/"+resultId+"/"+randomUUID()+"_"+cleanName;
  const uploaded=await sb.storage.from("exam-results").upload(storagePath,new Uint8Array(await file.arrayBuffer()),{
    contentType:file.type,upsert:false
  });
  if(uploaded.error) refuse();
  const {error}=await sb.from("exam_result_files").insert({
    result_id:resultId,center_id:centerId,storage_path:storagePath,
    file_name:file.name.slice(0,180),content_type:file.type,size_bytes:file.size,uploaded_by:user.id
  });
  if(error){
    try{await supabaseAdmin().storage.from("exam-results").remove([storagePath]);}catch{}
    refuse();
  }
  return centerId;
}
export async function transitionExamIncident(sb:ExamDb,user:User,form:FormData){
  const centerId=textValue(form,"center_id",64);
  const incidentId=textValue(form,"incident_id",64);
  const state=textValue(form,"state",32);
  const resolution=textValue(form,"resolution_summary",2000);
  await verifyExamActor(sb,user,centerId,["security_manage"]);
  if(!validUuid(incidentId)||!["EN_ANALYSE","CONFINEMENT","CORRECTION","SURVEILLANCE","CLOTURE"].includes(state)) refuse();
  const {data,error}=await sb.from("exam_security_incidents").update({state,resolution_summary:resolution||null})
    .eq("id",incidentId).eq("center_id",centerId)
    .select("id").maybeSingle();
  if(error||!data) refuse();
  return centerId;
}
export async function postExamAccountingEvent(sb:ExamDb,user:User,form:FormData){
  const centerId=textValue(form,"center_id",64);
  const entryId=textValue(form,"entry_id",64);
  await verifyExamActor(sb,user,centerId,["finance_approve"]);
  if(!validUuid(entryId)) refuse();
  const {data,error}=await sb.from("exam_accounting_events").update({status:"posted"})
    .eq("id",entryId).eq("center_id",centerId).eq("status","draft")
    .select("id").maybeSingle();
  if(error||!data) refuse();
  return centerId;
}
