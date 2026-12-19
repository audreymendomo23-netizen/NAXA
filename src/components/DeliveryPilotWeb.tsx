"use client";
import { useCallback,useEffect,useState } from "react";
import { cameroonPaymentTimeToIso } from "@/lib/client-payment-stage";

const api="/api/client/paiements/livraison/pilote";
type State={id:string;revision:number;status:string;amount:number;approval_by?:string;ticket_code?:string;
  instructions?:{operator:string;destination:string;beneficiary_name:string;pay_by:string}};
type Snapshot={eligible?:boolean;blocked?:boolean;receiver?:boolean;reservation_id?:string;state?:State|null;
  methods?:{id:string;operator:string;beneficiary:string}[];claim_open?:boolean;
  receipt?:{number:string;amount:number;confirmed_at:string}|null};
type Queue={queue?:{reservation_id:string;state:State}[]};
const channel=(value:string)=>value==="mtn_momo"?"MTN MoMo":"Orange Money";
const money=(n:number)=>new Intl.NumberFormat("fr-FR").format(n)+" FCFA";
const date=(s:string)=>new Date(s).toLocaleString("fr-FR",{timeZone:"Africa/Douala"});
const statuses:Record<string,string>={pending_approval:"En attente de l’accord du receveur",
 ready_to_pay:"Autorisation accordée",expired:"Autorisation expirée",declared:"Déclaré, pas encore confirmé",
 needs_review:"À vérifier, ne payez pas à nouveau",cancelled:"Annulé"};
async function read<T>(query:string):Promise<T>{
  const res=await fetch(api+query,{cache:"no-store"});
  if(!res.ok)throw new Error("Lecture indisponible");
  return res.json() as Promise<T>;
}
export function useDeliveryPilotGate(reservationId:string) {
  const [value,set]=useState<{id:string;data?:Snapshot;failed?:boolean}>();
  const [revision,retry]=useState(0);
  useEffect(()=>{
    let active=true;set(undefined);
    void read<Snapshot>("?reservation="+encodeURIComponent(reservationId))
      .then(data=>{if(active)set({id:reservationId,data});})
      .catch(()=>{if(active)set({id:reservationId,failed:true});});
    return ()=>{active=false;};
  },[reservationId,revision]);
  return {value:value?.id===reservationId?value:undefined,retry:()=>retry(n=>n+1)};
}
export function DeliveryPilotStatePanel({reservationId,initial,receiver=false}:{reservationId:string;initial:Snapshot;receiver?:boolean}){
  const [snapshot,set]=useState(initial);
  const [pending,busy]=useState(false);
  const [notice,setNotice]=useState("");
  const [method,setMethod]=useState("");
  const [operator,setOperator]=useState("orange_money");
  const [reference,setReference]=useState("");
  const [occurred,setOccurred]=useState("");
  const [reason,setReason]=useState("not_confirmed");
  const [note,setNote]=useState("");
  const [showClaim,setShowClaim]=useState(false);
  const [noDebit,setNoDebit]=useState(false);
  const state=snapshot.state;
  const reload=useCallback(async ()=>{
    const updated=await read<Snapshot>("?reservation="+encodeURIComponent(reservationId));
    if(updated.eligible!==true) throw new Error("Dossier indisponible");
    set(updated);
  },[reservationId]);
  async function execute(action:string,payload:Record<string,unknown>={}){
    if(pending)return;
    busy(true);setNotice("");
    try{
      if(action==="refresh"){await reload();return;}
      const res=await fetch(api,{method:"POST",headers:{"Content-Type":"application/json"},
        body:JSON.stringify({action,reservationId,...payload})});
      if(!res.ok){
        const error=await res.json().catch(()=>({}));
        setNotice(typeof error.error==="string"?error.error:"Action non confirmée. Actualisez avant de recommencer.");
        return;
      }
      const updated=await res.json() as Snapshot;
      if(updated.eligible!==true)throw new Error("Dossier indisponible");
      set(updated);
      if(action==="claim")setShowClaim(false);
      if(action==="reauthorize")setNoDebit(false);
    }catch{setNotice("Action non confirmée. Actualisez le dossier avant de recommencer.");}
    finally{busy(false);}
  }
  if(snapshot.blocked)return <p role="alert">Ce dossier appartient au pilote désactivé. N’utilisez pas un autre parcours pour payer.</p>;
  if(receiver&&!snapshot.receiver)return <p role="alert">Ce dossier n’est pas disponible pour votre poste.</p>;
  const availableChange=state?.status==="pending_approval"||state?.status==="ready_to_pay";
  const proof=Boolean(state?.ticket_code)&&state?.status!=="cancelled"&&state?.status!=="declared"&&state?.status!=="needs_review";
  const timestamp=occurred?cameroonPaymentTimeToIso(occurred):null;
  return <section className="carte space-y-3" aria-label="Pilote paiement livraison">
    <h3 className="font-bold">Qualification du paiement livraison</h3>
    <p><strong>Simulation uniquement.</strong> Ne transférez pas d’argent depuis ce parcours.</p>
    {notice&&<p role="status">{notice}</p>}
    <button className="btn btn-clair" type="button" disabled={pending} onClick={()=>void execute("refresh")}>Actualiser le dossier</button>
    {!state&&!receiver&&!snapshot.receipt&&<button className="btn btn-vert" type="button" disabled={pending} onClick={()=>void execute("request")}>Demander l’autorisation</button>}
    {snapshot.receipt?<p role="status">Reçu de rapprochement : <strong>{snapshot.receipt.number}</strong> · {money(snapshot.receipt.amount)}</p>:state&&<>
      <p><strong>{statuses[state.status]??"Vérification en cours"}</strong> · {money(state.amount)}</p>
      {state.approval_by&&state.status==="pending_approval"&&<p>Réponse attendue avant {date(state.approval_by)} (heure de Douala).</p>}
      {state.ticket_code&&<p>Ticket : <strong>{state.ticket_code}</strong></p>}
      {receiver&&state.status==="pending_approval"&&<>
        <label htmlFor="pilot-dest">Destinataire de qualification</label>
        <select id="pilot-dest" value={method} disabled={pending} className="champ" onChange={e=>setMethod(e.target.value)}>
          <option value="">Sélectionner</option>{snapshot.methods?.map(m=><option key={m.id} value={m.id}>{channel(m.operator)} · {m.beneficiary}</option>)}
        </select>
        <button className="btn btn-vert" type="button" disabled={pending||!method} onClick={()=>void execute("approve",{method,revision:state.revision})}>Autoriser pour 10 minutes</button>
      </>}
      {!receiver&&state.instructions&&<p>Canal de qualification : {channel(state.instructions.operator)} · {state.instructions.beneficiary_name} · autorisé jusqu’à {date(state.instructions.pay_by)}. Aucun lien ne lance un paiement.</p>}
      {!receiver&&state.status==="expired"&&!snapshot.claim_open&&<>
        {state.ticket_code&&<label className="flex gap-2"><input type="checkbox" checked={noDebit} disabled={pending} onChange={e=>setNoDebit(e.target.checked)}/>
          J’ai vérifié : aucun débit n’apparaît. En cas de doute, utilisez la réclamation et ne payez pas à nouveau.</label>}
        <button type="button" className="btn btn-clair" disabled={pending||Boolean(state.ticket_code&&!noDebit)}
          onClick={()=>void execute("reauthorize",{revision:state.revision,no_debit:noDebit})}>Redemander l’autorisation</button>
      </>}
      {!receiver&&proof&&<details><summary>Déclarer une preuve fictive ou tardive</summary>
        <label htmlFor="pilot-op">Opérateur</label><select id="pilot-op" value={operator} onChange={e=>setOperator(e.target.value)} className="champ"><option value="orange_money">Orange Money</option><option value="mtn_momo">MTN MoMo</option></select>
        <label htmlFor="pilot-ref">Référence fictive</label><input id="pilot-ref" maxLength={128} value={reference} onChange={e=>setReference(e.target.value)} className="champ"/>
        <label htmlFor="pilot-time">Heure de Douala (facultative)</label><input id="pilot-time" type="datetime-local" value={occurred} onChange={e=>setOccurred(e.target.value)} className="champ"/>
        <button type="button" disabled={pending||!reference.trim()||Boolean(occurred&&!timestamp)} className="btn btn-clair"
          onClick={()=>void execute("declare",{operator,reference,occurred_at:timestamp})}>Déclarer sans confirmer le paiement</button>
      </details>}
      {!receiver&&availableChange&&<button className="btn btn-clair" type="button" disabled={pending} onClick={()=>{
        if(window.confirm("Annuler cette autorisation ?"))void execute("cancel",{revision:state.revision,reason:"client_cancelled"});
      }}>Annuler la demande</button>}
      {!receiver&&state.ticket_code&&(snapshot.claim_open?<p>Réclamation ouverte. Ne payez pas une seconde fois.</p>:
        <button className="btn btn-clair" type="button" disabled={pending} onClick={()=>setShowClaim(v=>!v)}>Réclamation</button>)}
      {!receiver&&showClaim&&!snapshot.claim_open&&<>
        <label htmlFor="pilot-claim">Motif</label><select id="pilot-claim" value={reason} onChange={e=>setReason(e.target.value)} className="champ"><option value="not_confirmed">Non confirmé</option><option value="amount_mismatch">Montant différent</option><option value="other">Autre</option></select>
        <label htmlFor="pilot-note">Précisions (facultatives)</label><textarea id="pilot-note" maxLength={1000} value={note} onChange={e=>setNote(e.target.value)} className="champ"/>
        <button type="button" className="btn btn-clair" disabled={pending} onClick={()=>void execute("claim",{reason,note})}>Ouvrir la réclamation</button>
      </>}
    </>}
  </section>;
}
export function DeliveryPilotReceiverQueue(){
  const [queue,setQueue]=useState<Queue["queue"]>(undefined);
  const [selected,setSelected]=useState<Snapshot>();
  const [ticket,setTicket]=useState("");
  const [error,setError]=useState("");
  const load=useCallback(async ()=>{
    try {const q=await read<Queue>("?view=queue");setQueue(q.queue);}
    catch{setError("File pilote indisponible.");}
  },[]);
  useEffect(()=>{void load();},[load]);
  async function open(q:string){
    setError("");
    try{const result=await read<Snapshot>(q);if(!result.receiver||!result.reservation_id)throw new Error();setSelected(result);}
    catch{setError("Ce dossier n’est pas disponible pour votre poste.");}
  }
  return <div className="mx-auto max-w-3xl space-y-4 p-5"><h1>Autorisations de livraison · qualification</h1>
    {error&&<p role="alert">{error}</p>}
    {queue===undefined?<p>File de qualification non disponible pour ce poste.</p>:queue.length===0?<p>Aucune demande de qualification.</p>:
      queue.map(row=><button className="btn btn-clair mr-2" key={row.reservation_id} type="button"
         onClick={()=>void open("?reservation="+encodeURIComponent(row.reservation_id))}>{money(row.state.amount)} · {statuses[row.state.status]??"Vérification"}</button>)}
    <form onSubmit={e=>{e.preventDefault();void open("?ticket="+encodeURIComponent(ticket.trim()));}}>
      <label htmlFor="pilot-ticket">Retrouver un ticket</label>
      <input id="pilot-ticket" className="champ" required maxLength={36} value={ticket} onChange={e=>setTicket(e.target.value)}/>
      <button type="submit" className="btn btn-clair">Rechercher</button>
    </form>
    {selected?.reservation_id&&<DeliveryPilotStatePanel key={selected.reservation_id} reservationId={selected.reservation_id} initial={selected} receiver/>}
  </div>;
}
