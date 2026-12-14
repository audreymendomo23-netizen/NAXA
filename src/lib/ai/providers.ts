/** Fixed provider hosts; keys remain server-side. */
export type AiProvider = "gemini" | "groq";
type Result = {ok:true;provider:AiProvider;model:string;value:Record<string,unknown>} | {ok:false;provider:AiProvider;model:string;reason:string};
export const AI_ORDER: readonly AiProvider[] = ["gemini","groq"];
export function aiModel(provider:AiProvider){
  const raw=provider==="gemini"?(process.env.GEMINI_MODEL||process.env.IA_MODELE):process.env.GROQ_MODEL;
  const fallback=provider==="gemini"?"gemini-3.5-flash-lite":"openai/gpt-oss-120b";
  return !raw||raw==="gemini-2.5-flash"||raw==="llama-3.3-70b-versatile"||!/^[A-Za-z0-9][A-Za-z0-9._/-]{0,99}$/.test(raw)?fallback:raw;
}
export async function requestAiJson(provider:AiProvider,prompt:string,maxTokens=1536):Promise<Result>{
  const model=aiModel(provider);
  const key=provider==="gemini"?(process.env.GEMINI_API_KEY||process.env.GOOGLE_GEMINI_API_KEY||process.env.Gemini_API_Key):process.env.GROQ_API_KEY;
  const fail=(reason:string):Result=>({ok:false,provider,model,reason});
  if(!key?.trim())return fail("missing_key");
  const limit=Math.max(128,Math.min(4096,Math.trunc(maxTokens)));
  try{
    const gemini=provider==="gemini";
    const response=await fetch(gemini?"https://generativelanguage.googleapis.com/v1beta/models/"+encodeURIComponent(model)+":generateContent":"https://api.groq.com/openai/v1/chat/completions",{
      method:"POST",redirect:"manual",cache:"no-store",signal:AbortSignal.timeout(10000),
      headers:gemini?{"Content-Type":"application/json","x-goog-api-key":key.trim()}:{"Content-Type":"application/json",Authorization:"Bearer "+key.trim()},
      body:JSON.stringify(gemini?{contents:[{role:"user",parts:[{text:prompt}]}],generationConfig:{responseMimeType:"application/json",maxOutputTokens:limit}}:{model,messages:[{role:"user",content:prompt}],response_format:{type:"json_object"},max_completion_tokens:limit,...(model.startsWith("openai/gpt-oss-")?{reasoning_effort:"low"}:{})})
    });
    // Workers before 2026-12-22 do not support redirect:error. Never follow a redirect carrying credentials.
    if(response.status>=300&&response.status<400)return fail("redirect_refused");
    if(!response.ok)return fail("http_"+response.status);
    const data=await response.json() as {candidates?:Array<{content?:{parts?:Array<{text?:string;thought?:boolean}>}}>;choices?:Array<{message?:{content?:string}}>};
    const raw=gemini?data.candidates?.[0]?.content?.parts?.filter(p=>!p.thought).map(p=>p.text??"").join("\n"):data.choices?.[0]?.message?.content;
    let value:unknown;
    try{value=JSON.parse((raw??"").trim().replace(/^\x60\x60\x60(?:json)?/i,"").replace(/\x60\x60\x60$/,"").trim());}catch{return fail("invalid_json");}
    return value&&typeof value==="object"&&!Array.isArray(value)?{ok:true,provider,model,value:value as Record<string,unknown>}:fail("invalid_json");
  }catch(error){
    const name=error instanceof Error?error.name:"";
    return fail(name==="TimeoutError"||name==="AbortError"?"transport_timeout":name==="TypeError"?"transport_type_error":"transport_error");
  }
}
export async function probeAiProviders(){
  return Promise.all(AI_ORDER.map(async provider=>{
    const r=await requestAiJson(provider,'Qualification technique. Retourne uniquement {"ok":true}.',512);
    return {provider,model:r.model,ready:r.ok&&r.value.ok===true,reason:r.ok?(r.value.ok===true?"ready":"unexpected_response"):r.reason};
  }));
}
