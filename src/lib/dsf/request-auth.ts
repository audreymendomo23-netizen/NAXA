import { authenticateSupabaseBearer } from "@/lib/supabase/bearer-auth";
import { supabaseServer } from "@/lib/supabase/server";

/** Browser cash/accounting workspaces use the verified cookie; native stays bearer-only when it sends Authorization. */
export async function authenticateDsf(request:Request) {
  if(request.headers.has("authorization")) {
    const result=await authenticateSupabaseBearer(request);
    return result.ok ? {...result,browser:false as const} : result;
  }
  if(request.method!=="GET" && request.headers.get("origin")!==new URL(request.url).origin)
    return {ok:false as const,status:403,code:"ACCESS_DENIED"};
  const supabase=supabaseServer();
  const {data,error}=await supabase.auth.getUser();
  if(error && error.status!==400 && error.status!==401 && error.status!==403)
    return {ok:false as const,status:503,code:"AUTH_UNAVAILABLE"};
  if(!data.user) return {ok:false as const,status:401,code:"AUTH_REQUIRED"};
  return {ok:true as const,supabase,user:data.user,browser:true as const};
}
