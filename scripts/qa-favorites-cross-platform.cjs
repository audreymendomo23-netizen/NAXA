const fs=require('node:fs'),vm=require('node:vm'),assert=require('node:assert/strict'),{stripTypeScriptTypes}=require('node:module');
const [base,uid,command,cache,id]=process.argv.slice(2);
const source=stripTypeScriptTypes(fs.readFileSync('src/lib/favoris-client.ts','utf8')).replace(/^import .*;$/m,'').replace(/export /g,'');
const window=new EventTarget(), memory=new Map(fs.existsSync(cache)?JSON.parse(fs.readFileSync(cache,'utf8')):[]);
window.localStorage={getItem:k=>memory.get(k)??null,setItem:(k,v)=>memory.set(k,v)};
async function send(method,params,body){
 try{
  const r=await fetch(base+'/rest/v1/favoris_client?'+new URLSearchParams(params),{method,headers:{Authorization:'Bearer '+uid,Prefer:'resolution=ignore-duplicates,return=minimal','Content-Type':'application/json'},body:body?JSON.stringify(body):undefined});
  return r.ok?{data:method==='GET'?await r.json():null,error:null}:{data:null,error:{message:'rejet '+r.status}};
 }catch(error){return {data:null,error};}
}
const sb={auth:{getUser:async()=>({data:{user:{id:uid}},error:null}),onAuthStateChange:()=>{}},
 from:table=>{assert.equal(table,'favoris_client');return {
  select:()=>({eq:(_,user)=>({order:()=>({limit:()=>send('GET',{user_id:'eq.'+user})})})}),
  upsert:row=>send('POST',{on_conflict:'user_id,produit_ref'},row),
  delete:()=>({eq:(_,user)=>({eq:(_,ref)=>send('DELETE',{user_id:'eq.'+user,produit_ref:'eq.'+ref})})})
 };}};
const api=vm.runInNewContext(source+'\n({lireFavoris,synchroniserFavorisCompte,basculerFavori})',{window,CustomEvent,supabaseBrowser:()=>sb});
(async()=>{
 const med={id,nom:'Produit synthétique',dosage:'100 mg',photo_url:null,prix:0,pharmacie:'',demo:false};
 if(command==='add')assert.equal((await api.basculerFavori(med,true)).filter(f=>f.id===id).length,1);
 else if(command==='absent')assert.equal((await api.synchroniserFavorisCompte()).filter(f=>f.id===id).length,0);
 else throw Error('unknown command');
 fs.writeFileSync(cache,JSON.stringify([...memory]));
})().catch(e=>{console.error(e);process.exitCode=1;});
