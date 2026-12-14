// Standalone local test with a loopback-only Supabase substitute. No external credentials.
const http=require("node:http"),assert=require("node:assert/strict"),{spawn}=require("node:child_process");
const {once}=require("node:events");
const id="aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa", partner="bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb";
const roles={admin:"admin",promoteur:"promoteur",prestations:"client"};
const mock=http.createServer((req,res)=>{
  const url=new URL(req.url,"http://127.0.0.1");
  const name=url.pathname.split("/").pop(),role=req.headers.authorization?.split(" ")[1];
  const privileged=req.headers.apikey==="local-fixture-only";
  const one=req.headers.accept?.includes("object");
  const site={id:partner,status:"active",partner_type:"professionnel_domicile"};
  const row={promoteur_id:id,id:partner,numero_recu:"TEST-01",statut:"confirme",montant:1500,
    canal:"mtn_momo",identifiant_paiement:"TEST",periode_du:"2026-12-01",periode_au:"2027-01-01",
    paye_le:"2026-12-01T08:00:00Z",confirme_le:"2026-12-01T09:00:00Z"};
  const sources={
    profiles:[{id,actif:true,age_verified:true,username:"fixture_finance",first_name:"Test",last_name:"Finance",phone:"+237600000001",date_of_birth:"1990-01-01",consent_accepted_at:"2026-01-01T00:00:00Z",role:privileged?"promoteur":roles[role]}],
    partner_members:[{partner_id:partner,member_role:"owner",partners:site}],
    exam_staff_assignments:[],promoteur_pharmacies:[{promoteur_id:id,pharmacie_id:partner}],
    pharmacies:[{id:partner,nom:"Officine test"}],
    abonnement_promoteur_reglements:url.searchParams.get("statut")==="eq.en_attente"?[]:[row],
    naxa_payment_destinations:[],naxa_merchant_payment_destinations:[{partner_id:partner,merchant_code:"000123",
      canal:"mtn_momo",merchant_name:"Test",merchant_phone:"+237690000000",is_active:true}]
  };
  let result;
  if(name==="user" && roles[role]) result={id,email:"fixture@example.invalid",email_confirmed_at:"2026-01-01T00:00:00Z",role:"authenticated",aud:"authenticated",app_metadata:{},user_metadata:{}};
  else if(name==="naxa_business_function") result=role;
  else if(name==="naxa_active_role_partner") result=role==="prestations"?partner:null;
  else if(sources[name]){
    if(name==="abonnement_promoteur_reglements"&&!privileged)throw Error("invalid client");
    result=one?sources[name][0]:sources[name];
    if (req.headers.prefer?.includes("count=exact")) res.setHeader("Content-Range","0-0/1");
  } else {res.statusCode=401;result={message:"denied"}}
  res.setHeader("Content-Type","application/json");res.end(JSON.stringify(result));
});
async function main(){
  mock.listen(0,"127.0.0.1");await once(mock,"listening");
  const free=http.createServer();free.listen(0,"127.0.0.1");await once(free,"listening");
  const port=free.address().port;free.close();await once(free,"close");
  const child=spawn(process.execPath,[require.resolve("next/dist/bin/next"),"dev","--webpack","-H","127.0.0.1","-p",String(port)],{
    env:{PATH:process.env.PATH,HOME:process.env.HOME,NEXT_TELEMETRY_DISABLED:"1",
      NEXT_PUBLIC_SUPABASE_URL:"http://127.0.0.1:"+mock.address().port,NEXT_PUBLIC_SUPABASE_ANON_KEY:"fixture",
      SUPABASE_SECRET_KEY:"local-fixture-only"},stdio:"inherit"
  });
  try{
    const root="http://127.0.0.1:"+port+"/api/";
    for(let i=0;i<80;i++){
      if(await fetch(root+"v1/auth/session").catch(()=>null))break;
      await new Promise(r=>setTimeout(r,250));
    }
    const checks=[
      ["v1/auth/session","prestations",r=>r.profile.activePartnerId===partner && r.profile.activeRole==="owner"],
      ["v1/partenaire/paiements?partner_id="+partner,"prestations",r=>r.destinations[0].merchant_code==="000123"],
      ["v1/admin/reglements","admin",r=>r.items[0].pharmacies[0]==="Officine test"],
      ["v1/admin/reglements/configuration","admin",r=>Array.isArray(r.items)],
      ["promoteur/paiements/recus","promoteur",r=>r.recus[0].numero_recu==="TEST-01" && r.promoteur_id===id]
    ];
    for(const [route,actor,verify] of checks){
      const res=await fetch(root+route,{headers:{authorization:"Bearer "+actor}});
      assert.equal(res.status,200,route);
      assert.ok(verify(await res.json()),route);
      if(actor!=="admin")continue;
      assert.equal((await fetch(root+route,{headers:{authorization:"Bearer promoteur"}})).status,403);
    }
    console.log("OK 5 authorized responses and 2 wrong-role denials");
  }finally{child.kill("SIGTERM");mock.close();}
}
main().catch(e=>{console.error(e);process.exitCode=1;mock.close()});
