type InvitationLinkInput = { token:string };
type EmailInput = InvitationLinkInput & { invitationId:string; generation:number; email:string };
type WhatsAppInput = InvitationLinkInput & { phone:string|null|undefined };
type DeliveryConfig = { origin?:string; provider?:string; secret?:string; fetcher?:typeof fetch };
export type InvitationEmailResult =
  | { status:"accepted"; alreadyAccepted:boolean }
  | { status:"unconfirmed"; reason:"invalid_input"|"unconfigured"|"provider_unconfirmed" };
const tokenFormat=/^[a-zA-Z0-9_-]{24,160}$/;
const uuidFormat=/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
const emailFormat=/^[^\s@<>]+@[^\s@<>]+\.[^\s@<>]+$/;
const configuredOrigin=()=>process.env.NEXT_PUBLIC_SITE_URL||process.env.NEXT_PUBLIC_APP_URL;

function strictUrl(raw:string|undefined):URL|null {
  if(!raw)return null;
  try {
    const u=new URL(raw);
    return u.protocol==="https:"&&!u.username&&!u.password&&!u.port&&!u.search&&!u.hash?u:null;
  } catch { return null; }
}

export function buildInvitationAccessUrl({token}:InvitationLinkInput, origin=configuredOrigin()):string|null {
  const target=strictUrl(origin);
  if(!target||target.pathname!=="/"||!tokenFormat.test(token))return null;
  target.pathname="/invitation/acces";
  target.searchParams.set("token",token);
  return target.toString();
}

export function normalizeInvitationPhone(phone:string|null|undefined):string|null {
  if(typeof phone!=="string"||!/^\s*(?:\+|00)[\d .-]+\s*$/.test(phone))return null;
  const digits=phone.trim().replace(/^[+]|^00/,"").replace(/[ .-]/g,"");
  return /^[1-9]\d{7,14}$/.test(digits)?digits:null;
}
function invitationText(link:string):string {
  return "Bonjour, vous êtes invité(e) à accéder à NAXA+. Ouvrez ce lien personnel pour consulter et accepter votre invitation : "+link;
}
export function buildInvitationWhatsApp(input:WhatsAppInput, origin=configuredOrigin()):{url:string;maskedPhone:string}|null {
  const digits=normalizeInvitationPhone(input.phone);
  const link=buildInvitationAccessUrl(input,origin);
  if(!digits||!link)return null;
  return {url:"https://wa.me/"+digits+"?text="+encodeURIComponent(invitationText(link)),maskedPhone:"•••• "+digits.slice(-4)};
}

const htmlEscape=(x:string)=>x.replace(/[&<>"']/g,c=>({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c]??c));
export async function dispatchInvitationEmail(input:EmailInput, config:DeliveryConfig={}):Promise<InvitationEmailResult> {
  const email=input.email.trim();
  if(email.length>254||!emailFormat.test(email)||!uuidFormat.test(input.invitationId)
    ||!Number.isSafeInteger(input.generation)||input.generation<1||!tokenFormat.test(input.token))
    return {status:"unconfirmed",reason:"invalid_input"};
  const link=buildInvitationAccessUrl(input,config.origin??configuredOrigin());
  const script=strictUrl(config.provider??process.env.GOOGLE_APPS_SCRIPT_URL);
  const secret=config.secret??process.env.GOOGLE_APPS_SCRIPT_SECRET;
  if(!link||!script||!secret||script.hostname!=="script.google.com"||!/^\/macros\/s\/[a-zA-Z0-9_-]+\/exec$/.test(script.pathname))
    return {status:"unconfirmed",reason:"unconfigured"};
  const fetcher=config.fetcher??fetch;
  const idempotencyKey="naxa-access-inv-"+input.invitationId.toLowerCase()+"-"+input.generation;
  try {
    const signal=AbortSignal.timeout(25_000);
    let response=await fetcher(script.toString(),{
      method:"POST",
      headers:{"Content-Type":"application/json"},
      body:JSON.stringify({
        secret,to:email,subject:"Votre invitation NAXA+",text:invitationText(link),
        html:"<p>Bonjour, vous êtes invité(e) à accéder à NAXA+.</p><p><a href=\""+htmlEscape(link)+"\">Consulter et accepter mon invitation</a></p>",
        idempotencyKey
      }),cache:"no-store",redirect:"manual",signal
    });
    if(response.status===302||response.status===303) {
      const raw=response.headers.get("location");
      const u=raw?new URL(raw):null;
      if(!u||u.protocol!=="https:"||u.hostname!=="script.googleusercontent.com"||u.port||u.username||u.password||u.hash)
        return {status:"unconfirmed",reason:"provider_unconfirmed"};
      response=await fetcher(u.toString(),{method:"GET",cache:"no-store",redirect:"manual",signal});
    }
    const data=await response.json().catch(()=>null);
    if(!response.ok||data?.sent!==true)return {status:"unconfirmed",reason:"provider_unconfirmed"};
    return {status:"accepted",alreadyAccepted:data.alreadySent===true};
  } catch {
    return {status:"unconfirmed",reason:"provider_unconfirmed"};
  }
}
