// Standalone local test with a loopback-only Supabase substitute. No external credentials.
const http=require("node:http"),assert=require("node:assert/strict"),{spawn}=require("node:child_process");
const {once}=require("node:events");
const id="aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa", partner="bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb";
const roles={admin:"admin",promoteur:"promoteur",prestations:"client",comptable:"comptable",inactive:"comptable",no_scope:"comptable",no_office:"comptable"};
let exportReads=0;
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
    profiles:[{id,actif:role!=="inactive",age_verified:true,username:"fixture_finance",first_name:"Test",last_name:"Finance",phone:"+237600000001",date_of_birth:"1990-01-01",consent_accepted_at:"2026-01-01T00:00:00Z",role:privileged?"promoteur":roles[role]}],
    partner_members:[{partner_id:partner,member_role:"owner",partners:site}],
    exam_staff_assignments:[],promoteur_pharmacies:[{promoteur_id:id,pharmacie_id:partner}],
    pharmacies:[{id:partner,nom:"Officine test"}],
    ventes:[{numero_vente:"RECETTE-001",statut:"payee",total_net:1500}],
    abonnement_promoteur_reglements:url.searchParams.get("statut")==="eq.en_attente"?[]:[row],
    naxa_payment_destinations:[],naxa_merchant_payment_destinations:[{partner_id:partner,merchant_code:"000123",
      canal:"mtn_momo",merchant_name:"Test",merchant_phone:"+237690000000",is_active:true}]
  };
  let result;
  if(name==="user" && roles[role]) result={id,email:"fixture@example.invalid",email_confirmed_at:"2026-01-01T00:00:00Z",role:"authenticated",aud:"authenticated",app_metadata:{},user_metadata:{}};
  else if(name==="naxa_business_function") result=roles[role];
  else if(name==="naxa_active_role_pharmacy") result=role==="no_office"?null:partner;
  else if(name==="compta_scope_autorise") result=role==="comptable";
  else if(name==="compta_auditer" && privileged) result=true;
  else if(name==="naxa_active_role_partner") result=role==="prestations"?partner:null;
  else if(sources[name]){
    if(name==="ventes") exportReads++;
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
    const route=root+"v1/pharmacie/comptable/exports";
    const qs="?pharmacie_id="+partner+"&type=ventes&debut=2026-12-01&fin=2026-12-19";
    const auth={headers:{authorization:"Bearer comptable"}};
    assert.equal((await fetch(route+qs)).status,401);
    assert.equal((await fetch(route+qs,{headers:{authorization:"Bearer promoteur"}})).status,403);
    assert.equal((await fetch(route+qs.replace(partner,id),auth)).status,403);
    assert.equal((await fetch(route+qs.replace("ventes","bilan"),auth)).status,409);
    assert.equal((await fetch(route+qs.replace("2026-12-19","2026-11-30"),auth)).status,400);
    // A synthetic session cookie (no real user); @supabase/ssr receives it and
    // runs the same getUser verification as the Web route under test.
    const cookie=token=>"sb-127-auth-token=base64-"+Buffer.from(JSON.stringify({
      access_token:token,refresh_token:"unused-fixture",expires_at:Math.floor(Date.now()/1000)+3600
    })).toString("base64url");
    const web=root+"pharmacie/comptable/exports";
    const before=exportReads;
    assert.equal((await fetch(web+qs,{headers:{authorization:"Bearer comptable"}})).status,401,"Web must not fall back to a bearer");
    assert.equal((await fetch(route+qs,{headers:{cookie:cookie("comptable")}})).status,401,"native must not fall back to a cookie");
    for(const role of ["promoteur","inactive","no_scope","no_office"]){
      assert.equal((await fetch(web+qs,{headers:{cookie:cookie(role)}})).status,403,role+":cookie");
      assert.equal((await fetch(route+qs,{headers:{authorization:"Bearer "+role}})).status,403,role+":bearer");
    }
    assert.equal(exportReads,before,"denied export must not read sales");
    const cookieExport=await fetch(web+qs+"&format=csv",{headers:{cookie:cookie("comptable")}});
    const nativeExport=await fetch(route+qs+"&format=csv",auth);
    assert.equal(cookieExport.status,200);
    assert.equal(nativeExport.status,200);
    const stableCsv=body=>body.split(/\r?\n/).filter(line=>!/Généré le/.test(line)).join("\n");
    assert.equal(stableCsv(await cookieExport.text()),stableCsv(await nativeExport.text()));
    const crypto=require("node:crypto");
    for(const [format,mime,magic] of [["csv","text/csv","RECETTE-001"],["xlsx","application/vnd.openxmlformats-officedocument.spreadsheetml.sheet","PK"],["pdf","application/pdf","%PDF-1.4"]]){
      const res=await fetch(route+qs+"&format="+format,auth);
      assert.equal(res.status,200,format);
      assert.equal(res.headers.get("content-type").split(";")[0],mime);
      assert.match(res.headers.get("content-disposition"), new RegExp(format+'"$'));
      assert.equal(res.headers.get("cache-control"),"private, no-store");
      const bytes=Buffer.from(await res.arrayBuffer());
      assert.ok(bytes.includes(magic),format);
      assert.equal(res.headers.get("x-naxa-export-sha256"),crypto.createHash("sha256").update(bytes).digest("hex"));
    }
    console.log("PASS accounting export formats and fail-closed access");
  }finally{child.kill("SIGTERM");mock.close();}
}
main().catch(e=>{console.error(e);process.exitCode=1;mock.close()});
