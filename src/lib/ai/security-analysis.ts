import { AI_ORDER, requestAiJson } from "./providers";
const TYPES=["motion","intrusion","line_crossing","camera_tamper","camera_obstructed","signal_lost","after_hours_presence","system_offline","other"] as const;
const SOURCES=["onvif","edge_ai","gateway","operator"] as const;
const SEVERITIES=["info","warning","high","critical"] as const;
const STATES=["new","acknowledged","in_review","false_positive","confirmed","closed"] as const;
function pick<T extends string>(choices:readonly T[],v:unknown):T|"unknown"{return choices.find(x=>x===v)??"unknown";}
function count(v:unknown):number|null{return typeof v==="number"&&Number.isInteger(v)&&v>=0&&v<=201?v:null;}
export function securityAiInput(raw:unknown){
 const r=raw&&typeof raw==="object"?raw as Record<string,unknown>:{};
 const t=r.recent_types&&typeof r.recent_types==="object"?r.recent_types as Record<string,unknown>:{};
 const recent_types:Record<string,number>={};
 for(const k of TYPES){const n=count(t[k]);if(n!==null)recent_types[k]=n;}
 return {event_type:pick(TYPES,r.event_type),source_type:pick(SOURCES,r.source_type),severity:pick(SEVERITIES,r.severity),review_status:pick(STATES,r.review_status),
  recent_count:count(r.recent_count),recent_cameras:count(r.recent_cameras),recent_types,truncated:r.truncated===true,window_minutes:30};
}
const ACTIONS={
 review:"Vérifier l’événement auprès d’une personne habilitée.",
 signal:"Contrôler la disponibilité de la caméra et de la passerelle.",
 obstruction:"Faire vérifier l’état et le champ de la caméra par le personnel autorisé.",
 hours:"Comparer l’événement aux horaires et accès autorisés.",
 correlation:"Examiner la proximité temporelle des autres signaux du site, sans supposer une cause commune.",
 coverage:"Consulter l’historique complet : la fenêtre analysée est plafonnée.",
 archive:"Consulter la qualification humaine existante, sans la modifier."
} as const;
type Action=keyof typeof ACTIONS;
export function securityActions(input:ReturnType<typeof securityAiInput>):Action[]{
 if(input.review_status==="false_positive"||input.review_status==="closed")return ["archive"];
 const actions:Action[]=["review"];
 if(["signal_lost","system_offline"].includes(input.event_type))actions.push("signal");
 if(["camera_tamper","camera_obstructed"].includes(input.event_type))actions.push("obstruction");
 if(input.event_type==="after_hours_presence")actions.push("hours");
 if((input.recent_count??0)>0)actions.push("correlation");
 if(input.truncated)actions.push("coverage");
 return actions;
}
export async function analyseSecurityEvent(raw:unknown){
 const input=securityAiInput(raw);
 const allowed=securityActions(input);
 const result=(status:"local"|"disponible",ordered:Action[],provider?:string)=>({status,provider,context:input,actions:ordered.map(code=>ACTIONS[code])});
 if(input.event_type==="unknown"||input.review_status==="unknown"||allowed.length<2)return result("local",allowed);
 const prompt=["J’IA NAXA+ : aide à la revue technique des signaux de vidéosurveillance. Les signaux ne prouvent ni une intrusion ni une intention. Priorise uniquement les actions proposées, sans requalifier le statut ni commander un dispositif. Réponds par JSON {order:[string]} contenant exactement chaque code autorisé une seule fois.",JSON.stringify({context:input,allowed:allowed.map(code=>({code,action:ACTIONS[code]}))})].join("\n");
 for(const provider of AI_ORDER){
  const r=await requestAiJson(provider,prompt,500);
  if(!r.ok)continue;
  const order=r.value.order;
  if(Array.isArray(order)&&order.length===allowed.length&&new Set(order).size===allowed.length&&order.every(x=>typeof x==="string"&&allowed.includes(x as Action)))return result("disponible",order as Action[],provider);
 }
 return result("local",allowed);
}
