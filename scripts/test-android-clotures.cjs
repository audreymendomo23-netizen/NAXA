const {test} = require('node:test');
const assert = require('node:assert/strict');
const ts = require('typescript');
const path = 'src/app/api/v1/pharmacie/comptable/clotures/route.ts';
const source = require('fs').readFileSync(path,'utf8');
const office='bd744fac-9a40-47c4-b2a2-c2eb76cfc041';
const periode='922a3402-6e84-466c-a9ef-d42690885492';
const compiled = ts.transpileModule(source,{compilerOptions:{module:ts.ModuleKind.CommonJS,target:ts.ScriptTarget.ES2022}}).outputText;
async function run(fields,opts={}) {
  const calls=[];
  const sb={
    from(){return this},select(){return this},
    eq(k,v){assert.equal(k,'id');assert.equal(v,'user');return this},
    single:async()=>({data:{actif:!opts.inactive,pharmacie_id:office}}),
    rpc:async(name,args)=>{
      if(name==='naxa_business_function') return {data:opts.wrongRole?'caisse':'comptable'};
      if(name==='naxa_active_role_pharmacy') return {data:opts.wrongOffice?'other':office};
      if(name==='compta_scope_autorise') return {data:!opts.out};
      assert.equal(name,'naxa_can');
      assert.equal(args.p_privilege,'MANAGE_ACCOUNTING');
      assert.equal(args.p_pharmacie,office);
      return {data:!opts.deny};
    }
  };
  const mocks={
    'next/server':{NextResponse:Response},
    '@/lib/supabase/bearer-auth':{authenticateSupabaseBearer:async()=>opts.missing?{ok:false,code:'AUTH_REQUIRED',status:401}:{ok:true,user:{id:'user'},supabase:sb}},
    '@/lib/supabase/server':{supabaseAdmin:()=>({rpc:async(name,args)=>{calls.push({name,args});return {error:opts.fail};}})}
  };
  const api={};
  new Function('exports','require',compiled)(api,key=>mocks[key]);
  const response=await api.POST(new Request('https://example.invalid',{method:'POST',body:new URLSearchParams({pharmacie_id:office,periode,...fields})}));
  assert.equal(response.headers.get('cache-control'),'no-store');
  return {status:response.status,result:(await response.json()).result,calls};
}
test('accès refusé avant mutation',async()=>{
  for(const opts of [{missing:true},{inactive:true},{deny:true},{wrongRole:true},{wrongOffice:true},{out:true},{}]){
    const r=await run({action:'cloturer',pharmacie_id: Object.keys(opts).length?office:'autre'},opts);
    assert.equal(r.status,opts.missing?401:403); assert.equal(r.calls.length,0);
  }
});
test('contrôle des paramètres',async()=>{
  for(const fields of [{action:'ouvrir',date_debut:'2026-02-30',date_fin:'2026-03-31'},{action:'controle',controle_code:'autre',statut:'valide'},{action:'cloturer',periode:'invalide'},{action:'autre'},{action:'controle',controle_code:'stock',statut:'valide'},{action:'controle',controle_code:'stock',statut:'non_applicable'}]){
    const r=await run(fields);assert.equal(r.status,400);assert.equal(r.calls.length,0);
  }
});
test('ouverture, contrôle et clôture avec acteur imposé',async()=>{
  for(const [fields,expected,rpc] of [
    [{action:'ouvrir',date_debut:'2026-01-01',date_fin:'2026-12-31'},'periode_ouverte','compta_ouvrir_periode'],
    [{action:'controle',controle_code:'stock',statut:'valide',reference_preuve:'Dossier'},'controle_enregistre','compta_enregistrer_controle_cloture'],
    [{action:'cloturer'},'periode_cloturee','compta_cloturer_periode']]){
    const r=await run({...fields,p_acteur:'ignored'});assert.equal(r.status,200);assert.equal(r.result,expected);assert.equal(r.calls.length,1);
    assert.equal(r.calls[0].name,rpc);assert.equal(r.calls[0].args.p_acteur,'user');assert.equal(r.calls[0].args.p_pharmacie,office);
  }
});
test('refus serveur sans rejeu',async()=>{
  const r=await run({action:'cloturer'},{fail:true});assert.equal(r.status,409);assert.equal(r.calls.length,1);
});
