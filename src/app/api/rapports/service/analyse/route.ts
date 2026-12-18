import { NextRequest,NextResponse } from "next/server";
import { authenticateSupabaseBearer } from "@/lib/supabase/bearer-auth";
import { supabaseServer } from "@/lib/supabase/server";
import { deterministicServiceAdvice,serviceAnalysisInput } from "@/lib/ai/service-analysis";
import { processServiceAnalysis } from "@/lib/ai/service-analysis-worker";
export const runtime="nodejs";
export const dynamic="force-dynamic";
export async function POST(request:NextRequest){
 let id:unknown;
 try{id=(await request.json()).id;}catch{return NextResponse.json({error:"Paramètres invalides."},{status:400});}
 if(typeof id!=="string"||! /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(id))return NextResponse.json({error:"Rapport invalide."},{status:400});
 const native=request.headers.has("authorization")?await authenticateSupabaseBearer(request):null;
 if(native&&!native.ok)return NextResponse.json({error:"Connexion requise."},{status:native.status});
 const sb=native?.ok?native.supabase:supabaseServer();
 const {data,error}=await sb.rpc("naxa_service_report_read",{p_report:id});
 if(error||!data)return NextResponse.json({error:"Rapport inaccessible."},{status:403});
 const headers={"Cache-Control":"no-store"};
 if(data.analysis)return NextResponse.json(data.analysis,{headers});
 // The worker can outlive the reader's assignment. Never return the admin
 // worker's private result directly, including during queue failures.
 try{await processServiceAnalysis(id);}catch{/* the reader may still have local advice */}
 try{
  const {data:latest,error:readError}=await sb.rpc("naxa_service_report_read",{p_report:id});
  if(readError||!latest)return NextResponse.json({error:"Rapport inaccessible."},{status:403,headers});
  if(latest.analysis)return NextResponse.json(latest.analysis,{headers});
  return NextResponse.json({status:"local",actions:deterministicServiceAdvice(serviceAnalysisInput(latest)),points:[]},{headers});
 }catch{
  return NextResponse.json({error:"Relecture indisponible."},{status:503,headers});
 }
}
