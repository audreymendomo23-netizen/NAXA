import { NextResponse } from "next/server";
import { supabaseAdmin } from "@/lib/supabase/server";
import { isNotificationProduction } from "@/lib/notifications/policy";
import { probeAiProviders } from "@/lib/ai/providers";
export const runtime="nodejs";
export const dynamic="force-dynamic";
export async function GET(request:Request){
  const auth=request.headers.get("authorization")??"";
  const candidate=auth.startsWith("Bearer ")?auth.slice(7).trim():"";
  const headers={"Cache-Control":"no-store"};
  if(!candidate)return NextResponse.json({contract:"naxa-ai-probe-v2"},{status:401,headers});
  try{
    if(isNotificationProduction()){
      const {data,error}=await supabaseAdmin().rpc("naxa_verify_posology_cron_secret",{p_candidate:candidate});
      if(error||data!==true)return NextResponse.json({error:"Non autorisé"},{status:401,headers});
    }else if(!process.env.CRON_SECRET||candidate!==process.env.CRON_SECRET)return NextResponse.json({error:"Non autorisé"},{status:401,headers});
    const providers=await probeAiProviders();
    const ok=providers.every(p=>p.ready);
    return NextResponse.json({contract:"naxa-ai-probe-v2",ok,providers},{status:ok?200:503,headers});
  }catch{return NextResponse.json({error:"Diagnostic indisponible"},{status:503,headers});}
}
