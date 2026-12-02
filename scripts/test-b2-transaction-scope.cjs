"use strict";
const test=require("node:test"),assert=require("node:assert/strict"),fs=require("node:fs"),path=require("node:path"),ts=require("typescript");
const read=p=>fs.readFileSync(path.join(__dirname,"..",p),"utf8");
const source=read("src/lib/panier-owner.ts"),api={};
new Function("exports",ts.transpileModule(source,{compilerOptions:{module:ts.ModuleKind.CommonJS,target:ts.ScriptTarget.ES2022}}).outputText)(api);
test("B2 basket owner: legacy and canonical match, different pharmacy cannot checkout",()=>{
 for(const x of [{pharmacie_id:"a"},{owner_type:"pharmacie",owner_id:"a"},{owner_type:"pharmacie",owner_id:"a",pharmacie_id:"a"}]){assert.equal(api.belongsToPharmacy(x,"a"),true);assert.equal(api.belongsToPharmacy(x,"b"),false);}
});
test("B2 contradictory owner fields never checkout",()=>{
 for(const x of [{owner_type:"pharmacie",owner_id:"b",pharmacie_id:"a"},{pharmacie_id:"a",partner_id:"b"},{owner_type:"parapharmacie",pharmacie_id:"a"},{owner_type:"pharmacie",partner_id:"a"}]){assert.equal(api.cartOwner(x).conflicting,true);assert.equal(api.belongsToPharmacy(x,"a"),false);}
 assert.equal(api.belongsToPharmacy({owner_type:"parapharmacie",owner_id:"a"},"a"),false);
 assert.equal(api.belongsToPharmacy({},"a"),false);
});
test("B2 supplier and inventory share active scope on both UI and mutations",()=>{
 const s=read("src/lib/pharmacie/stock-workflow-scope.ts");assert.match(s,/naxa_business_function/);assert.match(s,/naxa_active_role_pharmacy/);assert.doesNotMatch(s,/fonction_interne|naxa_professional_assignments/);
 for(const dir of ["inventaires","fournisseurs-receptions"])for(const file of ["page.tsx","actions.ts"])assert.match(read("src/app/pharmacie/gestionnaire-stock/"+dir+"/"+file),/loadStockWorkflowScope/);
});
test("B2 checkout has synchronous submission guard and exact owner removal",()=>{const s=read("src/app/commande/nouvelle/page.tsx");assert.match(s,/submitting\.current=true/);assert.match(s,/finally\{submitting\.current=false/);assert.match(s,/retirer\(x\.produit_id,"pharmacie",cartOwner\(x\)\.id\)/);});
