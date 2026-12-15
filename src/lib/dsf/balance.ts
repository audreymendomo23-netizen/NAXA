import type {DsfModel} from "./models";
import {DsfError} from "./transport";
const pdf="https://www.impots.cm/sites/default/files/uploads/annexe_dsf_revise_syscohada_systeme_normal.pdf";
const record=(x:unknown):Record<string,unknown>|null=>x&&typeof x==="object"&&!Array.isArray(x)?x as Record<string,unknown>:null;
const fail=(code="DSF_BALANCE_INVALID")=>new DsfError(code,422);
const reference=(v:unknown)=>{if(typeof v!=="string"||!v.trim()||v.length>300)throw fail();return v.trim()};
const amount=(v:unknown)=>{if(typeof v!=="string"||!/^\d{1,24}$/.test(v))throw fail();return BigInt(v)};
const safe=(v:bigint)=>{if(v<0n||v>BigInt(Number.MAX_SAFE_INTEGER))throw fail();return Number(v)};
export function dsfBalanceOptions(model:DsfModel){
 if(model.type!=="dsf"||model.version!==2020)return [];
 const source=model.page==="note17"?"supplier":model.page==="note82"?"receivable":null;if(!source)return [];
 // Printed detail labels, independent from JSON row numbers. No inferred row order.
 const labels=source==="supplier"?[
 ["ordinary","Dettes fournisseurs hors groupe"],["bills","Effets fournisseurs hors groupe"],["group","Dettes et effets fournisseurs du groupe"],["unbilled","Factures non parvenues hors groupe"],["unbilled_group","Factures non parvenues du groupe"]
 ]:[
 ["state","État et collectivités"],["international","Organismes internationaux"],["partners","Apporteurs, associés et groupe"],["transition","Ajustement transitoire SYSCOHADA"],["other","Autres débiteurs"],["branches","Comptes permanents des établissements et succursales"],["link","Liaison des charges et produits"],["joint","Liaison des sociétés en participation"]
 ];
 return labels.map(([key,label])=>({key,label,side:source==="supplier"?"credit":"debit",reference:pdf+"#page="+(source==="supplier"?36:26)}));
}
export function dsfBalanceRows(model:DsfModel){
 const roots=[...new Set(model.fields.filter(f=>/^r\d+\.anneen$/.test(f.path)).map(f=>f.path.split(".")[0]))];
 return dsfBalanceOptions(model).length?roots:[];
}
function fields(model:DsfModel,row:string){
 const suffixes=model.page==="note17"?["anneen","anneenmin1","dettesaunauplus","dettesaplus2ansauplus","dettesaplux2ans"]:["anneen","anneenmin1","creancesaunauplus","creancesaplus2ansauplus","creancesaplux2ans"];
 const paths=suffixes.map(s=>row+"."+s);
 if(!paths.every(path=>model.fields.some(f=>f.path===path&&f.kind==="number")))throw fail();
 return paths;
}
export function dsfBalanceImport(model:DsfModel,pharmacy:string,year:number,snapshot:unknown,input:unknown,existing:Record<string,string|number>,trace:unknown){
 const s=record(snapshot),src=record(input);
 if(!src||src.year!==year||src.confirmed!==true||src.openingExcludedFromMovements!==true||!Array.isArray(src.rows)||src.rows.length<1||src.rows.length>13)throw fail();
 if(!s||s.pharmacy!==pharmacy||s.year!==year||s.kind!=="annual_ledger_movements_not_opening_balances"||!Array.isArray(s.years))throw fail("DSF_BALANCE_SOURCE_UNAVAILABLE");
 const y=record(s.years.find(raw=>record(raw)?.year===year));
 if(!y||record(y.exerciseCalendar)?.calendarVerified!==true||record(y.exerciseCalendar)?.periodsClosed!==true||y.pendingEvents!==0||typeof y.entryCount!=="number"||y.entryCount<=0||!Array.isArray(y.accounts))throw fail("DSF_BALANCE_SOURCE_UNAVAILABLE");
 const options=dsfBalanceOptions(model),rows=dsfBalanceRows(model),old=record(trace)??{};
 const values={...existing},out:Record<string,unknown>={...old};
 const boundRows=new Map<string,string>(),boundLabels=new Map<string,string>(),boundCodes=new Map<string,string>();
 for(const [path,item] of Object.entries(old)){
  const b=record(record(item)?.balanceEvidence);
  if(!b||!Object.hasOwn(existing,path)||record(item)?.value!==existing[path])continue;
  if(typeof b.row!=="string"||typeof b.labelKey!=="string"||!Array.isArray(b.accounts))throw fail();
  boundRows.set(b.row,b.labelKey);boundLabels.set(b.labelKey,b.row);
  for(const raw of b.accounts){const c=record(raw)?.code;if(typeof c==="string")boundCodes.set(c,b.row)}
 }
 const batchRows=new Set<string>();
 for(const raw of src.rows){
  const row=record(raw);if(!row||typeof row.row!=="string"||!rows.includes(row.row)||batchRows.has(row.row))throw fail();
  const key=row.row;batchRows.add(key);
  const option=options.find(x=>x.key===row.labelKey);if(!option)throw fail();
  if(boundRows.has(key)&&boundRows.get(key)!==option.key||boundLabels.has(option.key)&&boundLabels.get(option.key)!==key)throw fail("DSF_BALANCE_BINDING_CONFLICT");
  const bindingEvidence=reference(row.bindingEvidence),documentReference=reference(row.documentReference);
  const previous=amount(row.previousBalance);
  if(!Array.isArray(row.accounts)||row.accounts.length<1||row.accounts.length>30||!Array.isArray(row.maturities)||row.maturities.length!==3)throw fail();
  const seen=new Set<string>();let opening=0n,closing=0n;
  const accounts=row.accounts.map(raw=>{
   const a=record(raw);
   if(!a||typeof a.code!=="string"||!a.code||seen.has(a.code)||boundCodes.has(a.code)&&boundCodes.get(a.code)!==key)throw fail("DSF_BALANCE_BINDING_CONFLICT");
   seen.add(a.code);
   const matches=(y.accounts as unknown[]).map(record).filter(x=>x?.code===a.code);
   if(matches.length!==1)throw fail("DSF_BALANCE_SOURCE_UNAVAILABLE");
   const movementDebit=amount(matches[0]?.debitFcfa),movementCredit=amount(matches[0]?.creditFcfa);
   const od=amount(a.openingDebit),oc=amount(a.openingCredit),cd=amount(a.closingDebit),cc=amount(a.closingCredit);
   if(od-oc+movementDebit-movementCredit!==cd-cc)throw fail("DSF_BALANCE_RECONCILIATION");
   // Gross debit/credit from the verified auxiliary source, never from netting.
   opening+=option.side==="debit"?od:oc;closing+=option.side==="debit"?cd:cc;
   return {code:a.code,openingDebit:String(od),openingCredit:String(oc),movementDebit:String(movementDebit),movementCredit:String(movementCredit),closingDebit:String(cd),closingCredit:String(cc)};
  });
  const openingReconciliation=previous===opening?null:reference(row.openingReconciliation);
  const buckets=row.maturities.map(amount);
  if(buckets.reduce((n,x)=>n+x,0n)!==closing)throw fail("DSF_BALANCE_MATURITY_MISMATCH");
  const paths=fields(model,key),numbers=[closing,previous,...buckets].map(safe);
  const evidence={row:key,labelKey:option.key,label:option.label,side:option.side,year,reference:option.reference,bindingEvidence,documentReference,openingReconciliation,accounts,maturities:buckets.map(String),previousBalance:String(previous)};
  for(let i=0;i<paths.length;i++){
   const path=paths[i],value=numbers[i];
   if(Object.hasOwn(values,path)&&values[path]!==value)throw fail("DSF_BALANCE_EXISTING_VALUE");
   values[path]=value;out[path]={origin:"manual",value,documentReference,balanceEvidence:evidence};
  }
  boundRows.set(key,option.key);boundLabels.set(option.key,key);for(const c of accounts)boundCodes.set(c.code,key);
 }
 return {values,trace:out};
}
export function dsfRetainBalanceTrace(current:Record<string,unknown>,previous:unknown){
 const old=record(previous)??{},out={...current},groups=new Map<string,string[]>();
 for(const [path,raw] of Object.entries(old)){
  const b=record(record(raw)?.balanceEvidence);
  if(b&&typeof b.row==="string"){const group=groups.get(b.row)??[];group.push(path);groups.set(b.row,group)}
 }
 for(const [path,raw] of Object.entries(out)){const item=record(raw);if(item&&Object.hasOwn(item,"balanceEvidence")){const {balanceEvidence:_,...rest}=item;out[path]=rest}}
 for(const group of groups.values()){
  if(group.length!==5||!group.every(path=>{const a=record(current[path]),b=record(old[path]);return !!a&&!!b&&a.value===b.value&&a.documentReference===b.documentReference}))continue;
  for(const path of group){const a=record(current[path])!,b=record(old[path])!;out[path]={...a,balanceEvidence:b.balanceEvidence}}
 }
 return out;
}
