const assert=require("node:assert/strict");
const {mkdtempSync,writeFileSync,readFileSync,mkdirSync}=require("node:fs");
const {tmpdir}=require("node:os");
const path=require("node:path");
const {execFileSync}=require("node:child_process");
const {createServer}=require("node:http");
const {chromium}=require("playwright");
const {build}=require("esbuild");

async function main(){
  const tmp=mkdtempSync(path.join(tmpdir(),"naxa-pay-fixture-"));
  const bundle=path.join(tmp,"fixture.js"), css=path.join(tmp,"fixture.css");
  await build({
    stdin:{contents:`import React from "react";import {createRoot} from "react-dom/client";
      import {DeliveryPaymentSelector} from "./src/components/DeliveryPaymentSelector";
      import {PartnerUniversePaymentPanel} from "./src/components/PartnerUniversePaymentPanel";
      const common={reservationId:"11111111-1111-4111-8111-111111111111"};
      const mode=new URL(location.href).searchParams.get("mode");
      createRoot(document.getElementById("root")).render(<main className="mx-auto max-w-4xl p-4">
        {mode==="partner"?<PartnerUniversePaymentPanel {...common} reservationStatus="confirmed" totalFcfa={6000} partnerName="Partenaire fictif"/>:
        <DeliveryPaymentSelector {...common} stockConfirmedAt="2026-12-19T00:00:00Z" paymentMode={mode==="cash"?"especes_livraison":"orange_money"}
          paymentStatus="en_attente" paymentReference={null} totalArticles={5000} fraisLivraison={1000}/>}
      </main>);`,resolveDir:process.cwd(),loader:"tsx"},
    outfile:bundle,bundle:true,format:"iife",jsx:"automatic",logLevel:"warning",
    plugins:[{name:"synthetic-application-boundaries",setup(builder){
      builder.onResolve({filter:/^(@\/lib\/supabase\/client|next\/link)$/},args=>({path:args.path,namespace:"fixture"}));
      builder.onLoad({filter:/.*/,namespace:"fixture"},args=>({loader:"jsx",resolveDir:process.cwd(),contents:args.path==="next/link"?
        'export default function Link({href,children,...other}){return <a href={href} {...other}>{children}</a>;}':
        'export function supabaseBrowser(){return {auth:{getSession:async()=>({ data:{session:{access_token:"synthetic-only"}} })},rpc:async()=>({data:true,error:null})};}'}));
    }}],
  });
  execFileSync(path.resolve("node_modules/.bin/tailwindcss"),["-c","tailwind.config.ts","-i","src/app/globals.css","-o",css],{stdio:"inherit"});
  const server=createServer((req,res)=>{
    const url=new URL(req.url,"http://127.0.0.1");
    if(url.pathname==="/fixture.js"){res.writeHead(200,{"Content-Type":"text/javascript"});return res.end(readFileSync(bundle));}
    if(url.pathname==="/fixture.css"){res.writeHead(200,{"Content-Type":"text/css"});return res.end(readFileSync(css));}
    res.writeHead(200,{"Content-Type":"text/html; charset=utf-8"});
    res.end('<!doctype html><meta name="viewport" content="width=device-width, initial-scale=1"><link rel="stylesheet" href="/fixture.css"><div id="root"></div><script src="/fixture.js"></script>');
  });
  await new Promise(resolve=>server.listen(0,"127.0.0.1",resolve));
  const address="http://127.0.0.1:"+server.address().port;
  const browser=await chromium.launch({headless:true});
  const dir="out/payment-web-fixtures";mkdirSync(dir,{recursive:true});
  try {
    for(const width of [360,1280]){
      for(const mode of ["delivery","partner","cash"]){
        const page=await browser.newPage({viewport:{width,height:900}});
        let view="checking",declarations=0;
        const fixture=(status,extra={})=>({status,...extra});
        const summary={receiptNumber:"NAXA-TEST-0001",channel:"orange_money",transactionReference:"FAKE-12345",amount:6000,confirmedAt:"2026-12-19T08:00:00Z"};
        await page.route("**/*",async route=>{
          const req=route.request();
          if(!req.url().startsWith(address+"/"))return route.abort();
          const pathname=new URL(req.url()).pathname;
          if(pathname.includes("/confirmation/")) {
            if(view==="checking")return route.fulfill({status:503,json:{}});
            return route.fulfill({status:200,json:view==="confirmed"?
              fixture(mode==="partner"?"financially_confirmed":"financially_confirmed_waiting_pos",{confirmation:summary}):
              fixture(view)});
          }
          if(pathname.startsWith("/api/pay/"))return route.fulfill({status:200,json:{
            status:"active",canal:"orange_money",merchant_name:"Receveur fictif",merchant_code:"000000",merchant_phone:"000000000",
            total:6000,ussd:"",expires_at:"2099-12-19T08:00:00Z",intent_expires_at:"2099-12-19T08:00:00Z"
          }});
          if(pathname.endsWith("/share")){declarations++;return route.abort();}
          if(pathname.startsWith("/api/"))return route.abort();
          return route.continue();
        });
        const fit=async()=>assert(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));
        await page.goto(address+"/?mode="+mode);
        if(mode==="cash"){
          await page.getByText("Le règlement se fera à la remise.",{exact:false}).waitFor();
          assert.equal(await page.getByRole("button",{name:"Transmettre ma déclaration manuellement"}).count(),0);
          await fit();await page.screenshot({path:dir+`/${width}-cash.png`});
          await page.close();continue;
        }
        await page.getByRole("button",{name:"Actualiser"}).waitFor();
        assert.equal(await page.getByRole("button",{name:"Orange Money",exact:true}).count(),0);
        await fit();await page.screenshot({path:dir+`/${width}-${mode}-verification.png`});
        view="not_submitted";
        await page.getByRole("button",{name:"Actualiser"}).click();
        if(mode==="partner")await page.getByRole("button",{name:"Orange Money",exact:true}).click();
        const reference=page.getByLabel("ID / Référence de transaction");
        await reference.fill("FAKE-12345");
        const send=page.getByRole("button",{name:mode==="partner"?"Transmettre le SMS et ma déclaration":"Transmettre ma déclaration manuellement"});
        await send.click();
        await page.getByText("La déclaration n’a pas pu être confirmée.",{exact:false}).waitFor();
        assert.equal(declarations,1);
        assert.equal(await send.count(),0);
        assert.equal(await page.getByRole("button",{name:/Changer de mode|Changer d'opérateur/}).count(),0);
        await page.getByRole("link",{name:"Contacter l’assistance"}).waitFor();
        await fit();await page.screenshot({path:dir+`/${width}-${mode}-refus-transport.png`});
        view="confirmed";
        await page.reload();
        await page.getByText("NAXA-TEST-0001",{exact:true}).waitFor();
        assert.equal(await send.count(),0);
        await fit();await page.screenshot({path:dir+`/${width}-${mode}-recu.png`});
        assert.equal(declarations,1);
        await page.close();
      }
    }
    writeFileSync(dir+"/manifest.txt","14 captures de contrôle; aucune connexion opérateur; aucune déclaration réelle.\n");
  }finally{
    await browser.close();server.close();
  }
}
main().catch(error=>{console.error(error);process.exitCode=1;});
