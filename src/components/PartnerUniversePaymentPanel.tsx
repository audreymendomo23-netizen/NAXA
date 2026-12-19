"use client";

import { clientPaymentStage, paymentInstructionsAvailable, type LocalDeclaration } from "@/lib/client-payment-stage";
import Link from "next/link";
import { useCallback, useEffect, useRef, useState } from "react";
import { buildTelephoneUri } from "@/lib/merchant-payment";
import { parsePromoteurPaymentSms } from "@/lib/promoteurPaymentSms";
import { isoToCameroonDateTime } from "@/lib/cameroon-datetime";

type Props = {
  reservationId: string;
  reservationStatus: string;
  totalFcfa: number;
  partnerName: string;
};

type PaymentDetails = {
  paymentIntentId: string;
  canal: "orange_money" | "mtn_momo";
  merchant_name: string;
  merchant_phone: string;
  merchant_code: string;
  total: number;
  ussd: string;
  status?: string;
  expires_at?: string;
};

type ConfirmationState = {
  status: string;
  paymentMode?: string | null;
  transactionReference?: string | null;
  confirmation?: {
    receiptNumber: string;
    channel: "orange_money" | "mtn_momo";
    transactionReference: string;
    amount: number;
    merchantName: string | null;
    merchantPhone: string | null;
    confirmedAt: string;
    merchantSmsReceivedAt: string;
  };
};

function localDateTimeValue() {
  const parts = new Intl.DateTimeFormat("en-GB", {
    timeZone: "Africa/Douala",
    year: "numeric", month: "2-digit", day: "2-digit",
    hour: "2-digit", minute: "2-digit", hourCycle: "h23",
  }).formatToParts(new Date());
  const part=(type:string)=>parts.find(item=>item.type===type)?.value??"";
  return part("year")+"-"+part("month")+"-"+part("day")+"T"+part("hour")+":"+part("minute");
}
function cameroonDateTimeToIso(value:string) {
  if(!/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}$/.test(value)) {
    throw new Error("Date de paiement invalide.");
  }
  return new Date(value+":00+01:00").toISOString();
}
const money=(value:number)=>Number(value??0).toLocaleString("fr-FR")+" FCFA";

export function PartnerUniversePaymentPanel({
  reservationId,reservationStatus,totalFcfa,partnerName,
}:Props) {
  const [confirmation,setConfirmation]=useState<ConfirmationState|null>(null);
  const [details,setDetails]=useState<PaymentDetails|null>(null);
  const [canal,setCanal]=useState<"orange_money"|"mtn_momo"|null>(null);
  const [smsText,setSmsText]=useState("");
  const [payerNumber,setPayerNumber]=useState("");
  const [defaultAmount]=useState(String(totalFcfa));
  const [amount,setAmount]=useState(defaultAmount);
  const [amountSource,setAmountSource]=useState<"generated_default"|"sms_extracted"|"manual_entry">("generated_default");
  const [defaultPaidAt]=useState(localDateTimeValue);
  const [paidAt,setPaidAt]=useState(defaultPaidAt);
  const [paidAtSource,setPaidAtSource]=useState<"generated_default"|"sms_extracted"|"manual_entry">("generated_default");
  const [reference,setReference]=useState("");
  const [referenceSource,setReferenceSource]=useState<"sms_extracted"|"manual_entry">("manual_entry");
  const [payerNumberSource,setPayerNumberSource]=useState<"sms_extracted"|"manual_entry"|"not_provided">("not_provided");
  const [local,setLocal]=useState<LocalDeclaration>(null);
  const [now,setNow]=useState(0);
  const stage=clientPaymentStage(confirmation?.status,local,Boolean(confirmation?.confirmation?.receiptNumber));
  const canUseInstructions=stage==="payable" && paymentInstructionsAvailable(details?.expires_at,now)
    && details?.status==="active";
  const declaring=useRef(false);
  const declaring=useRef(false);
  const [busy,setBusy]=useState(false);
  const [error,setError]=useState("");
  const [message,setMessage]=useState("");

  const refresh=useCallback(async()=>{
    try {
      const response=await fetch(
        "/api/client/paiements/univers/confirmation/"+encodeURIComponent(reservationId),
        {cache:"no-store"}
      );
      if(!response.ok){setConfirmation(null);return;}
      const value=await response.json() as ConfirmationState;
      setConfirmation(value);
    } catch {
      setConfirmation(null);
    }
  },[reservationId]);

  useEffect(()=>{
    setNow(Date.now());
    const tick=window.setInterval(()=>setNow(Date.now()),1000);
    return ()=>window.clearInterval(tick);
  },[]);

  useEffect(()=>{
    if(totalFcfa<=0) return;
    void refresh();
    const timer=window.setInterval(()=>void refresh(),10000);
    return ()=>window.clearInterval(timer);
  },[refresh,totalFcfa]);



  async function chooseChannel(next:"orange_money"|"mtn_momo") {
    if(busy || stage!=="payable") return;
    setBusy(true);setError("");setMessage("");setDetails(null);setCanal(next);
    setSmsText("");
    setPayerNumber("");setPayerNumberSource("not_provided");
    setReference("");setReferenceSource("manual_entry");
    setAmount(defaultAmount);setAmountSource("generated_default");
    setPaidAt(defaultPaidAt);setPaidAtSource("generated_default");
    try {
      const response=await fetch("/api/pay/universe/"+encodeURIComponent(reservationId)+"?canal="+next,{cache:"no-store"});
      const result=await response.json().catch(()=>({})) as PaymentDetails & {error?:string};
      if(!response.ok) throw new Error(result.error||"Coordonnées marchandes indisponibles.");
      setDetails(result);
    } catch(reason) {
      setError("Impossible de préparer le paiement. Réessayez.");
      setCanal(null);
    } finally {setBusy(false);}
  }

  async function cancelIntent() {
    if(!details||!canUseInstructions||busy) return;
    setBusy(true);setError("");setMessage("");
    try {
      const response=await fetch("/api/client/paiements/univers/cancel",{
        method:"POST",headers:{"Content-Type":"application/json"},cache:"no-store",
        body:JSON.stringify({reservationId}),
      });
      const result=await response.json().catch(()=>({})) as {error?:string;message?:string};
      if(!response.ok) throw new Error(result.error||"Annulation du choix électronique impossible.");
      setDetails(null);setCanal(null);
      setConfirmation({status:"not_submitted"});
      setMessage("Choix de paiement électronique annulé.");
    } catch(reason) {
      setError("L’annulation n’a pas été confirmée. Vérifiez l’état du paiement.");
    } finally {setBusy(false);}
  }

  function handleSmsTextChange(value:string) {
    setSmsText(value);
    if(!canal) return;
    const parsed=parsePromoteurPaymentSms(value,canal);
    if(!parsed||parsed.direction!=="payer_debit"||parsed.success!==true) return;
    if(parsed.amount!==null) {
      setAmount(String(parsed.amount));
      setAmountSource("sms_extracted");
    }
    if(parsed.reference) {
      setReference(parsed.reference);
      setReferenceSource("sms_extracted");
    }
    if(parsed.payerNumber) {
      setPayerNumber(parsed.payerNumber);
      setPayerNumberSource("sms_extracted");
    }
    if(parsed.occurredAt) {
      setPaidAt(isoToCameroonDateTime(parsed.occurredAt));
      setPaidAtSource("sms_extracted");
    }
  }

  async function submit() {
    if(declaring.current||!canal||!details||!canUseInstructions||busy) return;
    const numericAmount=Number(amount);
    if(reference.trim().length<5||!Number.isSafeInteger(numericAmount)||numericAmount<=0||!paidAt) {
      setError("Indiquez la référence, le montant et la date du paiement.");
      return;
    }
    setBusy(true);setError("");setMessage("");
    try {
      const paidAtIso=cameroonDateTimeToIso(paidAt);
      declaring.current=true;
      setLocal("uncertain");
      const response=await fetch("/api/client/paiements/univers/share",{
        method:"POST",headers:{"Content-Type":"application/json"},cache:"no-store",
        body:JSON.stringify({
          reservationId,canal,smsText,payerNumber,amount:numericAmount,
          paidAt:paidAtIso,reference:reference.trim(),
          fieldSources:{
            amount:amountSource,
            paidAt:paidAtSource,
            reference:referenceSource,
            payerNumber:payerNumberSource,
          },
        }),
      });
      const result=await response.json().catch(()=>({})) as {error?:string;message?:string;status?:string;receiptNumber?:string};
      if(!response.ok) throw new Error(result.error||"Déclaration non enregistrée.");
      setLocal("submitted");
      setMessage(result.status==="financially_confirmed"&&result.receiptNumber
        ? "Paiement confirmé. Reçu : "+result.receiptNumber+"."
        : "Paiement déclaré. Il reste à confirmer.");
      setDetails({...details,status:"submitted"});
      await refresh();
    } catch(reason) {
      setError("La déclaration n’a pas pu être confirmée. Vérifiez son état avant de réessayer. Ne payez pas une deuxième fois.");
    } finally {void refresh();setBusy(false);}
  }

  if(!["confirmed","ready","picked_up"].includes(reservationStatus)||totalFcfa<=0) return null;

  if(confirmation?.status==="financially_confirmed"&&confirmation.confirmation) {
    const c=confirmation.confirmation;
    return <section className="carte mt-4 space-y-3">
      <div>
        <h2 className="font-extrabold text-emerald-800">Paiement confirmé par NAXA</h2>
        <p className="mt-1 text-sm text-emerald-900">Les SMS de débit et de crédit ont été rapprochés. Le reçu NAXA atteste de la correspondance des deux messages.</p>
      </div>
      <dl className="grid gap-2 rounded-xl border border-emerald-200 p-3 text-sm sm:grid-cols-2">
        <div><dt className="text-slate-500">Reçu de rapprochement</dt><dd className="font-extrabold">{c.receiptNumber}</dd></div>
        <div><dt className="text-slate-500">Montant confirmé</dt><dd className="font-extrabold">{money(c.amount)}</dd></div>
        <div><dt className="text-slate-500">ID de transaction</dt><dd className="break-all font-semibold">{c.transactionReference}</dd></div>
        <div><dt className="text-slate-500">Opérateur</dt><dd className="font-semibold">{c.channel==="orange_money"?"Orange Money":"MTN Mobile Money"}</dd></div>
        <div><dt className="text-slate-500">Bénéficiaire</dt><dd className="font-semibold">{c.merchantName??partnerName}</dd></div>
        <div><dt className="text-slate-500">Confirmé le</dt><dd className="font-semibold">{new Date(c.confirmedAt).toLocaleString("fr-FR",{timeZone:"Africa/Douala"})}</dd></div>
      </dl>
      <p className="text-sm text-slate-700">Le paiement est confirmé. Présentez le code de retrait au partenaire lorsque la réservation est prête.</p>
    </section>;
  }

  const locked=stage!=="payable";
  const activeIntent=confirmation?.status==="intent_active";
  return <section className="carte mt-4 space-y-3">
    <div>
      <h2 className="font-extrabold">Paiement électronique (facultatif)</h2>
      <p className="mt-1 text-sm text-slate-600">Vous pouvez régler cette réservation par MTN ou Orange après sa confirmation. Le règlement sur place reste possible si vous ne choisissez pas le paiement électronique.</p>
      <p className="mt-1 text-sm font-bold">Total de la réservation : {money(totalFcfa)}</p>
    </div>

    {confirmation?.status==="manual_review"&&
      <p role="status" className="rounded-xl bg-amber-50 p-3 text-sm text-amber-950">Les éléments transmis nécessitent une revue manuelle. NAXA ne présume pas d'un échec opérateur. Présentez le reçu ou les informations au partenaire avant tout retrait.</p>}
    {activeIntent&&
      <p role="status" className="rounded-xl bg-sky-50 p-3 text-sm text-sky-950">Une intention de paiement est déjà préparée. Rechoisissez le même opérateur pour reprendre les coordonnées figées, ou annulez cette intention avant de régler sur place.</p>}
    {confirmation?.status==="awaiting_pair"&&
      <p role="status" className="rounded-xl bg-amber-50 p-3 text-sm text-amber-950">Votre déclaration est enregistrée. NAXA attend le SMS de crédit du partenaire. L'absence de ce SMS dans NAXA ne signifie pas un échec chez l'opérateur.</p>}

    {stage==="checking"&&<div role="status" className="rounded-xl bg-amber-50 p-3 text-sm text-amber-950">État du dossier indisponible. Ne payez pas avant vérification. <button type="button" className="min-h-11 font-semibold underline" onClick={()=>void refresh()}>Actualiser</button></div>}
    {stage==="review"&&<div role="status" className="rounded-xl bg-amber-50 p-3 text-sm text-amber-950">Si vous avez été débité, ne payez pas de nouveau. <Link href="/assistance" className="font-semibold underline">Contacter l’assistance</Link></div>}
    {!canal&&!locked&&<div className="grid gap-2 sm:grid-cols-2">
      <button type="button" disabled={busy||locked} onClick={()=>void chooseChannel("mtn_momo")} className="min-h-11 rounded-xl border px-4 py-3 text-left font-bold disabled:opacity-40">MTN Mobile Money</button>
      <button type="button" disabled={busy||locked} onClick={()=>void chooseChannel("orange_money")} className="min-h-11 rounded-xl border px-4 py-3 text-left font-bold disabled:opacity-40">Orange Money</button>
    </div>}

    {details&&canal&&stage==="payable"&&!canUseInstructions&&<div role="status" className="rounded-xl bg-amber-50 p-3 text-sm text-amber-950">Les instructions ont expiré ou ne sont plus vérifiables. Si vous avez déjà payé, <Link href="/assistance" className="font-semibold underline">contactez l’assistance</Link> sans repayer.</div>}
    {details&&canal&&canUseInstructions&&<div className="space-y-3">
      <div className="rounded-xl bg-emerald-50 p-3">
        <p className="text-xs font-semibold text-emerald-900">Bénéficiaire figé pour cette intention</p>
        <p className="mt-1 text-lg font-black">{details.merchant_name}</p>
        <p className="text-sm text-emerald-950">Téléphone : <strong>{details.merchant_phone}</strong></p>
        <p className="mt-2 text-xs font-semibold text-emerald-900">Code marchand</p>
        <p className="text-xl font-black tracking-widest">{details.merchant_code}</p>
        <p className="mt-2 text-sm">Montant exact : <strong>{money(details.total)}</strong></p>
      </div>
      {details.ussd&&<a href={buildTelephoneUri(details.ussd)} className="flex min-h-12 items-center justify-center rounded-xl bg-naxa-green-900 px-4 py-3 text-center font-bold text-white">Ouvrir le composeur {canal==="mtn_momo"?"MTN":"Orange"}</a>}
      <p className="text-xs text-slate-600">Vérifiez le bénéficiaire et validez vous-même chez l'opérateur. Votre code secret reste uniquement dans l'interface de l'opérateur.</p>
      <label className="block text-sm font-semibold">SMS de débit partagé (facultatif)
        <textarea value={smsText} onChange={e=>handleSmsTextChange(e.target.value)} className="champ mt-1 min-h-24" placeholder="Collez ici le SMS de confirmation de débit, ou utilisez Partager → NAXA Paiement sur Android."/>
        <span className="mt-1 block text-xs font-normal text-slate-500">Les champs reconnus sont préremplis automatiquement. Vérifiez-les et corrigez-les avant l'envoi ; toute correction manuelle désactive le rapprochement automatique de ce SMS.</span>
      </label>
      <label className="block text-sm font-semibold">ID / Référence de transaction
        <input value={reference} onChange={e=>{setReference(e.target.value);setReferenceSource("manual_entry");}} className="champ mt-1" maxLength={120} placeholder="ID commun aux deux SMS"/>
      </label>
      <label className="block text-sm font-semibold">Montant déclaré (FCFA)
        <input type="number" min="1" value={amount} onChange={e=>{setAmount(e.target.value);setAmountSource("manual_entry");}} className="champ mt-1"/>
      </label>
      <label className="block text-sm font-semibold">Date et heure du paiement
        <input type="datetime-local" value={paidAt} onChange={e=>{setPaidAt(e.target.value);setPaidAtSource("manual_entry");}} className="champ mt-1"/>
      </label>
      <label className="block text-sm font-semibold">Numéro payeur (facultatif si absent des SMS)
        <input value={payerNumber} onChange={e=>{setPayerNumber(e.target.value);setPayerNumberSource(e.target.value.trim()?"manual_entry":"not_provided");}} className="champ mt-1" maxLength={40} placeholder="6XX XX XX XX"/>
      </label>
      <button type="button" disabled={busy||reference.trim().length<5} onClick={()=>void submit()} className="btn btn-vert w-full">{busy?"Transmission…":"Transmettre le SMS et ma déclaration"}</button>
      <p className="text-xs text-slate-500">Un SMS partagé remplit les champs mais ne confirme pas seul le paiement. NAXA attend aussi le SMS de crédit reçu par le partenaire.</p>
      {details.status==="active"&&<button type="button" disabled={busy} onClick={()=>void cancelIntent()} className="min-h-10 rounded-lg border border-slate-300 px-3 py-2 text-sm font-semibold disabled:opacity-40">Annuler et régler sur place</button>}
      {details.status==="active"&&<button type="button" disabled={busy||locked} onClick={()=>{setCanal(null);setDetails(null);setError("");}} className="min-h-10 rounded-lg border px-3 py-2 text-sm font-semibold disabled:opacity-40">Changer d'opérateur</button>}
    </div>}

    {message&&<p role="status" className="rounded-xl bg-emerald-50 p-3 text-sm text-emerald-900">{message}</p>}
    {error&&<p role="alert" className="rounded-xl bg-red-50 p-3 text-sm text-red-800">{error}</p>}
  </section>;
}
