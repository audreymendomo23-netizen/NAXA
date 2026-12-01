"use strict";
const assert=require("node:assert/strict");
const fs=require("node:fs");
const {chromium}=require("playwright");
const {readAccessTokenFromCookies}=require("./read-ssr-access-token.cjs");
const origin="http://127.0.0.1:3000", replay="https://pwfftcsjyeibxxqhwysw.supabase.co";
assert.equal(process.env.NAXA_STORAGE_E2E_URL,replay);
const results=new Map();
const targeted=process.argv.includes("--remaining")||process.argv.includes("--last-two");
const targetIds=process.argv.includes("--last-two")?[7,9]:[1,6,7,8,9];
async function runUnit(n,label,fn){
 try{await fn();results.set(n,"PASS");console.log("B1_APP "+n+" PASS — "+label);}
 catch(e){results.set(n,"FAIL");console.error("B1_APP "+n+" FAIL — "+label+" — "+String(e.message).split("\n")[0].slice(0,220));}
}
async function route(page,path,heading){
 const response=await page.goto(origin+path,{waitUntil:"domcontentloaded",timeout:45000});
 assert.ok(response&&response.ok(),"document HTTP "+response?.status());
 assert.equal(new URL(page.url()).pathname,path,"unexpected redirect to "+new URL(page.url()).pathname);
 if(heading)await page.getByRole("heading",{name:heading,exact:true}).first().waitFor({state:"visible",timeout:20000});
}
async function login(ctx,role,username,space){
 const file=process.env["NAXA_STORAGE_E2E_"+role+"_PASSWORD_FILE"];
 assert.ok(file&&fs.existsSync(file),"fixture password file unavailable for "+role);
 const password=fs.readFileSync(file,"utf8");assert.ok(password);
 const res=await ctx.request.post(origin+"/api/auth/login",{data:{username,password,remember:false,espace:space},timeout:45000});
 assert.ok(res.ok(),"login HTTP "+res.status()+" for "+role);
}
const groups=[
 {role:"CLIENT",username:"naxa_e2e_acheteur",space:"client",mobile:true,units:[
 [1,"profil et session",async p=>{await route(p,"/client/profil");await p.getByRole("button",{name:"Modifier mes informations"}).click();const dialog=p.getByRole("dialog",{name:"Modifier mes informations",exact:true});await dialog.getByRole("heading",{name:"Modifier mes informations",exact:true}).waitFor();await dialog.getByRole("button",{name:"Annuler",exact:true}).click();await dialog.waitFor({state:"hidden"});await p.reload();await p.getByRole("button",{name:"Modifier mes informations"}).waitFor();}],
 [5,"notifications internes",async p=>{await route(p,"/notifications","Notifications");await p.getByText(/\d+ non lue\(s\)/).first().waitFor();}],
 [7,"reçus : historique et rendu imprimable si fixture disponible",async p=>{
   let stage="history",popup;
   try {
    await route(p,"/client/historique","Historique");
    let fixture;
    if(targeted){
     fixture=JSON.parse(fs.readFileSync(process.env.RUNNER_TEMP+"/naxa-b1-receipt.json","utf8"));
     await p.locator("#history-search").fill(fixture.reservationId.slice(0,8));
    }
    stage="receipt-button";
    const button=p.getByRole("button",{name:"Télécharger le récapitulatif numérique",exact:true}).first();
    await button.waitFor({timeout:15000});
    console.log("B1_RECEIPT_BUTTON_PASS");
    stage="popup-open";
    await p.context().addInitScript(()=>{window.print=()=>{};});
    const popupPromise=p.waitForEvent("popup",{timeout:15000});
    await button.click();
    popup=await popupPromise;
    stage="popup-heading";
    await popup.getByRole("heading",{name:"NAXA · Récapitulatif numérique d’achat",exact:true}).waitFor({timeout:15000});
    console.log("B1_RECEIPT_HEADING_PASS");
    if(fixture){
     stage="purchase-reference";
     const field=popup.locator(".meta > div").filter({has:popup.getByText("Référence achat",{exact:true})});
     assert.equal(await field.count(),1,"purchase reference field must be unique");
     assert.ok((await field.innerText()).includes(fixture.reservationId.toUpperCase()),"rendered purchase reference does not match the fixture");
     console.log("B1_RECEIPT_REFERENCE_PASS");
    }
    stage="printable-document";
    await popup.getByRole("button",{name:"Imprimer / Enregistrer en PDF",exact:true}).waitFor({timeout:15000});
    const pdf=await popup.pdf({format:"A4",printBackground:true});
    assert.equal(pdf.subarray(0,4).toString(),"%PDF","Chromium did not render a PDF");
    assert.ok(pdf.length>1000,"printable receipt PDF empty");
    console.log("B1_RECEIPT_PRINTABLE_PDF_PASS");
   } catch(e){throw Error("receipt stage="+stage+" — "+String(e.message).split("\n")[0]);}
   finally{if(popup)await popup.close();}
 }],
 [10,"historique et recherche",async p=>{await route(p,"/client/historique","Historique");await p.locator("#history-search").fill("B1-e2e-inexistant");assert.equal(await p.locator("#history-search").inputValue(),"B1-e2e-inexistant");await p.locator("#history-search").clear();}],
 [15,"messagerie et recherche",async p=>{await route(p,"/client/messages","Mes messages");await p.getByPlaceholder("Rechercher une pharmacie ou un message…").fill("B1-e2e-inexistant");await p.getByPlaceholder("Rechercher une pharmacie ou un message…").clear();}]
 ]},
 {role:"PROMOTEUR",username:"naxa_e2e_promoteur",space:"pharmacie",units:[
 [3,"invitations et révocations : écran autorisé",async p=>{await route(p,"/pharmacie/affectations","Affectations professionnelles");await p.getByRole("heading",{name:"Accorder une fonction"}).waitFor();await p.getByRole("heading",{name:"Affectations accordées par vous"}).waitFor();}]
 ]},
 {role:"COMPTABLE",username:"naxa_e2e_comptable",space:"pharmacie",units:[
 [6,"documents autorisés et périmètre",async p=>{await route(p,"/pharmacie/comptable/documents","Documents autorisés");await p.getByRole("heading",{name:"Rapports disponibles"}).waitFor();await p.getByRole("heading",{name:"Reçus d’abonnement NAXA"}).waitFor();}],
 [8,"export PDF et Excel réel",async p=>{await route(p,"/pharmacie/comptable/rapports-exports","Rapports & exports");for(const [label,magic] of [["PDF","%PDF"],["Excel","PK"]]){const href=await p.getByRole("link",{name:label,exact:true}).first().getAttribute("href");assert.ok(href);const u=new URL(href,origin);assert.equal(u.origin,origin);const r=await p.context().request.get(u.href,{timeout:45000});assert.ok(r.ok(),label+" HTTP "+r.status());assert.ok((await r.body()).subarray(0,magic.length).toString()===magic,label+" invalid binary signature");}}]
 ]},
 {role:"ADMIN",username:"e2e_admin_261104",space:null,units:[
 [11,"administration des dossiers comptes",async p=>{await route(p,"/admin/promoteurs","Dossiers Promoteurs & pharmacies");await p.getByRole("heading",{name:"Liste des dossiers pharmacies"}).waitFor();}],
 [12,"suspensions : contrôle écran sans sanction",async p=>{await route(p,"/admin/promoteurs","Dossiers Promoteurs & pharmacies");await p.getByRole("heading",{name:"Suspensions disciplinaires Promoteurs"}).waitFor();}],
 [13,"abonnements partenaires : file de règlement",async p=>{await route(p,"/admin/abonnements-partenaires","Règlements d’abonnements partenaires");}],
 [14,"géolocalisation : écran et garde-fous",async p=>{await route(p,"/admin/geolocalisation","Géolocalisation des pharmacies");await p.getByRole("heading",{name:"Garde-fous de qualité"}).waitFor();}],
 [18,"rappels : écran et actualisation",async p=>{await route(p,"/admin/rappels-lots","Avis réseau de rappel de lot");await p.getByRole("heading",{name:"Historique et accusés de réception"}).waitFor();await p.getByRole("button",{name:"Actualiser",exact:true}).click({timeout:15000});}]
 ]},
 {role:"LIVREUR",username:"naxa_e2e_livreur",space:"pharmacie",mobile:true,units:[
 [16,"performances personnelles",async p=>{await route(p,"/pharmacie/livreur","Tableau de bord Livreur");await p.getByRole("link",{name:"Performances",exact:true}).click();await p.getByRole("heading",{name:"Performances personnelles"}).waitFor();}],
 [17,"commandes et livraisons : file et missions actives",async p=>{await route(p,"/pharmacie/livreur","Tableau de bord Livreur");await p.getByRole("heading",{name:"File des missions"}).waitFor();await p.getByRole("heading",{name:"Mes livraisons en cours"}).waitFor();}]
 ]},
 {role:"PUBLIC",units:[
 [9,"FAQ : recherche et accordéon",async p=>{
   await route(p,"/faq","Comment pouvons-nous t’aider ?");
   const search=p.getByRole("searchbox",{name:"Rechercher dans les questions fréquentes",exact:true});
   await search.fill("B1-e2e-question-inexistante");
   await p.getByText("Aucune réponse trouvée",{exact:true}).waitFor();
   await search.clear();
   await p.getByRole("heading",{name:"Questions fréquentes",exact:true}).waitFor();
   const initial=p.locator("article button[aria-expanded]").first();
   await initial.waitFor({state:"visible"});
   const question=(await initial.innerText()).trim().replace(/\s*[+−]\s*$/,"").trim();
   assert.ok(question);
   const stable=p.locator("article").filter({has:p.getByRole("button",{name:question,exact:true})});
   // The question's accessible name is stable, the aria-expanded state is not.
   const q=stable.getByRole("button",{name:question,exact:true});
   assert.equal(await q.count(),1,"question must be unique");
   assert.equal(await q.getAttribute("aria-expanded"),"false");
   await q.click();
   await stable.locator("button[aria-expanded=true]").waitFor({state:"visible"});
   await stable.locator("p").waitFor({state:"visible"});
   await q.click();
   await stable.locator("button[aria-expanded=false]").waitFor({state:"visible"});
   await stable.locator("p").waitFor({state:"hidden"});
 }],
 [19,"pharmacies de garde",async p=>{await route(p,"/gardes","Pharmacies de garde au Cameroun");await p.getByRole("heading",{name:"Annuaire national par ville"}).waitFor();}]
 ]}
];
(async()=>{
 const browser=await chromium.launch({headless:true});
 try{
  await Promise.all(groups.map(g=>({...g,units:targeted?g.units.filter(u=>targetIds.includes(u[0])):g.units})).filter(g=>g.units.length).map(async g=>{
   const ctx=await browser.newContext({viewport:g.mobile?{width:390,height:844}:{width:1440,height:900}});
   try{
    await ctx.addCookies([{name:"naxa-age-status-v2",value:"adult",url:origin}]);
    await ctx.addInitScript(()=>{localStorage.setItem("naxa-age-declaration-v1",JSON.stringify({confirmed:true,at:Date.now()}));});
    if(g.role!=="PUBLIC"){
     try{await login(ctx,g.role,g.username,g.space);}
     catch(e){for(const [n,label] of g.units){await runUnit(n,label,async()=>{throw e;});}return;}
    }
    const page=await ctx.newPage();
    for(const [n,label,fn] of g.units)await runUnit(n,label,()=>fn(page));
    if(g.role==="CLIENT"&&!targeted){
     await runUnit(2,"permissions : refus espace admin au Client",async()=>{const response=await page.goto(origin+"/admin/promoteurs",{waitUntil:"domcontentloaded"});assert.ok(response);assert.notEqual(new URL(page.url()).pathname,"/admin/promoteurs","client cannot access admin page");});
    }
   }finally{
    if(g.role!=="PUBLIC"){
     try {const token=readAccessTokenFromCookies(await ctx.cookies());if(token)await fetch(replay+"/auth/v1/logout?scope=local",{method:"POST",headers:{apikey:process.env.NAXA_STORAGE_E2E_ANON_KEY,Authorization:"Bearer "+token}});}catch{/* cleanup of local fixture session only */}
    }
    await ctx.close();
   }
  }));
 }finally{await browser.close();}
 const expected=targeted?targetIds:[1,2,3,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19];
 for(const n of expected)if(!results.has(n)){results.set(n,"FAIL");console.error("B1_APP "+n+" FAIL — non exécuté");}
 const pass=expected.filter(n=>results.get(n)==="PASS").length;
 console.log("B1_APP_SUMMARY "+pass+"/"+expected.length+" — couverture applicative ciblée, pas qualification métier exhaustive");
 if(pass!==expected.length)process.exitCode=1;
})().catch(e=>{console.error("B1_APP_FATAL "+String(e.message).split("\n")[0]);process.exitCode=1;});
