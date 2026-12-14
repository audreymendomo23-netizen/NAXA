import {NextResponse} from "next/server";
import {supabaseAdmin} from "@/lib/supabase/server";
import {isNotificationProduction} from "@/lib/notifications/policy";
import {processServiceAnalysis} from "@/lib/ai/service-analysis-worker";
export const runtime="nodejs";
export const dynamic="force-dynamic";
export async function GET(request:Request){
 const headers={"Cache-Control":"no-store"};
 const auth=request.headers.get("authorization")??"";
 const token=auth.startsWith("Bearer ")?auth.slice(7).trim():"";
 if(!token)return NextResponse.json({contract:"naxa-service-ai-v1"},{status:401,headers});
 try{
  if(isNotificationProduction()){
   const {data,error}=await supabaseAdmin().rpc("naxa_verify_posology_cron_secret",{p_candidate:token});
   if(error||data!==true)return NextResponse.json({error:"Non autorisé"},{status:401,headers});
  }else if(!process.env.CRON_SECRET||token!==process.env.CRON_SECRET)return NextResponse.json({error:"Non autorisé"},{status:401,headers});
  const result=await processServiceAnalysis();
  return NextResponse.json({contract:"naxa-service-ai-v1",processed:result?1:0,status:result?.status??"empty"},{headers});
 }catch{return NextResponse.json({error:"Analyse différée indisponible"},{status:503,headers});}
}
