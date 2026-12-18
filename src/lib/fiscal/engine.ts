// Fiscal computation candidate: explicit, reviewed rules only. No DGI certification or final numbering.
export type FiscalRule={productId:string;version:string;legalReference:string;effectiveFrom:string;effectiveUntil:string|null;kind:"taxable"|"exempt";rateBasisPoints:number;reviewed:boolean};
export type FiscalLine={productId:string;grossXaf:number};
const uuid=/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
function day(s:string){return /^\d{4}-\d{2}-\d{2}$/.test(s)&&!Number.isNaN(Date.parse(s))&&new Date(s).toISOString().slice(0,10)===s}
export function calculateFiscalDraft(lines:FiscalLine[],rules:FiscalRule[],date:string){
 if(!day(date)||!Array.isArray(lines)||lines.length<1||lines.length>500||!Array.isArray(rules))throw Error("FISCAL_INVALID_INPUT");
 const items=lines.map(l=>{
  if(!uuid.test(l.productId)||!Number.isSafeInteger(l.grossXaf)||l.grossXaf<0)throw Error("FISCAL_INVALID_LINE");
  const matches=rules.filter(r=>r.productId===l.productId&&r.reviewed===true&&day(r.effectiveFrom)&&(r.effectiveUntil===null||day(r.effectiveUntil))&&r.effectiveFrom<=date&&(r.effectiveUntil===null||date<r.effectiveUntil));
  if(matches.length!==1)throw Error("FISCAL_RULE_REVIEW_REQUIRED");
  const r=matches[0];
  if(!r.version?.trim()||!r.legalReference?.trim()||!Number.isInteger(r.rateBasisPoints)||r.rateBasisPoints<0||r.rateBasisPoints>10000||
    (r.kind==="exempt"?r.rateBasisPoints!==0:r.kind!=="taxable"||r.rateBasisPoints===0))throw Error("FISCAL_RULE_REVIEW_REQUIRED");
  const gross=BigInt(l.grossXaf),den=10000n+BigInt(r.rateBasisPoints);
  const vat=(gross*BigInt(r.rateBasisPoints)+den/2n)/den;
  return {...l,netXaf:Number(gross-vat),vatXaf:Number(vat),rateBasisPoints:r.rateBasisPoints,kind:r.kind,ruleVersion:r.version,legalReference:r.legalReference};
 });
 const totals=items.reduce((a,l)=>({grossXaf:a.grossXaf+BigInt(l.grossXaf),netXaf:a.netXaf+BigInt(l.netXaf),vatXaf:a.vatXaf+BigInt(l.vatXaf)}),{grossXaf:0n,netXaf:0n,vatXaf:0n});
 if(totals.grossXaf>BigInt(Number.MAX_SAFE_INTEGER)||totals.grossXaf!==totals.netXaf+totals.vatXaf)throw Error("FISCAL_TOTAL_INVALID");
 return {status:"draft_review_required" as const,numberAssigned:false,dgiCertified:false,items,grossXaf:Number(totals.grossXaf),netXaf:Number(totals.netXaf),vatXaf:Number(totals.vatXaf)};
}
export function fiscalExpiry(date:string|null,today:string){
 if(!day(today)||date!==null&&!day(date))throw Error("FISCAL_INVALID_DATE");
 if(date===null)return {state:"no_expiry_recorded",days:null};
 const days=(Date.parse(date)-Date.parse(today))/86400000;
 return {state:days<0?"expired":days<=3?"urgent":days<=7?"seven_days":days<=15?"fifteen_days":days<=30?"thirty_days":"current",days};
}
export function fiscalOcrCandidates(text:string){
 if(typeof text!=="string"||text.length>30000)throw Error("FISCAL_OCR_INVALID");
 const candidates=Array.from(new Set(text.split(/\r?\n/).flatMap(line=>{
  const match=line.match(/^\s*(NIU|RCCM|RAISON SOCIALE|R[ÉE]GIME FISCAL|CENTRE DES IMP[ÔO]TS)\s*[:：]\s*(.{2,180})\s*$/i);
  return match?[{field:match[1].toUpperCase(),value:match[2].trim(),status:"human_review_required"}]:[];
 } ).map(x=>JSON.stringify(x)))).slice(0,30).map(x=>JSON.parse(x));
 return {status:"human_review_required",authenticityVerified:false,candidates};
}


export const fiscalDocumentKinds=["niu","registre_commerce","attestation_non_redevance","existence_legale","plan_localisation"] as const;
type FiscalDocumentKind=typeof fiscalDocumentKinds[number];
type FiscalDocumentMetadata={id:string;type_document:string;statut_validation:unknown;recu_le:unknown;valide_le:unknown;version:unknown};
// Administrative evidence only. Never infer a legally valid NIU or an ACF from a
// document label, OCR result, or administrative review.
export function summarizeFiscalEvidence(rows:FiscalDocumentMetadata[],complete:boolean){
 if(!Array.isArray(rows)||rows.length>101||typeof complete!=="boolean")throw Error("FISCAL_INVALID_EVIDENCE");
 const evidence=fiscalDocumentKinds.map(kind=>{
  const matches=rows.filter(r=>r.type_document===kind);
  const valid=matches.filter(r=>uuid.test(r.id)&&typeof r.version==="number"&&Number.isSafeInteger(r.version)&&r.version>0);
  const base={kind,sourceCount:matches.length,officialAuthenticityVerified:false,expiryVerified:false};
  if(!complete)return {...base,state:"incomplete_source",documentId:null,version:null};
  if(matches.length===0)return {...base,state:"missing",documentId:null,version:null};
  if(valid.length!==matches.length)return {...base,state:"review_required",documentId:null,version:null};
  // Different IDs may denote independently deposited originals, not versions of
  // a single document. Never choose by version across unrelated IDs.
  if(new Set(valid.map(r=>r.id.toLowerCase())).size!==1)return {...base,state:"ambiguous",documentId:null,version:null};
  const highest=Math.max(...valid.map(r=>r.version as number));
  const latest=valid.filter(r=>r.version===highest);
  if(latest.length!==1)return {...base,state:"ambiguous",documentId:null,version:null};
  const row=latest[0];
  const status=row.statut_validation;
  const state=status==="valide"&&typeof row.valide_le==="string"&&Number.isFinite(Date.parse(row.valide_le))?"administrative_validated":status==="rejete"?"rejected":status==="en_attente"?"pending":"review_required";
  return {...base,state,documentId:row.id,version:highest};
 });
 return {evidence,sourceComplete:complete,officialFiscalCompliance:false,identityValidated:false};
}
