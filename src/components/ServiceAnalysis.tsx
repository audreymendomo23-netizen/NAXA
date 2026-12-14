"use client";
import {useState} from "react";
type Analysis={status:string;actions:string[];points:string[]};
export default function ServiceAnalysis({id,initial=null}:{id:string;initial?:Analysis|null}){
 const [busy,setBusy]=useState(false),[error,setError]=useState(""),[result,setResult]=useState<Analysis|null>(initial);
 async function run(){setBusy(true);setError("");try{const r=await fetch("/api/rapports/service/analyse",{method:"POST",headers:{"Content-Type":"application/json"},body:JSON.stringify({id})});if(!r.ok)throw Error();setResult(await r.json());}catch{setError("Analyse indisponible. Le rapport reste accessible.");}finally{setBusy(false);}}
 return <section className="carte space-y-3"><h2 className="font-bold">J’IA · Aide opérationnelle</h2><button className="btn btn-vert" disabled={busy} onClick={()=>void run()}>{busy?"Analyse en cours…":result?"Consulter l’analyse":"Analyser le rapport"}</button>{error&&<p role="alert">{error}</p>}{result&&<><h3 className="font-semibold">Actions à vérifier</h3><ul>{result.actions.map((a,i)=><li key={i}>{a}</li>)}</ul>{result.points.length>0?<><h3 className="font-semibold">Suggestions J’IA</h3><ul>{result.points.map((a,i)=><li key={i}>{a}</li>)}</ul></>:<p>Conseils locaux · analyse IA non disponible ou données insuffisantes.</p>}</>}</section>;
}
