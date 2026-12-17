import { AI_ORDER, requestAiJson } from "./providers";
const KEYS=["duree_minutes","fond_initial_fcfa","total_theorique_fcfa","total_compte_fcfa","ecart_fcfa","references_comptees","references_en_ecart","references_non_comptees"] as const;
const ROLES=["pharmacien","comptable","stock","caisse","responsable","pharmacien_assistant","livreur","directeur","accueil","caissier","technicien_laboratoire","biologiste","manipulateur_imagerie","radiologue","responsable_qualite","responsable_securite","prestations","promoteur","gestionnaire_stock","magasinier"] as const;
const CHECKS:Record<string,string>={
 pharmacien:"Vérifier les transmissions et tâches du poste pharmaceutique dans son périmètre.",
 pharmacien_assistant:"Vérifier les préparations et transmissions à remettre au pharmacien habilité.",
 comptable:"Vérifier les rapprochements et justificatifs encore à traiter.",
 caisse:"Vérifier les transactions en attente et les justificatifs de caisse.",
 caissier:"Vérifier les justificatifs de caisse et les transmissions administratives.",
 responsable:"Vérifier les tâches ouvertes et transmissions de l’équipe.",
 directeur:"Vérifier les tâches administratives et transmissions du centre.",
 accueil:"Vérifier les rendez-vous et dossiers administratifs en attente.",
 technicien_laboratoire:"Vérifier les tâches et transmissions techniques avec le valideur habilité.",
 biologiste:"Vérifier les dossiers en attente de validation humaine.",
 manipulateur_imagerie:"Vérifier la disponibilité des équipements et les transmissions techniques.",
 radiologue:"Vérifier les dossiers en attente de validation humaine.",
 responsable_qualite:"Vérifier les actions qualité et les écarts non clôturés.",
 responsable_securite:"Vérifier les incidents ouverts et leurs transmissions aux responsables habilités.",
 livreur:"Vérifier les missions et transmissions logistiques encore ouvertes.",
 prestations:"Vérifier les rendez-vous et transmissions opérationnelles autorisés.",
 promoteur:"Vérifier les remontées d’activité et les tâches administratives du périmètre.",
 stock:"Vérifier les inventaires et mouvements encore à traiter.",
 gestionnaire_stock:"Vérifier les inventaires et mouvements encore à traiter.",
 magasinier:"Vérifier les inventaires et mouvements encore à traiter."
};
export function serviceAnalysisInput(raw:unknown){
 const report=raw&&typeof raw==="object"?raw as Record<string,unknown>:{};
 const m=report.metrics&&typeof report.metrics==="object"?report.metrics as Record<string,unknown>:{};
 const role=report.source_kind==="attendance"?m.poste:report.source_kind==="stock_inventory"?"stock":report.source_kind;
 const poste=ROLES.find(r=>r===role)??"service";
 const phase=report.phase==="closing"?"closing":report.phase==="opening"?"opening":"unknown";
 const indicateurs:Record<string,number>={};
 const cash=poste==="caisse"||poste==="caissier";
 const inventory=poste==="stock"||poste==="gestionnaire_stock"||poste==="magasinier";
 for(const k of KEYS){
  if(k!=="duree_minutes" && !(cash&&k.endsWith("_fcfa")) && !(inventory&&k.startsWith("references_")))continue;
  const v=m[k];
  if(typeof v==="number"&&Number.isSafeInteger(v)&&(v>=0||k==="ecart_fcfa"))indicateurs[k]=v;
 }
 return {poste,phase,indicateurs,inventaire_requis:inventory&&m.inventaire_ouverture==="a_realiser"};
}
export function deterministicServiceAdvice(input:ReturnType<typeof serviceAnalysisInput>):string[]{
 const m=input.indicateurs;const points:string[]=[];
 if(input.inventaire_requis)points.push("Effectuer l’inventaire physique d’ouverture avant les opérations.");
 if(typeof m.ecart_fcfa==="number"&&m.ecart_fcfa!==0)points.push("Contrôler et documenter l’écart de caisse sans présumer de sa cause.");
 if(typeof m.references_en_ecart==="number"&&m.references_en_ecart>0)points.push("Vérifier les références présentant un écart et transmettre les justificatifs.");
 if(typeof m.references_non_comptees==="number"&&m.references_non_comptees>0)points.push("Vérifier les références non comptées.");
 const roleCheck=CHECKS[input.poste];if(roleCheck)points.push(roleCheck);
 if(!points.length)points.push(input.phase==="unknown"?"Vérifier les tâches du service.":input.phase==="opening"?"Consulter les tâches en attente et les transmissions du service précédent.":"Vérifier les tâches en attente et transmettre les observations à l’équipe suivante.");
 return points;
}
export async function analyseServiceReport(raw:unknown){
 const input=serviceAnalysisInput(raw);const actions=deterministicServiceAdvice(input);
 if(input.poste==="service"||!Object.keys(input.indicateurs).length)return {status:"local",actions,points:[] as string[]};
 // The model ranks source-backed observations. It cannot author amounts, identities or decisions.
 const facts=Object.entries(input.indicateurs).map(([key,value])=>{
  const labels:Record<string,string>={duree_minutes:"Durée (minutes)",fond_initial_fcfa:"Fond initial (FCFA)",total_theorique_fcfa:"Total théorique (FCFA)",total_compte_fcfa:"Total compté (FCFA)",ecart_fcfa:"Écart de caisse (FCFA)",references_comptees:"Références comptées",references_en_ecart:"Références en écart",references_non_comptees:"Références non comptées"};
  return labels[key]+" · "+value;
 });
 if(input.indicateurs.ecart_fcfa!==undefined)facts.push("Vérifier le rapprochement.");
 const prompt=["J’IA NAXA+ : sélectionne les observations prioritaires de ce service. Renvoie une à trois chaînes exactes parmi les faits proposés, sans reformulation ni décision. JSON strict {points:[string]}.",JSON.stringify({poste:input.poste,phase:input.phase,faits:facts})].join("\n");
 for(const provider of AI_ORDER){
  const response=await requestAiJson(provider,prompt,700).catch(()=>null);
  if(!response?.ok)continue;
  const p=response.value.points;
  if(Array.isArray(p)&&p.length>=1&&p.length<=3&&p.every(x=>typeof x==="string"&&facts.includes(x.trim()))&&new Set(p.map(x=>x.trim())).size===p.length)return {status:"disponible",actions,points:p.map(x=>x.trim()),provider};
 }
 return {status:"local",actions,points:[] as string[]};
}
