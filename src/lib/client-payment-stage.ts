export type LocalDeclaration = null | "uncertain" | "submitted";
export type ClientPaymentStage = "checking" | "payable" | "review" | "confirmed";

export function clientPaymentStage(
  status:string|null|undefined,
  local:LocalDeclaration,
  receiptVerified=false,
  terminal=false,
):ClientPaymentStage {
  if(terminal || (receiptVerified && ["financially_confirmed","financially_confirmed_waiting_pos"].includes(status??""))) return "confirmed";
  if(local || ["awaiting_pair","awaiting_merchant_sms","manual_review",
    "financially_confirmed","financially_confirmed_waiting_pos","confirmed_receipt_unavailable"].includes(status??"")) return "review";
  return status==="not_submitted" || status==="intent_active" ? "payable" : "checking";
}

export function paymentInstructionsAvailable(expiresAt:unknown,now:number):boolean {
  return typeof expiresAt==="string" && Number.isFinite(now) && now>0 && Date.parse(expiresAt)>now;
}

// datetime-local is a civil time, not UTC. Douala is UTC+01:00.
export function cameroonPaymentTimeToIso(value:string):string {
  if(!/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}$/.test(value)) throw new Error("Date de paiement invalide.");
  const date=new Date(value+":00+01:00");
  if(!Number.isFinite(date.getTime()) || new Date(date.getTime()+3600000).toISOString().slice(0,16)!==value)
    throw new Error("Date de paiement invalide.");
  return date.toISOString();
}
