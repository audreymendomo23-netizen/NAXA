const {test}=require("node:test"),assert=require("node:assert/strict"),fs=require("node:fs"),ts=require("typescript");
function load(path,modules) {
  const output={exports:{}};
  new Function("module","exports","require",ts.transpileModule(fs.readFileSync(path,"utf8"),
    {compilerOptions:{module:ts.ModuleKind.CommonJS}}).outputText)(output,output.exports,
    name=>{assert(name in modules,name);return modules[name]});
  return output.exports;
}
const csv=load("src/lib/partner-catalogue-csv.ts",{"@/lib/universe-product-rules":{isMedicationProduct:p=>p.name==="Médicament fictif"}});
test("CSV : BOM, virgule et valeurs protégées; erreurs index et medicine rejetés",()=>{
  const header="name;price_fcfa;stock_quantity";
  assert.equal(csv.parsePartnerCatalogueCsv("\uFEFF"+header+"\r\n\"Crème; fictive\";5000;1,5","parapharmacie").payload[0].stock_quantity,1.5);
  for(const bad of ["\nMédicament fictif;2;1","\nCrème;2;-1","\nCrème;2","\n\"Crème;2;1"])
    assert(!csv.parsePartnerCatalogueCsv(header+bad,"parapharmacie").payload,bad);
});
test("photo : périmètre, consentement et signature de fichier avant toute écriture",async()=>{
  const partner="12345678-1234-4234-9234-123456789abc",product="dc3fdbcd-2235-45eb-9111-e2f387f05c97";
  let writes=0;
  const sb={async rpc(name){if(name==="naxa_active_role_partner")return {data:partner};if(name==="naxa_can_partner")return {data:true};writes++;return {data:true};},
    from(table){return {select(){return this},eq(){return this},async maybeSingle(){
      return {data:table==="partner_members"?{partner_id:partner}:table==="partner_universes"?{enabled:true}:{id:product,status:"draft",photo_path:null}}
    }}},storage:{from(){return {async upload(){writes++}}}}};
  const reply=(value,status=200)=>Response.json(value,{status});
  const endpoint=load("src/app/api/v1/partenaire/catalogue/photo/route.ts",{
    "next/cache":{revalidatePath(){writes++}},
    "@/lib/supabase/bearer-auth":{authenticateSupabaseBearer:async()=>({ok:true,user:{id:partner},supabase:sb})},
    "@/lib/supabase/android-finance":{refused:(status=403)=>reply({ok:false},status),reply,uuid:/^[0-9a-f-]{36}$/},
  });
  for(const [who,rights,expected] of [[product,true,403],[partner,false,400],[partner,true,400]]) {
    const response=await endpoint.POST(new Request("http://localhost/api/v1/partenaire/catalogue/photo?partner_id="+who+"&product_id="+product+"&action=attach",{
      method:"POST",headers:{"content-type":"application/json"},body:JSON.stringify({webp:btoa("Not a WebP"),source_url:"https://example.org/photo",licence:"Licence fictive",rights_confirmed:rights})
    }));
    assert.equal(response.status,expected);
  }
  assert.equal(writes,0);
});
