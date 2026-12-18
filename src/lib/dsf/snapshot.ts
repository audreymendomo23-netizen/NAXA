import {montantFcfa} from "../compta/calculs";
import {dsfExercise} from "./exercise";
import {DsfError} from "./transport";
const fail=()=>new DsfError("DSF_ACCOUNTING_REVIEW_REQUIRED",409);
function record(v:unknown):Record<string,unknown>{if(!v||typeof v!=="object"||Array.isArray(v))throw fail();return v as Record<string,unknown>}
function count(v:unknown){if(typeof v!=="number"||!Number.isSafeInteger(v)||v<0)throw fail();return v}
function amount(v:unknown){if(typeof v!=="string"||!/^\d+$/.test(v))throw fail();return montantFcfa(v)}
const closureCodes=["dotations","paie","tva","stock","rapprochements","regularisations","a_nouveaux"] as const;
export function dsfClosureEvidence(raw:unknown,periods:unknown[],year:number){
 if(raw===undefined)return {controls:[],missing:[...closureCodes],attested:false};
 if(!Array.isArray(raw)||raw.length>7)throw fail();
 const yearEnd=periods.map(record).filter(p=>p.date_fin===year+"-12-31"&&typeof p.date_debut==="string"&&p.date_debut>=year+"-01-01"&&p.statut==="cloturee");
 const seen=new Set<string>();
 const controls=raw.map(item=>{
  const c=record(item);
  if(typeof c.code!=="string"||!(closureCodes as readonly string[]).includes(c.code)||seen.has(c.code)||yearEnd.length!==1||typeof c.periodId!=="string"||!c.periodId||c.periodId!==yearEnd[0].id)throw fail();
  seen.add(c.code);
  if(!["a_controler","valide","non_applicable"].includes(String(c.status)))throw fail();
  const ref=typeof c.reference==="string"?c.reference.trim():"",reason=typeof c.reason==="string"?c.reason.trim():"";
  if(ref.length>500||reason.length>500)throw fail();
  const checked=typeof c.actor==="string"&&!!c.actor&&typeof c.checkedAt==="string"&&Number.isFinite(Date.parse(c.checkedAt));
  const attested=checked&&(c.status==="valide"&&!!ref||c.status==="non_applicable"&&!!reason);
  return {code:c.code,status:c.status,periodId:c.periodId,reference:ref,reason,actor:c.actor,checkedAt:c.checkedAt,attested};
 });
 const missing=closureCodes.filter(code=>!controls.some(c=>c.code===code&&c.attested));
 return {controls,missing,attested:missing.length===0};
}
export function validateDsfSnapshot(value:unknown,pharmacy:string,year:number){
 const src=record(value);if(src.pharmacy!==pharmacy||src.year!==year||!Array.isArray(src.years)||src.years.length!==3)throw fail();
 const years=src.years.map((raw,i)=>{
  const row=record(raw),y=year-i;if(row.year!==y||!Array.isArray(row.accounts)||!Array.isArray(row.periods)||count(row.invalidEntries)!==0)throw fail();
  const seen=new Set<string>(),codes=new Set<string>();let d=0n,c=0n;
  const accounts=row.accounts.map(raw=>{
   const a=record(raw);if(typeof a.accountId!=="string"||!a.accountId||typeof a.code!=="string"||!a.code||seen.has(a.accountId)||codes.has(a.code))throw fail();seen.add(a.accountId);codes.add(a.code);
   const debit=amount(a.debitFcfa),credit=amount(a.creditFcfa);d+=debit;c+=credit;if(debit===0n&&credit===0n)throw fail();
   return {accountId:a.accountId,code:a.code,debitFcfa:String(debit),creditFcfa:String(credit),movementNetFcfa:String(debit-credit)};
  });
  if(d!==c||d!==amount(row.totalDebitFcfa)||c!==amount(row.totalCreditFcfa))throw fail();
  const periods=row.periods.map(raw=>{const p=record(raw);if(typeof p.date_debut!=="string"||typeof p.date_fin!=="string"||typeof p.statut!=="string"||!["ouverte","cloturee"].includes(p.statut))throw fail();return {date_debut:p.date_debut,date_fin:p.date_fin,statut:p.statut}});
  const entryCount=count(row.entryCount),pendingEvents=count(row.pendingEvents);
  if((entryCount===0)!==(accounts.length===0))throw fail();
  // Previous periods before the supported selection floor are context only.
  const exerciseCalendar=y>=2000?dsfExercise(y,periods):null;
  const closureEvidence=dsfClosureEvidence(row.closureControls,row.periods,y);
  return {year:y,entryCount,pendingEvents,exerciseCalendar,totalDebitFcfa:String(d),totalCreditFcfa:String(c),accounts,closureEvidence};
 });
 const current=years[0],calendar=current.exerciseCalendar;if(!calendar)throw fail();
 const summary={status:"draft_review_required",official:false,submitted:false,year,exerciseCalendar:calendar,entryCount:current.entryCount,accountCount:current.accounts.length,periodsClosed:calendar.periodsClosed,pendingEvents:current.pendingEvents,totalDebitFcfa:current.totalDebitFcfa,totalCreditFcfa:current.totalCreditFcfa,balanced:true,closureEvidence:{attested:current.closureEvidence.attested,missing:current.closureEvidence.missing},comparatives:years.map(({year,entryCount,pendingEvents,exerciseCalendar,totalDebitFcfa,totalCreditFcfa})=>({year,entryCount,pendingEvents,periodsClosed:exerciseCalendar?.periodsClosed??false,totalDebitFcfa,totalCreditFcfa})),blockers:["OFFICIAL_MAPPING_UNVERIFIED","OPENING_BALANCES_AND_ANNEXES_UNVERIFIED",...(!current.closureEvidence.attested?["ACCOUNTING_CLOSURE_EVIDENCE_INCOMPLETE"]:[]),...(!calendar.periodsClosed?["PERIOD_NOT_FULLY_CLOSED"]:[]),...(current.pendingEvents?["ACCOUNTING_EVENTS_PENDING"]:[]),...(!current.entryCount?["NO_POSTED_ENTRIES"]:[]),...(years.slice(1).some(x=>!x.exerciseCalendar?.periodsClosed||!x.entryCount||x.pendingEvents>0)?["COMPARATIVE_REVIEW_REQUIRED"]:[])]};
 return {summary,snapshot:{pharmacy,year,kind:"annual_ledger_movements_not_opening_balances",years}};
}
