// Standalone Replay-only pilot; no OpenNext, assets, runtime routing or scheduled handler.
const REPLAY="https://pwfftcsjyeibxxqhwysw.supabase.co";
const UUID=/^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/;
const EMAIL=/^[a-z0-9._+\-]+@[a-z0-9.-]+\.[a-z]{2,}$/;
const TOKEN=/^[a-f0-9]{64}$/;
const ROLE="agent_accueil";
const COOKIE="__Host-naxa-invite-pilot";
const security={"Cache-Control":"no-store","Referrer-Policy":"no-referrer","X-Content-Type-Options":"nosniff","X-Robots-Tag":"noindex, nofollow","Content-Security-Policy":"default-src 'none'; script-src 'self'; connect-src 'self'; form-action 'self'; frame-ancestors 'none'; base-uri 'none'"};
const reply=(status,body,headers={})=>new Response(body,{status,headers:{...security,...headers}});
const json=(status,body,headers={})=>reply(status,JSON.stringify(body),{"Content-Type":"application/json",...headers});
const denied=()=>json(403,{error:"not_allowed"});
const unavailable=()=>json(503,{error:"unavailable"});
const roleName="Agent d’accueil";
function config(e){
  if(e.NAXA_INVITATION_PILOT_ENABLED!=="true"||e.NEXT_PUBLIC_SUPABASE_URL!==REPLAY)return null;
  let origin,provider;
  try { origin=new URL(e.NEXT_PUBLIC_SITE_URL);provider=new URL(e.GOOGLE_APPS_SCRIPT_URL); }catch{return null;}
  if(origin.protocol!=="https:"||origin.origin!==e.NEXT_PUBLIC_SITE_URL||origin.username||origin.password||origin.port||
     [".workers.dev",".pages.dev"].some(x=>origin.hostname.endsWith(x))||
     ["naxa.cm","www.naxa.cm","my.naxa.cm"].includes(origin.hostname)||
     provider.protocol!=="https:"||provider.hostname!=="script.google.com"||provider.username||provider.password||provider.port||provider.search||provider.hash||
     !/^\/macros\/s\/[A-Za-z0-9_-]+\/exec$/.test(provider.pathname)||
     !UUID.test(e.PILOT_ISSUER_ID)||!UUID.test(e.PILOT_RECIPIENT_ID)||!UUID.test(e.NAXA_INVITATION_PILOT_ESTABLISHMENT)||
     e.PILOT_ISSUER_ID===e.PILOT_RECIPIENT_ID||!EMAIL.test(e.PILOT_ISSUER_EMAIL)||!EMAIL.test(e.NAXA_INVITATION_PILOT_RECIPIENT)||
     e.PILOT_ISSUER_EMAIL===e.NAXA_INVITATION_PILOT_RECIPIENT||
     !e.NEXT_PUBLIC_SUPABASE_ANON_KEY||!e.SUPABASE_SECRET_KEY?.startsWith("sb_secret_")||
     !e.GOOGLE_APPS_SCRIPT_SECRET||!Number.isSafeInteger(Number(e.PILOT_END_EPOCH_MS))||Number(e.PILOT_END_EPOCH_MS)<=Date.now())return null;
  return {origin:origin.origin,provider:provider.toString(),est:e.NAXA_INVITATION_PILOT_ESTABLISHMENT,
    issuer:{id:e.PILOT_ISSUER_ID,email:e.PILOT_ISSUER_EMAIL},recipient:{id:e.PILOT_RECIPIENT_ID,email:e.NAXA_INVITATION_PILOT_RECIPIENT},
    anon:e.NEXT_PUBLIC_SUPABASE_ANON_KEY,service:e.SUPABASE_SECRET_KEY,secret:e.GOOGLE_APPS_SCRIPT_SECRET};
}
const side=(user,c)=>user?.email_confirmed_at?
  ["issuer","recipient"].find(k=>user.id===c[k].id&&user.email===c[k].email):undefined;
async function body(req){
  if(req.headers.get("content-type")?.split(";")[0].trim()!=="application/json")throw 400;
  const r=req.body?.getReader(); if(!r)throw 400;
  const d=new TextDecoder("utf-8",{fatal:true}); let n=0,s="";
  for(;;){const p=await r.read();if(p.done)break;
    if((n+=p.value.byteLength)>4096){void r.cancel().catch(()=>{});throw 400;}
    s+=d.decode(p.value,{stream:true});}
  const value=JSON.parse(s+d.decode());if(!value||typeof value!=="object"||Array.isArray(value))throw 400;
  return value;
}
const jwt=s=>typeof s==="string"&&s.length<=3500&&/^[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+$/.test(s);
function accessCookie(req){
 const got=(req.headers.get("cookie")||"").split(";").map(x=>x.trim()).filter(x=>x.startsWith(COOKIE+"="));
 const val=got.length===1?got[0].slice(COOKIE.length+1):null;
 return jwt(val)?val:null;
}
const setCookie=(value,ttl)=>({ "Set-Cookie":COOKIE+"="+value+"; Path=/; Secure; HttpOnly; SameSite=Strict; Max-Age="+ttl });
function supa(c,fetcher,path,{token,service,method="GET",payload}={}){
 const headers={apikey:service?c.service:c.anon};
 if(token)headers.Authorization="Bearer "+token;
 if(payload)headers["Content-Type"]="application/json";
 return fetcher(REPLAY+path,{method,headers,body:payload?JSON.stringify(payload):undefined,redirect:"error",signal:AbortSignal.timeout(10000)});
}
const rpc=(c,f,action,payload,token)=>supa(c,f,"/rest/v1/rpc/naxa_invitation_command",{token,method:"POST",payload:{p_action:action,p_payload:payload}});
const scope=c=>({kind:"staff",workspace:"pharmacy",establishmentId:c.est});
function invitationQuery(c,filters={}){
 return "/rest/v1/naxa_access_invitations?"+new URLSearchParams({
   select:"id,accepted_at,sent_at,revoked_at,expires_at,accepted_by",
   kind:"eq.staff",workspace:"eq.pharmacy",establishment_id:"eq."+c.est,role_code:"eq."+ROLE,
   email:"eq."+c.recipient.email,invited_by:"eq."+c.issuer.id,limit:"2",...filters
 });
}
async function readRows(c,f,path){
 const r=await supa(c,f,path,{service:true});if(!r.ok)throw 503; const rows=await r.json();if(!Array.isArray(rows))throw 503;return rows;
}
async function status(c,f){
 const rows=await readRows(c,f,invitationQuery(c));
 if(rows.length===0)return {status:"not_created"};
 if(rows.length!==1)throw 503;
 const i=rows[0];
 if(i.accepted_at){
  if(i.accepted_by!==c.recipient.id)throw 503;
  const assignments=await readRows(c,f,"/rest/v1/naxa_professional_assignments?"+new URLSearchParams({
   select:"role_code",profile_id:"eq."+c.recipient.id,pharmacie_id:"eq."+c.est,role_code:"eq."+ROLE,
   statut:"eq.active",accorde_par:"eq."+c.issuer.id,commence_at:"lte."+new Date().toISOString(),
   or:"(expire_at.is.null,expire_at.gt."+new Date().toISOString()+")",limit:"2"
  }));
  return assignments.length===1&&assignments[0].role_code===ROLE?{status:"accepted",role:roleName}:{status:"assignment_unconfirmed"};
 }
 if(i.revoked_at)return {status:"revoked"};
 if(!(Date.parse(i.expires_at)>Date.now()))return {status:"expired"};
 return {status:i.sent_at?"provider_accepted":"pending"};
}
async function send(c,f,inv){
 const d=inv.delivery,i=inv.invitation;
 if(!UUID.test(i?.id)||i.kind!=="staff"||i.workspace!=="pharmacy"||i.establishmentId!==c.est||
    i.role!==ROLE||i.email!==c.recipient.email||d?.email!==c.recipient.email||!TOKEN.test(d?.token)||!UUID.test(d?.generation))return false;
 const signal=AbortSignal.timeout(25000);
 let p=await f(c.provider,{method:"POST",headers:{"Content-Type":"application/json"},redirect:"manual",signal,
    body:JSON.stringify({secret:c.secret,to:c.recipient.email,subject:"Votre invitation NAXA+",
      text:"Consulter et accepter mon invitation\n"+c.origin+"/invitation/acces#token="+d.token,
      idempotencyKey:"naxa-access-inv-"+i.id+"-"+d.generation})});
 if([302,303].includes(p.status)){
  const next=new URL(p.headers.get("location")||"");
  if(next.protocol!=="https:"||next.hostname!=="script.googleusercontent.com"||next.port||next.username||next.password||next.hash)return false;
  p=await f(next,{method:"GET",redirect:"manual",signal});
 }
 if(!p.ok||(await p.json())?.sent!==true)return false;
 const att=await supa(c,f,"/rest/v1/rpc/naxa_invitation_sent",{service:true,method:"POST",payload:{p_id:i.id,p_generation:d.generation}});
 return att.ok&&(await att.json())===true;
}
const html=`<!doctype html><html lang="fr"><meta charset="utf-8"><meta name="viewport" content="width=device-width"><title>Invitation NAXA+</title>
<main><h1>Invitation NAXA+</h1><p id="notice" role="status"></p>
<form id="connect"><label>Adresse e-mail <input name="email" type="email" autocomplete="username" required></label>
<label>Mot de passe <input name="password" type="password" autocomplete="current-password" required></label><button>Se connecter</button></form>
<button id="create" hidden>Créer et envoyer l’invitation</button><button id="accept" hidden>Accepter mon invitation</button><button id="logout" hidden>Se déconnecter</button>
</main><script defer src="/pilot.js"></script></html>`;
const script=`"use strict"; const el=id=>document.getElementById(id), notice=el("notice");
let invite=new URLSearchParams(location.hash.slice(1)).get("token"); if(!/^[a-f0-9]{64}$/.test(invite||""))invite=null;
if(location.hash)history.replaceState(null,"",location.pathname);
const labels={not_created:"Aucune invitation créée.",pending:"Invitation préparée ; envoi non confirmé. Ne relancez pas.",provider_accepted:"Le service d’envoi a accepté l’invitation. La réception reste à confirmer.",accepted:"Invitation acceptée. Rôle : Agent d’accueil.",assignment_unconfirmed:"Acceptation enregistrée, rôle non confirmé.",expired:"Invitation expirée.",revoked:"Invitation retirée."};
async function call(path, data){const r=await fetch(path,{method:data===undefined?"GET":"POST",headers:data===undefined?{}:{"Content-Type":"application/json"},body:data===undefined?undefined:JSON.stringify(data),cache:"no-store"});return {ok:r.ok,data:await r.json()};}
async function refresh(){const s=await call("/api/pilot/status"); const d=s.data;
 el("connect").hidden=s.ok; el("logout").hidden=!s.ok;
 el("create").hidden=!s.ok||d.side!=="issuer"||d.status!=="not_created";
 el("accept").hidden=!s.ok||d.side!=="recipient"||!invite||d.status!=="provider_accepted";
 if(s.ok)notice.textContent=labels[d.status]||"Aucun accès confirmé.";
}
el("connect").addEventListener("submit",async e=>{e.preventDefault();const v=new FormData(e.currentTarget);el("connect").reset();
 try{const s=await call("/api/pilot/login",{email:v.get("email"),password:v.get("password")});if(!s.ok){notice.textContent="Connexion refusée ou indisponible.";return;} await refresh();}catch{notice.textContent="Connexion indisponible.";}
});
function action(id,url,input){el(id).addEventListener("click",async()=>{el(id).disabled=true;try{
 const r=await call(url,input()); if(!r.ok){notice.textContent="Action non confirmée. Vérifiez le statut avant de poursuivre.";return;}
 if(id==="accept"&&r.data.status==="accepted")invite=null; if(id==="logout"){invite=null;notice.textContent="Session fermée.";}await refresh();
 }catch{notice.textContent="Action non confirmée.";}finally{el(id).disabled=false;}});}
action("create","/api/pilot/create",()=>({}));action("accept","/api/pilot/accept",()=>({token:invite}));action("logout","/api/pilot/logout",()=>({}));void refresh().catch(()=>{notice.textContent="Service indisponible.";});`;
export function makePilot(fetcher=fetch){
 return {async fetch(r,e){
  const c=config(e); if(!c)return unavailable();
  const u=new URL(r.url);
  if(u.origin!==c.origin||u.search||r.headers.has("authorization"))return denied();
  const p=u.pathname, m=r.method;
  if(m==="GET"&&["/","/invitation/acces"].includes(p))return reply(200,html,{"Content-Type":"text/html;charset=utf-8"});
  if(m==="GET"&&p==="/pilot.js")return reply(200,script,{"Content-Type":"text/javascript;charset=utf-8"});
  if(!((m==="GET"&&p==="/api/pilot/status")||(m==="POST"&&["/api/pilot/login","/api/pilot/logout","/api/pilot/create","/api/pilot/accept"].includes(p))))return reply(404,null);
  if(m==="POST"&&r.headers.get("origin")!==c.origin)return denied();
  try{
   if(p==="/api/pilot/login"){
    const a=await body(r);
    if(![c.recipient.email,c.issuer.email].includes(a.email)||typeof a.password!=="string"||!a.password||a.password.length>1024)return denied();
    const auth=await supa(c,fetcher,"/auth/v1/token?grant_type=password",{method:"POST",payload:{email:a.email,password:a.password}});
    if(!auth.ok)return auth.status>=500||auth.status===429?unavailable():denied();
    const data=await auth.json(); if(!jwt(data.access_token)||!side(data.user,c)||data.user.email!==a.email)return denied();
    const ttl=Math.floor(Math.min(900,Number(data.expires_in)));if(!Number.isSafeInteger(ttl)||ttl<=0)return unavailable();
    return json(200,{ok:true},setCookie(data.access_token,ttl));
   }
   const t=accessCookie(r); if(!t)return json(401,{error:"authentication_required"});
   const ident=await supa(c,fetcher,"/auth/v1/user",{token:t});
   if(!ident.ok)return ident.status>=500||ident.status===429?unavailable():denied();
   const who=side(await ident.json(),c);if(!who)return denied();
   if(p==="/api/pilot/logout")return json(200,{ok:true},setCookie("",0));
   if(p==="/api/pilot/status")return json(200,{...await status(c,fetcher),side:who});
   if(p==="/api/pilot/create"){
    if(who!=="issuer")return denied();
    if(Object.keys(await body(r)).length)return json(400,{error:"invalid_request"});
    if((await status(c,fetcher)).status!=="not_created")return json(409,{error:"invitation_exists"});
    const q=await rpc(c,fetcher,"create",{...scope(c),role:ROLE,email:c.recipient.email},t);
    if(!q.ok)return q.status<500?denied():unavailable();
    let confirmed=false;try{confirmed=await send(c,fetcher,await q.json());}catch{/* Never retry an uncertain provider attempt. */}
    return json(201,{status:confirmed?"provider_accepted":"pending"});
   }
   if(who!=="recipient")return denied();
   const a=await body(r);if(!TOKEN.test(a.token)||Object.keys(a).length!==1)return json(400,{error:"invalid_request"});
   // Restrict the scope before the mutation; never accept another site's token.
   const digest=Array.from(new Uint8Array(await crypto.subtle.digest("SHA-256",new TextEncoder().encode(a.token))),x=>x.toString(16).padStart(2,"0")).join("");
   const rows=await readRows(c,fetcher,invitationQuery(c,{email_digest:"eq.\\x"+digest}));
   if(rows.length!==1||!rows[0].sent_at||rows[0].accepted_at||rows[0].revoked_at||!(Date.parse(rows[0].expires_at)>Date.now()))return denied();
   const q=await rpc(c,fetcher,"accept",{token:a.token},t); if(!q.ok)return q.status<500?denied():unavailable();
   const accepted=await q.json();
   if(accepted.accepted!==true||accepted.workspace!=="pharmacy"||accepted.establishmentId!==c.est)return unavailable();
   return json(200,await status(c,fetcher));
  }catch(error){return error===400||error instanceof SyntaxError||error instanceof TypeError&&r.headers.get("content-type")==="application/json"&&!r.bodyUsed?json(400,{error:"invalid_request"}):unavailable();}
 }};
}
export default makePilot();
