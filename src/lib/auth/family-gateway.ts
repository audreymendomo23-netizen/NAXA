import { createCipheriv, createDecipheriv, createHash, randomBytes, randomUUID } from "node:crypto";
import { createClient } from "@supabase/supabase-js";
import { familyOperation, familyVerifiedUserFetch } from "./family-transport";
type Claim = { status: string; sid?: string; uid?: string; cipher?: string };
type Pair = { access_token?: string; refresh_token?: string; user?: { id?: string }; [key: string]: unknown };
const uuid = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
const opaque = () => "naxa_" + randomBytes(32).toString("hex");
const digest = (token: string) => createHash("sha256").update(token).digest("hex");
const response = (status:number,body:unknown) => Response.json(body,{status,headers:{"Cache-Control":"no-store",Pragma:"no-cache"}});
const error = (status:number,code:string) => response(status,{error_code:code,code,msg:code});
function configuration() {
  const url=process.env.NEXT_PUBLIC_SUPABASE_URL, anon=process.env.NEXT_PUBLIC_SUPABASE_ANON_KEY;
  const secret=process.env.SUPABASE_SECRET_KEY || (process.env.VERCEL_ENV==="production" ? process.env.SUPABASE_SERVICE_ROLE_KEY : undefined);
  const key=process.env.NAXA_FAMILY_ENCRYPTION_KEY;
  if(!url||!anon||!secret||!key||!/^[0-9a-f]{64}$/i.test(key)) throw new Error("FAMILY_CONFIG");
  const admin=createClient(url,secret,{auth:{persistSession:false,autoRefreshToken:false,detectSessionInUrl:false},
    ...(secret.startsWith("sb_secret_")?{global:{fetch:(input:RequestInfo|URL,init?:RequestInit)=>{const headers=new Headers(init?.headers);headers.delete("Authorization");headers.set("apikey",secret);return fetch(input,{...init,headers});}}}:{})});
  return {url,anon,key:Buffer.from(key,"hex"),admin};
}
function encrypt(value:string,key:Buffer,sid:string) {
  const iv=randomBytes(12), cipher=createCipheriv("aes-256-gcm",Uint8Array.from(key),Uint8Array.from(iv));cipher.setAAD(new TextEncoder().encode(sid));
  const ciphertext=Buffer.concat([Uint8Array.from(cipher.update(value,"utf8")),Uint8Array.from(cipher.final())]);
  return [iv,cipher.getAuthTag(),ciphertext].map(x=>x.toString("base64url")).join(".");
}
function decrypt(value:string,key:Buffer,sid:string) {
  const parts=value.split("."); if(parts.length!==3)throw new Error("FAMILY_CIPHER");
  const [iv,tag,ciphertext]=parts.map(x=>Buffer.from(x,"base64url"));
  const cipher=createDecipheriv("aes-256-gcm",Uint8Array.from(key),Uint8Array.from(iv));cipher.setAAD(new TextEncoder().encode(sid));cipher.setAuthTag(Uint8Array.from(tag));
  return Buffer.concat([Uint8Array.from(cipher.update(Uint8Array.from(ciphertext))),Uint8Array.from(cipher.final())]).toString("utf8");
}
function identity(token:string) {
  const claims=JSON.parse(Buffer.from(token.split(".")[1],"base64url").toString()) as {sub:string;session_id:string};
  if(!uuid.test(claims.sub)||!uuid.test(claims.session_id))throw new Error("FAMILY_IDENTITY");
  return {uid:claims.sub,sid:claims.session_id};
}
export async function exchangeFamily(operation:string,body:string,authorization?:string|null):Promise<Response> {
  if(process.env.NAXA_FAMILY_AUTH_ENABLED!=="true")return error(503,"FAMILY_DISABLED");
  try {
    const c=configuration();
    async function rpc(name:string,args:Record<string,unknown>) {
      const {data,error:failure}=await c.admin.rpc(name,args);
      if(failure){
        // Log only the allowlisted operation and SQLSTATE; never arguments, ciphertext or provider payloads.
        console.error("NAXA_FAMILY_DB_FAILURE",{operation:name,code:/^[A-Z0-9]{5}$/.test(failure.code??"")?failure.code:"UNKNOWN"});
        throw new Error("FAMILY_DB");
      }
      return data;
    }
    const upstream=async(path:string,payload:string,auth?:string|null)=>fetch(new URL("/auth/v1/"+path,c.url),{
      method:"POST",headers:{apikey:c.anon,Authorization:auth||"Bearer "+c.anon,"Content-Type":"application/json"},body:payload,cache:"no-store",redirect:"error",signal:AbortSignal.timeout(20000)
    });
    async function verified(token:string) {
      const r=await fetch(new URL("/auth/v1/user",c.url),{headers:{apikey:c.anon,Authorization:"Bearer "+token},cache:"no-store",redirect:"error",signal:AbortSignal.timeout(20000)});
      if(!r.ok)throw new Error("FAMILY_VERIFY");
      const u=await r.json() as {id?:string};const ids=identity(token);
      if(u.id!==ids.uid)throw new Error("FAMILY_VERIFY");
      return ids;
    }
    if(operation.startsWith("logout:")) {
      const scope=operation.slice(7);
      if(!["local","global","others"].includes(scope)||!authorization?.startsWith("Bearer "))return error(400,"invalid_request");
      const {uid,sid}=await verified(authorization.slice(7));
      await rpc("naxa_family_revoke",{p_sid:sid,p_uid:uid,p_scope:scope});
      const r=await upstream("logout?scope="+scope,"",authorization);
      return new Response(null,{status:r.status,headers:{"Cache-Control":"no-store"}});
    }
    if(!["password","pkce","refresh_token","verify","signup"].includes(operation))return error(400,"invalid_request");
    if(body.length>65536)return error(400,"invalid_request");
    let payload:Record<string,unknown>;
    try {payload=JSON.parse(body);if(!payload||typeof payload!=="object"||Array.isArray(payload))return error(400,"invalid_request");}
    catch{return error(400,"invalid_request");}
    if(operation==="refresh_token"){
      const token=payload.refresh_token;
      if(typeof token!=="string"||!/^naxa_[0-9a-f]{64}$/.test(token))return error(400,"refresh_token_not_found");
      const attempt=randomUUID();
      const claim=await rpc("naxa_family_claim",{p_hash:digest(token),p_attempt:attempt}) as Claim;
      if(claim.status==="CONFLICT")return error(409,"refresh_conflict");
      if(claim.status!=="CLAIMED"||!claim.sid||!claim.uid||!claim.cipher)return error(400,"refresh_token_already_used");
      try {
        const original=decrypt(claim.cipher,c.key,claim.sid);
        const r=await upstream("token?grant_type=refresh_token",JSON.stringify({refresh_token:original}));
        if(!r.ok)throw new Error("UPSTREAM_REFRESH");
        const pair=await r.json() as Pair;
        if(!pair.access_token||!pair.refresh_token)throw new Error("FAMILY_PAIR");
        const ids=await verified(pair.access_token);
        if(ids.sid!==claim.sid||ids.uid!==claim.uid)throw new Error("FAMILY_CHANGED");
        const next=opaque();
        if(await rpc("naxa_family_finish",{p_sid:claim.sid,p_attempt:attempt,p_hash:digest(next),p_cipher:encrypt(pair.refresh_token,c.key,ids.sid)})!==true)throw new Error("FAMILY_FINISH");
        return response(200,{...pair,refresh_token:next});
      } catch {
        // A provider rotation may already have happened. Never retry an ambiguous
        // claim with the old token; fail closed, force fresh authentication.
        await rpc("naxa_family_abort",{p_sid:claim.sid,p_attempt:attempt});
        return error(400,"session_expired");
      }
    }
    const path=operation==="verify"||operation==="signup"?operation:"token?grant_type="+operation;
    const r=await upstream(path,JSON.stringify(payload));
    if(!r.ok){const safe=await r.json().catch(()=>({})) as {error_code?:string;code?:string};return error(r.status,safe.error_code||safe.code||"auth_failed");}
    const pair=await r.json() as Pair;
    // Signup can return a user without a session when confirmation is required.
    if(!pair.access_token&&!pair.refresh_token)return response(r.status,pair);
    if(!pair.access_token||!pair.refresh_token)return error(503,"FAMILY_PAIR");
    const ids=await verified(pair.access_token);
    const token=opaque();
    if(await rpc("naxa_family_register",{p_sid:ids.sid,p_uid:ids.uid,p_hash:digest(token),p_cipher:encrypt(pair.refresh_token,c.key,ids.sid)})!==true)return error(503,"FAMILY_REGISTER");
    return response(r.status,{...pair,refresh_token:token});
  }catch{return error(503,"AUTH_UNAVAILABLE");}
}
export const familyServerFetch:typeof fetch=async(input,init)=>{
  const operation=familyOperation(input,init);
  if(!operation)return familyVerifiedUserFetch(input,init);
  const req=new Request(input,init);
  return exchangeFamily(operation,await req.text(),req.headers.get("authorization"));
};
