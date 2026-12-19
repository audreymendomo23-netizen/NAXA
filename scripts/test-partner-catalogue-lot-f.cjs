const {test}=require("node:test"),assert=require("node:assert/strict"),fs=require("node:fs"),ts=require("typescript");
function load(path,modules={}) {
  const output={exports:{}};
  new Function("module","exports","require",ts.transpileModule(fs.readFileSync(path,"utf8"),
    {compilerOptions:{module:ts.ModuleKind.CommonJS}}).outputText)(output,output.exports,
    name=>{if(!(name in modules)) throw Error("Unknown import "+name);return modules[name]});
  return output.exports;
}
const policy=load("src/lib/partner-catalogue-state.ts",{"@/lib/universe-product-rules":{isMedicationProduct:p=>p.name==="Médicament fictif"}});
const id="12345678-1234-4234-9234-123456789abc";
const product="dc3fdbcd-2235-45eb-9111-e2f387f05c97";
test("brouillon autorisé, champs et médicament refusés",()=>{
  assert.deepEqual(policy.parseParapharmacyDraft({name:"Crème fictive",price_fcfa:1500}),{
    name:"Crème fictive",brand:null,category:"Autres",description:null,price_fcfa:1500,low_stock_threshold:3,unit_label:"unité"
  });
  for(const invalid of [{name:"Médicament fictif",price_fcfa:1},{name:"Bon article",price_fcfa:-1},{name:"Bon article",price_fcfa:1.2}])
    assert.equal(policy.parseParapharmacyDraft(invalid),null);
});
function fixture({flag=true,stored="active",name="Crème fictive"}={}) {
  const writes=[];const db={from(table){let patch=null;
    return {select(){return this},eq(){return this},update(data){patch=data;writes.push(data);return this},
      async maybeSingle(){return {data:table==="partner_products"?(patch?{id:product,status:stored}:{id:product,name}):{enabled:table==="feature_flags"?flag:true},error:null}}};
  }};return {db,writes};
}
test("publication, blocage médicament/drapeau et divergence de relecture",async()=>{
  for(const [f,value,n] of [[{} ,null,1],[{flag:false},"univers",0],[{name:"Médicament fictif"},"produit",0],[{stored:"draft"},"produit",1]]) {
    const {db,writes}=fixture(f);
    assert.equal(await policy.setParapharmacyCatalogueState(db,id,product,"active"),value);
    assert.equal(writes.length,n);
  }
  const {db}=fixture({flag:false,stored:"archived"});
  assert.equal(await policy.setParapharmacyCatalogueState(db,id,product,"archived"),null);
});
test("catalogue refuse identité de partenaire forgée avant requête de droits",async()=>{
  const response=(data,status=200)=>Response.json(data,{status});
  const api=load("src/app/api/v1/partenaire/catalogue/route.ts",{
    "next/cache":{revalidatePath(){throw Error("Unexpected redirect")}},
    "@/lib/supabase/bearer-auth":{authenticateSupabaseBearer:async()=>({ok:true,user:{id},supabase:{
      async rpc(name){assert.equal(name,"naxa_active_role_partner");return {data:id,error:null};},
      from(){throw Error("Unexpected data access");}
    }})},
    "@/lib/supabase/android-finance":{refused:(status=403)=>response({ok:false},status),reply:response,uuid:/^[0-9a-f-]{36}$/},
    "@/lib/partner-catalogue-state":policy,
  });
  const responseValue=await api.POST(new Request("http://localhost/api/v1/partenaire/catalogue",{
    method:"POST",headers:{"content-type":"application/json"},body:JSON.stringify({action:"create",partner_id:product,name:"Crème fictive",price_fcfa:100})
  }));
  assert.equal(responseValue.status,403);
});
