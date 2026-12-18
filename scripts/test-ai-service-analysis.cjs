const test=require("node:test");const assert=require("node:assert/strict");const fs=require("node:fs");const ts=require("typescript");
function load(providers){const code=ts.transpileModule(fs.readFileSync("src/lib/ai/service-analysis.ts","utf8"),{compilerOptions:{module:ts.ModuleKind.CommonJS,target:ts.ScriptTarget.ES2022}}).outputText;const api={};new Function("exports","require",code)(api,n=>n==="./providers"?providers:require(n));return api;}
test("service report AI: fixed metrics only; no identity, identifiers or notes",async()=>{let prompts=[];const api=load({AI_ORDER:["gemini","groq"],requestAiJson:async(p,prompt)=>{prompts.push(prompt);return p==="gemini"?{ok:false}:{ok:true,value:{points:["Vérifier le rapprochement."]}};}});const result=await api.analyseServiceReport({source_kind:"caisse",phase:"closing",personnel:"JEAN_SECRET",pharmacie:"PHARMACIE_SECRET",metrics:{ecart_fcfa:-500,note:"NOTE_SECRET",duree_minutes:60}});assert.equal(result.provider,"groq");assert.equal(prompts.length,2);assert.ok(prompts.every(p=>!p.includes("_SECRET")));assert.match(result.actions[0],/écart/);});
test("service report: no fabricated figures and local fallback when no provider",async()=>{const api=load({AI_ORDER:["gemini"],requestAiJson:async()=>({ok:false})});assert.deepEqual(api.serviceAnalysisInput({metrics:{ecart_fcfa:null,references_comptees:"2"}}).indicateurs,{});assert.equal((await api.analyseServiceReport({source_kind:"stock",phase:"opening",metrics:{inventaire_ouverture:"a_realiser"}})).status,"local");assert.equal((await api.analyseServiceReport({source_kind:"stock",phase:"closing",metrics:{references_en_ecart:1}})).status,"local");});

test("JIA: vingt postes, données strictement limitées au métier",async()=>{
 const roles=["pharmacien","comptable","stock","caisse","responsable","pharmacien_assistant","livreur","directeur","accueil","caissier","technicien_laboratoire","biologiste","manipulateur_imagerie","radiologue","responsable_qualite","responsable_securite","prestations","promoteur","gestionnaire_stock","magasinier"];
 const api=load({AI_ORDER:[]});
 for(const poste of roles){
  const input=api.serviceAnalysisInput({source_kind:"attendance",phase:"closing",metrics:{poste,duree_minutes:0,ecart_fcfa:-10,references_comptees:3,patient:"SECRET",note:"SECRET",inventaire_ouverture:"a_realiser"}});
  assert.equal(input.poste,poste);
  assert.equal(input.indicateurs.duree_minutes,0);
  assert.equal("ecart_fcfa" in input.indicateurs,["caisse","caissier"].includes(poste));
  assert.equal("references_comptees" in input.indicateurs,["stock","magasinier","gestionnaire_stock"].includes(poste));
  assert.equal(input.inventaire_requis,"references_comptees" in input.indicateurs);
  assert.doesNotMatch(JSON.stringify(input),/SECRET/);
  assert.ok(api.deterministicServiceAdvice(input).length);
 }
});
test("JIA: chiffres inventés, réponse imprévue, absence de droit métier et repli",async()=>{
 const calls=[];
 const ai=load({AI_ORDER:["gemini","groq"],requestAiJson:async name=>{
   calls.push(name);
   return {ok:true,value:{points:[name==="gemini"?"Paiement confirmé · 95000":"Références comptées · 3"]}};
 }});
 const result=await ai.analyseServiceReport({source_kind:"stock_inventory",metrics:{references_comptees:3}});
 assert.deepEqual(calls,["gemini","groq"]);
 assert.deepEqual(result.points,["Références comptées · 3"]);
 for(const source_kind of ["patient","inconnu"]){
   assert.equal((await ai.analyseServiceReport({source_kind,metrics:{duree_minutes:60}})).status,"local");
 }
 assert.equal(calls.length,2);
 const offline=load({AI_ORDER:["gemini","groq"],requestAiJson:async()=>{throw Error("offline")}});
 assert.equal((await offline.analyseServiceReport({source_kind:"caisse",metrics:{ecart_fcfa:-10}})).status,"local");
});
test("JIA: vérifier l'accès une seconde fois, même si la file échoue",async()=>{
 const code=ts.transpileModule(fs.readFileSync("src/app/api/rapports/service/analyse/route.ts","utf8"),{compilerOptions:{module:ts.ModuleKind.CommonJS,target:ts.ScriptTarget.ES2022}}).outputText;
 for(const denied of [true,false])for(const failed of [true,false]){
  let reads=0;
  const handler={};
  const deps={
   "next/server":{NextResponse:{json:(data,options)=>({data,options})}},
   "@/lib/supabase/bearer-auth":{authenticateSupabaseBearer:async()=>({ok:true,supabase:{rpc:async()=>++reads===2&&denied?{error:true}:{data:{source_kind:"caisse",metrics:{}}}}})},
   "@/lib/ai/service-analysis":load({AI_ORDER:[]}),
   "@/lib/ai/service-analysis-worker":{processServiceAnalysis:async()=>{if(failed)throw Error("offline");return {points:["SECRET"]}}},
   "@/lib/supabase/server":{}
  };
  new Function("exports","require",code)(handler,n=>deps[n]);
  const response=await handler.POST({json:async()=>({id:"01020304-1111-4444-8888-121212121212"}),headers:new Headers({authorization:"Bearer test"})});
  assert.equal(reads,2);
  assert.equal(response.options.status||200,denied?403:200);
  assert.doesNotMatch(JSON.stringify(response),/SECRET/);
  if(!denied)assert.equal(response.data.status,"local");
 }
});
