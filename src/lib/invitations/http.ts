import { NextResponse } from "next/server";
import { authenticateSupabaseBearer } from "@/lib/supabase/bearer-auth";
import { supabaseAdmin, supabaseServer } from "@/lib/supabase/server";
import { buildInvitationWhatsApp, dispatchInvitationEmail } from "@/lib/access-invitations/delivery";

const uuid = /^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;
const token = /^[a-f0-9]{64}$/;
const workspace = /^(pharmacy|partner|medical_exams)$/;
type Action = "list" | "create" | "revoke" | "resend" | "whatsapp" | "accept";
const reply = (data:unknown,status=200) => NextResponse.json(data,{
  status, headers:{"Cache-Control":"no-store","Referrer-Policy":"no-referrer"},
});
const refuse = (error:string,status:number) => reply({error},status);

/** Only the authenticated invitation RPC can decide who may manage or consume grants. */
export async function invitationApi(request:Request,action:Action,id?:string) {
  if (id!==undefined && !uuid.test(id)) return refuse("invalid_request",400);
  try {
    let sb;
    if(request.headers.has("authorization")) {
      const bearer=await authenticateSupabaseBearer(request);
      if(!bearer.ok) return refuse(bearer.status===401?"authentication_required":"unavailable",bearer.status);
      sb=bearer.supabase;
    } else {
      if(action!=="list" && request.headers.get("origin")!==new URL(request.url).origin)
        return refuse("not_allowed",403);
      sb=supabaseServer();
      const {data,error}=await sb.auth.getUser();
      if(error && (!error.status || error.status>=500 || error.status===429)) return refuse("unavailable",503);
      if(!data.user) return refuse("authentication_required",401);
    }
    let payload:Record<string,unknown>={};
    if(action==="list") {
      const {searchParams}=new URL(request.url);
      payload={workspace:searchParams.get("workspace"),establishmentId:searchParams.get("establishmentId")};
    }
    if(action==="create" || action==="accept") {
      if(!request.headers.get("content-type")?.toLowerCase().startsWith("application/json")) return refuse("invalid_request",400);
      const reader=request.body?.getReader();
      if(!reader) return refuse("invalid_request",400);
      const decoder=new TextDecoder();
      let raw="", size=0;
      for (;;) {
        const {done,value}=await reader.read();
        if(done) break;
        size+=value.length;
        if(size>4096) { await reader.cancel();return refuse("invalid_request",400); }
        raw+=decoder.decode(value,{stream:true});
      }
      try {
        const body=JSON.parse(raw+decoder.decode());
        if(!body || typeof body!=="object" || Array.isArray(body)) return refuse("invalid_request",400);
        payload=body;
      } catch { return refuse("invalid_request",400); }
    }
    if(action==="list" || action==="create") {
      if(typeof payload.workspace!=="string" || !workspace.test(payload.workspace) ||
         typeof payload.establishmentId!=="string" || !uuid.test(payload.establishmentId)) return refuse("invalid_request",400);
    }
    if(action==="create" && (
      !["holder","staff"].includes(String(payload.kind)) ||
      (payload.targetUserId!==undefined && (typeof payload.targetUserId!=="string" || !uuid.test(payload.targetUserId))) ||
      (payload.email!==undefined && (typeof payload.email!=="string" || payload.email.length>254)) ||
      (payload.role!==undefined && (typeof payload.role!=="string" || !/^[a-z_]{2,40}$/.test(payload.role)))
    )) return refuse("invalid_request",400);
    if(action==="accept" && (typeof payload.token!=="string" || !token.test(payload.token))) return refuse("invalid_request",400);
    if(id!==undefined) payload={id};
    const {data,error}=await sb.rpc("naxa_invitation_command",{p_action:action,p_payload:payload});
    if(error) {
      if(error.code==="28000") return refuse("authentication_required",401);
      if(error.code==="42501") return refuse("not_allowed",403);
      if(error.code==="23505") return refuse("conflict",409);
      if(error.code==="22023" || error.code==="22P02") return refuse("invalid_request",400);
      return refuse("unavailable",503);
    }
    if(!data || typeof data!=="object") return refuse("unavailable",503);
    if(action==="whatsapp") {
      if(typeof data.phone!=="string" || !/^[1-9][0-9]{10,14}$/.test(data.phone) ||
         typeof data.token!=="string" || !token.test(data.token)) return refuse("unavailable",503);
      const handoff=buildInvitationWhatsApp({phone:"+"+data.phone,token:data.token});
      if(!handoff)return refuse("unavailable",503);
      return reply({whatsappUrl:handoff.url,maskedPhone:handoff.maskedPhone});
    }
    if(action==="create" || action==="resend") {
      const inv=data.invitation;
      if(!inv || typeof inv!=="object" || typeof inv.id!=="string" || !uuid.test(inv.id))
        return refuse("unavailable",503);
      // Disclose only the authorized invitation projection, never the sending envelope.
      const invitation=Object.fromEntries(
        ["id","kind","workspace","establishmentId","role","email","expiresAt","status"]
          .filter(key=>typeof inv[key]==="string").map(key=>[key,inv[key]])
      );
      let emailStatus:"not_requested"|"sent"|"unconfirmed"="not_requested";
      const delivery=data.delivery;
      if(delivery && typeof delivery==="object") {
        emailStatus="unconfirmed";
        if(typeof delivery.generation==="string"&&uuid.test(delivery.generation) &&
           typeof delivery.email==="string"&&delivery.email===inv.email &&
           typeof delivery.token==="string"&&token.test(delivery.token)) {
          try {
            const result=await dispatchInvitationEmail({
              invitationId:inv.id,email:delivery.email,token:delivery.token,generation:delivery.generation
            });
            if(result.status==="accepted") {
              const mark=await supabaseAdmin().rpc("naxa_invitation_sent",{p_id:inv.id,p_generation:delivery.generation});
              if(!mark.error&&mark.data===true) { invitation.status="sent";emailStatus="sent"; }
            }
          } catch { /* Preserve the pending invitation; a provider response or attestation was uncertain. */ }
        }
      }
      return reply({invitation,emailStatus},action==="create"?201:200);
    }
    return reply(data);
  } catch { return refuse("unavailable",503); }
}

