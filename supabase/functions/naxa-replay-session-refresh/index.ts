// Replay-only proof. Do not enable as a global refresh router.
const ORIGIN = "https://pwfftcsjyeibxxqhwysw.supabase.co";
const uuid = /^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}$/i;
const jwtShape = /^[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+$/;
const refreshShape = /^[A-Za-z0-9_-]{8,4096}$/;
const headers = {"Content-Type":"application/json","Cache-Control":"private, no-store"};
const json = (code: number, value: unknown) => new Response(JSON.stringify(value),{status:code,headers});
const bytes = (value: string) => new TextEncoder().encode(value);

async function input(req: Request) {
 const stream=req.body?.getReader();
 if(!stream)return null;
 try {
  let total=0, text="";
  const decoder=new TextDecoder();
  for(;;) {
   const {value,done}=await stream.read();
   if(done){text+=decoder.decode();break;}
   total+=value.byteLength;
   if(total>8192){await stream.cancel();return null;}
   text+=decoder.decode(value,{stream:true});
  }
  const item=JSON.parse(text);
  return typeof item?.refresh_token==="string" && refreshShape.test(item.refresh_token) ? item.refresh_token : null;
 }catch{return null;}finally{stream.releaseLock();}
}

export function makeRefreshGate(config: {url:string; anon:string; admin:string}, network:typeof fetch=fetch) {
 const endpoint=config.url.replace(/\/$/,"");
 const role=config.admin, anon=config.anon;
 const upstream=(path:string,key:string,bearer:string,body?:unknown)=>network(endpoint+path,{
  method:body===undefined?"GET":"POST",headers:{apikey:key,Authorization:"Bearer "+bearer,"Content-Type":"application/json"},
  body:body===undefined?undefined:JSON.stringify(body),redirect:"error",signal:AbortSignal.timeout(8000)
 });
 const rpc=async (name:string, key:string, bearer:string, args:unknown)=>{
  const response=await upstream("/rest/v1/rpc/"+name,key,bearer,args);
  if(!response.ok)throw new Error("RPC_UNAVAILABLE");
  const result=await response.json();
  if(typeof result!=="boolean")throw new Error("RPC_INVALID");
  return result;
 };
 async function verified(bearer:string) {
  const r=await upstream("/auth/v1/user",anon,bearer);
  if(r.status===429||r.status>=500)throw new Error("AUTH_UNAVAILABLE");
  if(!r.ok)return null;
  const user=await r.json();
  const middle=bearer.split(".")[1].replaceAll("-","+").replaceAll("_","/");
  const claims=JSON.parse(atob(middle.padEnd(Math.ceil(middle.length/4)*4,"=")));
  if(!uuid.test(claims.sub??"")||!uuid.test(claims.session_id??"")||user.id!==claims.sub)return null;
  return {user:claims.sub as string, sid:claims.session_id as string};
 }
 return async (req:Request)=>{
  if(req.method!=="POST")return json(405,{code:"METHOD_NOT_ALLOWED"});
  if(endpoint!==ORIGIN||!role||!anon)return json(503,{code:"REPLAY_ONLY"});
  const oldAccess=(req.headers.get("authorization")??"").match(/^Bearer (.{12,8192})$/i)?.[1];
  if(!oldAccess||!jwtShape.test(oldAccess))return json(401,{code:"AUTH_REQUIRED"});
  const oldRefresh=await input(req);
  if(!oldRefresh)return json(400,{code:"INVALID_REQUEST"});
  try {
   const session=await verified(oldAccess);
   if(!session||!await rpc("naxa_iam_current_session_allowed",anon,oldAccess,{}))
    return json(401,{code:"SESSION_REAUTH_REQUIRED"});
   // Domain separation; never retain a raw token or return a fingerprint.
   const material=await crypto.subtle.importKey("raw",bytes(role),"HKDF",false,["deriveKey"]);
   const key=await crypto.subtle.deriveKey({name:"HKDF",hash:"SHA-256",salt:bytes(ORIGIN),info:bytes("naxa-iam-replay-binding-v1")},
    material,{name:"HMAC",hash:"SHA-256",length:256},false,["sign"]);
   const fingerprint=async (refresh:string)=>Array.from(new Uint8Array(await crypto.subtle.sign("HMAC",key,
     bytes(session.user+":"+session.sid+":"+refresh))), b=>b.toString(16).padStart(2,"0")).join("");
   const oldHash=await fingerprint(oldRefresh);
   const refreshed=await upstream("/auth/v1/token?grant_type=refresh_token",anon,anon,{refresh_token:oldRefresh});
   if(!refreshed.ok) {
    if(refreshed.status===429||refreshed.status>=500) {
     console.info("NAXA_IAM_RENEWAL_TRANSIENT_NO_REVOKE");
     return json(503,{code:"AUTH_UNAVAILABLE"});
    }
    const reason=await refreshed.json().catch(()=>null);
    if(refreshed.status===400&&reason?.error_code==="refresh_token_already_used") {
     // The only revocation source is the direct HTTPS response from GoTrue.
     // Unknown or cross-session fingerprints are never attributed or revoked.
     const applied=await rpc("naxa_iam_accept_refresh_reuse_signal",role,role,
       {p_fingerprint:oldHash,p_provider_code:"refresh_token_already_used"});
     console.info(applied ? "NAXA_IAM_PROVIDER_SIGNAL_HANDLED" : "NAXA_IAM_PROVIDER_SIGNAL_UNMATCHED");
     return json(401,{code:applied?"SESSION_REVOKED":"SESSION_REAUTH_REQUIRED"});
    }
    return json(401,{code:"SESSION_REAUTH_REQUIRED"});
   }
   const wire=await refreshed.json();
   if(typeof wire?.access_token!=="string"||!jwtShape.test(wire.access_token)||
      typeof wire?.refresh_token!=="string"||!refreshShape.test(wire.refresh_token))return json(503,{code:"AUTH_UNAVAILABLE"});
   const fresh=await verified(wire.access_token);
   if(!fresh||fresh.user!==session.user||fresh.sid!==session.sid)return json(401,{code:"SESSION_REAUTH_REQUIRED"});
   for(const hash of new Set([oldHash,await fingerprint(wire.refresh_token)])) {
    if(!await rpc("naxa_iam_record_refresh_binding",role,role,
      {p_fingerprint:hash,p_user_id:session.user,p_session_id:session.sid}))return json(401,{code:"SESSION_REAUTH_REQUIRED"});
   }
   if(!await rpc("naxa_iam_current_session_allowed",anon,wire.access_token,{}))return json(401,{code:"SESSION_REAUTH_REQUIRED"});
   return json(200,{access_token:wire.access_token,refresh_token:wire.refresh_token,expires_in:wire.expires_in,token_type:"bearer"});
  }catch{return json(503,{code:"AUTH_UNAVAILABLE"});}
 };
}
if(import.meta.main)Deno.serve(makeRefreshGate({url:Deno.env.get("SUPABASE_URL")??"",
 anon:Deno.env.get("SUPABASE_ANON_KEY")??"",admin:Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")??""}));
