const test=require("node:test");
const assert=require("node:assert/strict");
const fs=require("node:fs");
const ts=require("typescript");
function load(providers){
 const code=ts.transpileModule(fs.readFileSync("src/lib/ai/bi-analysis.ts","utf8"),{compilerOptions:{module:ts.ModuleKind.CommonJS,target:ts.ScriptTarget.ES2022}}).outputText;
 const api={};new Function("exports","require",code)(api,n=>n==="./providers"?providers:require(n));return api;
}
test("BI: only fixed aggregate labels and real numeric series; no names or invented zeros",()=>{
 const api=load({});
 const result=api.buildAiMetrics({serie:[{jour:"Jean Exemple",ventes:9},{jour:"2026-12-14",ventes:4},{jour:"2026-12-13",ventes:null}]},[
 {indicateur:"Ventes",valeur:12},{indicateur:"Service Jean Exemple · durée (heures)",valeur:8},
 {indicateur:"Comptes globaux · Jean Exemple",valeur:3},{indicateur:"Détail Promoteur · Jean Exemple",valeur:1},
 {indicateur:"Ruptures de stock",valeur:"Indisponible"}]);
 assert.deepEqual(result,{indicateurs:{Ventes:12},serie:[{jour:"2026-12-14",ventes:4}]});
});
test("BI: common provider fallback, contextual role, bounded output and unchanged metrics",async()=>{
 const calls=[];const api=load({AI_ORDER:["gemini","groq"],requestAiJson:async(provider,prompt)=>{calls.push({provider,prompt});return provider==="gemini"?{ok:true,value:{points:[""]}}:{ok:true,value:{points:["Vérifier les écarts."]}};}});
 const metrics=api.buildAiMetrics({},[{indicateur:"Ventes",valeur:12}]);
 const result=await api.explainWithAi(metrics,"comptable","Quotidien");
 assert.equal(result.provider,"groq");assert.equal(result.status,"disponible");
 assert.match(calls[0].prompt,/Rapprochement, dépenses/);
 assert.deepEqual(calls.map(c=>c.provider),["gemini","groq"]);
 assert.deepEqual(metrics.indicateurs,{Ventes:12});
});
test("BI: missing sources or providers never prevent deterministic report",async()=>{
 let calls=0;const api=load({AI_ORDER:["gemini","groq"],requestAiJson:async()=>{calls++;return {ok:false,reason:"missing_key"};}});
 assert.equal((await api.explainWithAi({indicateurs:{},serie:[]},"admin","Quotidien")).status,"indisponible");assert.equal(calls,0);
 assert.equal((await api.explainWithAi({indicateurs:{Ventes:0},serie:[]},"admin","Quotidien")).status,"indisponible");assert.equal(calls,2);
});

test("J'IA 360: operational aggregates across roles exclude raw identities and fail over safely",async()=>{
 const requests=[];
 const api=load({AI_ORDER:["gemini","groq"],requestAiJson:async(provider,prompt,limit)=>{
  requests.push({provider,prompt,limit});
  return provider==="gemini"?{ok:false,reason:"transport"}:{ok:true,value:{points:["Contrôler les écarts de la période."]}};
 }});
 const privateValues=["Nom Patient Réservé","TEL-77-PRIVATE","KEY-PRIVATE","Ordonnance privée"];
 const data=api.buildAiMetrics({serie:[
  {jour:"2026-12-14",ventes:13,nom:privateValues[0],medical:privateValues[3]},
  {jour:privateValues[1],ventes:42}
 ]},[{indicateur:"Ventes",valeur:13},
     {indicateur:"Téléphone "+privateValues[1],valeur:3},
     {indicateur:"Notes patient",valeur:privateValues[3]},
     {indicateur:"Ventes",valeur:privateValues[2]}]);
 for(const [role,period,expected] of [
  ["responsable","Quotidien",/Organisation de l.officine/],
  ["comptable","Hebdomadaire",/Rapprochement, dépenses/],
  ["centre_examens","Mensuel",/sans données cliniques/],
  ["partenaire","Annuel",/Disponibilité, activité/],
  ["patient","Quotidien",/organisation non clinique/],
  [privateValues[0],privateValues[1],/Organisation de l.officine/]
 ]){
  const result=await api.explainWithAi(data,role,period);
  assert.deepEqual(result,{status:"disponible",texte:"• Contrôler les écarts de la période.",provider:"groq"});
  const batch=requests.slice(-2);
  assert.deepEqual(batch.map(r=>r.provider),["gemini","groq"]);
  for(const req of batch){
   assert.match(req.prompt,expected);
   assert.match(req.prompt,/"Ventes":13/);
   assert.equal(req.limit,1200);
   for(const p of privateValues)assert.ok(!req.prompt.includes(p),"private fixture field was included");
  }
 }
 assert.deepEqual(data,{indicateurs:{Ventes:13},serie:[{jour:"2026-12-14",ventes:13}]});
});
test("J'IA 360: simultaneous invalid and unavailable providers do not block the report",async()=>{
 const seen=[];
 const api=load({AI_ORDER:["gemini","groq"],requestAiJson:async(provider)=>{
  seen.push(provider);
  return provider==="gemini"?{ok:true,value:{points:Array(6).fill("Observation")}}:{ok:false,reason:"timeout"};
 }});
 const report=api.buildAiMetrics({},[{indicateur:"Ventes",valeur:13}]);
 const response=await api.explainWithAi(report,"promoteur","Quotidien");
 assert.equal(response.status,"erreur");
 assert.match(response.texte,/indicateurs chiffrés restent disponibles/);
 assert.deepEqual(report.indicateurs,{Ventes:13});
 assert.deepEqual(seen,["gemini","groq"]);
});
