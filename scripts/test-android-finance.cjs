// Exercise the actual handlers with a deterministic Auth/PostgREST substitute.
const test=require("node:test");
const assert=require("node:assert/strict");
const ts=require("typescript");
const fs=require("node:fs");
const path=require("node:path");
const id="bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb";
const partner="aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa";
const other="cccccccc-cccc-4ccc-8ccc-cccccccccccc";
const base="/api/v1/admin/reglements";
const config=base+"/configuration";
const receipts="/api/promoteur/paiements/recus";
const merchant="/api/v1/partenaire/paiements";
const table="abonnement_promoteur_reglements";

function fixture(role="admin") {
  const history=[];
  const data={
    profiles:[{id,role:role==="prestations"?"client":role,actif:true,age_verified:true,username:"fixture_finance",first_name:"Sam",last_name:"Test",phone:"+237600000001",date_of_birth:"1990-01-01",consent_accepted_at:"2026-01-01T00:00:00Z"},
      {id:other,role:"promoteur",first_name:"Léo"}],
    promoteur_pharmacies:[{promoteur_id:other,pharmacie_id:partner},{promoteur_id:id,pharmacie_id:partner}],
    pharmacies:[{id:partner,nom:"A"}],
    partner_members:[{user_id:id,partner_id:partner,member_role:"owner",partners:{id:partner,status:"active",partner_type:"professionnel_domicile"}}],
    exam_staff_assignments:[],naxa_merchant_payment_destinations:[],naxa_payment_destinations:[],
    [table]:[{id:partner,promoteur_id:other,statut:"en_attente",updated_at:"r1",montant:500,compte_payeur:"123",canal:"mtn_momo",reference:"x",paye_le:"2026-10-01"}]
  };
  const rpc={naxa_business_function:role,naxa_active_role_partner:role==="prestations"?partner:null};
  const db={
    async rpc(name,args){
      history.push([name,args]);
      if(name==="admin_confirmer_reglement_promoteur") data[table][0].statut="confirme";
      if(name==="admin_refuser_reglement_promoteur") data[table][0].statut="conteste";
      return {data:rpc[name],error:null};
    },
    from(name){
      assert.ok(data[name],name);
      let rows=data[name],single=false,changes;
      const q={
        select(){return q},order(){return q},limit(n){rows=rows.slice(0,n);return q},
        eq(k,v){rows=rows.filter(r=>k.split(".").reduce((x,key)=>x?.[key],r)===v);return q},
        in(k,arr){rows=rows.filter(r=>arr.includes(r[k]));return q},
        is(k,v){return q.eq(k,v)},not(k,op,v){rows=rows.filter(r=>r[k]!=v);return q},
        single(){single=true;return q},maybeSingle(){single=true;return q},
        update(obj){changes=obj;return q},insert(obj){rows=[obj];data[name].push(obj);return q},
        then(resolve){if(changes)rows.forEach(r=>Object.assign(r,changes));
          resolve({data:single?rows[0]:rows,error:null,count:rows.length})}
      };return q;
    }
  };
  const modules={
    "@/lib/supabase/bearer-auth":{authenticateSupabaseBearer:async req=>
      req.headers.has("authorization")?{ok:true,user:{id,email:"fixture@example.invalid",email_confirmed_at:"2026-01-01T00:00:00Z"},supabase:db}:{ok:false,status:401}},
    "@/lib/supabase/server":{supabaseAdmin(){history.push(["admin-client"]);return db}}
  };
  function load(key){
    if(!key.startsWith("@/"))return require(key);
    if(modules[key])return modules[key];
    const src=fs.readFileSync(path.join(__dirname,"../src",key.slice(2)+".ts"),"utf8");
    const js=ts.transpileModule(src,{compilerOptions:{module:ts.ModuleKind.CommonJS,target:ts.ScriptTarget.ES2020}}).outputText;
    const exports={};
    new Function("require","exports",js)(load,exports);
    return modules[key]=exports;
  }
  async function call(route,body,scope=partner,auth=true){
    const method=body?(route===merchant?"PUT":"POST"):"GET";
    const req=new Request("https://example.invalid"+route+"?partner_id="+scope,{method,
      headers:{"content-type":"application/json",...(auth?{authorization:"Bearer test"}:{})},body:JSON.stringify(body)});
    const res=await load("@/app"+route+"/route")[method](req);
    assert.match(res.headers.get("cache-control"),/no-store/);
    return {status:res.status,body:await res.json()};
  }
  return {data,call,history,rpc};
}
const decision={reglement_id:partner,decision:"confirme",preuve_verifiee:true,motif:"",expected_updated_at:"r1"};
test("missing bearer and wrong workspace never acquire privileged client",async()=>{
  const f=fixture("livreur");
  for(const route of [base,config,receipts,merchant]){
    assert.equal((await f.call(route,undefined,partner,false)).status,401);
    assert.notEqual((await f.call(route)).status,200);
  }
  assert.ok(!f.history.some(([name])=>name==="admin-client"));
});
test("inactive and minor rejected",async()=>{
  for(const field of ["actif","age_verified"]){
    const f=fixture();f.data.profiles[0][field]=false;
    assert.equal((await f.call(base)).status,403);
    assert.ok(!f.history.some(([name])=>name==="admin-client"));
  }
});
test("receipt history is restricted to signed-in promoter and confirmed receipts",async()=>{
  const f=fixture("promoteur");
  f.data[table]=[id,other].map(promoteur_id=>({promoteur_id,statut:"confirme",numero_recu:"1"}));
  f.data[table].push({promoteur_id:id,statut:"en_attente",numero_recu:"2"});
  const r=await f.call(receipts);
  assert.equal(r.status,200);
  assert.deepEqual(r.body.recus.map(x=>x.promoteur_id),[id]);
});
test("no confirmation with stale revision, no proof or missing pharmacy",async()=>{
  const f=fixture();
  assert.equal((await f.call(base,{...decision,expected_updated_at:"old"})).status,409);
  assert.equal((await f.call(base,{...decision,preuve_verifiee:false})).status,400);
  f.data.pharmacies=[];
  assert.equal((await f.call(base,decision)).status,409);
  assert.ok(!f.history.some(([name])=>name==="admin_confirmer_reglement_promoteur"));
});
test("confirmation uses authenticated actor and denies repeat",async()=>{
  const f=fixture();
  assert.equal((await f.call(base)).body.items[0].promoteur_nom,"Léo");
  assert.equal((await f.call(base,{...decision,p_admin:other})).body.statut,"confirme");
  assert.equal((await f.call(base,decision)).status,409);
  assert.deepEqual(f.history.filter(([n])=>n==="admin_confirmer_reglement_promoteur"),
    [["admin_confirmer_reglement_promoteur",{p_reglement:partner,p_admin:id}]]);
});
test("rejection requires a reason",async()=>{
  const f=fixture();
  const reject={...decision,decision:"conteste",preuve_verifiee:false};
  assert.equal((await f.call(base,reject)).status,400);
  assert.equal((await f.call(base,{...reject,motif:"Référence absente"})).body.statut,"conteste");
});
test("configuration uses compare and set",async()=>{
  const f=fixture();
  const body={canal:"mtn_momo",beneficiaire:"Test",reference_destination:"123456",actif:true,instructions:"",expected_updated_at:null};
  assert.equal((await f.call(config,body)).body.updated_by,id);
  const before=(await f.call(config)).body.items[0];
  assert.equal((await f.call(config,{...body,actif:false,expected_updated_at:"stale"})).status,409);
  assert.equal((await f.call(config,{...body,actif:false,expected_updated_at:before.updated_at})).body.actif,false);
});
test("merchant scope requires selected partner, membership and active partner",async()=>{
  const f=fixture("prestations");
  assert.equal((await f.call(merchant)).status,200);
  assert.equal((await f.call(merchant,undefined,other)).status,403);
  f.data.partner_members[0].member_role="operator";
  assert.equal((await f.call(merchant)).status,403);
  f.data.partner_members[0].member_role="owner";
  f.data.partner_members[0].partners.status="inactive";
  assert.equal((await f.call(merchant)).status,403);
  f.rpc.naxa_active_role_partner=null;
  assert.equal((await f.call(merchant)).status,403);
});
test("merchant code and identity checked before rpc",async()=>{
  const f=fixture("prestations");
  const body={partner_id:partner,canal:"orange_money",merchant_name:"Test",merchant_phone:"+237690000000",
    merchant_code:"000123",is_active:true,p_actor_id:other};
  assert.equal((await f.call(merchant,{...body,merchant_code:"12"})).status,400);
  assert.equal((await f.call(merchant,{...body,partner_id:other})).status,400);
  assert.equal((await f.call(merchant,body)).status,200);
  const calls=f.history.filter(([name])=>name==="naxa_save_merchant_payment_destination");
  assert.equal(calls.length,1);assert.equal(calls[0][1].p_actor_id,id);
});
