const {test}=require("node:test"),assert=require("node:assert/strict"),fs=require("node:fs"),ts=require("typescript");
const output={exports:{}};
new Function("module","exports",ts.transpileModule(fs.readFileSync("src/lib/admin/partner-universe.ts","utf8"),
  {compilerOptions:{module:ts.ModuleKind.CommonJS}}).outputText)(output,output.exports);
const {setPartnerUniverse}=output.exports;
const id="12345678-1234-4234-9234-123456789abc";
function fixture({partner="active",flag=true,persist=true,journal=true}={}) {
  const calls=[];const db={from(table){return {select(){return this},eq(){return this},
    async maybeSingle(){return {data:table==="partners"?{status:partner}:table==="feature_flags"?{enabled:flag}:{enabled:table==="universes"||persist},error:null}},
    async insert(data){calls.push(["journal",data]);return {error:journal?null:{bad:true}}}
  };},async rpc(name,args){calls.push([name,args]);return {error:null};}};
  return {db,calls};
}
test("association cible exacte, écriture RPC puis journal",async()=>{
  const {db,calls}=fixture();assert.equal(await setPartnerUniverse(db,id,id,"parapharmacie",true),null);
  assert.deepEqual(calls[0],["admin_set_partner_universe",{p_partner_id:id,p_universe_slug:"parapharmacie",p_enabled:true}]);
  assert.equal(calls[1][1].metadata.verified,true);
});
test("refuse association interdite, partenaire suspendu et univers inactif sans écrire",async()=>{
  for(const [f,slug,expected] of [[{}, "bebe-maman","service_pharmacie"],[{}, "suivi","parametres"],
    [{partner:"suspended"},"examens","partenaire_inactif"],[{flag:false},"prestations","univers_inactif"]]){
    const {db,calls}=fixture(f);assert.equal(await setPartnerUniverse(db,id,id,slug,true),expected);assert.equal(calls.length,0);
  }
});
test("pas de confirmation sur relecture divergente ou journal impossible; retrait autorisé",async()=>{
  const a=fixture({persist:false});const b=fixture({journal:false});const c=fixture({persist:false,partner:"suspended",flag:false});
  assert.equal(await setPartnerUniverse(a.db,id,id,"examens",true),"association_verification");
  assert.equal(await setPartnerUniverse(b.db,id,id,"examens",true),"journal");
  assert.equal(await setPartnerUniverse(c.db,id,id,"suivi",false),null);
});
