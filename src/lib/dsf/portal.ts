import {DsfError} from "./transport";

export function portalFingerprint(input:unknown, workbook:string){
 if(!input||typeof input!=="object"||Array.isArray(input))throw new DsfError("DSF_RECEIPT_INVALID",422);
 const body=input as Record<string,unknown>;
 if(Object.keys(body).sort().join(",")!=="confirmed,receiptSha256,revision,workbookSha256"||
    body.confirmed!==true||body.workbookSha256!==workbook||typeof body.receiptSha256!=="string"||
    !/^[a-f0-9]{64}$/.test(body.receiptSha256)||body.receiptSha256===workbook||
    typeof body.revision!=="number"||!Number.isSafeInteger(body.revision)||body.revision<0||body.revision>=2147483647)
  throw new DsfError("DSF_RECEIPT_INVALID",422);
 return {revision:body.revision+1,receipt_sha256:body.receiptSha256};
}

type Entry={revision:number;receipt_sha256:string;actor_id:string;recorded_at:string};
export function portalStatus(entry:Entry|null){
 return {revision:entry?.revision??0,receiptSha256:entry?.receipt_sha256??null,recordedAt:entry?.recorded_at??null,
   state:entry?"USER_REPORTED_UNVERIFIED":"NO_LOCAL_RECEIPT",official:false,submitted:false};
}
export function matchesPortalRetry(entry:Entry|null,attempt:Pick<Entry,"revision"|"receipt_sha256"|"actor_id">){
 return !!entry&&entry.revision===attempt.revision&&entry.actor_id===attempt.actor_id&&entry.receipt_sha256===attempt.receipt_sha256;
}
