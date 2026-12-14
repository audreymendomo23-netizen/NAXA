import {supabaseAdmin} from "@/lib/supabase/server";
import {analyseServiceReport} from "./service-analysis";
export async function processServiceAnalysis(reportId?:string){
 const sb=supabaseAdmin();
 const {data:claim,error}=await sb.rpc("naxa_service_ai_claim",{p_report:reportId??null});
 if(error)throw Error("Service analysis queue unavailable");
 if(!claim)return null;
 const result=await analyseServiceReport(claim.report);
 const {data:done,error:finishError}=await sb.rpc("naxa_service_ai_finish",{p_report:claim.report_id,p_claim:claim.claim_token,p_result:result});
 if(finishError||done!==true)throw Error("Service analysis claim lost");
 return result;
}
