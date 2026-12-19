const test=require("node:test"), assert=require("node:assert/strict"), fs=require("node:fs"),vm=require("node:vm"),{stripTypeScriptTypes}=require("node:module");
const source=stripTypeScriptTypes(fs.readFileSync("src/lib/favoris-client.ts","utf8")).replace(/^import .*;$/m,"").replace(/export /g,"");
function setup(){
 const memory=new Map(), rows=new Map(), writes=[];let user=null, listener;
 const window=new EventTarget();
 window.localStorage={getItem:k=>memory.get(k)??null,setItem:(k,v)=>memory.set(k,v)};
 const sb={auth:{getUser:async()=>({data:{user:user?{id:user}:null},error:null}), onAuthStateChange:f=>{listener=f}},
 from:()=>({select:()=>({eq:(_,id)=>({order:()=>({limit:async()=>({data:[...rows.values()].filter(r=>r.user_id===id)})})})}),upsert:async r=>{writes.push("add");rows.set(r.user_id+":"+r.produit_ref,r);return{}},delete:()=>({eq:(_,uid)=>({eq:async(_,id)=>{writes.push("remove");rows.delete(uid+":"+id);return {}}})})})};
 const api=vm.runInNewContext(source+"\n({lireFavoris,synchroniserFavorisCompte,basculerFavori,retirerFavori})",{window,CustomEvent,supabaseBrowser:()=>sb});
 return {api, memory, rows, writes, sign:(id)=>{user=id;listener?.(id?"SIGNED_IN":"SIGNED_OUT",id?{user:{id}}:null)}};
}
const med={id:"ref",nom:"Produit",dosage:"",photo_url:null,prix:10,pharmacie:"Office",demo:false};
test("une suppression Android ne ressuscite pas la copie Web",async()=>{
 const {api, rows,writes,sign}=setup();sign("A");
 await api.basculerFavori(med);
 assert.equal(api.lireFavoris().length,1);
 rows.delete("A:ref");
 assert.equal((await api.synchroniserFavorisCompte()).length,0);
 assert.deepEqual(writes,["add"]);
});
test("le legacy et les favoris invités ne sont pas importés dans les comptes",async()=>{
 const {api, memory,writes,sign}=setup();
 memory.set("naxa-favoris-v1",JSON.stringify([{...med,savedAt:0}]));
 assert.equal((await api.synchroniserFavorisCompte()).length,0);
 await api.basculerFavori(med);
 sign("A");assert.equal(api.lireFavoris().length,0);
 assert.equal((await api.synchroniserFavorisCompte()).length,0);
 await api.basculerFavori(med);
 sign("B");assert.equal(api.lireFavoris().length,0);
 assert.equal((await api.synchroniserFavorisCompte()).length,0);
 sign(null);assert.equal((await api.synchroniserFavorisCompte()).length,1);
 assert.deepEqual(writes,["add"]);
});
test("seul le produit demandé est supprimé",async()=>{
 const {api,rows,writes,sign}=setup();sign("A");
 await api.basculerFavori(med);
 await api.basculerFavori({...med,id:"other"});
 await api.retirerFavori(med.id);
 assert.equal(rows.has("A:ref"),false);
 assert.equal(rows.has("A:other"),true);
 assert.deepEqual(writes,["add","add","remove"]);
});

test("le coeur déjà périmé ne produit pas l’action inverse",async()=>{
 const {api,rows,writes,sign}=setup();sign("A");
 rows.set("A:ref",{user_id:"A",produit_ref:"ref",nom:"Produit"});
 assert.equal((await api.basculerFavori(med,true)).length,1);
 assert.deepEqual(writes,[]);
 rows.delete("A:ref");
 assert.equal((await api.basculerFavori(med,false)).length,0);
 assert.deepEqual(writes,[]);
});
