// Isolated HTTP contract with synthetic bearer users and a loopback database substitute.
const assert=require("node:assert/strict"), http=require("node:http"), {spawn}=require("node:child_process"), {once}=require("node:events");
const here="aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa", foreign="bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb", importId="cccccccc-cccc-4ccc-8ccc-cccccccccccc";
const traces=[];
const csv="Numéro adhérent,Date début,Statut\nFICTIF-001,2026-01-01,actif";
const mock=http.createServer(async (req,res)=>{
  const end=new URL(req.url,"http://127.0.0.1").pathname.split("/").pop();
  const identity=req.headers.authorization?.split(" ")[1];
  let data;
  if(end==="user" && ["promoteur","responsable","comptable"].includes(identity)) {
    data={id:here,email:"synthetic@example.invalid",role:"authenticated",aud:"authenticated",app_metadata:{},user_metadata:{}};
  } else if(end==="naxa_business_function"){data=identity;}
  else if(end==="naxa_active_role_pharmacy"){data=here;}
  else if(end==="promoteur_pharmacies"){
    const query=new URL(req.url,"http://127.0.0.1").searchParams;
    const clientsMatch=query.get("pharmacie_id")==="eq."+here && query.get("promoteur_id")==="eq."+here && query.get("actif")==="eq.true";
    data=clientsMatch?[{pharmacie_id:here}]:[];
  }
  else if(end==="assurance_import_simuler_mode") {
    let raw="";
    for await (const chunk of req)raw+=chunk.toString();
    const record=JSON.parse(raw);
    traces.push(record);
    data={import_id:importId,statut:"simulee",mode_import:record.p_mode_import,total_lignes:1,correspondances:1,sans_correspondance:0,ambiguite:0,invalides:0,doublons:0};
  } else {res.statusCode=401;data={message:"denied"};}
  res.setHeader("content-type","application/json");res.end(JSON.stringify(data));
});
async function run(){
  mock.listen(0,"127.0.0.1");await once(mock,"listening");
  const free=http.createServer();free.listen(0,"127.0.0.1");await once(free,"listening");
  const port=free.address().port;free.close();await once(free,"close");
  const child=spawn(process.execPath,[require.resolve("next/dist/bin/next"),"dev","--webpack","-H","127.0.0.1","-p",String(port)],{
    env:{PATH:process.env.PATH,HOME:process.env.HOME,NEXT_TELEMETRY_DISABLED:"1",NEXT_PUBLIC_SUPABASE_URL:"http://127.0.0.1:"+mock.address().port,NEXT_PUBLIC_SUPABASE_ANON_KEY:"synthetic-only"},stdio:"inherit"
  });
  const root="http://127.0.0.1:"+port+"/api/v1/pharmacie/assurance/imports?pharmacie_id=";
  const send=(site,role,mode="delta",data=csv)=>fetch(root+site,{method:"POST",body:data,headers:{
    ...(role?{authorization:"Bearer "+role}:{}),"content-type":"application/octet-stream",
    "x-naxa-insurer":foreign,"x-naxa-source":encodeURIComponent("Bordereau fictif"),"x-naxa-filename":"membres.csv","x-naxa-import-mode":mode,
  }});
  try {
    for(let i=0;i<80;i++){
      if(await fetch(root+here).catch(()=>null))break;
      await new Promise(r=>setTimeout(r,250));
    }
    assert.equal((await send(here,null)).status,401);
    assert.equal((await send(here,"comptable")).status,403);
    assert.equal((await send(foreign,"responsable")).status,403);
    assert.equal((await send(foreign,"promoteur")).status,403);
    assert.equal((await send(here,"promoteur","unknown")).status,400);
    assert.equal((await send(here,"promoteur","delta","nom,invalide\nTEST,actif")).status,422);
    assert.equal(traces.length,0);
    for (const [role,mode] of [["promoteur","complet"],["responsable","delta"]]){
      const reply=await send(here,role,mode);
      assert.equal(reply.status,200,role);
      const body=await reply.json();
      assert.equal(body.statut,"simulee");
      assert.equal(body.correspondances,1);
      assert.equal(body.mode_import,mode);
      const request=traces.at(-1);
      assert.equal(request.p_pharmacie,here);
      assert.equal(request.p_assureur,foreign);
      assert.equal(request.p_reference_source,"Bordereau fictif");
      assert.match(request.p_sha256,/^[a-f0-9]{64}$/);
      assert.deepEqual(request.p_lignes,[{numero_adherent:"FICTIF-001",numero_police:"",beneficiaire_nom:"",date_debut:"2026-01-01",date_fin:"",statut:"actif"}]);
    }
    console.log("PASS insurance roster simulation, scope and roles");
  }finally{child.kill("SIGTERM");mock.close();}
}
run().catch(e=>{console.error(e);process.exitCode=1;mock.close()});
