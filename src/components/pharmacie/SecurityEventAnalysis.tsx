"use client";
import {useState} from "react";
type Result={status:string;actions:string[];context:{recent_count:number|null;recent_cameras:number|null;truncated:boolean}};
export default function SecurityEventAnalysis({eventId,pharmacyId}:{eventId:string;pharmacyId:string}){
 const [busy,setBusy]=useState(false),[error,setError]=useState(""),[result,setResult]=useState<Result|null>(null);
 async function analyse(){
  setBusy(true);setError("");setResult(null);
  try{const response=await fetch("/api/security/events/analyse",{method:"POST",headers:{"Content-Type":"application/json"},body:JSON.stringify({eventId,pharmacyId})});
   const data=await response.json();if(!response.ok)throw Error(typeof data.error==="string"?data.error:"Analyse indisponible.");setResult(data);
  }catch(e){setError(e instanceof Error?e.message:"Analyse indisponible.");}finally{setBusy(false);}
 }
 return <div className="mt-3 space-y-2 border-t pt-3">
  <button type="button" disabled={busy} onClick={()=>void analyse()} className="min-h-10 rounded-xl border border-naxa-green-900 px-3 font-bold">{busy?"Analyse en cours…":"Analyser avec J’IA"}</button>
  {error&&<p role="alert" className="text-sm">{error}</p>}
  {result&&<div aria-live="polite" className="rounded-xl bg-slate-50 p-3 space-y-2">
   <p className="font-bold">{result.status==="disponible"?"J’IA · Priorités de vérification":"Conseils de vérification locaux"}</p>
   {result.context.recent_count!==null&&<p>{result.context.truncated?"Au moins 201":result.context.recent_count} autre(s) signal(aux) en 30 minutes sur le site.</p>}
   {result.context.recent_cameras!==null&&<p>{result.context.recent_cameras} caméra(s) distincte(s) dans la fenêtre analysée{result.context.truncated?" (échantillon plafonné)":""}.</p>}
   <ul className="list-disc pl-5">{result.actions.map((action,i)=><li key={i}>{action}</li>)}</ul>
   <p className="text-xs">Aucune image analysée. Les signaux ne constituent pas une preuve d'intrusion. La qualification reste humaine.</p>
  </div>}
 </div>;
}
