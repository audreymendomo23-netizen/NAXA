import {montantFcfa} from "../compta/calculs";
import {dsfExercise} from "./exercise";
import {DsfError} from "./transport";
const fail=()=>new DsfError("DSF_ACCOUNTING_REVIEW_REQUIRED",409);
function record(v:unknown):Record<string,unknown>{if(!v||typeof v!=="object"||Array.isArray(v))throw fail();return v as Record<string,unknown>}
function count(v:unknown){if(typeof v!=="number"||!Number.isSafeInteger(v)||v<0)throw fail();return v}
function amount(v:unknown){if(typeof v!=="string"||!/^\d+$/.test(v))throw fail();return montantFcfa(v)}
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
  return {year:y,entryCount,pendingEvents,exerciseCalendar,totalDebitFcfa:String(d),totalCreditFcfa:String(c),accounts};
 });
 const current=years[0],calendar=current.exerciseCalendar;if(!calendar)throw fail();
 const summary={status:"draft_review_required",official:false,submitted:false,year,exerciseCalendar:calendar,entryCount:current.entryCount,accountCount:current.accounts.length,periodsClosed:calendar.periodsClosed,pendingEvents:current.pendingEvents,totalDebitFcfa:current.totalDebitFcfa,totalCreditFcfa:current.totalCreditFcfa,balanced:true,comparatives:years.map(({year,entryCount,pendingEvents,exerciseCalendar,totalDebitFcfa,totalCreditFcfa})=>({year,entryCount,pendingEvents,periodsClosed:exerciseCalendar?.periodsClosed??false,totalDebitFcfa,totalCreditFcfa})),blockers:["OFFICIAL_MAPPING_UNVERIFIED","OPENING_BALANCES_AND_ANNEXES_UNVERIFIED",...(!calendar.periodsClosed?["PERIOD_NOT_FULLY_CLOSED"]:[]),...(current.pendingEvents?["ACCOUNTING_EVENTS_PENDING"]:[]),...(!current.entryCount?["NO_POSTED_ENTRIES"]:[]),...(years.slice(1).some(x=>!x.exerciseCalendar?.periodsClosed||!x.entryCount||x.pendingEvents>0)?["COMPARATIVE_REVIEW_REQUIRED"]:[])]};
 return {summary,snapshot:{pharmacy,year,kind:"annual_ledger_movements_not_opening_balances",years}};
}
