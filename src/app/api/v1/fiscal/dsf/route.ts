import {NextResponse} from "next/server";
import {authenticateDsf} from "@/lib/dsf/request-auth";
import {supabaseAdmin} from "@/lib/supabase/server";
import {DsfError,DsfTransport,validateCredentials,validateSelection} from "@/lib/dsf/transport";
import {dsfModels,getDsfModel,nestedDsfBody,type DsfModel} from "@/lib/dsf/models";
import {dsfRulePage,availableDsfAccounts,dsfProposals,dsfDraftValues,dsfProposalToken,dsfEditableRevision,type RuleRow,dsfRuleBatch,dsfPageCoverage,dsfDocumentedTrace,dsfEvidenceMissing,dsfLocalClosure} from "@/lib/dsf/prefill";
import {dsfBalanceOptions,dsfBalanceRows,dsfBalanceImport,dsfRetainBalanceTrace} from "@/lib/dsf/balance";
import {dsfMappingGuide,dsfMappingInventory,dsfArithmeticChecks} from "@/lib/dsf/mapping";
import {storedDsfExercise} from "@/lib/dsf/exercise";
import {openDsf,sealDsf} from "@/lib/dsf/vault";
import {validateDsfSnapshot} from "@/lib/dsf/snapshot";
export const dynamic="force-dynamic";
const reply=(body:unknown,status=200)=>NextResponse.json(body,{status,headers:{"Cache-Control":"private, no-store"}});
const uuid=/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
async function handle(request:Request){
 const auth=await authenticateDsf(request);
 if(!auth.ok)return reply({code:auth.code},auth.status);
 const requestedPharmacy=new URL(request.url).searchParams.get("pharmacy");
 if(!requestedPharmacy||!uuid.test(requestedPharmacy))return reply({code:"DSF_SELECTION_INVALID"},400);
 const pharmacy:string=requestedPharmacy;
 const sb=auth.supabase,actor=auth.user.id,confirmed=!!auth.user.email_confirmed_at;
 async function role(){
  const [profile,r]=await Promise.all([sb.from("profiles").select("actif,age_verified").eq("id",actor).maybeSingle(),sb.rpc("naxa_business_function")]);
  if(profile.error||profile.data?.actif!==true||profile.data?.age_verified!==true||!confirmed||r.error)return null;
  if(r.data==="promoteur"){const x=await sb.rpc("my_pharmacies");return !x.error&&Array.isArray(x.data)&&x.data.includes(pharmacy)?"promoteur":null}
  if(r.data!=="comptable")return null;
  const [active,scope]=await Promise.all([sb.rpc("naxa_active_role_pharmacy"),sb.rpc("compta_scope_autorise",{p_pharmacie:pharmacy})]);
  return !active.error&&!scope.error&&active.data===pharmacy&&scope.data===true?"comptable":null;
 }
 const initial=await role();if(!initial)return reply({code:"ACCESS_DENIED"},403);
 async function guard(){if(await role()!==initial)throw new DsfError("ACCESS_DENIED",403)}
 async function canWrite(){const r=await sb.rpc("compta_ecriture_autorisee",{p_pharmacie:pharmacy});return !r.error&&r.data===true}
 async function requireWrite(){await guard();if(!await canWrite())throw new DsfError("ACCESS_DENIED",403)}
 const db=supabaseAdmin(),secret=process.env.NAXA_DSF_VAULT_KEY,live=process.env.NAXA_DSF_HTTPS_VERIFIED==="true";
 if(request.method==="GET"){
  const [config,drafts]=await Promise.all([db.from("naxa_dsf_credentials").select("updated_at").eq("pharmacie_id",pharmacy).maybeSingle(),db.from("naxa_dsf_preparations").select("id,exercise,declaration_type,summary,created_at").eq("pharmacie_id",pharmacy).order("created_at",{ascending:false}).limit(20)]);
  if(config.error||drafts.error)throw new DsfError("DSF_STORAGE_NOT_READY",503);
  await guard();return reply({pharmacy,configured:!!config.data,canConfigure:initial==="promoteur",canPrepare:initial==="comptable"&&await canWrite(),canEdit:await canWrite(),vaultReady:!!secret&&/^[a-fA-F0-9]{64}$/.test(secret),liveReadEnabled:live,remoteWritesEnabled:false,submissionEnabled:false,preparations:drafts.data});
 }
 if(Number(request.headers.get("content-length")??"0")>131072)return reply({code:"DSF_REQUEST_INVALID"},413);
 const reader=request.body?.getReader();if(!reader)return reply({code:"DSF_REQUEST_INVALID"},400);
 const decoder=new TextDecoder();let raw="",bytes=0;
 while(true){const part=await reader.read();if(part.done)break;bytes+=part.value.byteLength;if(bytes>131072){await reader.cancel();return reply({code:"DSF_REQUEST_INVALID"},413)}raw+=decoder.decode(part.value,{stream:true})}
 raw+=decoder.decode();
 let body:Record<string,unknown>;try{body=JSON.parse(raw);if(!body||typeof body!=="object"||Array.isArray(body))throw Error()}catch{return reply({code:"DSF_REQUEST_INVALID"},400)}
 if(auth.browser&&!["prepare","models","load_page","save_page","review_page"].includes(String(body.action)))
  return reply({code:body.action==="submit"?"DSF_REMOTE_WRITES_LOCKED":"DSF_REQUEST_INVALID"},body.action==="submit"?409:400);
 if(body.action==="configure"||body.action==="disconnect"){
  if(initial!=="promoteur")return reply({code:"ACCESS_DENIED"},403);
  await guard();
  const result=body.action==="configure"?await db.from("naxa_dsf_credentials").upsert({pharmacie_id:pharmacy,sealed:await sealDsf(pharmacy,validateCredentials(body),secret),updated_by:actor,updated_at:new Date().toISOString()},{onConflict:"pharmacie_id"}):await db.from("naxa_dsf_credentials").delete().eq("pharmacie_id",pharmacy);
  if(result.error)throw new DsfError("DSF_STORAGE_NOT_READY",503);
  return reply({pharmacy,configured:body.action==="configure"});
 }
 if(["submit","create_remote","patch_remote","delete_remote"].includes(String(body.action)))return reply({code:"DSF_REMOTE_WRITES_LOCKED"},409);
 if(["models","load_page","save_page","review_page","export_local","save_prefill_rule","import_balance"].includes(String(body.action))){
  if(typeof body.preparationId!=="string"||!uuid.test(body.preparationId))throw new DsfError("DSF_SELECTION_INVALID",400);
  const prepId=body.preparationId;
  const prep=await db.from("naxa_dsf_preparations").select("id,exercise,declaration_type,summary,accounting_snapshot").eq("pharmacie_id",pharmacy).eq("id",prepId).maybeSingle();
  if(prep.error)throw new DsfError("DSF_STORAGE_NOT_READY",503);
  if(!prep.data)throw new DsfError("DSF_NOT_FOUND",404);
  const preparation=prep.data;
  const models=dsfModels.filter(m=>m.type===preparation.declaration_type);
  const exerciseCalendar=storedDsfExercise(preparation.exercise,preparation.summary);
  const accountCodes=availableDsfAccounts(preparation.accounting_snapshot,pharmacy,preparation.exercise);
  const mappingInventory=dsfMappingInventory(preparation.declaration_type);
  async function latest(m:DsfModel){
   const r=await db.from("naxa_dsf_page_versions").select("revision,field_values,missing_fields,locally_reviewed,prefill_trace,override_reason").eq("pharmacie_id",pharmacy).eq("preparation_id",prepId).eq("model_version",m.version).eq("page_code",m.page).order("revision",{ascending:false}).limit(1).maybeSingle();
   if(r.error)throw new DsfError("DSF_STORAGE_NOT_READY",503);return r.data;
  }
  async function rulesForPage(m:DsfModel){
   const rules=await db.from("naxa_dsf_prefill_rules").select("field_path,page_code,rule_id,rule").eq("pharmacie_id",pharmacy).eq("declaration_type",preparation.declaration_type).eq("model_version",m.version).in("page_code",[m.page,"identity"]).limit(1001);
   if(rules.error||!Array.isArray(rules.data)||rules.data.length>1000)throw new DsfError("DSF_STORAGE_NOT_READY",503);
   return rules.data as RuleRow[];
  }
  async function coverage(){
   const entries=await Promise.all(models.map(async m=>({m,row:await latest(m),rules:await rulesForPage(m)})));
   const pages=entries.map(({m,row,rules})=>dsfPageCoverage(m,exerciseCalendar,preparation.accounting_snapshot,pharmacy,rules,row));
   const closure=dsfLocalClosure(models,entries.flatMap(({m,row})=>row?[{page:m.page,version:m.version,revision:row.revision,locallyReviewed:row.locally_reviewed,values:row.field_values,trace:row.prefill_trace}]:[]));
   return {catalogueOnly:true,official:false,pages,closure,allKnownPagesReviewed:closure.allKnownPagesReviewed,fieldCount:pages.reduce((n,p)=>n+p.fieldCount,0),missing:pages.reduce((n,p)=>n+p.missing,0)};
  }
  if(body.action==="models"){const progress=await coverage();await guard();return reply({pharmacy,preparationId:prepId,exerciseCalendar,accountingClosureEvidence:preparation.summary?.closureEvidence??null,accountCodes,mappingInventory,models:models.map(({page,version,source,fields})=>({page,version,source,fieldCount:fields.length})),coverage:progress,official:false,submissionEnabled:false})}
  if(body.action==="export_local"){
   const saved=await Promise.all(models.map(async m=>({m,row:await latest(m)})));
   const pages=saved.flatMap(({m,row:r})=>r?[{page:m.page,version:m.version,revision:r.revision,locallyReviewed:r.locally_reviewed,missing:r.missing_fields,body:nestedDsfBody(r.field_values),prefillTrace:r.prefill_trace,overrideReason:r.override_reason}]:[]);
   const closure=dsfLocalClosure(models,saved.flatMap(({m,row})=>row?[{page:m.page,version:m.version,revision:row.revision,locallyReviewed:row.locally_reviewed,values:row.field_values,trace:row.prefill_trace}]:[]));
   await guard();return reply({pharmacy,preparationId:prepId,exercise:preparation.exercise,exerciseCalendar,type:preparation.declaration_type,status:"LOCAL_PREPARATION_ONLY",official:false,submitted:false,complete:false,summary:preparation.summary,accountingSnapshot:preparation.accounting_snapshot,pages,closure,mappingInventory,mappingGuides:models.map(m=>({page:m.page,version:m.version,fields:dsfMappingGuide(m,accountCodes)})),warning:"Référentiel DGI publié, couverture partielle. Non transmissible sans qualification."});
  }
  const model=getDsfModel(preparation.declaration_type,body.version,body.page),previous=await latest(model);
  const revision=previous?.revision??0;
  async function proposalsForPage(){
   return dsfProposals(model,exerciseCalendar,preparation.accounting_snapshot,pharmacy,await rulesForPage(model));
  }
  if(body.action==="save_prefill_rule"){
   if(initial!=="comptable"||body.confirm!==true)throw new DsfError("ACCESS_DENIED",403);
   await requireWrite();
   if(body.revision!==revision)throw new DsfError("DSF_STALE_REVISION",409);
   const batch=dsfRuleBatch(model,body.field,body.rule,body.includeComparatives===true);
   const available=new Set(availableDsfAccounts(preparation.accounting_snapshot,pharmacy,preparation.exercise));
   for(const {rule} of batch)if(rule.kind==="movement"&&rule.codes.some(c=>!available.has(c)))throw new DsfError("DSF_PREFILL_RULE_INVALID",422);
   await requireWrite();
   const saved=await db.from("naxa_dsf_prefill_rules").upsert(batch.map(({field,rule})=>({pharmacie_id:pharmacy,declaration_type:preparation.declaration_type,model_version:model.version,page_code:dsfRulePage(field,model.page),field_path:field,rule_id:crypto.randomUUID(),rule,validated_by:actor,validated_at:new Date().toISOString()})),{onConflict:"pharmacie_id,declaration_type,model_version,page_code,field_path"});
   if(saved.error)throw new DsfError("DSF_STORAGE_NOT_READY",503);
  }
  const proposals=await proposalsForPage(),proposalToken=await dsfProposalToken(proposals);
  const base={pharmacy,preparationId:prepId,model,exerciseCalendar,proposals,proposalToken,mappingGuide:dsfMappingGuide(model,accountCodes),balanceOptions:dsfBalanceOptions(model),balanceRows:dsfBalanceRows(model)};
  if(body.action==="load_page"||body.action==="save_prefill_rule"){
   const checked=dsfDraftValues(model,proposals,previous?.field_values??null);
   await guard();return reply({...base,revision,values:checked.values,missing:checked.missing,prefillTrace:previous?.prefill_trace??{},evidenceMissing:dsfEvidenceMissing(model,checked.values,previous?.prefill_trace),overrideReason:previous?.override_reason??"",arithmeticChecks:dsfArithmeticChecks(model,checked.values),locallyReviewed:previous?.locally_reviewed===true&&checked.missing.length===0&&dsfEvidenceMissing(model,checked.values,previous?.prefill_trace).length===0&&dsfArithmeticChecks(model,checked.values).every(c=>c.status==="matched")});
  }
  await requireWrite();
  if(body.revision!==revision)throw new DsfError("DSF_STALE_REVISION",409);
  const review=body.action==="review_page";
  if(review&&(initial!=="comptable"||body.confirm!==true||!previous))throw new DsfError("ACCESS_DENIED",403);
  if(!review&&body.proposalToken!==proposalToken)throw new DsfError("DSF_PREFILL_CHANGED",409);
  if(body.action==="import_balance"){
   if(initial!=="comptable"||body.confirm!==true)throw new DsfError("ACCESS_DENIED",403);
   const saved=dsfDraftValues(model,proposals,previous?.field_values??null);
   // Preserve the complete saved revision, including intentionally cleared values.
   const initialTrace=previous?.prefill_trace??dsfEditableRevision(model,exerciseCalendar,proposals,Object.fromEntries(Object.entries(saved.values).map(([key,v])=>[key,String(v)])),"").trace;
   const imported=dsfBalanceImport(model,pharmacy,preparation.exercise,preparation.accounting_snapshot,body.balance,saved.values,initialTrace);
   const checked=dsfDraftValues(model,{},imported.values);
   const reason=previous?.override_reason??"";
   await requireWrite();
   const write=await db.from("naxa_dsf_page_versions").insert({preparation_id:prepId,pharmacie_id:pharmacy,model_version:model.version,page_code:model.page,revision:revision+1,actor_id:actor,field_values:checked.values,missing_fields:checked.missing,locally_reviewed:false,prefill_trace:imported.trace,override_reason:reason});
   if(write.error)throw new DsfError(write.error.code==="23505"?"DSF_STALE_REVISION":"DSF_STORAGE_NOT_READY",write.error.code==="23505"?409:503);
   await guard();return reply({...base,revision:revision+1,values:checked.values,missing:checked.missing,prefillTrace:imported.trace,evidenceMissing:dsfEvidenceMissing(model,checked.values,imported.trace),arithmeticChecks:dsfArithmeticChecks(model,checked.values),overrideReason:reason,locallyReviewed:false},201);
  }
  // Reviewing a saved revision never reapplies changed rules or overwrites a correction.
  const checked=review?dsfEditableRevision(model,exerciseCalendar,{},Object.fromEntries(Object.entries(previous!.field_values as Record<string,unknown>).map(([k,v])=>[k,String(v)])),""):dsfEditableRevision(model,exerciseCalendar,proposals,body.values,body.overrideReason);
  if(review&&checked.missing.length)throw new DsfError("DSF_REQUIRED_FIELDS_MISSING",422);
  const arithmeticChecks=dsfArithmeticChecks(model,checked.values);
  if(review&&arithmeticChecks.some(c=>c.status!=="matched"))throw new DsfError("DSF_TOTAL_RECONCILIATION_REQUIRED",422);
  const trace=review?previous!.prefill_trace:dsfRetainBalanceTrace(dsfDocumentedTrace(model,checked.values,checked.trace,body.documentReferences),previous?.prefill_trace);
  if(review&&dsfEvidenceMissing(model,checked.values,trace).length)throw new DsfError("DSF_DOCUMENT_EVIDENCE_REQUIRED",422);
  const overrideReason=review?previous!.override_reason:("overrideReason" in checked?checked.overrideReason:"");
  await requireWrite();
  const write=await db.from("naxa_dsf_page_versions").insert({preparation_id:prepId,pharmacie_id:pharmacy,model_version:model.version,page_code:model.page,revision:revision+1,actor_id:actor,field_values:checked.values,missing_fields:checked.missing,locally_reviewed:review,prefill_trace:trace,override_reason:overrideReason});
  if(write.error)throw new DsfError(write.error.code==="23505"?"DSF_STALE_REVISION":"DSF_STORAGE_NOT_READY",write.error.code==="23505"?409:503);
  await guard();return reply({...base,revision:revision+1,values:checked.values,missing:checked.missing,prefillTrace:trace,evidenceMissing:dsfEvidenceMissing(model,checked.values,trace),arithmeticChecks,overrideReason,locallyReviewed:review},201);

 }
 const {year,type}=validateSelection(body.year,body.type);
 if(body.action==="history"){
  if(initial==="comptable")await requireWrite();
  if(!live)throw new DsfError("DSF_HTTPS_NOT_QUALIFIED",409);
  const config=await db.from("naxa_dsf_credentials").select("sealed,updated_at").eq("pharmacie_id",pharmacy).maybeSingle();
  if(config.error)throw new DsfError("DSF_STORAGE_NOT_READY",503);
  if(!config.data)throw new DsfError("DSF_NOT_CONFIGURED",409);
  await guard();const transport=new DsfTransport(),token=await transport.login(await openDsf(pharmacy,config.data.sealed,secret));
  await guard();const current=await db.from("naxa_dsf_credentials").select("updated_at").eq("pharmacie_id",pharmacy).maybeSingle();
  if(current.error||current.data?.updated_at!==config.data.updated_at)throw new DsfError("DSF_CONFIGURATION_CHANGED",409);
  const list=await transport.list(token,year,type);await guard();
  const last=await db.from("naxa_dsf_credentials").select("updated_at").eq("pharmacie_id",pharmacy).maybeSingle();if(last.error||last.data?.updated_at!==config.data.updated_at)throw new DsfError("DSF_CONFIGURATION_CHANGED",409);
  return reply({pharmacy,year,type,total:list.total,returned:list.records.length,recordsSchemaQualified:false});
 }
 if(body.action!=="prepare")return reply({code:"DSF_REQUEST_INVALID"},400);
 if(initial!=="comptable")throw new DsfError("DSF_ACCOUNTANT_REQUIRED",403);
 await requireWrite();
 const source=await sb.rpc("naxa_dsf_accounting_snapshot",{p_pharmacie:pharmacy,p_year:year});
 if(source.error)throw new DsfError(source.error.code==="42501"?"ACCESS_DENIED":source.error.code==="54000"?"DSF_ACCOUNTING_INCOMPLETE":"DSF_ACCOUNTING_SOURCE_UNAVAILABLE",source.error.code==="42501"?403:409);
 const {summary,snapshot}=validateDsfSnapshot(source.data,pharmacy,year);
 await requireWrite();
 const saved=await db.from("naxa_dsf_preparations").insert({pharmacie_id:pharmacy,exercise:year,declaration_type:type,actor_id:actor,summary,accounting_snapshot:snapshot}).select("id").single();
 if(saved.error)throw new DsfError("DSF_STORAGE_NOT_READY",503);
 return reply({pharmacy,id:saved.data.id,summary},201);
}
async function safe(request:Request){try{return await handle(request)}catch(e){return e instanceof DsfError?reply({code:e.code},e.status):reply({code:"DSF_UNAVAILABLE"},503)}}
export const GET=safe;
export const POST=safe;
