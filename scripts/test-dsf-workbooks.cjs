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

test("DSF annex decisions preserve exact names and reject gaps, duplicates and unknown sheets",()=>{
 const {annexSheets,validateAnnexes}=load("src/lib/dsf/workbook.ts");
 for(const t of Object.values(workbookTemplates)){
  const names=annexSheets(t);
  assert.equal(names.length,t.id==="normal"?61:17);
  const rows=names.map((name,i)=>({name,decision:i%2?"applicable":"excluded",evidence:"LAB-1"}));
  assert.deepEqual(validateAnnexes(t,rows,true),rows);
  assert.equal(validateAnnexes(t,rows.slice(1),false).length,rows.length-1);
  assert.throws(()=>validateAnnexes(t,rows.slice(1),true));
  for(const extra of [rows[0],{...rows[0],name:"ENTETE"},{...rows[0],evidence:"  "},{...rows[0],decision:"auto"}]){
   assert.throws(()=>validateAnnexes(t,[...rows.slice(1),extra,rows[0]],false));
  }
  assert.throws(()=>validateAnnexes(t,[{...rows[0],evidence:"  "}],false));
  assert.throws(()=>validateAnnexes(t,[{...rows[0],decision:"auto"}],false));
 }
});
test("DSF compares formula text and address even at equal counts and ignores recalculated caches",async()=>{
 const {workbookDigest}=load("src/lib/dsf/workbook.ts");
 const fixture=(formula,value,cache=2)=>{
  const book=XLSX.utils.book_new();
  workbookTemplates.smt.sheets.forEach((name,i)=>{
   const sheet=XLSX.utils.aoa_to_sheet([[i===10?value:i,cache]]);
   sheet.B1.f=formula;
   XLSX.utils.book_append_sheet(book,sheet,name);
  });
  return new Uint8Array(XLSX.write(book,{type:"array",bookType:"xlsx",compression:true}));
 };
 const original=fixture("1+1",10),t={...workbookTemplates.smt,bytes:original.length,sha256:await workbookDigest(original),originalFormulas:28};
 const manual=await inspectWorkbook(fixture("1+1",0),t,original);
 assert.equal(manual.sheets[10].changes,1);assert.equal(manual.formulaDifferences,0);
 const changed=await inspectWorkbook(fixture("2+0",0),t,original);
 assert.equal(changed.formulaCountDiffers,false);assert.equal(changed.formulaDifferences,28);
 await assert.rejects(inspectWorkbook(fixture("1+1",10,3),t,original),{message:"DSF_WORKBOOK_UNFILLED"});
});

test("DSF packaged originals are exact and expose only checked direct financial links",async()=>{
 const {reconcileLinks}=load("src/lib/dsf/workbook.ts");
 for(const t of Object.values(workbookTemplates)){
  const bytes=new Uint8Array(fs.readFileSync("android/app/src/main/assets/dsf/"+t.filename));
  await verifyOriginal(bytes,t);
  const book=XLSX.read(bytes,{type:"array",cellFormula:true,cellHTML:false,cellText:false});
  assert.deepEqual(book.SheetNames,t.sheets);
  const check=reconcileLinks(book,book,t);
  if(t.id==="normal")assert(check.matched+check.mismatch+check.missing>10);
  assert(!JSON.stringify(check).includes("value"));
 }
});
test("DSF direct link reconciliation separates explicit zero, blank, edited formula and stale cache",()=>{
 const {reconcileLinks}=load("src/lib/dsf/workbook.ts"),t=workbookTemplates.normal;
 const sheets=Object.fromEntries(t.sheets.map(n=>[n,{}]));
 const a={t:"n",v:0,f:"+\u0027NOTE 13 \u0027!$E$22"};
 sheets["BILAN PAYSAGE"].K12=a;
 const original={Sheets:sheets},copy=structuredClone(original);
 const run=()=>reconcileLinks(original,copy,t);
 assert.equal(run().missing,1);
 copy.Sheets["NOTE 13 "].E22={t:"n",v:0};
 assert.equal(run().matched,1);
 copy.Sheets["NOTE 13 "].E22.v=500;
 assert.equal(run().mismatch,1);
 copy.Sheets["BILAN PAYSAGE"].K12.f="1+1";
 assert.equal(run().missing,1);
});

test("DSF comparative statement totals require numbers on both sides, including explicit zero",()=>{
 const {checkStatements}=load("src/lib/dsf/workbook.ts");
 for(const t of Object.values(workbookTemplates)){
  const book={Sheets:Object.fromEntries(t.sheets.map(x=>[x,{}]))};
  const checks=()=>checkStatements(book,t);
  assert.equal(checks().missing,4);
  const paths=t.id==="normal"?[["BILAN PAYSAGE","F40 K40 G40 L40 K19 L19"],["COMPTE DE RESULTAT","E52 F52"]]:[["MOD BILAN","E16 J16 F16 K16 J12 E42 K12 F42"]];
  for(const [sheet,cells] of paths)for(const address of cells.split(" "))book.Sheets[sheet][address]={t:"n",v:0};
  assert.equal(checks().missing,0);
  assert.equal(checks().mismatch,0);
  for(const row of checks().rows){
   const [sheet,address]=row.to.split("!");
   book.Sheets[sheet][address]={t:"n",v:-123};
   assert.equal(checks().mismatch,1);
   book.Sheets[sheet][address]={t:"s",v:"0"};
   assert.equal(checks().missing,1);
   book.Sheets[sheet][address]={t:"n",v:0};
  }
 }
});

test("DSF manual checks retain discrepancies on drafts, recalculate and block sealing",()=>{
 const {annexSheets,validateAnnexes}=load("src/lib/dsf/workbook.ts");
 for(const t of Object.values(workbookTemplates)){
  const rows=annexSheets(t).map(name=>({name,decision:"applicable",evidence:"Balance 2026"}));
  rows[0].amounts={annex:"-125",ledger:"0",difference:"0"};
  assert.equal(validateAnnexes(t,rows,false)[0].amounts.difference,"-125");
  assert.throws(()=>validateAnnexes(t,rows,true),{message:"DSF_ANNEX_MISMATCH"});
  rows[0].amounts.ledger="-125";
  assert.equal(validateAnnexes(t,rows,true)[0].amounts.difference,"0");
  rows[0].decision="excluded";
  assert.throws(()=>validateAnnexes(t,rows,false));
  rows[0].decision="applicable";
  for(const v of [null,"",0,"1.3","1e6","001","-0","1234567890123456"]){
   rows[0].amounts.ledger=v;
   assert.throws(()=>validateAnnexes(t,rows,false));
  }
 }
});
