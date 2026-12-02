"use strict";
// Real inventory lifecycle on the already provisioned, hidden NAXA Replay
// credit pharmacy. No admin writes; no fake data beyond the named E2E records.
// Keep the resulting closed/cancelled inventory audit records.
const assert=require("node:assert/strict"),fs=require("node:fs"),{randomUUID}=require("node:crypto");
const origin="https://pwfftcsjyeibxxqhwysw.supabase.co";
const pharmacy="1a4f1ce5-cccf-477e-9a5b-474c8c9fc713";
const uuid=/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
const env=process.env, anon=env.NAXA_STORAGE_E2E_ANON_KEY, admin=env.NAXA_STORAGE_E2E_ADMIN_KEY;
const product=env.NAXA_STORAGE_E2E_CREDIT_PRODUCT_ID, expectedStock=env.NAXA_STORAGE_E2E_CREDIT_CASHIER_USER_ID;
assert.equal(env.NAXA_STORAGE_E2E_URL,origin,"Replay only");
assert.equal(env.NAXA_STORAGE_E2E_CREDIT_PHARMACY_ID,pharmacy,"unexpected fixture pharmacy");
assert.ok(anon&&admin&&uuid.test(product||"")&&uuid.test(expectedStock||""),"provisioned fixture required");
const refs=["NAXA-E2E-B2-COUNT-"+randomUUID(),"NAXA-E2E-B2-CANCEL-"+randomUUID(),"NAXA-E2E-B2-DELTA-"+randomUUID(),"NAXA-E2E-B2-RESTORE-"+randomUUID()];
const sessions=[];
let stock,client,baseline,mutationStarted=false,cleanupUnsafe=false,failed=false,deltaAttempted=false;
async function call(path,{method="GET",body,token,key=anon}={}){
 const headers={apikey:key,"Content-Type":"application/json"};
 if(token)headers.Authorization="Bearer "+token;
 else if(!key.startsWith("sb_secret_")&&!key.startsWith("sb_publishable_"))headers.Authorization="Bearer "+key;
 const res=await fetch(origin+path,{method,headers,redirect:"error",signal:AbortSignal.timeout(30000),...(body!==undefined?{body:JSON.stringify(body)}:{})});
 const raw=await res.text();let data=null;try{data=raw?JSON.parse(raw):null;}catch{}
 return {status:res.status,ok:res.ok,data};
}
async function login(email,file){
 assert.ok(file&&fs.existsSync(file),"missing E2E credential file");
 const x=await call("/auth/v1/token?grant_type=password",{method:"POST",body:{email,password:fs.readFileSync(file,"utf8")}});
 assert.ok(x.ok&&x.data?.access_token&&uuid.test(x.data?.user?.id||""),"fixture login HTTP "+x.status);
 const s={token:x.data.access_token,id:x.data.user.id};sessions.push(s);return s;
}
const rpc=(s,name,body={})=>call("/rest/v1/rpc/"+name,{method:"POST",token:s.token,body});
async function success(s,name,body){const x=await rpc(s,name,body);assert.ok(x.ok,name+" HTTP "+x.status+" code="+String(x.data?.code??"").replace(/[^A-Z0-9]/g,"").slice(0,10));return x.data;}
async function read(s,path,key=anon){const x=await call("/rest/v1/"+path,{token:s?.token,key});assert.ok(x.ok&&Array.isArray(x.data),"fixture read HTTP "+x.status);return x.data;}
function denied(x,pattern){assert.ok([400,401,403].includes(x.status)&&!x.ok&&(x.data?.code==="42501"||pattern.test(String(x.data?.message??""))),"expected explicit business denial HTTP "+x.status);}
const scope="pharmacie_id=eq."+pharmacy;
const productScope=scope+"&produit_id=eq."+product;
async function quantity(){const rows=await read(stock,"stocks?select=quantite,produit_id&"+productScope);assert.equal(rows.length,1);const q=Number(rows[0].quantite);assert.ok(Number.isSafeInteger(q)&&q>=0);return q;}
async function ownInventory(ref){
 const rows=await read(stock,"inventaires?select=id,statut,reference,created_by&"+scope+"&created_by=eq."+stock.id+"&reference=eq."+encodeURIComponent(ref));
 assert.ok(rows.length<=1,"ambiguous inventory reference");return rows[0]??null;
}
async function start(ref){
 mutationStarted=true;
 const id=await success(stock,"gestionnaire_stock_inventaire_demarrer",{p_pharmacie:pharmacy,p_type:"cible",p_reference:ref});
 assert.match(String(id),uuid);
 const row=await ownInventory(ref);assert.equal(row?.id,id);assert.equal(row?.statut,"en_cours");return id;
}
async function countTo(ref,target,expected){
 const id=await start(ref);assert.equal(await success(stock,"gestionnaire_stock_inventaire_ajouter_produit",{p_inventaire:id,p_produit:product}),1);
 const lines=await read(stock,"inventaire_lignes?select=id,produit_id,lot_id,quantite_theorique,quantite_comptee,cout_unitaire,valeur_theorique&inventaire_id=eq."+id);
 assert.equal(lines.length,1);const line=lines[0];assert.equal(line.produit_id,product);assert.equal(line.lot_id,null);assert.equal(Number(line.quantite_theorique),expected);
 assert.equal(await success(stock,"gestionnaire_stock_inventaire_compter",{p_ligne:line.id,p_quantite:target}),true);
 await success(stock,"inventaire_cloturer",{p_inventaire:id});
 assert.equal((await ownInventory(ref))?.statut,"cloture");assert.equal(await quantity(),target);
 const adjustments=await read(stock,"inventaire_ajustements?select=ligne_id,ecart&inventaire_id=eq."+id);assert.equal(adjustments.length,1);assert.equal(adjustments[0].ligne_id,line.id);assert.equal(Number(adjustments[0].ecart),target-expected);
 const closed=await read(stock,"inventaire_lignes?select=cout_unitaire,valeur_theorique,valeur_comptee&id=eq."+line.id);
 assert.equal(closed.length,1);return closed[0];
}
async function main(){
 const ph=await read(null,"pharmacies?select=id,actif,archivee_le,visible_recherche,est_demo&id=eq."+pharmacy,admin);
 assert.equal(ph.length,1);assert.equal(ph[0].actif,true);assert.equal(ph[0].archivee_le,null);assert.equal(ph[0].visible_recherche,false);assert.equal(ph[0].est_demo,false);
 stock=await login("naxa.e2e.expiry-stock@example.invalid",env.NAXA_STORAGE_E2E_EXPIRY_STOCK_PASSWORD_FILE);
 client=await login("naxa.e2e.client-acheteur@example.invalid",env.NAXA_STORAGE_E2E_CLIENT_PASSWORD_FILE);
 assert.equal(stock.id,expectedStock);assert.equal(await success(stock,"naxa_select_active_role",{p_role_code:"gestionnaire_stock",p_pharmacie_id:pharmacy}),true);
 assert.equal(await success(stock,"naxa_business_function"),"gestionnaire_stock");assert.equal(await success(stock,"naxa_active_role_pharmacy"),pharmacy);
 assert.equal(await success(client,"naxa_business_function"),"client");
 const products=await read(stock,"produits?select=id,nom&id=eq."+product);assert.equal(products.length,1);assert.equal(products[0].nom,"NAXA E2E — Produit crédit comptoir");
 const lots=await read(stock,"stocks_lots?select=id&"+productScope);assert.equal(lots.length,0,"fixture expected without lots");
 const open=await read(stock,"inventaires?select=id&"+scope+"&statut=in.(brouillon,en_cours)");assert.equal(open.length,0,"existing inventory must never be touched");
 baseline=await quantity();assert.equal(baseline,4,"credit fixture quantity before qualification");
 const id=await start(refs[0]);assert.equal(await success(stock,"gestionnaire_stock_inventaire_ajouter_produit",{p_inventaire:id,p_produit:product}),1);
 const lines=await read(stock,"inventaire_lignes?select=id,produit_id,lot_id,quantite_theorique,quantite_comptee&inventaire_id=eq."+id);
 assert.equal(lines.length,1);assert.equal(lines[0].produit_id,product);assert.equal(lines[0].lot_id,null);assert.equal(Number(lines[0].quantite_theorique),baseline);assert.equal(lines[0].quantite_comptee,null);
 denied(await rpc(stock,"gestionnaire_stock_inventaire_ajouter_produit",{p_inventaire:id,p_produit:product}),/déjà présente|duplicate/i);
 denied(await rpc(stock,"inventaire_cloturer",{p_inventaire:id}),/comptées|comptage/i);
 denied(await rpc(client,"gestionnaire_stock_inventaire_compter",{p_ligne:lines[0].id,p_quantite:baseline}),/hors périmètre|non autoris|accès refus|permission denied/i);
 const before=await read(stock,"inventaire_lignes?select=quantite_comptee&id=eq."+lines[0].id);assert.equal(before[0]?.quantite_comptee,null);
 assert.equal(await success(stock,"gestionnaire_stock_inventaire_compter",{p_ligne:lines[0].id,p_quantite:baseline}),true);
 await success(stock,"inventaire_cloturer",{p_inventaire:id});assert.equal((await ownInventory(refs[0]))?.statut,"cloture");
 const adjustments=await read(stock,"inventaire_ajustements?select=ligne_id,quantite_theorique,quantite_comptee,ecart&inventaire_id=eq."+id);
 assert.equal(adjustments.length,1);assert.equal(adjustments[0].ligne_id,lines[0].id);assert.equal(Number(adjustments[0].ecart),0);assert.equal(await quantity(),baseline);
 console.log("B2_INVENTORY_COUNT_CLOSE PASS — stock unchanged, one audited adjustment, unauthorized count and incomplete closure denied");
 const cancelled=await start(refs[1]);assert.equal(await success(stock,"gestionnaire_stock_inventaire_annuler",{p_inventaire:cancelled}),true);assert.equal((await ownInventory(refs[1]))?.statut,"annule");
 assert.equal(await quantity(),baseline);
 console.log("B2_INVENTORY_CANCEL PASS — no stock movement");
 const costs=await read(null,"stocks_couts?select=cout_unitaire&"+productScope,admin);assert.equal(costs.length,1);assert.equal(Number(costs[0].cout_unitaire),500);
 deltaAttempted=true;
 const down=await countTo(refs[2],baseline-1,baseline);
 const up=await countTo(refs[3],baseline,baseline-1);
 console.log("B2_INVENTORY_NONZERO_DELTA PASS — two opposing real adjustments; original quantity restored");
 for(const [row,q,t] of [[down,baseline,baseline-1],[up,baseline-1,baseline]]){assert.equal(Number(row.cout_unitaire),500,"inventory must freeze source purchase cost");assert.equal(Number(row.valeur_theorique),q*500);assert.equal(Number(row.valeur_comptee),t*500);}
 console.log("B2_INVENTORY_VALUATION PASS — exact frozen purchase cost and values");
}
(async()=>{
 try{await main();}catch(e){failed=true;console.error("B2_INVENTORY FAIL — "+String(e.message).split("\n")[0].slice(0,200));}
 finally{
  if(mutationStarted){
   try{
    for(const ref of refs){const row=await ownInventory(ref);if(row&&["brouillon","en_cours"].includes(row.statut)){assert.equal(await success(stock,"gestionnaire_stock_inventaire_annuler",{p_inventaire:row.id}),true);assert.equal((await ownInventory(ref))?.statut,"annule");}}
    const current=await quantity();
    if(deltaAttempted&&current===baseline-1&&!await ownInventory(refs[3])){await countTo(refs[3],baseline,current);}
    assert.equal(await quantity(),baseline,"stock drift");
    const open=await read(stock,"inventaires?select=id&"+scope+"&statut=in.(brouillon,en_cours)");assert.equal(open.length,0,"inventory left open");
    console.log("B2_INVENTORY_CLEANUP PASS — only named fixtures closed/cancelled, stock unchanged; audit retained");
   }catch(e){cleanupUnsafe=true;console.error("B2_INVENTORY_CLEANUP FAIL — downstream stock mutation prohibited");}
  }
  for(const session of sessions){try{const x=await call("/auth/v1/logout?scope=local",{method:"POST",token:session.token});if(!x.ok)failed=true;}catch{failed=true;}}
  process.exitCode=cleanupUnsafe?2:failed?1:0;
 }
})().catch(()=>{console.error("B2_INVENTORY unexpected failure");process.exitCode=2;});
