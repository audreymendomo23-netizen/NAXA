import { supabaseServer } from "@/lib/supabase/server";
import Link from "next/link";
import ServiceAnalysis from "@/components/ServiceAnalysis";
import ServiceReceipt from "@/components/ServiceReceipt";
export const dynamic="force-dynamic";
const labels:Record<string,string>={duree_minutes:"Durée (minutes)",fond_initial_fcfa:"Fond initial (FCFA)",total_theorique_fcfa:"Total théorique (FCFA)",total_compte_fcfa:"Total compté (FCFA)",ecart_fcfa:"Écart (FCFA)",inventaire_ouverture:"Inventaire d’ouverture",references_comptees:"Références comptées",references_en_ecart:"Références en écart",references_non_comptees:"Références non comptées",poste:"Poste",pauses_count:"Nombre de pauses",pauses_minutes:"Durée des pauses (minutes)",security_signals_site:"Signaux techniques du site",security_pending_site:"Signaux à vérifier sur le site"};
const roles:Record<string,string>={pharmacien:"Pharmacien",comptable:"Comptable",stock:"Gestionnaire de stock",stock_inventory:"Inventaire de prise de service",caisse:"Caisse",attendance:"Pointage individuel"};
export default async function ServiceReportPage({params}:{params:Promise<{id:string}>}){
 const {id}=await params;
 if(!/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(id))return <main className="p-6">Rapport indisponible.</main>;
 const sb=supabaseServer();
 const {data,error}=await sb.rpc("naxa_service_report_read",{p_report:id});
 if(error||!data)return <main className="p-6">Rapport indisponible ou accès non autorisé. <Link href="/notifications">Retour aux notifications</Link></main>;
 const date=(s:string)=>new Intl.DateTimeFormat("fr-CM",{dateStyle:"medium",timeStyle:"short",timeZone:"Africa/Douala"}).format(new Date(s));
 return <main className="mx-auto max-w-2xl space-y-4 p-5">
 <Link href="/notifications" className="underline">Retour aux notifications</Link>
 <h1 className="text-2xl font-bold">{data.source_kind==="stock_inventory"?"Inventaire de prise de service terminé":data.source_kind==="caisse"?(data.phase==="opening"?"Ouverture de caisse":"Clôture de caisse"):(data.phase==="opening"?"Prise de service":"Fin de service")}</h1>
 <section className="carte space-y-2"><p>{roles[data.source_kind]??"Service"} · {data.pharmacie}</p><p>Personnel : {data.personnel??"Non renseigné"}</p><p>Début : {date(data.started_at)}</p><p>Événement : {date(data.occurred_at)}</p>
 {Object.entries(data.metrics??{}).filter(([key])=>Object.prototype.hasOwnProperty.call(labels,key)).map(([key,value])=><p key={key}>{labels[key]} : {value==="a_realiser"?"À réaliser":value==="termine"?"Terminé":value==null?"Non renseigné":String(value)}</p>)}
 {data.source_kind==="caisse"&&<p className="text-sm">Ce rapport concerne le tiroir de caisse, et non la présence individuelle.</p>}
 </section><p className="text-sm text-slate-600">Rapport horodaté à partir des opérations enregistrées. Les données absentes ne sont pas assimilées à zéro.</p>
 <ServiceReceipt id={id} acknowledged={Boolean(data.acknowledged_at)}/>
 <ServiceAnalysis id={id} initial={data.analysis??null}/>
 </main>;
}
