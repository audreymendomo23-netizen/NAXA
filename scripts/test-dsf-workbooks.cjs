const test=require("node:test"),assert=require("node:assert/strict"),fs=require("node:fs"),ts=require("typescript"),path=require("node:path"),XLSX=require("xlsx");
const cache=new Map();
function load(file){file=path.resolve(file);if(cache.has(file))return cache.get(file);const api={};cache.set(file,api);const src=ts.transpileModule(fs.readFileSync(file,"utf8"),{compilerOptions:{module:ts.ModuleKind.CommonJS,target:ts.ScriptTarget.ES2022}}).outputText;new Function("exports","require",src)(api,x=>x.startsWith(".")?load(path.resolve(path.dirname(file),x+".ts")):require(x));return api}
const {workbookTemplates,workbookTemplate,checkWorkbookZip,inspectWorkbook,verifyOriginal,readWorkbookBody}=load("src/lib/dsf/workbook.ts");
function synthetic(t,wrong=false){const book=XLSX.utils.book_new();t.sheets.forEach((name,i)=>XLSX.utils.book_append_sheet(book,XLSX.utils.aoa_to_sheet([[i]]),wrong&&i===0?"BAD":name));return new Uint8Array(XLSX.write(book,{type:"array",bookType:"xlsx",compression:true}))}
test("DSF workbooks pin owner originals, reject unknown formats and invalid structures",async()=>{
 assert.equal(workbookTemplates.normal.sheets.length,74);assert.equal(workbookTemplates.smt.sheets.length,28);assert.throws(()=>workbookTemplate("obnlpda"));
 const t=workbookTemplate("smt"),bytes=synthetic(t);assert(checkWorkbookZip(bytes).entryCount>28);
 const result=await inspectWorkbook(bytes,t);assert.equal(result.sheetCount,28);assert.equal(result.formulaCountDiffers,true);assert.equal(result.official,false);assert.equal(result.submitted,false);
 await assert.rejects(inspectWorkbook(synthetic(t,true),t),{message:"DSF_WORKBOOK_TEMPLATE_MISMATCH"});await assert.rejects(verifyOriginal(bytes,t),{message:"DSF_TEMPLATE_HASH_MISMATCH"});
 assert.throws(()=>checkWorkbookZip(new Uint8Array([1,2,3])));await assert.rejects(readWorkbookBody(new Response(new Uint8Array(20)),10),{message:"DSF_WORKBOOK_TOO_LARGE"});
});
test("DSF Excel imports use private immutable storage and do not submit",()=>{
 const sql=fs.readFileSync("supabase/qualification/naxa_dsf_workbooks.sql","utf8"),route=fs.readFileSync("src/app/api/v1/fiscal/dsf/workbooks/route.ts","utf8");
 assert.match(sql,/as restrictive for all to anon,authenticated/);assert.match(sql,/enable row level security/);assert.match(sql,/grant select,insert on public.naxa_dsf_workbook_imports,public.naxa_dsf_workbook_reviews to service_role/);
 assert.match(route,/upsert:false/);assert.match(route,/eq\("pharmacie_id",pharmacy\)/);assert.match(route,/DSF_REMOTE_WRITES_LOCKED/);assert.match(route,/compta_ecriture_autorisee/);
});

test("DSF rejects declared inflated size mismatch before parsing",async()=>{
 const t=workbookTemplate("smt"),bytes=synthetic(t);
 const d=new DataView(bytes.buffer,bytes.byteOffset,bytes.byteLength);
 const e=bytes.length-22,start=d.getUint32(e+16,true);
 // One central directory size is dishonest, while the actual compressed data is unchanged.
 d.setUint32(start+24,1,true);
 await assert.rejects(inspectWorkbook(bytes,t));
});
