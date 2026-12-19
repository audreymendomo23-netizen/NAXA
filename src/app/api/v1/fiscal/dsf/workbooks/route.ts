import {portalFingerprint,portalStatus,matchesPortalRetry} from "@/lib/dsf/portal";
import {NextResponse} from "next/server";
import {authenticateDsf} from "@/lib/dsf/request-auth";
import {supabaseAdmin} from "@/lib/supabase/server";
import {DsfError} from "@/lib/dsf/transport";
import {sameAnnexRevision,annexSheets,validateAnnexes,workbookTemplates,workbookTemplate,workbookMime,readWorkbookBody,verifyOriginal,inspectWorkbook,workbookDigest} from "@/lib/dsf/workbook";
export const dynamic="force-dynamic";
const reply=(body:unknown,status=200)=>NextResponse.json(body,{status,headers:{"Cache-Control":"private, no-store"}});
const uuid=/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
const bucket="naxa-dsf-workbooks";
const download=(bytes:Uint8Array,name:string)=>new Response(new Uint8Array(bytes),{headers:{"Content-Type":workbookMime,"Content-Disposition":'attachment; filename="'+name+'"',"Cache-Control":"private, no-store","X-Content-Type-Options":"nosniff"}});
async function handle(request:Request){
 const auth=await authenticateDsf(request);if(!auth.ok)return reply({code:auth.code},auth.status);
 const q=new URL(request.url).searchParams,pharmacy=q.get("pharmacy"),action=q.get("action")??"list";
 if(!pharmacy||!uuid.test(pharmacy))return reply({code:"DSF_SELECTION_INVALID"},400);
 const sb=auth.supabase,actor=auth.user.id,confirmed=!!auth.user.email_confirmed_at;
 async function role(){
  const [profile,r]=await Promise.all([sb.from("profiles").select("actif,age_verified").eq("id",actor).maybeSingle(),sb.rpc("naxa_business_function")]);
  if(profile.error||profile.data?.actif!==true||profile.data?.age_verified!==true||!confirmed||r.error)return null;
  if(r.data==="promoteur"){const x=await sb.rpc("my_pharmacies");return !x.error&&Array.isArray(x.data)&&x.data.includes(pharmacy)?"promoteur":null}
  if(r.data!=="comptable")return null;
  const [a,b]=await Promise.all([sb.rpc("naxa_active_role_pharmacy"),sb.rpc("compta_scope_autorise",{p_pharmacie:pharmacy})]);return !a.error&&!b.error&&a.data===pharmacy&&b.data===true?"comptable":null;
 }
 const initial=await role();if(!initial)return reply({code:"ACCESS_DENIED"},403);
 async function guard(write=false){if(await role()!==initial)throw new DsfError("ACCESS_DENIED",403);if(write){const p=await sb.rpc("compta_ecriture_autorisee",{p_pharmacie:pharmacy});if(initial!=="comptable"||p.error||p.data!==true)throw new DsfError("ACCESS_DENIED",403)}}
 const db=supabaseAdmin(),storage=db.storage.from(bucket);
 const templatePath=(t:ReturnType<typeof workbookTemplate>)=>"templates/"+t.sha256+"/"+t.filename;
 if(auth.browser&&!["list","template","upload","download","annexes","save_annexes","review"].includes(action))
  return reply({code:action==="submit"?"DSF_REMOTE_WRITES_LOCKED":"DSF_REQUEST_INVALID",official:false,submitted:false},action==="submit"?409:400);
 if(action==="submit")return reply({code:"DSF_REMOTE_WRITES_LOCKED",official:false,submitted:false},409);
 if(request.method==="GET"&&action==="template"){
  const t=workbookTemplate(q.get("template")),file=await storage.download(templatePath(t));
  if(file.error||!file.data)throw new DsfError("DSF_TEMPLATE_NOT_INSTALLED",409);
  const bytes=await verifyOriginal(new Uint8Array(await file.data.arrayBuffer()),t);await guard();return download(bytes,t.filename);
 }
 if(request.method==="POST"&&action==="install_template"){
  await guard(true);const t=workbookTemplate(q.get("template")),bytes=await verifyOriginal(await readWorkbookBody(request),t);
  await guard(true);
  const saved=await storage.upload(templatePath(t),bytes,{contentType:workbookMime,upsert:false});
  if(saved.error){const existing=await storage.download(templatePath(t));if(existing.error||!existing.data)throw new DsfError("DSF_WORKBOOK_STORAGE_NOT_READY",503);await verifyOriginal(new Uint8Array(await existing.data.arrayBuffer()),t)}
  await guard();return reply({pharmacy,installed:true,template:t.id,sha256:t.sha256});
 }
 if(request.method==="GET"&&action==="list"){
  const rows=await db.from("naxa_dsf_workbook_imports").select("id,exercise,template_id,sha256,metadata,created_at,naxa_dsf_workbook_reviews(reviewed_at)").eq("pharmacie_id",pharmacy).order("created_at",{ascending:false}).limit(30);
  if(rows.error)throw new DsfError("DSF_WORKBOOK_STORAGE_NOT_READY",503);
  await guard();return reply({pharmacy,templates:Object.values(workbookTemplates).map(t=>({id:t.id,filename:t.filename,sheetCount:t.sheets.length,sha256:t.sha256})),imports:rows.data,submissionEnabled:false});
 }
 if(request.method==="POST"&&action==="upload"){
  await guard(true);
  const t=workbookTemplate(q.get("template")),year=Number(q.get("year"));
  if(!Number.isInteger(year)||year<2000||year>2100||q.get("confirm")!=="true")throw new DsfError("DSF_SELECTION_INVALID",400);
  const original=await storage.download(templatePath(t));
  if(original.error||!original.data)throw new DsfError("DSF_TEMPLATE_NOT_INSTALLED",409);
  const bytes=await readWorkbookBody(request),metadata=await inspectWorkbook(bytes,t,new Uint8Array(await original.data.arrayBuffer()));
  const id=crypto.randomUUID(),path=pharmacy+"/"+id+"/"+t.filename;
  await guard(true);const saved=await storage.upload(path,bytes,{contentType:workbookMime,upsert:false});if(saved.error)throw new DsfError("DSF_WORKBOOK_STORAGE_NOT_READY",503);
  try{
   await guard(true);const row=await db.from("naxa_dsf_workbook_imports").insert({id,pharmacie_id:pharmacy,exercise:year,template_id:t.id,sha256:metadata.sha256,object_path:path,metadata,actor_id:actor}).select("id").single();
   if(row.error)throw new DsfError("DSF_WORKBOOK_STORAGE_NOT_READY",503);
  }catch(e){/* Keep any orphan private for reconciliation; a timed-out insert may have committed. Never delete a possibly referenced immutable file. */throw e}
  await guard();return reply({pharmacy,id,metadata,official:false,submitted:false},201);
 }
 const id=q.get("id");if(!id||!uuid.test(id))throw new DsfError("DSF_SELECTION_INVALID",400);
 const row=await db.from("naxa_dsf_workbook_imports").select("id,exercise,template_id,sha256,object_path,metadata").eq("pharmacie_id",pharmacy).eq("id",id).maybeSingle();
 if(row.error)throw new DsfError("DSF_WORKBOOK_STORAGE_NOT_READY",503);if(!row.data)throw new DsfError("DSF_NOT_FOUND",404);
 const item=row.data,t=workbookTemplate(item.template_id);
 if(item.object_path!==pharmacy+"/"+id+"/"+t.filename)throw new DsfError("DSF_WORKBOOK_STORAGE_NOT_READY",503);
 if(action==="portal_receipt"){
  const write=request.method==="POST";
  await guard(write);
  const review=await db.from("naxa_dsf_workbook_reviews").select("import_id").eq("pharmacie_id",pharmacy).eq("import_id",id).eq("sha256",item.sha256).maybeSingle();
  if(review.error)throw new DsfError("DSF_WORKBOOK_STORAGE_NOT_READY",503);
  if(!review.data)throw new DsfError("DSF_WORKBOOK_REVIEW_REQUIRED",409);
  const latest=async()=>{
   const result=await db.from("naxa_dsf_portal_evidence").select("revision,receipt_sha256,recorded_at,actor_id")
    .eq("pharmacie_id",pharmacy).eq("import_id",item.id).eq("sha256",item.sha256).order("revision",{ascending:false}).limit(1).maybeSingle();
   if(result.error)throw new DsfError("DSF_WORKBOOK_STORAGE_NOT_READY",503);
   return result.data;
  };
  if(write){
   let body;
   try{body=JSON.parse(new TextDecoder("utf-8",{fatal:true}).decode(await readWorkbookBody(request,1024)))}catch{throw new DsfError("DSF_RECEIPT_INVALID",422)}
   const attempt={...portalFingerprint(body,item.sha256),actor_id:actor};
   await guard(true);
   const saved=await db.from("naxa_dsf_portal_evidence").insert({...attempt,pharmacie_id:pharmacy,import_id:id,sha256:item.sha256});
   if(saved.error&&!["23505","40001"].includes(saved.error.code))throw new DsfError("DSF_WORKBOOK_STORAGE_NOT_READY",503);
   const current=await latest();await guard(true);
   if(!matchesPortalRetry(current,attempt))throw new DsfError("DSF_PORTAL_CONFLICT",409);
   return reply({pharmacy,id,...portalStatus(current)});
  }
  const current=await latest();await guard();return reply({pharmacy,id,...portalStatus(current)});
 }
 if(request.method==="GET"&&action==="download"){
  const file=await storage.download(item.object_path);if(file.error||!file.data)throw new DsfError("DSF_WORKBOOK_STORAGE_NOT_READY",503);
  const bytes=new Uint8Array(await file.data.arrayBuffer());if(await workbookDigest(bytes)!==item.sha256)throw new DsfError("DSF_WORKBOOK_INTEGRITY",409);
  await guard();return download(bytes,t.filename);
 }
 if(request.method==="GET"&&action==="annexes"){
  const latest=await db.from("naxa_dsf_annex_revisions").select("revision,decisions,sealed").eq("pharmacie_id",pharmacy).eq("import_id",id).order("revision",{ascending:false}).limit(1).maybeSingle();
  if(latest.error)throw new DsfError("DSF_WORKBOOK_STORAGE_NOT_READY",503);
  await guard();return reply({pharmacy,id,names:annexSheets(t),revision:latest.data?.revision??0,decisions:latest.data?.decisions??[],sealed:latest.data?.sealed??false});
 }
 if(request.method==="POST"&&(action==="review"||action==="save_annexes")){
  await guard(true);
  const sealed=action==="review";
  let body;
  try{body=JSON.parse(new TextDecoder("utf-8",{fatal:true}).decode(await readWorkbookBody(request,98304)))}catch{throw new DsfError("DSF_ANNEX_INVALID",422)}
  if(!Number.isSafeInteger(body?.revision)||body.revision<0||body.revision>=2147483647||q.get("confirm")!=="true")throw new DsfError("DSF_ANNEX_INVALID",422);
  const decisions=validateAnnexes(t,body.decisions,sealed);
  if(sealed){
   if(item.metadata?.arithmetic?.mismatch!==0||item.metadata?.statementChecks?.mismatch!==0||item.metadata?.reconciliation?.mismatch!==0||item.metadata?.compared!==true||item.metadata?.formulaDifferences!==0)throw new DsfError("DSF_WORKBOOK_REVIEW_REQUIRED",422);
  await guard(true);if(q.get("confirm")!=="true"||item.metadata?.structureChecked!==true||item.metadata?.cachedErrors!==0)throw new DsfError("DSF_WORKBOOK_REVIEW_REQUIRED",422);
  const file=await storage.download(item.object_path);if(file.error||!file.data||await workbookDigest(new Uint8Array(await file.data.arrayBuffer()))!==item.sha256)throw new DsfError("DSF_WORKBOOK_INTEGRITY",409);
  }
  await guard(true);
  const revision=body.revision+1;
  const saved=await db.from("naxa_dsf_annex_revisions").insert({import_id:id,pharmacie_id:pharmacy,sha256:item.sha256,revision,decisions,sealed,actor_id:actor});
  if(saved.error){
   if(!["23505","40001"].includes(saved.error.code))throw new DsfError("DSF_WORKBOOK_STORAGE_NOT_READY",503);
   await guard(true);
   const latest=await db.from("naxa_dsf_annex_revisions").select("actor_id,revision,sealed,decisions")
    .eq("import_id",id).eq("pharmacie_id",pharmacy).eq("sha256",item.sha256)
    .order("revision",{ascending:false}).limit(1).maybeSingle();
   if(latest.error)throw new DsfError("DSF_WORKBOOK_STORAGE_NOT_READY",503);
   if(!sameAnnexRevision(t,latest.data,{actor_id:actor,revision,sealed,decisions}))throw new DsfError("DSF_ANNEX_CONFLICT",409);
  }
  await guard();return reply({pharmacy,id,revision,locallyReviewed:sealed,official:false,submitted:false});
 }
 return reply({code:"DSF_REQUEST_INVALID"},400);
}
async function safe(request:Request){try{return await handle(request)}catch(e){return e instanceof DsfError?reply({code:e.code},e.status):reply({code:"DSF_WORKBOOK_UNAVAILABLE"},503)}}
export const GET=safe;export const POST=safe;
