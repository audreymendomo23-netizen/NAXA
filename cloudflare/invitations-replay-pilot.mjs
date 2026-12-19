// Dedicated entry point: intentionally no scheduled handler, prod dispatch,
// welcome mail, diagnostics, or API capable of changing other workloads.
import handler from "../.open-next/worker.js";
export * from "../.open-next/worker.js";

const replay = "https://pwfftcsjyeibxxqhwysw.supabase.co";
const uuid=/^[a-f0-9-]{36}$/i;
const mailbox=/^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const error = (status) => new Response(null,{status,headers:{"Cache-Control":"no-store"}});
export default {
  async fetch(request, env, ctx){
    if (env.NAXA_INVITATION_PILOT_ENABLED !== "true" || env.NEXT_PUBLIC_SUPABASE_URL !== replay)
      return error(503);
    const requested = new URL(request.url);
    let site;
    try { site = new URL(env.NEXT_PUBLIC_SITE_URL); } catch { return error(503); }
    if (site.protocol!=="https:" || site.pathname!=="/" || site.username || site.password || site.port || site.hash || site.search ||
        site.hostname.endsWith(".workers.dev") || site.hostname.endsWith(".pages.dev") ||
        ["naxa.cm","www.naxa.cm","my.naxa.cm"].includes(site.hostname) ||
        requested.origin!==site.origin)
      return error(403);
    // Access authorization must be enforced by the registered Cloudflare
    // Access application. The header is only an additional presence check.
    if (!request.headers.has("CF-Access-Jwt-Assertion")) return error(403);
    const p=requested.pathname;
    if (p==="/api/invitations") {
      const siteId=env.NAXA_INVITATION_PILOT_ESTABLISHMENT;
      const email=env.NAXA_INVITATION_PILOT_RECIPIENT;
      if(!uuid.test(siteId||"")||!mailbox.test(email||""))return error(503);
      if(request.method==="GET" && requested.searchParams.get("workspace")==="pharmacy" &&
          requested.searchParams.get("establishmentId")===siteId) return handler.fetch(request,env,ctx);
      if(request.method==="POST") {
        if(!request.headers.get("content-type")?.toLowerCase().startsWith("application/json"))return error(400);
        const clone=request.clone(),reader=clone.body?.getReader();
        if(!reader)return error(400);
        const decoder=new TextDecoder();let text="",bytes=0;
        for(;;){const r=await reader.read();if(r.done)break;
          bytes+=r.value.byteLength;if(bytes>4096){void reader.cancel().catch(()=>{});return error(400);}
          text+=decoder.decode(r.value,{stream:true});}
        let data;try{data=JSON.parse(text+decoder.decode());}catch{return error(400);}
        if(data?.kind!=="staff" || data.workspace!=="pharmacy" || data.role!=="agent_accueil" ||
           data.establishmentId!==siteId || data.email!==email || data.targetUserId!==undefined) return error(403);
        return handler.fetch(request,env,ctx);
      }
      return error(403);
    }
    if(p==="/api/invitations/accept"&&request.method==="POST")return handler.fetch(request,env,ctx);
    if (["GET","HEAD"].includes(request.method) &&
        (p==="/invitation/acces"||p==="/connexion"||p.startsWith("/_next/")||p==="/naxa-icon.svg"))
      return handler.fetch(request,env,ctx);
    return error(404);
  }
};
