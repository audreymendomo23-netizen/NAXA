import {DsfError} from "./transport";
import {dsfMovementAllowed,dsfArithmeticChecks} from "./mapping";
import {dsfAutomaticFields,validateDsfPage,type DsfModel} from "./models";
import {validAccountingDate} from "../compta/accounting-period";
import type {DsfExercise} from "./exercise";
type Measure="debit"|"credit"|"netDebit"|"netCredit";
export type DsfRule={kind:"identity";value:string;evidence:string}|{kind:"movement";codes:string[];offset:number;measure:Measure;evidence:string};
export type RuleRow={field_path:string;page_code:string;rule_id:string;rule:unknown};
export type Proposal={value:string;source:"calendar"|"identity"|"accounting";reference:string;ruleId?:string;year?:number;codes?:string[];measure?:Measure;provisional?:boolean};
type Proposals=Record<string,Proposal>;
const object=(x:unknown):Record<string,unknown>|null=>x!==null&&typeof x==="object"&&!Array.isArray(x)?x as Record<string,unknown>:null;
const fail=(code="DSF_PREFILL_RULE_INVALID")=>new DsfError(code,422);
const identityFields=["desigEntite","numerodIdent"];
const measures=["debit","credit","netDebit","netCredit"];
export function validateDsfRule(model:DsfModel,path:unknown,input:unknown):DsfRule{
 const field=model.fields.find(f=>f.path===path),r=object(input);
 if(!field||!r||typeof r.evidence!=="string"||!r.evidence.trim()||r.evidence.length>500)throw fail();
 const evidence=r.evidence.trim();
 if(r.kind==="identity"){
  if(field.kind!=="string"||!identityFields.includes(field.path)||typeof r.value!=="string"||!r.value.trim()||r.value.length>200)throw fail();
  return {kind:"identity",value:r.value.trim(),evidence};
 }
 if(r.kind!=="movement"||!dsfMovementAllowed(model,field.path)||field.kind!=="number"||field.path==="dureeMois"||!Array.isArray(r.codes)||!r.codes.length||r.codes.length>30||r.codes.some(c=>typeof c!=="string"||!c.trim()||c.length>32)||new Set(r.codes).size!==r.codes.length||typeof r.offset!=="number"||![0,1,2].includes(r.offset)||typeof r.measure!=="string"||!measures.includes(r.measure))throw fail();
 return {kind:"movement",codes:r.codes as string[],offset:r.offset,measure:r.measure as Measure,evidence};
}
export function dsfRulePage(path:string,page:string){return identityFields.includes(path)?"identity":page}
function snapshotYears(snapshot:unknown,pharmacy:string,year:number){
 const s=object(snapshot);if(!s||s.pharmacy!==pharmacy||s.year!==year||s.kind!=="annual_ledger_movements_not_opening_balances"||!Array.isArray(s.years))return [];
 return s.years.map(object).filter((x):x is Record<string,unknown>=>x!==null);
}
export function availableDsfAccounts(snapshot:unknown,pharmacy:string,year:number){
 const codes=new Set<string>();
 for(const y of snapshotYears(snapshot,pharmacy,year))if(Array.isArray(y.accounts))for(const raw of y.accounts){const a=object(raw);if(typeof a?.code==="string")codes.add(a.code)}
 return [...codes].sort();
}
export function dsfProposals(model:DsfModel,calendar:DsfExercise,snapshot:unknown,pharmacy:string,rules:RuleRow[]):Proposals{
 const out:Proposals={};
 for(const [path,value] of Object.entries(dsfAutomaticFields(model,calendar)))out[path]={value,source:"calendar",reference:"Périodes comptables de la préparation",year:calendar.year};
 const years=snapshotYears(snapshot,pharmacy,calendar.year);
 for(const field of model.fields){
  const row=rules.find(r=>r.field_path===field.path&&r.page_code===dsfRulePage(field.path,model.page));
  if(!row)continue;
  let rule:DsfRule;try{rule=validateDsfRule(model,field.path,row.rule)}catch{continue}
  if(rule.kind==="identity"){out[field.path]={value:rule.value,source:"identity",reference:rule.evidence,ruleId:row.rule_id};continue}
  const year=calendar.year-rule.offset,y=years.find(x=>x.year===year);
  // A missing account is unknown, never silently zero. Open years are only
  // provisional proposals; incomplete calendars cannot establish a full year.
  if(!y||object(y.exerciseCalendar)?.calendarVerified!==true||typeof y.pendingEvents!=="number"||typeof y.entryCount!=="number"||y.entryCount<=0||!Array.isArray(y.accounts))continue;
  // The full-year ledger includes potential year-end nominal account closing
  // entries. A closed period alone does not qualify a fiscal flow or balance.
  const provisional=true;
  let total=0n,valid=true;
  for(const code of rule.codes){
   const rows=y.accounts.map(object).filter(a=>a?.code===code);
   const a=rows[0];
   if(rows.length!==1||typeof a?.debitFcfa!=="string"||typeof a.creditFcfa!=="string"||!/^\d+$/.test(a.debitFcfa)||!/^\d+$/.test(a.creditFcfa)){valid=false;break}
   const d=BigInt(a.debitFcfa),c=BigInt(a.creditFcfa);total+=rule.measure==="debit"?d:rule.measure==="credit"?c:rule.measure==="netDebit"?d-c:c-d;
  }
  if(!valid||total>BigInt(Number.MAX_SAFE_INTEGER)||total<BigInt(Number.MIN_SAFE_INTEGER))continue;
  out[field.path]={value:String(total),source:"accounting",reference:rule.evidence,ruleId:row.rule_id,year,codes:rule.codes,measure:rule.measure,provisional};
 }
 return out;
}
export function dsfDraftValues(model:DsfModel,proposals:Proposals,previous:unknown|null){
 const saved=object(previous);
 const input=previous===null?Object.fromEntries(Object.entries(proposals).map(([k,v])=>[k,v.value])):Object.fromEntries(Object.entries(saved??{}).map(([k,v])=>[k,String(v)]));
 return validateDsfPage(model,input);
}
export async function dsfProposalToken(proposals:Proposals){
 const text=JSON.stringify(Object.keys(proposals).sort().map(k=>[k,proposals[k]]));
 return Array.from(new Uint8Array(await crypto.subtle.digest("SHA-256",new TextEncoder().encode(text))),b=>b.toString(16).padStart(2,"0")).join("");
}
export function dsfEditableRevision(model:DsfModel,calendar:DsfExercise,proposals:Proposals,input:unknown,reason:unknown){
 const checked=validateDsfPage(model,input);
 const date=checked.values.exerciceClos,duration=checked.values.dureeMois;
 if(date!==undefined&&(typeof date!=="string"||!validAccountingDate(date)||!date.startsWith(calendar.year+"-")))throw fail("DSF_DATE_INVALID");
 if(duration!==undefined&&(typeof duration!=="number"||duration<1||duration>12))throw fail("DSF_DURATION_INVALID");
 const overrides=Object.keys(proposals).filter(k=>String(checked.values[k]??"")!==proposals[k].value);
 const normalized=typeof reason==="string"?reason.trim():"";
 if(overrides.length&&(!normalized||normalized.length>1000))throw fail("DSF_OVERRIDE_REASON_REQUIRED");
 const trace=Object.fromEntries(model.fields.filter(f=>Object.hasOwn(proposals,f.path)||Object.hasOwn(checked.values,f.path)).map(f=>{
  const k=f.path,p=proposals[k],value=checked.values[k]??null;
  return [k,{origin:p?(String(value??"")===p.value?"automatic":"manual_override"):"manual",value,...(p?{proposal:p}:{}),...(p&&String(value??"")!==p.value?{reason:normalized}:{})}];
 }));
 return {...checked,trace,overrideReason:overrides.length?normalized:"",overrides};
}

/** Explicitly labelled annual columns only; no inferred ratio, total or balance. */
export function dsfComparativeFields(model:DsfModel,path:string){
 const match=/^(.*)\.(anneeN|anneeN-1|anneeNmin1|anneeNmin2|N|Nmin1|Nmin2)$/i.exec(path);
 if(!match)return [];
 const offset=(suffix:string)=>/^(anneen|n)$/i.test(suffix)?0:/^(anneen-1|anneenmin1|nmin1)$/i.test(suffix)?1:2;
 return model.fields.flatMap(f=>{
  const m=/^(.*)\.(anneeN|anneeN-1|anneeNmin1|anneeNmin2|N|Nmin1|Nmin2)$/i.exec(f.path);
  return f.kind==="number"&&m&&m[1]===match[1]? [{path:f.path,offset:offset(m[2])}]:[];
 });
}
export function dsfRuleBatch(model:DsfModel,path:unknown,input:unknown,comparative:boolean){
 const rule=validateDsfRule(model,path,input);
 const field=String(path);
 if(!comparative)return [{field,rule}];
 if(rule.kind!=="movement")throw fail();
 const fields=dsfComparativeFields(model,field);
 if(fields.length<2||new Set(fields.map(f=>f.offset)).size!==fields.length||fields.find(f=>f.path===field)?.offset!==rule.offset)throw fail();
 return fields.map(f=>({field:f.path,rule:validateDsfRule(model,f.path,{...rule,offset:f.offset})}));
}
export function dsfPageCoverage(model:DsfModel,calendar:DsfExercise,snapshot:unknown,pharmacy:string,rules:RuleRow[],previous:{field_values:unknown;locally_reviewed:boolean;revision:number}|null){
 const proposals=dsfProposals(model,calendar,snapshot,pharmacy,rules);
 const checked=dsfDraftValues(model,proposals,previous?.field_values??null);
 const fields=model.fields.map(f=>{
  const row=rules.find(r=>r.field_path===f.path&&r.page_code===dsfRulePage(f.path,model.page));
  let configured=false;
  if(row)try{validateDsfRule(model,f.path,row.rule);configured=true}catch{}
  const proposal=proposals[f.path];
  const status=proposal?(proposal.provisional?"provisional":"automatic"):configured?"source_unavailable":f.path==="exerciceClos"||f.path==="dureeMois"?"source_unavailable":f.kind==="number"||identityFields.includes(f.path)?"mapping_required":"manual";
  return {path:f.path,required:f.required,status,filled:Object.hasOwn(checked.values,f.path)};
 });
 return {page:model.page,version:model.version,fieldCount:fields.length,required:fields.filter(f=>f.required).length,missing:checked.missing.length,automatic:fields.filter(f=>f.status==="automatic").length,provisional:fields.filter(f=>f.status==="provisional").length,sourceUnavailable:fields.filter(f=>f.status==="source_unavailable").length,mappingRequired:fields.filter(f=>f.status==="mapping_required").length,manual:fields.filter(f=>f.status==="manual").length,revision:previous?.revision??0,locallyReviewed:previous?.locally_reviewed===true&&checked.missing.length===0,fields};
}

/** Documentary evidence is exercise/revision-specific, never a reusable accounting rule. */
export function dsfDocumentedTrace(model:DsfModel,values:Record<string,string|number>,trace:unknown,input:unknown){
 const current=object(trace)??{};
 const refs=input===undefined?{}:object(input);
 if(!refs)throw fail("DSF_EVIDENCE_INVALID");
 const result:Record<string,unknown>={...current};
 for(const [path,raw] of Object.entries(refs)){
  if(!model.fields.some(f=>f.path===path)||!Object.hasOwn(values,path)||typeof raw!=="string"||raw.length>500||!raw.trim())throw fail("DSF_EVIDENCE_INVALID");
  const item=object(current[path]);
  if(!item||item.value!==values[path])throw fail("DSF_EVIDENCE_INVALID");
  result[path]={...item,documentReference:raw.trim()};
 }
 return result;
}
export function dsfEvidenceMissing(model:DsfModel,values:Record<string,string|number>,trace:unknown){
 const items=object(trace)??{};
 return model.fields.filter(f=>{
  if(!Object.hasOwn(values,f.path))return false;
  if(f.kind!=="number"&&f.path!=="numerodIdent"&&f.path!=="desigEntite"&&f.path!=="exerciceClos")return false;
  const item=object(items[f.path]),proposal=object(item?.proposal);
  if(item?.value!==values[f.path])return true;
  if(item.origin==="automatic"&&proposal&&proposal.source!=="accounting"&&proposal.provisional!==true&&String(values[f.path])===proposal.value&&typeof proposal.reference==="string"&&proposal.reference.trim())return false;
  return typeof item.documentReference!=="string"||!item.documentReference.trim()||item.documentReference.length>500;
 }).map(f=>f.path);
}
export function dsfLocalClosure(models:readonly DsfModel[],saved:readonly {page:string;version:number;revision:number;locallyReviewed:boolean;values:Record<string,string|number>;trace:unknown}[]){
 const pages=models.map(m=>{
  const row=saved.find(x=>x.page===m.page&&x.version===m.version);
  const checked=dsfDraftValues(m,{},row?.values??{});
  const evidenceMissing=dsfEvidenceMissing(m,checked.values,row?.trace);
  const arithmeticChecks=dsfArithmeticChecks(m,checked.values);
  return {page:m.page,version:m.version,revision:row?.revision??0,missing:checked.missing,evidenceMissing,arithmeticChecks,reviewed:!!row&&row.locallyReviewed&&checked.missing.length===0&&evidenceMissing.length===0&&arithmeticChecks.every(c=>c.status==="matched")};
 });
 return {catalogueOnly:true,official:false,submitted:false,submissionEnabled:false,allKnownPagesReviewed:pages.length>0&&pages.every(p=>p.reviewed),pages,blockers:["OFFICIAL_CATALOGUE_AND_MAPPING_UNVERIFIED","OPENING_BALANCES_AND_ANNEXES_UNVERIFIED","DGI_SUBMISSION_CONTRACT_UNVERIFIED",...(pages.length===0||pages.some(p=>!p.reviewed)?["LOCAL_REVIEW_INCOMPLETE"]:[])]};
}
