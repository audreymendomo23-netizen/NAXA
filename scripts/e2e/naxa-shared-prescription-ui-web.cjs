const assert=require("node:assert/strict"),path=require("node:path"),{build}=require("esbuild"),{chromium}=require("playwright");
const base="http://127.0.0.1:3000";
const office="55555555-5555-4555-8555-555555555555";
async function bundle(){
 const router='const router={replace(){},push(){},refresh(){}};export const useRouter=()=>router;export const usePathname=()=>location.pathname;export const useSearchParams=()=>new URLSearchParams(location.search);';
 const sup='import {createClient} from "@supabase/supabase-js"; export function supabaseBrowser(){ const actor=new URLSearchParams(location.search).get("actor");const header={Authorization:"Bearer fixture-"+actor};const url=location.origin;const client=createClient(url,"isolated_test_only",{auth:{persistSession:false,autoRefreshToken:false,detectSessionInUrl:false},global:{headers:header}});client.auth.getUser=async()=>{const response=await fetch(url+"/auth/v1/user",{headers:header});return response.ok?{data:{user:await response.json()},error:null}:{data:{user:null},error:{message:"Session indisponible"}}};return client; }';
 const shims={
   "@/lib/supabase/client":sup,
   "next/navigation":router,
   "next/link":'import React from "react";export default function Link({href,children,...props}){return React.createElement("a",{href,...props},children);}',
   "@/components/EspaceNaxaSwitcher":'export function EspaceNaxaSwitcher(){return null;}',
 };
 await build({bundle:true,outfile:process.argv[3],platform:"browser",jsx:"automatic",stdin:{
   contents:'import React from "react";import {createRoot} from "react-dom/client";import ClientOrdonnances from "./src/components/client/ClientOrdonnances";import {PharmacienWorkspace} from "./src/components/pharmacie/PharmacienWorkspace";const a=new URLSearchParams(location.search).get("actor");createRoot(document.getElementById("app")).render(React.createElement(a==="pro"||a==="outsider"?PharmacienWorkspace:ClientOrdonnances,{initialTab:"ordonnances"}));',
   resolveDir:process.cwd(),loader:"tsx"},plugins:[{name:"isolated-auth-and-router",setup(b){
    b.onResolve({filter:/./},args=>Object.hasOwn(shims,args.path)?{path:args.path,namespace:"shims"}:undefined);
    b.onLoad({filter:/.*/,namespace:"shims"},args=>({contents:shims[args.path],resolveDir:process.cwd(),loader:"js"}));
 }}]});
}
async function run(stage){
 const browser=await chromium.launch({headless:true});
 const context=await browser.newContext();
 await context.route("**/*",r=>{
   const u=new URL(r.request().url());
   if(u.origin===base || u.protocol==="about:")return r.continue();
   return r.abort();
 });
 try{
   const page=await context.newPage();
   if(stage==="before"){
      await page.goto(base+"/browser?actor=owner");
      const selector=page.getByRole("combobox",{name:/Pharmacie destinataire/});
      await selector.selectOption(office);
      const sample=Buffer.from(await (await fetch(base+"/fixture.pdf")).arrayBuffer());
      await page.locator("#naxa-client-ordonnance-file").setInputFiles({name:"Recette-fictive.pdf",mimeType:"application/pdf",buffer:sample});
      await page.getByRole("button",{name:"Transmettre à la pharmacie"}).click();
      await page.getByRole("status").filter({hasText:/Ordonnance transmise/}).waitFor();
      await page.getByText("En attente du Pharmacien",{exact:true}).waitFor();
      console.log("WEB_CLIENT_DEPOT_SYNTHETIQUE_ET_STATUT_OK");
   }else{
      await page.goto(base+"/browser?actor=pro");
      const open=page.getByRole("button",{name:"Ouvrir le document original sécurisé"});
      await open.waitFor();
      const file=context.waitForEvent("response",r=>r.url()===base+"/storage/v1/object/sign/fixture-ticket?token=synthetic-scoped-ticket");
      await open.click();
      const r=await file;
      assert.equal(r.status(),200);
      assert.equal(r.headers()["content-type"],"application/pdf");
      const out=await context.newPage();
      const refused=out.waitForResponse(r=>r.url().includes("/rest/v1/prescriptions")&&r.status()===200);
      await out.goto(base+"/browser?actor=outsider");
      const rows=await (await refused).json();
      assert.deepEqual(rows,[]);
      assert.equal(await out.getByRole("button",{name:"Ouvrir le document original sécurisé"}).count(),0);
      const proof=await (await fetch(base+"/test-proof")).json();
      assert.equal(proof.upload,1);assert.equal(proof.androidUpload,1);assert.equal(proof.ownerOpen,1);assert.equal(proof.foreignRequests,0);assert.equal(proof.submit,1);assert.equal(proof.professionalOpen,1);
      assert(proof.denied>=1);assert(proof.androidOwnerReads>=1);assert(proof.androidOtherReads>=1);
      console.log("PASS shared actual UI: one Android picker deposit over HTTPS, Android patient status and other patient refusal, Web pharmacist private PDF and other site refusal",proof);
   }
 }finally{await browser.close();}
}
(async()=>process.argv[2]==="bundle"?bundle():run(process.argv[2]))().catch(e=>{console.error(e);process.exitCode=1});
