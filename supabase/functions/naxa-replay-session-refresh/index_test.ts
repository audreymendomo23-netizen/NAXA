import { makeRefreshGate } from "./index.ts";

const root="https://pwfftcsjyeibxxqhwysw.supabase.co";
const user="00000000-0000-4000-8000-000000000101";
const sid="00000000-0000-4000-8000-000000000102";
const second="00000000-0000-4000-8000-000000000103";
const token=(s:string)=>"e30."+btoa(JSON.stringify({sub:user,session_id:s})).replaceAll("=","")+".test";
const testRequest=(access:string,refresh:string)=>new Request("https://local.example/refresh",{method:"POST",
 headers:{authorization:"Bearer "+access},body:JSON.stringify({refresh_token:refresh})});
const equal=(a:unknown,b:unknown)=>{if(a!==b)throw new Error("Assertion mismatch");};

Deno.test("only a matched trusted rejection revokes the enrolled session; no client can select another",async()=>{
 let upstreamMode="success", effects=0, requests=0;
 const bound=new Map<string,string>(), revoked=new Set<string>();
 const fakeFetch=async (url:RequestInfo|URL,init?:RequestInit)=>{
  requests++;
  const u=new URL(String(url));
  equal(u.origin,root);
  const reqHeaders=new Headers(init?.headers);
  const access=(reqHeaders.get("authorization")??"").replace("Bearer ","");
  const body=init?.body ? JSON.parse(String(init.body)) : {};
  const sess=access===token(second)?second:sid;
  if(u.pathname==="/auth/v1/user")return Response.json({id:user});
  if(u.pathname==="/auth/v1/token"){
   if(upstreamMode==="busy")return Response.json({error_code:"refresh_token_already_used"},{status:429});
   if(upstreamMode==="reused")return Response.json({error_code:"refresh_token_already_used"},{status:400});
   return Response.json({access_token:token(sid),refresh_token:"next_test_refresh_01",expires_in:3600});
  }
  if(u.pathname.endsWith("/naxa_iam_current_session_allowed"))return Response.json(!revoked.has(sess));
  equal(access,"isolated-test-admin");
  if(u.pathname.endsWith("/naxa_iam_record_refresh_binding")){
   bound.set(body.p_fingerprint,body.p_session_id);
   return Response.json(true);
  }
  if(u.pathname.endsWith("/naxa_iam_accept_refresh_reuse_signal")){
   const match=bound.get(body.p_fingerprint);
   if(match){revoked.add(match);effects++;}
   return Response.json(!!match);
  }
  throw new Error("unexpected network");
 };
 const gate=makeRefreshGate({url:root,anon:"isolated-test-anon",admin:"isolated-test-admin"},fakeFetch);
 const old="previous_test_refresh", original=token(sid), independent=token(second);
 equal((await gate(testRequest(original,old))).status,200);
 equal(bound.size,2);
 upstreamMode="busy";
 equal((await gate(testRequest(original,old))).status,503);
 equal(effects,0);
 upstreamMode="reused";
 equal((await (await gate(testRequest(independent,old))).json()).code,"SESSION_REAUTH_REQUIRED");
 equal(effects,0);
 equal((await (await gate(testRequest(original,old))).json()).code,"SESSION_REVOKED");
 equal(effects,1);
 equal((await (await gate(testRequest(original,old))).json()).code,"SESSION_REAUTH_REQUIRED");
 equal(effects,1);
 equal(revoked.has(second),false);
 const num=requests;
 const wrong=makeRefreshGate({url:"https://example.invalid",anon:"a",admin:"b"},fakeFetch);
 equal((await wrong(testRequest(original,old))).status,503);
 equal(requests,num);
});
