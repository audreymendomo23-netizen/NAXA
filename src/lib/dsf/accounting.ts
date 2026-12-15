import {calculerBalance} from "../compta/calculs";
import type {CompteComptable,EcritureComptable} from "../compta/types";
import {DsfError} from "./transport";
type Period={id:string;date_debut:string;date_fin:string;statut:string};
export function prepareDsfAccounting(input:{pharmacy:string;year:number;periods:Period[];events:{statut:string}[];entries:EcritureComptable[];accounts:CompteComptable[];complete:boolean}){
 const {pharmacy,year,periods,events,entries,accounts,complete}=input;
 if(!complete)throw new DsfError("DSF_ACCOUNTING_INCOMPLETE",409);
 const start=year+"-01-01",end=year+"-12-31";
 if(entries.some(e=>e.pharmacieId!==pharmacy||e.dateEcriture<start||e.dateEcriture>end))throw new DsfError("DSF_ACCOUNTING_SCOPE_INVALID",409);
 const sorted=[...periods].sort((a,b)=>a.date_debut.localeCompare(b.date_debut));let expected=start;
 const covered=sorted.length>0&&sorted.every(p=>{if(p.statut!=="cloturee"||p.date_debut!==expected||p.date_fin<p.date_debut||p.date_fin>end)return false;const next=new Date(p.date_fin+"T00:00:00Z");next.setUTCDate(next.getUTCDate()+1);expected=next.toISOString().slice(0,10);return true})&&expected===(year+1)+"-01-01";
 const pending=events.filter(e=>e.statut!=="traite").length,balance=calculerBalance(entries,accounts);
 return {status:"draft_review_required",official:false,submitted:false,year,entryCount:entries.length,accountCount:balance.lignes.length,periodsClosed:covered,pendingEvents:pending,totalDebitFcfa:String(balance.totalDebitFcfa),totalCreditFcfa:String(balance.totalCreditFcfa),balanced:balance.equilibree,blockers:["OFFICIAL_MAPPING_UNVERIFIED","OPENING_BALANCES_AND_ANNEXES_UNVERIFIED",...(!covered?["PERIOD_NOT_FULLY_CLOSED"]:[]),...(pending?["ACCOUNTING_EVENTS_PENDING"]:[]),...(!entries.length?["NO_POSTED_ENTRIES"]:[])]};
}
