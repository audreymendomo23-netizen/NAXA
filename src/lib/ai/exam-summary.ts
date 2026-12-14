import { AI_ORDER, requestAiJson } from "./providers";
type Counts={total:number;booked:number;confirmed:number;completed:number;cancelled:number};
const TIPS={
  confirmations:"Vérifier les rendez-vous en attente de confirmation.",
  schedule:"Vérifier l’organisation des rendez-vous confirmés.",
  followup:"Vérifier le suivi administratif des rendez-vous réalisés.",
  cancellation:"Vérifier le traitement administratif des annulations."
} as const;
export async function examOperationsSuggestion(counts:Counts,consent:boolean){
  if(!consent||counts.total<10)return null;
  // Only coarse bins, never patient data, exam names, times, IDs or raw records.
  const bucket=(n:number)=>n===0?"0":n<5?"1-4":n<20?"5-19":"20+";
  const bins={booked:bucket(counts.booked),confirmed:bucket(counts.confirmed),completed:bucket(counts.completed),cancelled:bucket(counts.cancelled)};
  const prompt='Assistant administratif uniquement. Choisis une priorité parmi confirmations,schedule,followup,cancellation selon les tranches. Retourne uniquement {"priority":"..."}; aucun acte médical. Données: '+JSON.stringify(bins);
  for(const provider of AI_ORDER){
    const result=await requestAiJson(provider,prompt,512);
    if(!result.ok)continue;
    const key=result.value.priority;
    if(typeof key==="string"&&Object.prototype.hasOwnProperty.call(TIPS,key))return {provider,text:TIPS[key as keyof typeof TIPS]};
  }
  return null;
}
