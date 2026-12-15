import {NextResponse} from "next/server";
import {authenticateSupabaseBearer} from "@/lib/supabase/bearer-auth";
import {supabaseAdmin} from "@/lib/supabase/server";
import {DsfError,DsfTransport,validateCredentials,validateSelection} from "@/lib/dsf/transport";
import {dsfModels,getDsfModel,dsfPageWithExercise,dsfAutomaticFields,nestedDsfBody,type DsfModel} from "@/lib/dsf/models";
import {storedDsfExercise} from "@/lib/dsf/exercise";
import {openDsf,sealDsf} from "@/lib/dsf/vault";
import {prepareDsfAccounting} from "@/lib/dsf/accounting";
import {accountingSourceIncomplete} from "@/lib/compta/accounting-period";
import type {CompteComptable,EcritureComptable} from "@/lib/compta/types";
export const dynamic="force-dynamic";
const reply=(body:unknown,status=200)=>NextResponse.json(body,{status,headers:{"Cache-Control":"private, no-store"}});
const uuid=/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
async function handle(request:Request){
 const auth=await authenticateSupabaseBearer(request);
 if(!auth.ok)return reply({code:auth.code},auth.status);
 const pharmacy=new URL(request.url).searchParams.get("pharmacy");
 if(!pharmacy||!uuid.test(pharmacy))return reply({code:"DSF_SELECTION_INVALID"},400);
 const sb=auth.supabase,actor=auth.user.id,confirmed=!!auth.user.email_confirmed_at;
 async function role(){
  const [profile,r]=await Promise.all([sb.from("profiles").select("actif,age_verified").eq("id",actor).maybeSingle(),sb.rpc("naxa_business_function")]);
  if(profile.error||profile.data?.actif!==true||profile.data?.age_verified!==true||!confirmed||r.error)return null;
  if(r.data==="promoteur"){const x=await sb.rpc("my_pharmacies");return !x.error&&Array.isArray(x.data)&&x.data.includes(pharmacy)?"promoteur":null}
  if(r.data!=="comptable")return null;
  const [active,scope,priv]=await Promise.all([sb.rpc("naxa_active_role_pharmacy"),sb.rpc("compta_scope_autorise",{p_pharmacie:pharmacy}),sb.rpc("naxa_can",{p_privilege:"MANAGE_ACCOUNTING",p_pharmacie:pharmacy,p_target:null})]);
  return !active.error&&!scope.error&&!priv.error&&active.data===pharmacy&&scope.data===true&&priv.data===true?"comptable":null;
 }
 const initial=await role();if(!initial)return reply({code:"ACCESS_DENIED"},403);
 async function guard(){if(await role()!==initial)throw new DsfError("ACCESS_DENIED",403)}
 const db=supabaseAdmin(),secret=process.env.NAXA_DSF_VAULT_KEY,live=process.env.NAXA_DSF_HTTPS_VERIFIED==="true";
 if(request.method==="GET"){
  const [config,drafts]=await Promise.all([db.from("naxa_dsf_credentials").select("updated_at").eq("pharmacie_id",pharmacy).maybeSingle(),db.from("naxa_dsf_preparations").select("id,exercise,declaration_type,summary,created_at").eq("pharmacie_id",pharmacy).order("created_at",{ascending:false}).limit(20)]);
  if(config.error||drafts.error)throw new DsfError("DSF_STORAGE_NOT_READY",503);
  await guard();return reply({pharmacy,configured:!!config.data,canConfigure:initial==="promoteur",vaultReady:!!secret&&/^[a-fA-F0-9]{64}$/.test(secret),liveReadEnabled:live,remoteWritesEnabled:false,submissionEnabled:false,preparations:drafts.data});
 }
 if(Number(request.headers.get("content-length")??"0")>131072)return reply({code:"DSF_REQUEST_INVALID"},413);
 const reader=request.body?.getReader();if(!reader)return reply({code:"DSF_REQUEST_INVALID"},400);
 const decoder=new TextDecoder();let raw="",bytes=0;
 while(true){const part=await reader.read();if(part.done)break;bytes+=part.value.byteLength;if(bytes>131072){await reader.cancel();return reply({code:"DSF_REQUEST_INVALID"},413)}raw+=decoder.decode(part.value,{stream:true})}
 raw+=decoder.decode();
 let body:Record<string,unknown>;try{body=JSON.parse(raw);if(!body||typeof body!=="object"||Array.isArray(body))throw Error()}catch{return reply({code:"DSF_REQUEST_INVALID"},400)}
 if(body.action==="configure"||body.action==="disconnect"){
  if(initial!=="promoteur")return reply({code:"ACCESS_DENIED"},403);
  await guard();
  const result=body.action==="configure"?await db.from("naxa_dsf_credentials").upsert({pharmacie_id:pharmacy,sealed:await sealDsf(pharmacy,validateCredentials(body),secret),updated_by:actor,updated_at:new Date().toISOString()},{onConflict:"pharmacie_id"}):await db.from("naxa_dsf_credentials").delete().eq("pharmacie_id",pharmacy);
  if(result.error)throw new DsfError("DSF_STORAGE_NOT_READY",503);
  return reply({pharmacy,configured:body.action==="configure"});
 }
 if(["submit","create_remote","patch_remote","delete_remote"].includes(String(body.action)))return reply({code:"DSF_REMOTE_WRITES_LOCKED"},409);
 if(["models","load_page","save_page","review_page","export_local"].includes(String(body.action))){
  if(typeof body.preparationId!=="string"||!uuid.test(body.preparationId))throw new DsfError("DSF_SELECTION_INVALID",400);
  const prepId=body.preparationId;
  const prep=await db.from("naxa_dsf_preparations").select("id,exercise,declaration_type,summary").eq("pharmacie_id",pharmacy).eq("id",prepId).maybeSingle();
  if(prep.error)throw new DsfError("DSF_STORAGE_NOT_READY",503);
  if(!prep.data)throw new DsfError("DSF_NOT_FOUND",404);
  const preparation=prep.data;
  const models=dsfModels.filter(m=>m.type===preparation.declaration_type);
  const exerciseCalendar=storedDsfExercise(preparation.exercise,preparation.summary);
  async function latest(m:DsfModel){
   const r=await db.from("naxa_dsf_page_versions").select("revision,field_values,missing_fields,locally_reviewed").eq("pharmacie_id",pharmacy).eq("preparation_id",prepId).eq("model_version",m.version).eq("page_code",m.page).order("revision",{ascending:false}).limit(1).maybeSingle();
   if(r.error)throw new DsfError("DSF_STORAGE_NOT_READY",503);return r.data;
  }
  if(body.action==="models"){await guard();return reply({pharmacy,preparationId:prepId,exerciseCalendar,models:models.map(({page,version,source,fields})=>({page,version,source,fieldCount:fields.length})),official:false,submissionEnabled:false})}
  if(body.action==="export_local"){
   const pages=await Promise.all(models.map(async m=>{const r=await latest(m);return r?{page:m.page,version:m.version,revision:r.revision,locallyReviewed:r.locally_reviewed,missing:r.missing_fields,body:nestedDsfBody(r.field_values)}:null}));
   await guard();return reply({pharmacy,preparationId:prepId,exercise:preparation.exercise,exerciseCalendar,type:preparation.declaration_type,status:"LOCAL_PREPARATION_ONLY",official:false,submitted:false,complete:false,summary:preparation.summary,pages:pages.filter(Boolean),warning:"Référentiel DGI publié, couverture partielle. Non transmissible sans qualification."});
  }
  const model=getDsfModel(preparation.declaration_type,body.version,body.page),previous=await latest(model);
  const revision=previous?.revision??0;
  const automatic=dsfAutomaticFields(model,exerciseCalendar);
  if(body.action==="load_page"){
   const checked=dsfPageWithExercise(model,Object.fromEntries(Object.entries(previous?.field_values??{}).map(([k,v])=>[k,String(v)])),exerciseCalendar);
   const unchanged=Object.entries(automatic).every(([k,v])=>String(previous?.field_values?.[k]??"")===v);
   await guard();return reply({pharmacy,preparationId:prepId,model,exerciseCalendar,automaticFields:Object.keys(automatic),revision,values:checked.values,missing:checked.missing,locallyReviewed:unchanged&&(previous?.locally_reviewed??false)});
  }
  if(body.revision!==revision)throw new DsfError("DSF_STALE_REVISION",409);
  const review=body.action==="review_page";
  if(review&&(initial!=="comptable"||body.confirm!==true||!previous))throw new DsfError("ACCESS_DENIED",403);
  const input=review?Object.fromEntries(Object.entries(previous!.field_values as Record<string,unknown>).map(([k,v])=>[k,String(v)])):body.values;
  const checked=dsfPageWithExercise(model,input,exerciseCalendar);
  if(review&&checked.missing.length)throw new DsfError("DSF_REQUIRED_FIELDS_MISSING",422);
  await guard();
  const write=await db.from("naxa_dsf_page_versions").insert({preparation_id:prepId,pharmacie_id:pharmacy,model_version:model.version,page_code:model.page,revision:revision+1,actor_id:actor,field_values:checked.values,missing_fields:checked.missing,locally_reviewed:review});
  if(write.error)throw new DsfError(write.error.code==="23505"?"DSF_STALE_REVISION":"DSF_STORAGE_NOT_READY",write.error.code==="23505"?409:503);
  await guard();return reply({pharmacy,preparationId:prepId,model,exerciseCalendar,automaticFields:Object.keys(automatic),revision:revision+1,values:checked.values,missing:checked.missing,locallyReviewed:review},201);
 }
 const {year,type}=validateSelection(body.year,body.type);
 if(body.action==="history"){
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
 const start=year+"-01-01",end=year+"-12-31",limit=5000;
 const [periods,events,entries]=await Promise.all([
  sb.from("compta_periodes").select("id,date_debut,date_fin,statut",{count:"exact"}).eq("pharmacie_id",pharmacy).lte("date_debut",end).gte("date_fin",start).limit(limit),
  sb.from("compta_evenement").select("statut",{count:"exact"}).eq("pharmacie_id",pharmacy).gte("date_evenement",start+"T00:00:00+01:00").lt("date_evenement",(year+1)+"-01-01T00:00:00+01:00").limit(limit),
  sb.from("compta_ecriture").select("id,pharmacie_id,date_ecriture,journal_code,libelle,reference_source",{count:"exact"}).eq("pharmacie_id",pharmacy).gte("date_ecriture",start).lte("date_ecriture",end).limit(limit)
 ]);
 if([periods,events,entries].some(x=>x.error||accountingSourceIncomplete(x.count,x.data?.length??0)))throw new DsfError("DSF_ACCOUNTING_INCOMPLETE",409);
 const es=entries.data??[];
 const lr=await sb.from("compta_ligne").select("ecriture_id,compte_id,libelle,debit_fcfa,credit_fcfa",{count:"exact"}).eq("pharmacie_id",pharmacy).in("ecriture_id",es.length?es.map(e=>e.id):["00000000-0000-0000-0000-000000000000"]).limit(limit);
 const ar=await sb.from("compta_plan_comptable").select("id,code,libelle,statut",{count:"exact"}).eq("pharmacie_id",pharmacy).limit(limit);
 if([lr,ar].some(x=>x.error||accountingSourceIncomplete(x.count,x.data?.length??0)))throw new DsfError("DSF_ACCOUNTING_INCOMPLETE",409);
 const mapped:EcritureComptable[]=es.map(e=>({id:e.id,pharmacieId:e.pharmacie_id,dateEcriture:e.date_ecriture,journalCode:e.journal_code,libelle:e.libelle,referenceSource:e.reference_source,lignes:(lr.data??[]).filter(l=>l.ecriture_id===e.id).map(l=>({compteId:l.compte_id,libelle:l.libelle,debitFcfa:l.debit_fcfa,creditFcfa:l.credit_fcfa}))}));
 let summary;try{summary=prepareDsfAccounting({pharmacy,year,periods:periods.data??[],events:events.data??[],entries:mapped,accounts:(ar.data??[]) as CompteComptable[],complete:true})}catch{throw new DsfError("DSF_ACCOUNTING_REVIEW_REQUIRED",409)}
 await guard();
 const saved=await db.from("naxa_dsf_preparations").insert({pharmacie_id:pharmacy,exercise:year,declaration_type:type,actor_id:actor,summary}).select("id").single();
 if(saved.error)throw new DsfError("DSF_STORAGE_NOT_READY",503);
 return reply({pharmacy,id:saved.data.id,summary},201);
}
async function safe(request:Request){try{return await handle(request)}catch(e){return e instanceof DsfError?reply({code:e.code},e.status):reply({code:"DSF_UNAVAILABLE"},503)}}
export const GET=safe;
export const POST=safe;
