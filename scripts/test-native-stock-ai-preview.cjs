const test=require("node:test"),assert=require("node:assert/strict"),fs=require("node:fs"),ts=require("typescript");
function load(path,imports={}){
 const code=ts.transpileModule(fs.readFileSync(path,"utf8"),{compilerOptions:{module:ts.ModuleKind.CommonJS,target:ts.ScriptTarget.ES2022}}).outputText;
 const api={};new Function("exports","require",code)(api,n=>imports[n]??require(n));return api;
}
const core=load("src/lib/importStock.ts"),preview=load("src/lib/native-stock-preview.ts",{"./importStock":core});
test("native stock preview reuses validated stock engine, rejects inconsistent mappings and dosage",()=>{
 const sheet=preview.prepareStockMatrix([["Export"],["Nom","Quantité","DCI","Dosage"],["Paracétamol",12,"paracetamol","500 mg"]]);
 assert.equal(sheet.mapping.name,"Nom");assert.equal(sheet.mapping.quantity,"Quantité");
 const products=[{id:"valid",nom:"Paracétamol",dci:"paracetamol",dosage:"500mg"},{id:"wrong",nom:"Paracétamol",dci:"paracetamol",dosage:"250mg"}];
 const result=preview.nativeStockPreview(sheet,sheet.mapping,products);
 assert.equal(result.rows.length,1);assert.equal(result.rows[0].quantity,12);assert.deepEqual(result.rows[0].candidates.map(x=>x.id),["valid"]);
 assert.throws(()=>preview.nativeStockPreview(sheet,{name:"Nom",quantity:"Nom"},products));
 assert.throws(()=>preview.prepareStockMatrix([["x"],Array(81).fill("y")]));
});
test("native path requires authorization and explicit snapshot before mutation",()=>{
 const route=fs.readFileSync("src/app/api/pharmacie/gestionnaire-stock/import/preview/route.ts","utf8");
 const screen=fs.readFileSync("android/app/src/main/java/cm/naxa/app/NativeStockImport.kt","utf8");
 assert.match(route,/authenticateSupabaseBearer/);assert.match(route,/IMPORT_STOCK/);
 assert.doesNotMatch(route,/naxa_import_stock_batch_as_actor/);
 assert.match(screen,/ActivityResultContracts.OpenDocument/);assert.match(screen,/post\("mapping"/);assert.match(screen,/post\("match"/);assert.match(screen,/post\("apply"/);
 assert.match(screen,/enabled=confirmed&&valid.isNotEmpty\(\)/);
});
