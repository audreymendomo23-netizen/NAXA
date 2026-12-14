import { NextRequest,NextResponse } from "next/server";
import { authenticateSupabaseBearer } from "@/lib/supabase/bearer-auth";
import { supabaseServer } from "@/lib/supabase/server";
import { analyseServiceReport } from "@/lib/ai/service-analysis";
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
 const result=await analyseServiceReport(data);
 return NextResponse.json(result,{headers:{"Cache-Control":"no-store"}});
}
