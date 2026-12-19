"use client";

import { DeliveryPilotStatePanel,useDeliveryPilotGate } from "@/components/DeliveryPilotWeb";
import { useEffect, useRef, useState } from "react";
import { supabaseBrowser } from "@/lib/supabase/client";
import { cameroonPaymentTimeToIso, clientPaymentStage, paymentInstructionsAvailable, type LocalDeclaration } from "@/lib/client-payment-stage";
import Link from "next/link";
import { buildTelephoneUri } from "@/lib/merchant-payment";

type Props = {
  reservationId: string;
  stockConfirmedAt: string | null;
  paymentMode: string | null;
  paymentStatus: string;
  paymentReference: string | null;
  totalArticles: number;
  fraisLivraison: number;
};

type PaymentDetails = { canal: "mtn_momo" | "orange_money"; merchant_name: string; merchant_phone: string; merchant_code: string; code_marchand: string; total: number; ussd: string; devise?: string; intent_expires_at?: string };
type FinancialConfirmationState = {
  status: string;
  transactionReference?: string | null;
  confirmation?: {
    receiptNumber: string;
    channel: "mtn_momo" | "orange_money";
    transactionReference: string;
    amount: number;
    merchantName: string | null;
    merchantPhone: string | null;
    providerOccurredAt: string | null;
    merchantSmsReceivedAt: string;
    confirmedAt: string;
  };
};

function localDateTimeValue() {
  const parts = new Intl.DateTimeFormat("en-GB", {
    timeZone: "Africa/Douala",
    year: "numeric", month: "2-digit", day: "2-digit",
    hour: "2-digit", minute: "2-digit", hourCycle: "h23",
  }).formatToParts(new Date());
  const part = (type: string) => parts.find(item => item.type === type)?.value ?? "";
  return `${part("year")}-${part("month")}-${part("day")}T${part("hour")}:${part("minute")}`;
}



function DeliveryPaymentLegacySelector({
  reservationId, stockConfirmedAt, paymentMode, paymentStatus, paymentReference,
  totalArticles, fraisLivraison,
}: Props) {
  const [installedPwa, setInstalledPwa] = useState(false);
  const [mode, setMode] = useState(paymentMode && paymentMode !== "a_convenir" ? paymentMode : "");
  const [reference, setReference] = useState(paymentReference ?? "");
  const [payerNumber, setPayerNumber] = useState("");
  const [amount, setAmount] = useState(String(totalArticles + fraisLivraison));
  const [defaultPaidAt] = useState(localDateTimeValue);
  const [paidAt, setPaidAt] = useState(defaultPaidAt);
  const [details, setDetails] = useState<PaymentDetails | null>(null);
  const [loadedConfirmation, setLoadedConfirmation] = useState<{ reservation: string; value: FinancialConfirmationState } | null>(null);
  const financialConfirmation = loadedConfirmation?.reservation === reservationId ? loadedConfirmation.value : null;
  const [local, setLocal] = useState<LocalDeclaration>(null);
  const [now, setNow] = useState(0);
  const [probe, setProbe] = useState(0);
  const stage = clientPaymentStage(financialConfirmation?.status, local,
    Boolean(financialConfirmation?.confirmation?.receiptNumber), paymentStatus === "effectue");
  const inReview = stage === "review" || (paymentStatus === "a_verifier" && Boolean(paymentReference));
  const canPay = stage === "payable" && !inReview;
  const canUseInstructions = canPay && paymentInstructionsAvailable(details?.intent_expires_at, now);
  const declaring=useRef(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [message, setMessage] = useState("");

  useEffect(() => {
    setMode(paymentMode && paymentMode !== "a_convenir" ? paymentMode : "");
    if (paymentReference) setReference(paymentReference);
  }, [paymentMode, paymentReference]);

  useEffect(() => {
    setAmount(String(totalArticles + fraisLivraison));
  }, [totalArticles, fraisLivraison]);

  useEffect(() => {
    const standalone = window.matchMedia("(display-mode: standalone)").matches
      || Boolean((navigator as Navigator & { standalone?: boolean }).standalone);
    setInstalledPwa(standalone);
  }, []);

  useEffect(() => {
    setNow(Date.now());
    const tick=window.setInterval(()=>setNow(Date.now()),1000);
    return ()=>window.clearInterval(tick);
  }, []);

  useEffect(() => {
    if (!stockConfirmedAt) {
      setLoadedConfirmation(null);
      return;
    }
    let active = true;
    const refresh = async () => {
      try {
        const response = await fetch(
          "/api/client/paiements/livraison/confirmation/" + encodeURIComponent(reservationId),
          { cache: "no-store" }
        );
        if (!response.ok) { if(active) setLoadedConfirmation(null); return; }
        const value = await response.json() as FinancialConfirmationState;
        if (active) setLoadedConfirmation({ reservation: reservationId, value });
      } catch {
        if(active) setLoadedConfirmation(null);
      }
    };
    void refresh();
    const timer = paymentStatus === "effectue" ? null : window.setInterval(() => void refresh(), 10000);
    return () => { active = false; if (timer !== null) window.clearInterval(timer); };
  }, [reservationId, paymentStatus, stockConfirmedAt, probe]);

  useEffect(() => {
    if (!stockConfirmedAt || !mode || mode === "especes_livraison" || !canPay) return;
    let active = true;
    void fetch("/api/pay/" + encodeURIComponent(reservationId), { cache: "no-store" })
      .then(async response => {
        if (!response.ok) throw new Error("Les coordonnées de paiement sont momentanément indisponibles.");
        return await response.json() as PaymentDetails;
      })
      .then(value => { if (active) setDetails(value); })
      .catch(reason => { if (active) setError("Impossible d’afficher le paiement. Réessayez."); });
    return () => { active = false; };
  }, [reservationId, stockConfirmedAt, mode, canPay]);

  async function choosePayment(nextMode: "mtn_marchand" | "orange_money" | "especes_livraison") {
    if (busy || !canPay) return;
    if (nextMode === "especes_livraison" && !installedPwa) {
      setError("Pour payer en espèces à la livraison, ouvrez NAXA depuis l’application installée.");
      return;
    }
    setBusy(true); setError(""); setMessage("");
    const { error: rpcError } = await supabaseBrowser().rpc("naxa_client_set_delivery_payment_mode", {
      p_reservation: reservationId, p_mode: nextMode,
    });
    if (rpcError) setError("Le mode de paiement n’a pas été enregistré. Réessayez.");
    else {
      setMode(nextMode);
      setMessage(nextMode === "especes_livraison"
        ? "Mode de règlement choisi : espèces à la remise. Préparez le montant exact."
        : "Mode de paiement enregistré. Effectuez le transfert au code marchand de la pharmacie.");
      setDetails(null);
    }
    setBusy(false);
  }

  async function submitManualDeclaration() {
    const numericAmount = Number(amount);
    if (declaring.current || busy || !canUseInstructions || reference.trim().length < 5 || !Number.isSafeInteger(numericAmount) || numericAmount <= 0 || !paidAt) return;
    setBusy(true); setError(""); setMessage("");
    try {
      const { data: sessionData, error: sessionError } = await supabaseBrowser().auth.getSession();
      const accessToken = sessionData.session?.access_token;
      if (sessionError || !accessToken) throw new Error("Reconnectez-vous pour transmettre la déclaration.");
      const paidAtIso=cameroonPaymentTimeToIso(paidAt);
      declaring.current=true;
      setLocal("uncertain");
      const response = await fetch("/api/client/paiements/livraison/share", {
        method: "POST",
        headers: { "Content-Type": "application/json", Authorization: "Bearer " + accessToken },
        cache: "no-store",
        body: JSON.stringify({
          reservationId,
          canal: mode === "mtn_marchand" ? "mtn_momo" : "orange_money",
          smsText: "",
          payerNumber,
          amount: numericAmount,
          paidAt: paidAtIso,
          reference: reference.trim(),
          fieldSources: {
            amount: numericAmount === totalArticles + fraisLivraison ? "generated_default" : "manual_entry",
            paidAt: paidAt === defaultPaidAt ? "generated_default" : "manual_entry",
            payerNumber: payerNumber.trim() ? "manual_entry" : "not_provided",
            reference: "manual_entry",
          },
        }),
      });
      const result = await response.json().catch(() => ({})) as { error?: string; status?: string; receiptNumber?: string };
      if (!response.ok) throw new Error(result.error || "Déclaration non enregistrée.");
      setLocal("submitted");
      setMessage(result.status === "financially_confirmed_waiting_pos" && result.receiptNumber
        ? "Paiement confirmé. Reçu : " + result.receiptNumber + ". La pharmacie doit encore enregistrer le ticket de caisse."
        : "Paiement déclaré. La pharmacie doit encore confirmer la réception.");
    } catch (reason) {
      setError("La déclaration n’a pas pu être confirmée. Vérifiez son état avant de réessayer. Ne payez pas une deuxième fois.");
    } finally {
      setProbe(value=>value+1);
      setBusy(false);
    }
  }

  if (!stockConfirmedAt) {
    return <section className="carte space-y-2">
      <h2 className="font-extrabold">Paiement après confirmation pharmacie</h2>
      <p className="text-sm text-slate-600">La demande doit d'abord être confirmée par le Gestionnaire de stock. Vous serez ensuite invité à choisir votre mode de paiement.</p>
    </section>;
  }

  if (paymentStatus === "effectue") {
    const receipt = financialConfirmation?.status === "financially_confirmed_waiting_pos" ? financialConfirmation.confirmation : null;
    return <section className="carte space-y-2">
      <h2 className="font-extrabold">Paiement confirmé</h2>
      <p className="text-sm text-emerald-800">La pharmacie a enregistré l’encaissement. La livraison peut se poursuivre.</p>
      {receipt?.receiptNumber && <p className="text-sm">Reçu NAXA : <strong>{receipt.receiptNumber}</strong> · {receipt.amount.toLocaleString("fr-FR")} FCFA</p>}
    </section>;
  }

  if (inReview || stage === "confirmed") {
    const confirmation = financialConfirmation?.confirmation;
    const isFinanciallyConfirmed = financialConfirmation?.status === "financially_confirmed_waiting_pos" && Boolean(confirmation);
    const isAwaitingMerchant = financialConfirmation?.status === "awaiting_merchant_sms";
    const isManualReview = financialConfirmation?.status === "manual_review";
    return <section className="carte space-y-3">
      {isFinanciallyConfirmed && confirmation
        ? <>
            <div>
              <h2 className="font-extrabold text-emerald-800">Paiement confirmé par NAXA</h2>
              <p className="mt-1 text-sm text-emerald-900">La pharmacie a bien reçu votre paiement.</p>
            </div>
            <dl className="grid gap-2 rounded-xl border border-emerald-200 p-3 text-sm sm:grid-cols-2">
              <div><dt className="text-slate-500">Reçu de rapprochement NAXA</dt><dd className="font-extrabold">{confirmation.receiptNumber}</dd></div>
              <div><dt className="text-slate-500">Montant confirmé</dt><dd className="font-extrabold">{confirmation.amount.toLocaleString("fr-FR")} FCFA</dd></div>
              <div><dt className="text-slate-500">ID de transaction</dt><dd className="break-all font-semibold">{confirmation.transactionReference}</dd></div>
              <div><dt className="text-slate-500">Opérateur</dt><dd className="font-semibold">{confirmation.channel === "orange_money" ? "Orange Money" : "MTN Mobile Money"}</dd></div>
              <div><dt className="text-slate-500">Bénéficiaire</dt><dd className="font-semibold">{confirmation.merchantName ?? "Pharmacie"}</dd></div>
              <div><dt className="text-slate-500">Date de confirmation</dt><dd className="font-semibold">{new Date(confirmation.confirmedAt).toLocaleString("fr-FR", { timeZone: "Africa/Douala" })}</dd></div>
            </dl>
            <p className="text-sm text-slate-700">Votre paiement est confirmé. La pharmacie doit encore l’enregistrer en caisse.</p>
          </>
        : <>
            <h2 className="font-extrabold">{local==="uncertain" && !financialConfirmation?.transactionReference ? "Déclaration à vérifier" : "Paiement à vérifier"}</h2>
            <p className="text-sm text-amber-900">
              {isManualReview
                ? "Certaines informations ne concordent pas. Votre paiement doit être vérifié manuellement."
                : isAwaitingMerchant
                  ? "Votre preuve de débit est enregistrée. La réception du paiement reste à vérifier."
                  : "Nous vérifions les informations de votre paiement. Il n’est pas encore confirmé."}
            </p>
            {(paymentReference || financialConfirmation?.transactionReference) &&
              <p className="text-sm">ID / Référence : <strong>{paymentReference ?? financialConfirmation?.transactionReference}</strong></p>}
            <p className="text-sm font-semibold">Si vous avez été débité, ne payez pas de nouveau.</p>
            <Link href="/assistance" className="btn btn-clair min-h-11 w-full sm:w-auto">Contacter l’assistance</Link>
          </>}
      {error && <p role="alert" className="text-sm text-red-800">{error}</p>}
      {message && <p role="status" className="text-sm text-emerald-900">{message}</p>}
    </section>;
  }

  if(stage==="checking" && mode!=="especes_livraison") return <section className="carte space-y-2">
    <h2 className="font-extrabold">Vérification de votre paiement</h2>
    <p className="text-sm text-slate-700">Ne payez pas tant que l’état du dossier n’a pas pu être vérifié.</p>
    <div className="flex flex-wrap gap-2"><button type="button" className="btn btn-clair min-h-11 w-full sm:w-auto" onClick={()=>setProbe(value=>value+1)}>Actualiser</button><Link href="/assistance" className="btn btn-clair min-h-11 w-full sm:w-auto">Contacter l’assistance</Link></div>
  </section>;

  return <section className="carte space-y-3">
    <div>
      <h2 className="font-extrabold">Choisir le paiement de la livraison</h2>
      <p className="text-sm text-slate-600">Articles : {totalArticles.toLocaleString("fr-FR")} FCFA · Livraison : {fraisLivraison.toLocaleString("fr-FR")} FCFA</p>
      <p className="mt-1 text-lg font-black">{(totalArticles + fraisLivraison).toLocaleString("fr-FR")} FCFA à régler à la pharmacie</p>
    </div>

    {!mode && <div className="grid gap-2">
      <button type="button" disabled={busy} onClick={() => void choosePayment("mtn_marchand")} className="min-h-11 rounded-xl border px-4 py-3 text-left text-sm font-bold">MTN Mobile Money · paiement électronique</button>
      <button type="button" disabled={busy} onClick={() => void choosePayment("orange_money")} className="min-h-11 rounded-xl border px-4 py-3 text-left text-sm font-bold">Orange Money · paiement électronique</button>
      {installedPwa && <button type="button" disabled={busy} onClick={() => void choosePayment("especes_livraison")} className="min-h-11 rounded-xl border px-4 py-3 text-left text-sm font-bold">Espèces à la livraison</button>}
    </div>}

    {mode === "especes_livraison" && <p className="rounded-xl bg-amber-50 p-3 text-sm text-amber-950">Le règlement se fera à la remise. La Caisse de la pharmacie rapprochera les espèces déclarées avant clôture de la livraison.</p>}

    {mode && mode !== "especes_livraison" && <>
      <div className="rounded-xl bg-emerald-50 p-3">
        <p className="text-xs font-semibold text-emerald-900">Bénéficiaire du paiement</p>
        {details
          ? <>
              <p className="mt-1 text-lg font-black">{details.merchant_name}</p>
              <p className="text-sm text-emerald-950">Téléphone : <strong>{details.merchant_phone}</strong></p>
              <p className="mt-2 text-xs font-semibold text-emerald-900">Code marchand · 6 chiffres</p>
              <p className="text-xl font-black tracking-widest">{details.merchant_code}</p>
            </>
          : <p className="mt-1 text-sm text-slate-600">Chargement des coordonnées marchandes…</p>}
        <p className="mt-2 text-sm text-emerald-950">Montant exact à payer : <strong>{(totalArticles + fraisLivraison).toLocaleString("fr-FR")} FCFA</strong></p>
      </div>
      {canUseInstructions && details?.ussd && <a
        href={buildTelephoneUri(details.ussd)}
        className="flex min-h-12 w-full items-center justify-center rounded-xl bg-naxa-green-900 px-4 py-3 text-center font-bold text-white"
      >
        Ouvrir le composeur et préparer le paiement {mode === "mtn_marchand" ? "MTN" : "Orange"}
      </a>}
      {details && !canUseInstructions && <div role="status" className="rounded-xl bg-amber-50 p-3 text-sm text-amber-950">Les instructions ont expiré ou ne sont plus vérifiables. Si vous avez déjà payé, <Link href="/assistance" className="font-semibold underline">contactez l’assistance</Link> sans repayer.</div>}
      {canUseInstructions && <>
      <p className="text-xs text-slate-600">Après ouverture du composeur, vérifiez le bénéficiaire et confirmez vous-même la commande chez l'opérateur. Votre code secret est saisi uniquement dans l'interface MTN ou Orange, jamais dans NAXA.</p>
      <div className="rounded-xl border border-emerald-100 p-3">
        <p className="font-bold">Après le paiement</p>
        <p className="mt-1 text-sm text-slate-600">Sur Android, ouvrez le SMS de confirmation, choisissez Partager puis « NAXA Paiement ». Les informations extraites rempliront automatiquement la déclaration. Vous pourrez corriger les champs manquants avant l'envoi.</p>
      </div>
      <label className="block text-sm font-semibold">Numéro utilisé pour payer (facultatif si absent du SMS)
        <input value={payerNumber} onChange={event => setPayerNumber(event.target.value)} maxLength={40} className="champ mt-1" placeholder="6XX XX XX XX"/>
      </label>
      <label className="block text-sm font-semibold">Montant déclaré (FCFA)
        <input type="number" min="1" value={amount} onChange={event => setAmount(event.target.value)} className="champ mt-1"/>
      </label>
      <label className="block text-sm font-semibold">Date et heure du paiement
        <input type="datetime-local" value={paidAt} onChange={event => setPaidAt(event.target.value)} className="champ mt-1"/>
      </label>
      <label className="block text-sm font-semibold">ID / Référence de transaction
        <input value={reference} onChange={event => setReference(event.target.value)} maxLength={120} minLength={5} className="champ mt-1" placeholder="Référence de la transaction"/>
      </label>
      <button type="button" disabled={busy || reference.trim().length < 5 || Number(amount) <= 0 || !paidAt} onClick={() => void submitManualDeclaration()} className="btn btn-vert w-full">{busy ? "Transmission…" : "Transmettre ma déclaration manuellement"}</button>
      <p className="text-xs text-slate-500">Le montant et la date sont préremplis à partir de la commande et de l'heure locale de votre téléphone. Une déclaration manuelle n'est pas une preuve d'encaissement : la pharmacie doit confirmer dans sa Caisse.</p>
      </>}
    </>}
    {mode && canPay && <button type="button" disabled={busy} onClick={() => { setMode(""); setDetails(null); setError(""); }} className="min-h-10 rounded-lg border px-3 py-2 text-sm font-semibold">Changer de mode de paiement</button>}
    {message && <p role="status" className="rounded-xl bg-emerald-50 p-3 text-sm text-emerald-900">{message}</p>}
    {error && <p role="alert" className="rounded-xl bg-red-50 p-3 text-sm text-red-800">{error}</p>}
  </section>;
}

export function DeliveryPaymentSelector(props:Props) {
  const {value,retry}=useDeliveryPilotGate(props.reservationId);
  if(!value) return <p role="status">Vérification du parcours de paiement…</p>;
  if(value.failed||!value.data) return <section className="carte"><p role="alert">Paiement indisponible. Réessayez sans lancer un autre paiement.</p><button type="button" className="btn btn-clair" onClick={retry}>Réessayer</button></section>;
  if(value.data.eligible===true) return <DeliveryPilotStatePanel key={props.reservationId} reservationId={props.reservationId} initial={value.data}/>;
  return <DeliveryPaymentLegacySelector {...props}/>;
}
