const {test} = require('node:test');
const assert = require('node:assert/strict');
const ts = require('typescript');
const fs = require('node:fs');
const http = require('node:http');
const office = 'bd744fac-9a40-47c4-b2a2-c2eb76cfc041';
const other = 'dc758faa-ad90-48a1-b2b7-6f163953ae01';
const period = '922a3402-6e84-466c-a9ef-d42690885492';
const webPath = '/api/pharmacie/comptable/clotures';
const appPath = '/api/v1/pharmacie/comptable/clotures';
test('Web et Android partagent une période, une preuve et des refus, sur HTTP local', async () => {
  const ledger = {status:null, proof:null, audit:[]};
  const admin = {rpc:async(name,args)=>{
    assert.equal(args.p_pharmacie,office);
    assert.equal(args.p_acteur,'comptable-fixture');
    if(name === 'compta_ouvrir_periode') {
      assert.equal(args.p_date_debut,'2026-01-01'); ledger.status='ouverte';
    } else if(name === 'compta_enregistrer_controle_cloture') {
      assert.equal(args.p_periode,period);
      assert.equal(args.p_controle_code,'stock'); ledger.proof=args.p_reference_preuve;
    } else if(name === 'compta_cloturer_periode') {
      assert.equal(args.p_periode,period);
      if(!ledger.proof) return {error:{message:'contrôle requis'}};
      ledger.status='cloturee';
    } else assert.fail(name);
    ledger.audit.push(name);
    return {};
  }};
  function actor(identity) {
    return {
      auth:{getUser:async()=>({data:{user:identity==='anon'?null:{id:identity+'-fixture'}}})},
      from(){return this}, select(){return this}, eq(){return this},
      single:async()=>({data:{actif:identity!=='inactive',pharmacie_id:identity==='mismatch'?other:office}}),
      rpc:async(name,args)=>{
        if(name==='naxa_business_function') return {data:identity==='cashier'?'caisse':'comptable'};
        if(name==='naxa_active_role_pharmacy') return {data:office};
        if(name==='compta_scope_autorise') {
          assert.equal(args.p_pharmacie,office); return {data:identity!=='out'};
        }
        assert.equal(name,'naxa_can'); assert.equal(args.p_pharmacie,office);
        assert.equal(args.p_privilege,'MANAGE_ACCOUNTING');
        return {data:identity!=='revoked'};
      }
    };
  }
  function handler(path,identity) {
    const sb=actor(identity);
    const mocks={
      'next/server':{NextResponse:Response},
      '@/lib/supabase/bearer-auth':{authenticateSupabaseBearer:async()=>identity==='anon'
        ?{ok:false,code:'AUTH_REQUIRED',status:401}:{ok:true,user:{id:identity+'-fixture'},supabase:sb}},
      '@/lib/supabase/server':{supabaseServer:()=>sb,supabaseAdmin:()=>admin}
    };
    const source=fs.readFileSync('src/app'+path+'/route.ts','utf8');
    const code=ts.transpileModule(source,{compilerOptions:{module:ts.ModuleKind.CommonJS,target:ts.ScriptTarget.ES2022}}).outputText;
    const api={};new Function('exports','require',code)(api,key=>mocks[key]);return api.POST;
  }
  let serverError;
  const server=http.createServer(async(req,res)=>{
    try {
      const body=[];for await(const buf of req) body.push(buf);
      const identity=(req.url===webPath?req.headers.cookie?.replace(/^fixture=/,''):req.headers.authorization?.replace(/^Bearer /,''))||'anon';
      const request=new Request('http://127.0.0.1'+req.url,{method:'POST',headers:req.headers,body:Buffer.concat(body)});
      const response=await handler(req.url,identity)(request);
      res.writeHead(response.status,Object.fromEntries(response.headers));
      res.end(await response.text());
    } catch(error) {serverError=error; res.writeHead(500).end();}
  });
  await new Promise(resolve=>server.listen(0,'127.0.0.1',resolve));
  async function send(path,identity,fields,responseResult,responseStatus) {
    const headers=path===webPath?{cookie:'fixture='+identity}:{authorization:'Bearer '+identity};
    const response=await fetch('http://127.0.0.1:'+server.address().port+path,{
      method:'POST',headers,redirect:'manual',
      body:new URLSearchParams({pharmacie_id:office,periode:period,...fields})
    });
    if(serverError) throw serverError;
    assert.equal(response.status,path===webPath?303:responseStatus);
    if(path===webPath) assert.equal(new URL(response.headers.get('location')).searchParams.get('result'),responseResult);
    else {assert.equal((await response.json()).result,responseResult);assert.equal(response.headers.get('cache-control'),'no-store');}
  }
  try {
    for(const path of [webPath,appPath]) {
      for(const id of ['cashier','inactive','revoked','out','mismatch']) await send(path,id,{action:'cloturer'},'acces_refuse',403);
      await send(path,'comptable',{action:'cloturer',pharmacie_id:other},'acces_refuse',403);
      await send(path,'comptable',{action:'controle',controle_code:'stock',statut:'valide'},'preuve_invalide',400);
    }
    assert.deepEqual(ledger.audit,[]);
    await send(webPath,'comptable',{action:'ouvrir',date_debut:'2026-01-01',date_fin:'2026-01-31'},'periode_ouverte',200);
    await send(appPath,'comptable',{action:'cloturer'},'cloture_refusee',409);
    assert.equal(ledger.status,'ouverte');
    await send(appPath,'comptable',{action:'controle',controle_code:'stock',statut:'valide',reference_preuve:'contrôle fictif'},'controle_enregistre',200);
    await send(webPath,'comptable',{action:'cloturer'},'periode_cloturee',200);
    assert.equal(ledger.status,'cloturee');
    assert.deepEqual(ledger.audit,['compta_ouvrir_periode','compta_enregistrer_controle_cloture','compta_cloturer_periode']);
  } finally {await new Promise(resolve=>server.close(resolve));}
});
