"use client";
import { useEffect, useId, useState } from "react";

type Row={id:string;email:string;role:string;status:string;expiresAt:string;emailStatus?:string};
type Data={canCreate:boolean;roles:string[];invitations:Row[]};
type Props={workspace:"pharmacy"|"partner"|"medical_exams";establishmentId:string;kind:"holder"|"staff"};
const posts:Record<string,string>={accueil:"Accueil",agent_accueil:"Agent d’accueil",caissier:"Caisse",caisse:"Caisse",gestionnaire_stock:"Gestion des stocks",magasinier:"Magasinier",pharmacien:"Pharmacien",responsable:"Responsable",preparateur:"Préparateur",comptable:"Comptabilité",technicien_laboratoire:"Technicien de laboratoire",biologiste:"Biologiste",manipulateur_imagerie:"Manipulateur en imagerie",radiologue:"Radiologue",responsable_qualite:"Responsable qualité",responsable_securite:"Responsable sécurité",promoteur:"Promoteur",partenaire:"Partenaire"};
const labels:Record<string,string>={pending:"Envoi non confirmé",sent:"Envoi confirmé",confirmed:"Envoi confirmé",failed:"Échec de l’envoi",unconfirmed:"Envoi non confirmé",not_requested:"Aucun e-mail demandé",accepted:"Acceptée",expired:"Expirée",revoked:"Annulée"};
const errors:Record<number,string>={400:"Vérifiez les informations de l’invitation.",401:"Reconnectez-vous pour poursuivre.",403:"Cette action n’est pas autorisée pour votre poste.",409:"Une invitation existe déjà ou a changé. Actualisez la liste."};
const idPattern=/^[0-9a-f-]{36}$/i;
export function invitationHref(value:unknown) {
  if(typeof value!=="string") return null;
  try {const link=new URL(value);return link.origin==="https://wa.me" && !link.username && !link.password && /^\/[1-9][0-9]{10,14}$/.test(link.pathname) && link.searchParams.has("text") ? link.href:null;} catch{return null;}
}
export default function AccessInvitations(props:Props) {
  return <InvitationPanel key={props.workspace+":"+props.establishmentId+":"+props.kind} {...props}/>;
}
function InvitationPanel({workspace,establishmentId,kind}:Props) {
  const heading=useId();
  const [data,setData]=useState<Data|null>(null), [failure,setFailure]=useState(""), [notice,setNotice]=useState("");
  const [role,setRole]=useState(""), [email,setEmail]=useState(""), [pending,setPending]=useState(false);
  const [version,setVersion]=useState(0);
  const [revoke,setRevoke]=useState<string|null>(null);
  const [share,setShare]=useState<{id:string;url:string;phone:string}|null>(null);
  useEffect(()=>{
    const ctrl=new AbortController();
    async function load() {
      try {
        const query=new URLSearchParams({workspace,establishmentId});
        const response=await fetch("/api/invitations?"+query,{cache:"no-store",signal:ctrl.signal});
        if(!response.ok) throw new Error(errors[response.status]||"La liste des invitations est indisponible.");
        const result=await response.json();
        if(!Array.isArray(result.invitations)||!Array.isArray(result.roles)) throw new Error("La liste des invitations est indisponible.");
        if(!ctrl.signal.aborted) setData(result);
      } catch(e) {
        if(!ctrl.signal.aborted) {setData(null);setFailure(e instanceof Error ? e.message : "La liste des invitations est indisponible.");}
      }
    }
    void load();
    return ()=>ctrl.abort();
  },[workspace,establishmentId,version]);
  async function act(action:"create"|"resend"|"revoke"|"whatsapp",id?:string) {
    if(pending || (id && !idPattern.test(id))) return;
    setPending(true);setFailure("");setNotice("");setShare(null);
    try {
      const response=await fetch("/api/invitations"+(id ? "/"+id+"/"+action:""),{
        method:"POST",cache:"no-store",headers:{"Content-Type":"application/json"},
        body:action==="create"?JSON.stringify({workspace,establishmentId,kind,...(kind==="staff"?{email:email.trim(),role}:{})}):undefined,
      });
      if(!response.ok) throw new Error(errors[response.status]||"L’action n’a pas pu être confirmée.");
      const result=await response.json();
      if(action==="whatsapp"){
        const url=invitationHref(result.whatsappUrl);
        if(!id||!url||typeof result.maskedPhone!=="string") throw new Error("WhatsApp n’a pas pu être préparé.");
        setShare({id,url,phone:result.maskedPhone});
      } else {
        const state=result.emailStatus||result.invitation?.emailStatus||result.invitation?.status;
        setNotice(action==="revoke"?"Invitation annulée.":labels[state]||"Invitation enregistrée. Envoi non confirmé.");
        if(action==="create") setEmail("");
        setVersion(x=>x+1);
      }
    }catch(e){setFailure(e instanceof Error ? e.message : "L’action n’a pas pu être confirmée.");}
    finally{setPending(false);setRevoke(null);}
  }
  const roles=(data?.roles??[]).filter(v=>Boolean(posts[v]));
  if(kind==="staff" && data && !data.canCreate && data.invitations.length===0) return null;
  return <section aria-labelledby={heading} aria-busy={pending||(!data&&!failure)} className="space-y-3 rounded-2xl border bg-white p-4">
    <h2 id={heading} className="text-lg font-extrabold">Invitations d’accès</h2>
    {kind==="holder"&&<p className="text-sm text-slate-600">L’invitation sera destinée au titulaire dont les coordonnées figurent au dossier.</p>}
    {failure&&<p role="alert" className="text-sm text-red-800">{failure}</p>}
    {notice&&<p role="status" className="text-sm text-naxa-green-900">{notice}</p>}
    {!data&&!failure&&<p role="status">Chargement des invitations…</p>}
    {data?.canCreate && (kind==="holder" || roles.length>0) ? <form className="space-y-3" onSubmit={e=>{e.preventDefault();void act("create");}}>
      {kind==="staff"&&<div className="flex flex-wrap gap-3">
        <label className="text-sm font-semibold">Adresse e-mail du collaborateur<input className="mt-1 block min-h-11 rounded-lg border px-3" type="email" required maxLength={254} value={email} onChange={e=>setEmail(e.target.value)}/></label>
        <label className="text-sm font-semibold">Poste<select className="mt-1 block min-h-11 rounded-lg border px-3" required value={role} onChange={e=>setRole(e.target.value)}><option value="">Choisir un poste</option>{roles.map(v=><option key={v} value={v}>{posts[v]}</option>)}</select></label>
      </div>}
      <button className="btn btn-vert min-h-11" disabled={pending || (kind==="staff" && (!roles.includes(role)||!email.trim()))}>Envoyer l’invitation par e-mail</button>
    </form>:data&&<p className="text-sm text-slate-600">Aucune invitation ne peut être créée pour ce dossier.</p>}
    {data&&data.invitations.length===0&&<p className="text-sm text-slate-600">Aucune invitation pour le moment.</p>}
    <ul className="divide-y">{data?.invitations.map(row=>{
      const live=["pending","sent","confirmed","failed"].includes(row.status);
      const resend=live;
      return <li key={row.id} className="space-y-2 py-3"><p className="break-words font-semibold">{row.email}</p>
        <p className="text-sm">{labels[row.status]||"État non confirmé"}{row.emailStatus && labels[row.emailStatus] && row.emailStatus!==row.status ? " · "+labels[row.emailStatus]:""}{posts[row.role] ? " · "+posts[row.role]:""}</p>
        {Number.isFinite(Date.parse(row.expiresAt))&&<p className="text-sm">Échéance : <time dateTime={row.expiresAt}>{new Intl.DateTimeFormat("fr-CM",{dateStyle:"medium",timeStyle:"short",timeZone:"Africa/Douala"}).format(new Date(row.expiresAt))}</time></p>}
        {data.canCreate&&<div className="flex flex-wrap gap-2">
          {resend&&<button type="button" className="min-h-11 px-2 underline" disabled={pending} onClick={()=>void act("resend",row.id)}>Renvoyer l’e-mail</button>}
          {live&&<button type="button" className="min-h-11 px-2 underline" disabled={pending} onClick={()=>void act("whatsapp",row.id)}>Préparer WhatsApp</button>}
          {(live||row.status==="expired")&&<button type="button" className="min-h-11 px-2 text-red-800 underline" disabled={pending} onClick={()=>{setShare(null);setRevoke(row.id);}}>Révoquer</button>}
        </div>}
        {share?.id===row.id&&<div role="status" className="rounded-lg bg-emerald-50 p-3 text-sm">
          <p>Numéro du dossier : {share.phone}. Rien n’a été envoyé.</p>
          <a href={share.url} rel="noreferrer noopener" target="_blank" className="inline-flex min-h-11 items-center underline">Ouvrir WhatsApp</a>
        </div>}
        {revoke===row.id&&<div className="rounded-lg bg-red-50 p-3" role="group" aria-label="Confirmer la révocation"><p>Cette invitation ne pourra plus être utilisée.</p>
          <button type="button" className="min-h-11 px-2 underline" disabled={pending} onClick={()=>void act("revoke",row.id)}>Confirmer la révocation</button>
          <button type="button" className="min-h-11 px-2 underline" onClick={()=>setRevoke(null)}>Garder l’invitation</button>
        </div>}
      </li>;
    })}</ul>
    <button className="min-h-11 underline" type="button" disabled={pending} onClick={()=>{setFailure("");setVersion(x=>x+1);}}>Actualiser la liste</button>
  </section>;
}
