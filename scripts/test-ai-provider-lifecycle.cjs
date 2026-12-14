const test=require("node:test");
const assert=require("node:assert/strict");
const fs=require("node:fs");
const ts=require("typescript");
function load(path,env,fetch,imports={}){
 const code=ts.transpileModule(fs.readFileSync(path,"utf8"),{compilerOptions:{module:ts.ModuleKind.CommonJS,target:ts.ScriptTarget.ES2022}}).outputText;
 const api={};new Function("exports","require","process","fetch",code)(api,n=>imports[n]??require(n),{env},fetch);return api;
}
test("providers independently probed; updated models, private headers and valid JSON",async()=>{
 const calls=[];
 const api=load("src/lib/ai/providers.ts",{Gemini_API_Key:"fixture-google",GROQ_API_KEY:"fixture-groq"},async(url,opt)=>{
  calls.push({url,opt});return url.includes("googleapis")?Response.json({candidates:[{content:{parts:[{thought:true,text:"hidden"},{text:'{"ok":true}'}]}}]}):Response.json({choices:[{message:{content:'{"ok":true}'}}]});
 });
 assert.equal((await api.probeAiProviders()).every(p=>p.ready),true);
 assert.match(calls[0].url,/gemini-3\.5-flash-lite:generateContent$/);
 assert.equal(calls[0].opt.headers["x-goog-api-key"],"fixture-google");
 assert.equal(JSON.parse(calls[0].opt.body).generationConfig.temperature,undefined);
 assert.equal(JSON.parse(calls[1].opt.body).model,"openai/gpt-oss-120b");
 assert.ok(calls.every(c=>!c.url.includes("fixture")));
});
test("provider errors, missing keys and invalid JSON cannot be successful",async()=>{
 const api=load("src/lib/ai/providers.ts",{GROQ_API_KEY:"fixture"},async()=>new Response("",{status:429}));
 assert.equal((await api.requestAiJson("gemini","{}")).reason,"missing_key");
 assert.equal((await api.requestAiJson("groq","{}")).reason,"http_429");
 const bad=load("src/lib/ai/providers.ts",{GROQ_API_KEY:"fixture"},async()=>Response.json({choices:[{message:{content:"[]"}}]}));
 assert.equal((await bad.requestAiJson("groq","{}")).reason,"invalid_json");
});
test("medical consent and obvious identifiers stay local; Groq fallback after Gemini failure",async()=>{
 const calls=[];
 const env={Gemini_API_Key:"fixture",GROQ_API_KEY:"fixture"};
 const api=load("src/lib/ai/providers.ts",env,async(url)=>{calls.push(url);return url.includes("googleapis")?new Response("",{status:503}):Response.json({choices:[{message:{content:'{"specialties":["Chirurgien-dentiste"],"keywords":["dent"]}'}}]});});
 const privacy=load("src/lib/ai/privacy.ts",{},()=>{});
 const medical=load("src/lib/medical-specialty-intent.ts",env,()=>{},{ "./ai/providers":api,"./ai/privacy":privacy });
 assert.equal((await medical.classifyMedicalSpecialtyIntent("dent",false)).source,"local");
 assert.equal((await medical.classifyMedicalSpecialtyIntent("dent patient: Jean Exemple",true)).source,"local");
 assert.equal(calls.length,0);
 assert.equal((await medical.classifyMedicalSpecialtyIntent("dent",true)).provider,"groq");
 assert.equal(calls.length,2);
 assert.equal(privacy.stockCellShape("Secret personnel"),"texte");
 assert.equal(privacy.stockCellShape("2026-12-14"),"date");
});

test("exam suggestion requires consent and coarse aggregates, only a predefined result",async()=>{
 const calls=[];
 const api={AI_ORDER:["gemini","groq"],requestAiJson:async(provider,prompt)=>{calls.push(prompt);return {ok:true,value:{priority:"confirmations"}}}};
 const exam=load("src/lib/ai/exam-summary.ts",{},()=>{},{ "./providers":api });
 const counts={total:24,booked:11,confirmed:8,completed:5,cancelled:0};
 assert.equal(await exam.examOperationsSuggestion(counts,false),null);
 assert.equal(await exam.examOperationsSuggestion({...counts,total:4},true),null);
 assert.equal(calls.length,0);
 assert.match((await exam.examOperationsSuggestion(counts,true)).text,/Vérifier/);
 assert.match(calls[0],/5-19/);
 assert.doesNotMatch(calls[0],/24|11/);
 api.requestAiJson=async()=>({ok:true,value:{priority:"arbitrary clinical advice"}});
 assert.equal(await exam.examOperationsSuggestion(counts,true),null);
});

test("Cloudflare compatible redirect refusal never forwards provider credentials",async()=>{
 const calls=[];
 const api=load("src/lib/ai/providers.ts",{GEMINI_API_KEY:"fixture",GROQ_API_KEY:"fixture"},async(url,opt)=>{calls.push({url,opt});assert.equal(opt.redirect,"manual");return new Response("",{status:302,headers:{Location:"https://example.invalid/"}});});
 for(const provider of ["gemini","groq"])assert.equal((await api.requestAiJson(provider,"{}")).reason,"redirect_refused");
 assert.equal(calls.length,2);
 const failed=load("src/lib/ai/providers.ts",{GROQ_API_KEY:"fixture"},async()=>{throw new TypeError("private detail");});
 const failure=await failed.requestAiJson("groq","{}");assert.equal(failure.reason,"transport_type_error");assert.doesNotMatch(JSON.stringify(failure),/private detail|fixture/);
});

test("stock mapping excludes private columns before sending or accepting AI mappings, including fallback",async()=>{
 const prompts=[];
 let mode="ai";
 const api={AI_ORDER:["gemini","groq"],requestAiJson:async(provider,prompt)=>{
  prompts.push(prompt);
  return mode==="ai"?{ok:true,value:{mapping:{name:"col_0",quantity:"col_3",location:"col_1",dci:"col_2"}}}:{ok:false};
 }};
 const sb={auth:{getUser:async()=>({data:{user:{id:"fixture"}},error:null})},
  from:()=>({select:()=>({eq:()=>({maybeSingle:async()=>({data:{actif:true},error:null})})})}),
  rpc:async()=>({data:true,error:null})};
 const privacy=load("src/lib/ai/privacy.ts",{},()=>{});
 const route=load("src/app/api/pharmacie/gestionnaire-stock/import/mapping/route.ts",{},()=>{},{
  "@/lib/supabase/bearer-auth":{}, "@/lib/ai/providers":api,"@/lib/ai/privacy":privacy,
  "next/server":{NextResponse:{json:(value,opts)=>({value,opts})}},
  "@/lib/supabase/server":{supabaseServer:()=>sb}
 });
 const headers=["Nom patient","Adresse","DCI","Quantité","Nom produit"];
 const payload={pharmacieId:"11111111-1111-4111-8111-111111111111",headers,samples:[{"Nom patient":"CONFIDENTIEL","Adresse":"Rue privée","DCI":"paracetamol","Quantité":3,"Nom produit":"Produit test"}]};
 const request={headers:new Headers(),json:async()=>payload};
 const result=await route.POST(request);
 assert.deepEqual(result.value.mapping,{dci:"DCI",quantity:"Quantité"});
 assert.doesNotMatch(prompts[0],/Nom patient|Adresse|CONFIDENTIEL|Rue privée|col_0|col_1|paracetamol|Produit test/);
 mode="fallback";
 const fallback=await route.POST(request);
 assert.equal(fallback.value.mapping.name,"Nom produit");
 assert.equal(fallback.value.mapping.quantity,"Quantité");
 assert.ok(!Object.values(fallback.value.mapping).includes("Nom patient"));
 assert.ok(!Object.values(fallback.value.mapping).includes("Adresse"));
 const before=prompts.length;
 const insufficient=await route.POST({headers:new Headers(),json:async()=>({...payload,headers:["Nom patient","Adresse"]})});
 assert.equal(insufficient.value.fallback,true);
 assert.deepEqual(insufficient.value.mapping,{});
 assert.equal(prompts.length,before);
});
