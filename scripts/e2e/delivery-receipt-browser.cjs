
const assert=require("node:assert/strict"),{createRequire}=require("module"),{spawn}=require("node:child_process");
const app=createRequire(process.cwd()+"/package.json"),{chromium}=app("playwright");
const url="http://localhost:3667",endpoint="/api/client/paiements/livraison/pilote",screen="/test-delivery-receipt";
const ticket="NXP-"+"a".repeat(32),receipt="NAXA-LIV-20261220-00000001";
const next=spawn(process.execPath,[app.resolve("next/dist/bin/next"),"dev","--webpack","-H","localhost","-p","3667"],{stdio:"inherit",env:{...process.env,NEXT_PUBLIC_SUPABASE_URL:"https://fixture.invalid",NEXT_PUBLIC_SUPABASE_ANON_KEY:"fixture",NEXT_TELEMETRY_DISABLED:"1"}});
const fullDeadline=setTimeout(()=>{next.kill("SIGKILL");process.exit(2);},125000).unref();
(async()=>{let browser;try {
 for(let i=0;i<70;i++){try{if((await fetch(url+screen,{signal:AbortSignal.timeout(5000)})).ok)break;}catch{}await new Promise(r=>setTimeout(r,300));}
 browser=await chromium.launch();
 const ctx=await browser.newContext({viewport:{width:390,height:850},isMobile:true,deviceScaleFactor:1,hasTouch:true,serviceWorkers:"block"});
 await ctx.addCookies([{name:"naxa-age-status-v2",value:"adult",url}]);
 const page=await ctx.newPage();page.setDefaultTimeout(9500);page.setDefaultNavigationTimeout(45000);
 let stage="declared",claimed=false,posts=0,reads=0;
 const id="11111111-1111-4111-8111-111111111111";
 function snap(){return {eligible:true,reservation_id:id,state:{id,revision:2,status:stage==="review"?"needs_review":"declared",amount:4250,ticket_code:ticket},claim_open:claimed,
  receipt:stage==="confirmed"?{number:receipt,amount:4250,confirmed_at:"2026-12-20T14:05:00Z"}:null};}
 await ctx.route("**"+endpoint+"**",async r=>{
  if(stage==="denied")return r.fulfill({status:403,json:{error:"Dossier indisponible pour ce compte."}});
  if(r.request().method()==="POST"){const body=r.request().postDataJSON();assert.equal(body.action,"claim");assert.equal(body.reservationId,id);posts++;claimed=true;}
  else reads++;
  return r.fulfill({json:snap()});
 });
 const panel=page.getByRole("region",{name:"Pilote paiement livraison"}), number=page.getByText(receipt,{exact:true}), code=page.getByText(ticket,{exact:true});
 const refresh=page.getByRole("button",{name:"Actualiser le dossier",exact:true});
 const goto=()=>page.goto(url+screen,{waitUntil:"domcontentloaded"});
 const noReceipt=async()=>{assert.equal(await number.count(),0);assert.equal(await page.getByText("Reçu de rapprochement :",{exact:false}).count(),0);assert.equal(await page.getByText("Paiement effectué",{exact:true}).count(),0);};
 await goto();await panel.waitFor();await code.waitFor();
 await page.getByText("Déclaré, pas encore confirmé",{exact:true}).waitFor();await noReceipt();
 assert.equal(await page.locator('a[href^="tel:"]').count(),0); console.log("DELIVERY_PRECONFIRM_PASS");
 stage="review";await refresh.click();await page.getByText("À vérifier, ne payez pas à nouveau",{exact:true}).waitFor();await noReceipt();
 await page.getByRole("button",{name:"Réclamation",exact:true}).click();
 await page.getByRole("button",{name:"Ouvrir la réclamation",exact:true}).click();
 await page.getByText("Réclamation ouverte. Ne payez pas une seconde fois.",{exact:true}).waitFor();assert.equal(posts,1);await noReceipt();
 console.log("DELIVERY_REVIEW_CLAIM_PASS");
 stage="confirmed";await refresh.click();await number.waitFor();await code.waitFor();
 assert.equal(await number.count(),1);assert.equal(await code.count(),1);assert.equal(await page.getByRole("button",{name:"Réclamation",exact:true}).count(),0);
 assert.equal(await page.locator('a[href^="tel:"]').count(),0);
 await page.screenshot({path:"livraison-proof.png"});
 const previousReads=reads;await goto();await number.waitFor();await code.waitFor(); assert(reads>previousReads);assert.equal(posts,1);
 assert.equal(await number.count(),1);assert.equal(await code.count(),1);
 console.log("DELIVERY_CANONICAL_RECEIPT_STABLE_PASS");
 stage="denied";await goto();await page.getByRole("alert").filter({hasText:"Paiement indisponible"}).waitFor();await noReceipt();
 assert.equal(await code.count(),0);assert.equal(await panel.count(),0);assert.equal(await page.locator('a[href^="tel:"]').count(),0);
 console.log("DELIVERY_REFUSAL_NO_FALLBACK_PASS");
 await ctx.close();
 }finally{if(browser)await browser.close();next.kill("SIGTERM");clearTimeout(fullDeadline);}
})().catch(e=>{console.error(e);process.exit(1);});
