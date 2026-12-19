/** Server-only activation: unconfigured environments never call the qualification RPC. */
export function deliveryPilotConfigured(env: Record<string,string|undefined> = process.env): boolean {
  const actual=env.NEXT_PUBLIC_SUPABASE_URL;
  const isolated=env.NAXA_DELIVERY_PILOT_REPLAY_ORIGIN;
  if(env.NAXA_DELIVERY_PAYMENT_PILOT!=="qualification" || !actual || !isolated) return false;
  try {
    const origin=new URL(actual);
    const replay=new URL(isolated);
    return origin.protocol==="https:" && replay.origin===origin.origin && !origin.username && !origin.password &&
      !replay.username && !replay.password && replay.pathname==="/" && !replay.search && !replay.hash;
  } catch { return false; }
}
const id=/^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;
const ticket=/^NXP-[0-9a-f]{32}$/;
export const pilotId=(s:unknown):s is string=>typeof s==="string" && id.test(s);
export const pilotTicket=(s:unknown):s is string=>typeof s==="string" && ticket.test(s);
export function pilotBody(value:unknown):{action:string;reservationId:string;data:Record<string,unknown>}|null {
  if(!value || typeof value!=="object" || Array.isArray(value))return null;
  const p=value as Record<string,unknown>;
  if(!pilotId(p.reservationId)||typeof p.action!=="string") return null;
  const result={action:p.action,reservationId:p.reservationId,data:{} as Record<string,unknown>};
  const version=typeof p.revision==="number"&&Number.isInteger(p.revision)&&p.revision>=0&&p.revision<2147483647;
  const stringWithin=(x:unknown,n:number):x is string=>typeof x==="string"&&x.trim().length>0&&x.trim().length<=n;
  switch(p.action){
    case "request": break;
    case "approve":
      if(!version||!pilotId(p.method))return null;
      result.data={revision:p.revision,method:p.method};break;
    case "reauthorize":
      if(!version||(p.no_debit!==undefined&&typeof p.no_debit!=="boolean"))return null;
      result.data={revision:p.revision,no_debit:p.no_debit??false};break;
    case "cancel":
      if(!version||!stringWithin(p.reason,40)||!["client_cancelled","receiver_cancelled","order_changed"].includes(p.reason))return null;
      result.data={revision:p.revision,reason:p.reason};break;
    case "declare": {
      if(!["orange_money","mtn_momo"].includes(String(p.operator))||!stringWithin(p.reference,128))return null;
      const time=p.occurred_at===null?null:p.occurred_at;
      if(time!==null&&(typeof time!=="string"||!/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(?:\.\d{3})?Z$/.test(time)||!Number.isFinite(Date.parse(time))))return null;
      result.data={operator:p.operator,reference:p.reference,occurred_at:time};break;
    }
    case "claim":
      if(!["not_confirmed","amount_mismatch","other"].includes(String(p.reason))||
         (p.note!==undefined&&(typeof p.note!=="string"||p.note.length>1000)))return null;
      result.data={reason:p.reason,note:p.note??""};break;
    default:return null;
  }
  return result;
}
