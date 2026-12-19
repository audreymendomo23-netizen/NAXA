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
