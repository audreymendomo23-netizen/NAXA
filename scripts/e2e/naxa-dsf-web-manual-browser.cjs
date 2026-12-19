const assert=require("node:assert/strict"),http=require("node:http"),fs=require("node:fs"),{build}=require("esbuild"),{chromium}=require("playwright");
const allowed="10000000-0000-4000-8000-000000000001";
const portal="https://teledeclaration-dgi.cm/?d=DSF";
(async()=>{
 const bundle=await build({bundle:true,write:false,platform:"browser",jsx:"automatic",stdin:{
   contents:'import React from "react";import {createRoot} from "react-dom/client";import {ComptableDsfWorkspace} from "./src/components/pharmacie/ComptableDsfWorkspace";createRoot(document.getElementById("app")).render(React.createElement(ComptableDsfWorkspace,{pharmacy:"'+allowed+'"}));',resolveDir:process.cwd(),loader:"tsx"}});
 const server=http.createServer((req,res)=>{
    if(req.url==="/bundle.js"){res.setHeader("Content-Type","text/javascript");return res.end(bundle.outputFiles[0].contents);}
    if(req.url==="/"){res.setHeader("Content-Type","text/html");return res.end('<html lang="fr"><meta charset="utf-8"><div id="app"></div><script src="/bundle.js"></script></html>');}
    res.statusCode=404;res.end();
 });
 await new Promise(r=>server.listen(0,"127.0.0.1",r));
 const url="http://127.0.0.1:"+server.address().port;
 const browser=await chromium.launch({headless:true});
 try{
  for(const [type,label] of [["normal","Normal"],["smt","SMT"]]){
   const context=await browser.newContext({acceptDownloads:true});
   let canPrepare=true,drafts=[],imports=[],decisions=[],revision=0,reviewed=false;const actions=[];
   const list=()=>imports.map(item=>({...item,naxa_dsf_workbook_reviews:reviewed?[{reviewed_at:"fixture"}]:[]}));
   const binary=fs.readFileSync("android/app/src/main/assets/dsf/"+(type==="normal"?"DSF_Normal_VEROUILLE-09-03-2021.xlsx":"DSF_SMT_VEROUILLE-09-03-2021.xlsx"));
   await context.route("**/*",async route=>{
      const req=route.request(),u=new URL(req.url());
      if(u.origin!==url) throw Error("Unexpected external request "+u.origin);
      if(!u.pathname.startsWith("/api/"))return route.continue();
      assert.equal(u.searchParams.get("pharmacy"),allowed);
      const body=req.method()==="POST"&&req.headers()["content-type"]?.startsWith("application/json")?req.postDataJSON():null;
      const action=body?.action??u.searchParams.get("action");actions.push(action);
      const respond=(json,status=200)=>route.fulfill({status,json});
      if(!action)return respond({canPrepare,canEdit:canPrepare,preparations:drafts});
      if(action==="prepare"){assert.equal(body.type,type==="normal"?"dsf":"dsfstp");assert.equal(body.year,2025);
        const row={id:"draft",exercise:body.year,declaration_type:body.type};drafts=[row];return respond(row,201);}
      if(action==="models")return respond({models:[{page:"note2",version:2020,fieldCount:1}],coverage:{missing:0}});
      if(action==="load_page"||action==="save_page"||action==="review_page")
        return respond({model:{page:"note2",version:2020,fields:[{path:"numerodIdent",kind:"string",required:true}]},
          revision:action==="load_page"?0:1,values:body?.values??{numerodIdent:"SYNTHETIC"},missing:[],evidenceMissing:[],proposalToken:"fixture",arithmeticChecks:[],locallyReviewed:action==="review_page"});
      if(action==="list")return respond({imports:list()});
      if(action==="template"||action==="download")
        return route.fulfill({status:200,contentType:"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",body:binary});
      if(action==="upload"){assert.equal(u.searchParams.get("template"),type);assert.equal(u.searchParams.get("confirm"),"true");
        imports=[{id:"book",exercise:2025,template_id:type,metadata:{sheetCount:10,cachedErrors:0,formulaDifferences:0}}];return respond({},201);}
      if(action==="annexes")return respond({id:"book",names:["NOTE 1"],revision,decisions,sealed:reviewed});
      if(action==="save_annexes"||action==="review"){
        assert.equal(body.revision,revision);revision++;decisions=body.decisions;reviewed=action==="review";
        return respond({revision,locallyReviewed:reviewed});
      }
      throw Error("Unexpected action "+action);
   });
   const page=await context.newPage();
   await page.goto(url);
   await page.getByLabel("Exercice fiscal").fill("2025");
   await page.getByRole("combobox",{name:/^Régime/}).selectOption(type);
   assert.equal(await page.getByRole("link",{name:"Ouvrir le portail DGI"}).count(),0);
   await page.getByRole("button",{name:"Préparer depuis la comptabilité"}).click();
   await page.getByText("Dossier préparé depuis la comptabilité.").waitFor();
   await page.getByRole("combobox",{name:/^Page du dossier/}).selectOption("2020:note2");
   await page.getByLabel("NIU (requis)").fill("FICTIF-25");
   await page.getByRole("button",{name:"Enregistrer le brouillon de la page"}).click();
   await page.getByText("Brouillon enregistré.").waitFor();
   await page.getByLabel("J’ai relu la page enregistrée").check();
   await page.getByRole("button",{name:"Confirmer la relecture de la page"}).click();
   await page.getByRole("status").filter({hasText:/^Page relue dans NAXA\+/}).waitFor();
   const download=page.waitForEvent("download");
   await page.getByRole("button",{name:"Télécharger le modèle "+label}).click();
   assert.equal((await download).suggestedFilename(),"DSF_"+label+".xlsx");
   await page.getByLabel("Classeur "+label+" rempli").setInputFiles({name:"fixture.xlsx",mimeType:"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",buffer:binary});
   await page.getByLabel("J’ai vérifié le régime, l’exercice et le recalcul Excel.").check();
   await page.getByRole("button",{name:"Importer le classeur pour contrôle"}).click();
   await page.getByRole("button",{name:"Examiner les annexes"}).click();
   await page.getByRole("combobox",{name:/^Décision/}).selectOption("excluded");
   await page.getByLabel("Justificatif ou motif").fill("Sans objet pour cette officine fictive.");
   await page.getByRole("button",{name:"Enregistrer le brouillon des annexes"}).click();
   await page.getByText("Brouillon des annexes enregistré.").waitFor();
   await page.getByLabel("J’ai vérifié l’identité, l’exercice, le modèle, le recalcul et les rapprochements.").check();
   await page.getByRole("button",{name:"Confirmer la relecture du classeur"}).click();
   const external=page.getByRole("link",{name:"Ouvrir le portail DGI"});
   await external.waitFor();assert.equal(await external.getAttribute("href"),portal);
   assert.equal(await external.getAttribute("rel"),"noopener noreferrer");
   const after=page.waitForEvent("download");
   await page.getByRole("button",{name:"Télécharger le classeur relu"}).click();await after;
   assert(!actions.includes("submit")&&!actions.includes("portal_receipt"));
   console.log(label+" – parcours navigateur synthétique, classeur et lien manuel contrôlés");
   await context.close();
  }
 } finally {await browser.close();await new Promise(r=>server.close(r));}
})().catch(e=>{console.error(e);process.exitCode=1});
