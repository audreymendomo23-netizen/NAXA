"use strict";
const assert=require("node:assert/strict");
const fs=require("node:fs");
const {chromium}=require("playwright");
const {createHash}=require("node:crypto");
const {readAccessTokenFromCookies}=require("./read-ssr-access-token.cjs");
const origin="http://127.0.0.1:3000",replay="https://pwfftcsjyeibxxqhwysw.supabase.co";
assert.equal(process.env.NAXA_STORAGE_E2E_URL,replay,"Replay only");
const mode=process.argv[2];assert.ok(["screens","centre","b2"].includes(mode));
const groups=mode!=="centre"?[
 {role:"STOCK",username:"naxa_e2e_stock",space:"pharmacie",checks:[
 ["B2","STOCK_SUPPLIERS","/pharmacie/gestionnaire-stock/fournisseurs-receptions","Fournisseurs & réceptions",["Ajouter un fournisseur","Répertoire fournisseurs","Commandes fournisseurs","Journal des réceptions"]],
 ["B2","STOCK_INVENTORY","/pharmacie/gestionnaire-stock/inventaires","Inventaires",["Démarrer un inventaire"]]
 ]},
 {role:"COMPTABLE",username:"naxa_e2e_comptable",space:"pharmacie",checks:[
 ["B2","CLAIMS","/pharmacie/comptable/creances-bordereaux","Créances & bordereaux",[]],
 ["B2","CASH_RECONCILIATION","/pharmacie/comptable/rapprochements","Trésorerie & rapprochements",["Mouvements de trésorerie"]],
 ["B2","CLOSING","/pharmacie/comptable/clotures","Clôtures comptables",["Ouvrir une période comptable"]],
 ["B2","REJECTIONS","/pharmacie/comptable/rejets-relances","Rejets & relances",[]],
 ["B2","SUPPLIERS_READ_ONLY","/pharmacie/comptable/referentiels","Référentiels & commandes",["Commandes fournisseurs","Fournisseurs visibles","Assureurs actifs"]],
 ["B2","SALES_JOURNAL","/pharmacie/comptable/journal-ventes","Journal des ventes",[]],
 ["B2","ACCOUNTANT_PROFILE","/pharmacie/comptable/profil","Profil & session",["Compte"]],
 ["B2","ACCOUNTANT_SERVICE","/pharmacie/comptable/service","Prise / fin de service",[]]
 ]},
 {role:"CLIENT",username:"naxa_e2e_acheteur",space:"client",mobile:true,checks:[
 ["B4","DOSAGE_MODE","/client/posologie","Configurer une posologie",["Votre schéma posologique"],"dosage"],
 ["B3","PARTNER_CATALOGUE_DENIAL","/partenaire/catalogue",null,[],"deny"],
 ["B3","HOME_PROVIDER_DENIAL","/partenaire/prestations",null,[],"deny"],
 ["B2","ACCOUNTING_DENIAL","/pharmacie/comptable/rapprochements",null,[],"deny"],
 ["B2","CLAIMS_DENIAL","/pharmacie/comptable/creances-bordereaux",null,[],"deny"],
 ["B2","REJECTIONS_DENIAL","/pharmacie/comptable/rejets-relances",null,[],"deny"],
 ["B3","CLIENT_CENTRE_DENIAL","/centre-examens",null,[],"deny"],
 ["B3","CLIENT_CENTRE_PERSONNEL_DENIAL","/centre-examens/personnel",null,[],"deny"]
 ]},
]:[
 {role:"EXAM_DIRECTOR",username:"naxa_e2e_exam_director",space:"client",checks:[
 ["B3","DIRECTOR_DRAFT_DASHBOARD","/centre-examens","Constituez l’équipe avant l’ouverture du centre.",[]],
 ["B3","DIRECTOR_STAFF_SETUP","/centre-examens/personnel","Personnel et affectations",["Ajout direct d’un collaborateur"]],
 ["B3","DRAFT_FINANCE_DENIAL","/centre-examens/comptabilite",null,[],"deny"],
 ["B3","DRAFT_AGENDA_DENIAL","/centre-examens/agenda",null,[],"deny"],
 ["B3","DRAFT_RESULTS_DENIAL","/centre-examens/resultats",null,[],"deny"],
 ["B3","DRAFT_EQUIPMENT_DENIAL","/centre-examens/equipements",null,[],"deny"]
 ]}
];
const selectedGroups=mode==="b2"?groups.map(g=>({...g,checks:g.checks.filter(c=>c[0]==="B2")})).filter(g=>g.checks.length):groups;
const totals={B2:{pass:0,fail:0},B3:{pass:0,fail:0},B4:{pass:0,fail:0}};
function result(b,id,ok,reason=""){totals[b][ok?"pass":"fail"]++;console.log("BULK_APP "+b+" "+id+" "+(ok?"PASS":"FAIL")+(reason?" — "+reason.slice(0,180):""));}
async function runGroup(browser,g){
 const ctx=await browser.newContext({viewport:g.mobile?{width:390,height:844}:{width:1440,height:900}});
 try{
  await ctx.addCookies([{name:"naxa-age-status-v2",value:"adult",url:origin}]);
  await ctx.addInitScript(()=>localStorage.setItem("naxa-age-declaration-v1",JSON.stringify({confirmed:true,at:Date.now()})));
  try{
   const file=process.env["NAXA_STORAGE_E2E_"+g.role+"_PASSWORD_FILE"];
   assert.ok(file&&fs.existsSync(file),"missing fixture secret");
   const login=await ctx.request.post(origin+"/api/auth/login",{data:{username:g.username,password:fs.readFileSync(file,"utf8"),remember:false,espace:g.space},timeout:45000});
   assert.ok(login.ok(),"login HTTP "+login.status());
  }catch(e){for(const [b,id] of g.checks)result(b,id,false,"AUTH "+String(e.message).split("\n")[0]);return;}
  const page=await ctx.newPage();
  for(const [b,id,path,heading,sections,action] of g.checks){
   try{
    const res=await page.goto(origin+path,{waitUntil:"domcontentloaded",timeout:45000});
    assert.ok(res&&res.ok(),"HTTP "+res?.status());
    if(action==="deny"){
     assert.notEqual(new URL(page.url()).pathname,path,"protected route accessible");
     assert.equal(new URL(page.url()).origin,origin,"unexpected external redirect");
     // A missing page or internal exception is never an authorization proof.
     assert.ok(!await page.getByText(/Application error|Internal Server Error/i).count(),"error page not authorization");
    }else{
     assert.equal(new URL(page.url()).pathname,path,"redirect "+new URL(page.url()).pathname);
     await page.getByRole("heading",{name:heading,exact:true}).first().waitFor({timeout:20000});
     for(const section of sections)await page.getByRole("heading",{name:section,exact:true}).first().waitFor({timeout:15000});
     assert.ok(!await page.getByText(/Application error|Internal Server Error|Catalogue temporairement indisponible/i).count(),"error rendered");
     if(mode==="b2"&&["STOCK_SUPPLIERS","STOCK_INVENTORY","CASH_RECONCILIATION","SUPPLIERS_READ_ONLY","SALES_JOURNAL"].includes(id))assert.ok(!await page.getByRole("alert").filter({hasText:/indisponible|pas accessibles|pas pu être chargé|pas lisibles/i}).count(),"source ERP indisponible");
     if(id==="CLAIMS"||id==="REJECTIONS")assert.ok(!await page.getByText(/Une source est indisponible|Source indisponible/i).count(),"source assurance indisponible");
     if(id==="DIRECTOR_DRAFT_DASHBOARD")assert.equal(await page.getByRole("link",{name:"Comptabilité",exact:true}).count(),0,"finance visible in draft navigation");
     if(action==="dosage"){
      const interval=page.getByRole("button",{name:"Intervalle",exact:true});
      await interval.click();assert.equal(await interval.getAttribute("aria-pressed"),"true");
      await page.locator("#intervalle").waitFor({state:"visible"});
      const fixed=page.getByRole("button",{name:"Heures fixes",exact:true});
      await fixed.click();assert.equal(await fixed.getAttribute("aria-pressed"),"true");
      await page.locator("#heure-0").waitFor({state:"visible"});
      // No prescription or personal health data is written.
     }
    }
    result(b,id,true);
   }catch(e){result(b,id,false,String(e.message).split("\n")[0]);}
  }
  if(mode==="b2"&&(g.role==="COMPTABLE"||g.role==="CLIENT")){
   const exportPath=origin+"/api/pharmacie/comptable/exports";
   try{
    if(g.role==="CLIENT"){
     const denial=await ctx.request.get(exportPath+"?type=ventes&format=csv",{maxRedirects:0});assert.equal(denial.status(),403);
    }else{
     for(const q of ["debut=2026-02-30","debut=2026-12-02&fin=2026-12-01"]){const bad=await ctx.request.get(exportPath+"?type=ventes&format=csv&"+q);assert.equal(bad.status(),400);}
     const official=await ctx.request.get(exportPath+"?type=tva&format=pdf");assert.equal(official.status(),409);
     for(const format of ["csv","xlsx","pdf"]){
      const response=await ctx.request.get(exportPath+"?type=ventes&format="+format,{timeout:60000});assert.equal(response.status(),200,format+" export HTTP "+response.status());
      const bytes=await response.body();assert.ok(bytes.length>0);const headers=response.headers();assert.equal(headers["x-naxa-export-sha256"],createHash("sha256").update(bytes).digest("hex"));assert.match(headers["x-naxa-export-rows"],/^\\d+$/);assert.match(headers["x-naxa-export-truncated"],/^(true|false)$/);
      if(format==="pdf")assert.equal(bytes.subarray(0,5).toString(),"%PDF-");else if(format==="xlsx")assert.equal(bytes.subarray(0,2).toString(),"PK");else assert.ok(bytes.toString("utf8").includes("Pharmacie"));
     }
    }
    result("B2",g.role==="COMPTABLE"?"EXPORTS_RUNTIME":"EXPORTS_CLIENT_DENIAL",true);
   }catch(e){result("B2",g.role==="COMPTABLE"?"EXPORTS_RUNTIME":"EXPORTS_CLIENT_DENIAL",false,String(e.message).split("\n")[0]);}
  }
 }finally{
  try{const token=readAccessTokenFromCookies(await ctx.cookies());if(token)await fetch(replay+"/auth/v1/logout?scope=local",{method:"POST",redirect:"error",headers:{apikey:process.env.NAXA_STORAGE_E2E_ANON_KEY,Authorization:"Bearer "+token}});}finally{await ctx.close();}
 }
}
(async()=>{
 const browser=await chromium.launch({headless:true});
 try{await Promise.all(selectedGroups.map(g=>runGroup(browser,g)));}
 finally{await browser.close();}
 let failures=0;for(const [b,v] of Object.entries(totals)){if(v.pass+v.fail){console.log("BULK_APP_SUMMARY "+b+" "+v.pass+"/"+(v.pass+v.fail)+" scope="+mode);failures+=v.fail;}}
 if(failures)process.exitCode=1;
})().catch(e=>{console.error("BULK_APP_FATAL "+String(e.message).split("\n")[0].slice(0,200));process.exitCode=1});
