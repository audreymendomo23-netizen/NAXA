const assert=require("node:assert/strict");
const http=require("node:http");
const fs=require("node:fs");
const {build}=require("esbuild");
const {chromium}=require("playwright");

(async()=>{
 const js=(await build({stdin:{contents:
  'import React from "react"; import {createRoot} from "react-dom/client";'+
  'import {DeliveryPaymentSelector as Selector} from "./src/components/DeliveryPaymentSelector"; import {DeliveryPilotStatePanel} from "./src/components/DeliveryPilotWeb";'+
  'const root=createRoot(document.getElementById("root"));'+
  'window.renderDelivery=(props)=>root.render(<Selector {...props}/>);'+
  'window.renderPilot=(props)=>root.render(<DeliveryPilotStatePanel {...props}/>);',
  resolveDir:process.cwd(),loader:"tsx"},bundle:true,write:false,jsx:"automatic",platform:"browser",format:"iife",plugins:[{
    name:"isolate-next-and-supabase",
    setup(builder){
      builder.onResolve({filter:/^next\/link$|^@\/lib\/supabase\/client$/},args=>({path:args.path,namespace:"test-dependency"}));
      builder.onLoad({filter:/.*/,namespace:"test-dependency"},args=>args.path==="next/link"
        ?{loader:"jsx",resolveDir:process.cwd(),contents:'export default function Link(props){return <a {...props}/>;}'}
        :{loader:"js",contents:'export function supabaseBrowser(){throw new Error("Unexpected mutation from read-only scenario");}'});
    }
  }],define:{"process.env.NODE_ENV":'"production"'}})).outputFiles[0].text;
 const css=fs.readFileSync(process.env.QUALIFIED_CSS,"utf8");
 const seen=[];
 const route="/api/client/paiements/livraison/confirmation/";
 const confirmation={receiptNumber:"NAXA-FICTIF-7781",transactionReference:"FICTIF-TRX-882",channel:"orange_money",amount:2100,merchantName:"Pharmacie de recette",confirmedAt:"2026-12-20T09:00:00Z"};
 const server=http.createServer((req,res)=>{
  if(req.url==="/bundle.js"){res.writeHead(200,{"Content-Type":"text/javascript"}).end(js);return;}
  if(req.url==="/app.css"){res.writeHead(200,{"Content-Type":"text/css"}).end(css);return;}
  if(req.url==="/"){res.writeHead(200,{"Content-Type":"text/html; charset=utf-8"}).end('<!doctype html><html lang=fr><meta name=viewport content="width=device-width,initial-scale=1"><link rel=stylesheet href=/app.css><main id=root class="mx-auto max-w-3xl p-4"></main><script src=/bundle.js></script>');return;}
  seen.push([req.method,req.url]);
  if(req.url.startsWith("/api/client/paiements/livraison/pilote?")&&req.method==="GET"){res.writeHead(200,{"Content-Type":"application/json"}).end(JSON.stringify({eligible:false}));return;}
  const scenario=req.url.startsWith(route)?req.url.slice(route.length):null;
  const response=scenario==="recorded"?{status:"financially_confirmed_waiting_pos",confirmation}:scenario==="manual"?{status:"manual_review",transactionReference:"MANUEL-447"}:
    scenario==="cash"?{status:"not_declared"}:scenario==="newcash"?{status:"not_declared"}:scenario==="other"?{status:"not_declared"}:null;
  if(response){res.writeHead(200,{"Content-Type":"application/json"}).end(JSON.stringify(response));return;}
  res.writeHead(404).end();
 });
 await new Promise(resolve=>server.listen(0,"127.0.0.1",resolve));
 const local="http://127.0.0.1:"+server.address().port;
 const browser=await chromium.launch({headless:true});
 try {
  for(const width of [360,1280]){
   const page=await browser.newPage({viewport:{width,height:900}});
   await page.route("**/*",r=>r.request().url().startsWith(local+"/")?r.continue():r.abort());
   const pageErrors=[];
   page.on("pageerror",err=>pageErrors.push(err.message));
   await page.goto(local);
   assert.deepEqual(pageErrors,[],"Browser fixture initialization errors");
   assert.equal(await page.evaluate(()=>typeof window.renderDelivery),"function");
   const render=(id,status,mode)=>page.evaluate(({id,status,mode})=>window.renderDelivery({
      reservationId:id,stockConfirmedAt:"2026-12-20T08:00:00Z",paymentMode:mode??"orange_money",paymentStatus:status,paymentReference:status==="a_verifier"?"MANUEL-447":null,totalArticles:1900,fraisLivraison:200
   }),{id,status,mode});
   await render("manual","a_verifier");
   await page.getByText(/doit être vérifié manuellement/).waitFor();
   assert.equal(await page.getByRole("link",{name:/ouvrir le composeur/i}).count(),0);
   assert.equal(await page.getByRole("heading",{name:"Paiement confirmé",exact:true}).count(),0);
   await page.getByText(/ne payez pas de nouveau/i).waitFor();
   await render("recorded","effectue");
   await page.getByRole("heading",{name:"Paiement confirmé",exact:true}).waitFor();
   await page.getByText("NAXA-FICTIF-7781",{exact:true}).waitFor();
   assert.equal(await page.getByText(/ticket POS|échec opérateur/).count(),0);
   await render("other","effectue");
   await page.getByText("NAXA-FICTIF-7781",{exact:true}).waitFor({state:"hidden"});
   await render("cash","en_attente","especes_livraison");
   await page.getByText(/Le règlement se fera à la remise/).waitFor();
   assert.equal(await page.getByRole("heading",{name:"Paiement confirmé",exact:true}).count(),0);
   await page.evaluate(()=>window.renderPilot({reservationId:"fixture",initial:{gate:"enabled",receipt:{number:"NAXA-PILOTE-119",amount:2100,confirmed_at:"2026-12-20T09:00:00Z"},state:{ticket_code:"PILOTE-777",status:"declared",amount:2100}}}));
   await page.getByText("PILOTE-777",{exact:true}).waitFor();
   await page.getByText("NAXA-PILOTE-119",{exact:true}).waitFor();
   assert.equal(await page.getByRole("button",{name:/déclarer|réclamation|autorisation/i}).count(),0);
   assert.ok(await page.evaluate(()=>document.documentElement.scrollWidth<=window.innerWidth));
   await page.close();
  }
  assert.equal(seen.filter(([method])=>method!=="GET").length,0);
  assert.equal(seen.filter(([,path])=>path===route+"recorded").length,2);
  console.log("LIVRAISON_RECEIPT_CONTINUITY_CHROMIUM_GREEN_360_1280");
 }finally{await browser.close();await new Promise(resolve=>server.close(resolve));}
})().catch(error=>{console.error(error);process.exitCode=1});
