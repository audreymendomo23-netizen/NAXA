import {validAccountingDate} from "../compta/accounting-period";
import {DsfError} from "./transport";
type Period={date_debut:string;date_fin:string;statut:string};
export function dsfExercise(year:number,periods:readonly Period[]){
 if(!Number.isInteger(year)||year<2000||year>2100)throw new DsfError("DSF_SELECTION_INVALID",400);
 const start=year+"-01-01",end=year+"-12-31",until=(year+1)+"-01-01";
 const sorted=[...periods].sort((a,b)=>a.date_debut.localeCompare(b.date_debut));
 let next=start;
 const verified=sorted.length>0&&sorted.every(p=>{
  if(!validAccountingDate(p.date_debut)||!validAccountingDate(p.date_fin)||p.date_debut!==next||p.date_fin<p.date_debut||p.date_fin>end)return false;
  next=new Date(Date.parse(p.date_fin+"T00:00:00Z")+86400000).toISOString().slice(0,10);return true;
 })&&next===until;
 // An incomplete register cannot establish a shorter first/last exercise.
 // Calendar-year target remains explicit; only continuous accounting evidence
 // authorizes automatic page values. Non-calendar periods require review.
 return {year,previousYear:year-1,previousPreviousYear:year-2,targetStart:start,targetEnd:end,
  openingDate:verified?start:null,closingDate:verified?end:null,durationMonths:verified?12:null,
  calendarVerified:verified,periodsClosed:verified&&sorted.every(p=>p.statut==="cloturee")};
}
export type DsfExercise=ReturnType<typeof dsfExercise>;
export function storedDsfExercise(year:number,summary:unknown):DsfExercise{
 const fallback=dsfExercise(year,[]);
 if(!summary||typeof summary!=="object")return fallback;
 const x=(summary as Record<string,unknown>).exerciseCalendar;
 if(!x||typeof x!=="object")return fallback;
 const v=x as Record<string,unknown>;
 if(v.year!==year||v.calendarVerified!==true||v.openingDate!==fallback.targetStart||v.closingDate!==fallback.targetEnd||v.durationMonths!==12)return fallback;
 return {...fallback,openingDate:fallback.targetStart,closingDate:fallback.targetEnd,durationMonths:12,calendarVerified:true,periodsClosed:v.periodsClosed===true};
}
