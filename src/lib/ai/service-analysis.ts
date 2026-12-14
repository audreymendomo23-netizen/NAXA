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
 const phase=report.phase==="closing"?"closing":"opening";
 const indicateurs:Record<string,number>={};
 for(const k of KEYS){const v=m[k];if(typeof v==="number"&&Number.isFinite(v))indicateurs[k]=v;}
 return {poste,phase,indicateurs,inventaire_requis:m.inventaire_ouverture==="a_realiser"};
}
export function deterministicServiceAdvice(input:ReturnType<typeof serviceAnalysisInput>):string[]{
 const m=input.indicateurs;const points:string[]=[];
 if(input.inventaire_requis)points.push("Effectuer l’inventaire physique d’ouverture avant les opérations.");
 if(typeof m.ecart_fcfa==="number"&&m.ecart_fcfa!==0)points.push("Contrôler et documenter l’écart de caisse sans présumer de sa cause.");
 if(typeof m.references_en_ecart==="number"&&m.references_en_ecart>0)points.push("Vérifier les références présentant un écart et transmettre les justificatifs.");
 if(typeof m.references_non_comptees==="number"&&m.references_non_comptees>0)points.push("Vérifier les références non comptées.");
 const roleCheck=CHECKS[input.poste];if(roleCheck)points.push(roleCheck);
 if(!points.length)points.push(input.phase==="opening"?"Consulter les tâches en attente et les transmissions du service précédent.":"Vérifier les tâches en attente et transmettre les observations à l’équipe suivante.");
 return points;
}
export async function analyseServiceReport(raw:unknown){
 const input=serviceAnalysisInput(raw);const actions=deterministicServiceAdvice(input);
 if(!Object.keys(input.indicateurs).length)return {status:"local",actions,points:[] as string[]};
 const prompt=["J’IA NAXA+ : analyse administrative et opérationnelle d’un service. N’invente aucun chiffre, aucune cause ni identité. Ne donne ni décision clinique, ni sanction, ni action financière. Propose au plus trois observations factuelles fondées uniquement sur les agrégats. JSON strict {points:[string]}.",JSON.stringify(input)].join("\n");
 for(const provider of AI_ORDER){
  const response=await requestAiJson(provider,prompt,700);
  if(!response.ok)continue;
  const p=response.value.points;
  if(Array.isArray(p)&&p.length>=1&&p.length<=3&&p.every(x=>typeof x==="string"&&x.trim().length>0&&x.length<=400))return {status:"disponible",actions,points:p.map(x=>x.trim()),provider};
 }
 return {status:"local",actions,points:[] as string[]};
}
