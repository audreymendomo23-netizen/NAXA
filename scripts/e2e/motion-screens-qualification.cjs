const assert=require("node:assert/strict"),http=require("node:http"),fs=require("node:fs"),{spawn}=require("node:child_process"),{createRequire}=require("node:module");
const reqApp=createRequire(process.cwd()+"/package.json"), {chromium}=reqApp("playwright");
const web="http://127.0.0.1:3640", db="http://127.0.0.1:3641", uid="11111111-1111-4111-8111-111111111111", product="33333333-3333-4333-8333-333333333333";
const profile={id:uid,role:"client",actif:true,username:"recette",first_name:"Compte",last_name:"Recette",phone:"237600000000",date_of_birth:"1990-01-01",age_verified:true,consent_accepted_at:"2026-01-01T00:00:00.000Z"};
const user={id:uid,email:"patient@fixture.test",app_metadata:{provider:"email"},user_metadata:{},role:"authenticated",aud:"authenticated",created_at:"2026-01-01T00:00:00Z"};
const enc=j=>Buffer.from(JSON.stringify(j)).toString("base64url"), exp=Math.floor(Date.now()/1000)+3600;
const session={access_token:[enc({alg:"HS256",typ:"JWT"}),enc({sub:uid,exp,role:"authenticated",aud:"authenticated"}),"test"].join("."),refresh_token:"fixture",expires_at:exp,expires_in:3600,token_type:"bearer",user};
const fixture=http.createServer((q,r)=>{
 const path=new URL(q.url,db).pathname;
 r.setHeader("access-control-allow-origin","*");r.setHeader("access-control-allow-headers","*");r.setHeader("access-control-allow-methods","GET,HEAD,OPTIONS,POST");r.setHeader("content-type","application/json");r.setHeader("content-range","0-0/0");
 if(["HEAD","OPTIONS"].includes(q.method)){r.end();return;}
 let response=[];
 if(path==="/auth/v1/user")response=user;
 if(path==="/rest/v1/profiles")response=String(q.headers.accept).includes("object")?profile:[profile];
 if(path==="/rest/v1/rpc/naxa_business_function")response="client";
 if(path==="/rest/v1/fils_messages"){
  response=[{id:"active",created_at:"2026-01-01",client_archived_at:null,anonyme:false,pharmacies:{nom:"Recette active"},messages_pharmacie:[]},{id:"archived",created_at:"2026-01-01",client_archived_at:"2026-01-02",anonyme:false,pharmacies:{nom:"Recette archivée"},messages_pharmacie:[]}];
  setTimeout(()=>r.end(JSON.stringify(response)),2500);return;
 }
 r.end(JSON.stringify(response));
}).listen(3641,"127.0.0.1");
const next=spawn(process.execPath,[reqApp.resolve("next/dist/bin/next"),"dev","--webpack","-H","127.0.0.1","-p","3640"],{stdio:"inherit",env:{...process.env,NEXT_PUBLIC_SUPABASE_URL:db,NEXT_PUBLIC_SUPABASE_ANON_KEY:"fixture",NEXT_TELEMETRY_DISABLED:"1"}});
const open=async(page,path)=>{const r=await page.goto(web+path,{timeout:65000,waitUntil:"domcontentloaded"});assert.equal(r.status(),200);assert.equal(new URL(page.url()).pathname,path);};
let errors=0;
(async()=>{let browser;try{
 for(let i=0;i<55;i++){try{if((await fetch(web+"/",{signal:AbortSignal.timeout(2000)})).ok)break;}catch{}await new Promise(r=>setTimeout(r,500));}
 fs.mkdirSync("motion-proof",{recursive:true});browser=await chromium.launch();
 for(const [theme,reducedMotion] of [["jour","no-preference"],["nuit","no-preference"],["jour","reduce"],["nuit","reduce"]]){
  for(const [label,test] of Object.entries({
   messages:async (p,shot)=>{
    await open(p,"/client/messages");
    await p.locator("[aria-busy=true]").filter({hasText:"Chargement des conversations"}).waitFor();await shot("attente");
    await p.getByRole("button",{name:"Recette active",exact:false}).waitFor();await shot("conversations");
    const archived=p.getByRole("button",{name:"Archivées",exact:true});
    const video=await archived.evaluate(async button=>{
     const shell=button.parentElement, thumb=shell.querySelector('span[aria-hidden=true]');
     if(!thumb || !shell.dataset.ready) throw Error("Segment indicator unavailable");
     const values=()=>["--segment-start","--segment-end"].map(k=>parseFloat(thumb.style.getPropertyValue(k)));
     const before=values(), original=shell.querySelector('button[aria-pressed=true]'), samples=[];
     button.click();
     for(let i=0;i<4;i++){await new Promise(requestAnimationFrame);samples.push(values());}
     original.click(); // reverse before first transition finishes
     await new Promise(resolve=>setTimeout(resolve,380));
     return {before,samples,after:values(),reduced:matchMedia("(prefers-reduced-motion: reduce)").matches};
    });
    console.log("WEB_SEGMENT_INTERMEDIATE",JSON.stringify(video));
    assert(video.before.every(Number.isFinite));
    assert(video.after.every((v,i)=>Math.abs(v-video.before[i])<0.5));
    if(video.reduced) assert(video.samples.every(v=>v[0]===video.samples[0][0]&&v[1]===video.samples[0][1]));
    else assert(video.samples.some(v=>v[0]===video.before[0]&&Math.abs(v[1]-video.before[1])>0.5));
    await archived.focus();await p.keyboard.press("Enter");assert.equal(await archived.getAttribute("aria-pressed"),"true");
    await p.getByRole("button",{name:"Recette archivée",exact:false}).waitFor();
    assert.equal(await p.getByRole("button",{name:"Recette active",exact:false}).count(),0);await shot("archivees");
   },
   panier:async (p,shot)=>{
    await open(p,"/panier");
    const hold=p.getByRole("button",{name:"Maintenir pour vider"});
    await hold.waitFor();await hold.scrollIntoViewIfNeeded();await shot("avant");
    let b=await hold.boundingBox();await p.mouse.move(b.x+b.width/2,b.y+b.height/2);await p.mouse.down();
    try {await p.waitForFunction(el=>el.dataset.holding==="true",await hold.elementHandle());const held=await hold.evaluate(async b=>{
     const fill=b.querySelector("span[aria-hidden=true]");
     const frames=[];
     for(let i=0;i<5;i++){await new Promise(requestAnimationFrame);const s=getComputedStyle(fill);frames.push({scale:s.transform==="none"?1:new DOMMatrix(s.transform).a,opacity:s.opacity,transition:s.transitionDuration});}
     return frames;
    });console.log("WEB_HOLD_INTERMEDIATE",JSON.stringify(held));
    const reduced=await p.evaluate(()=>matchMedia("(prefers-reduced-motion: reduce)").matches);
    if(reduced) assert(held.every(f=>f.transition==="0s"&&f.opacity==="1"));
    else {
     assert(held.every(f=>f.transition==="1.4s"));
     assert(held.some(f=>f.scale>0&&f.scale<1));
     assert(held[held.length-1].scale>held[0].scale);
    }
    await shot("maintien");}finally{await p.mouse.up();}
    assert.equal(await p.evaluate(()=>JSON.parse(localStorage.getItem("naxa-panier-v1")).length),1);
    await p.waitForFunction(el=>el.dataset.holding==="false",await hold.elementHandle());
    if(!reduced) await p.waitForFunction(b=>{const t=getComputedStyle(b.querySelector("span[aria-hidden=true]")).transform;return t!=="none"&&new DOMMatrix(t).a<.001},await hold.elementHandle());
    p.once("dialog",d=>d.dismiss());await p.getByRole("button",{name:"Vider le panier",exact:true}).click();
    assert.equal(await p.evaluate(()=>JSON.parse(localStorage.getItem("naxa-panier-v1")).length),1);
    b=await hold.boundingBox();await p.mouse.move(b.x+b.width/2,b.y+b.height/2);await p.mouse.down();
    try{await hold.waitFor({state:"detached"});}finally{await p.mouse.up();}
    await p.waitForFunction(()=>JSON.parse(localStorage.getItem("naxa-panier-v1")).length===0);await shot("apres");
   },
   profil:async (p,shot)=>{
    await open(p,"/client/profil");
    await p.getByText("patient@fixture.test",{exact:true}).waitFor();
    await p.getByRole("button",{name:"Modifier la photo de profil"}).click();
    await p.getByRole("dialog",{name:"Photo de profil"}).waitFor();
    const image=await p.evaluate(()=>{const c=document.createElement("canvas");c.width=120;c.height=100;
      const x=c.getContext("2d");x.fillStyle="#1e7b3a";x.fillRect(0,0,120,100);return c.toDataURL("image/png").split(",")[1];});
    await p.locator('input[type="file"]').setInputFiles({name:"recette.png",mimeType:"image/png",buffer:Buffer.from(image,"base64")});
    const zoom=p.getByRole("slider",{name:"Zoom de la photo"});await zoom.waitFor();
    assert.equal(await zoom.getAttribute("min"),"1");assert.equal(await zoom.getAttribute("max"),"2.5");
    assert.equal(await zoom.getAttribute("step"),"0.05");await shot("recadrage");
    await zoom.focus();await p.keyboard.press("ArrowRight");assert.equal(await zoom.inputValue(),"1.05");
    await shot("zoom");await p.getByRole("button",{name:"Annuler le recadrage"}).click();await zoom.waitFor({state:"detached"});
   }
  })){
   if(process.env.MOTION_CHECK&&!process.env.MOTION_CHECK.split(",").includes(label))continue;
   const ctx=await browser.newContext({viewport:{width:390,height:914},reducedMotion,colorScheme:theme==="nuit"?"dark":"light",serviceWorkers:"block"});
   await ctx.tracing.start({screenshots:true,snapshots:true});
   await ctx.addCookies([{name:"naxa-age-status-v2",value:"adult",url:web},{name:"sb-127-auth-token",value:"base64-"+enc(session),url:web}]);
   await ctx.addInitScript(({theme,product,seed})=>{localStorage.setItem("naxa-theme-night-v1",theme==="nuit"?"night":"day");if(seed && !localStorage.getItem("naxa-panier-v1"))localStorage.setItem("naxa-panier-v1",JSON.stringify([{produit_id:product,nom:"Produit recette",dosage:"100 mg",quantite:1}]));},{theme,product,seed:label==="panier" || process.env.BASELINE_PROBE==="1"});
   const page=await ctx.newPage();const hydration=[];page.on("pageerror",err=>{if(/Hydration failed|hydrated/i.test(err.message)){hydration.push(err.message);console.log("HYDRATION_NOTE",theme,label,err.message.slice(0,160));}});const shot=state=>page.screenshot({path:"motion-proof/"+theme+"-"+reducedMotion+"-"+label+"-"+state+".png"});
   try {await test(page,shot);console.log("WEB_MOTION_SCREEN_PASS",theme,reducedMotion,label,"hydration-errors",hydration.length);}
   catch(e){errors++;console.error("WEB_MOTION_SCREEN_FAIL",theme,label,e.message,(await page.locator("body").innerText().catch(()=>"" )).slice(0,450));await shot("erreur").catch(()=>{});}
   finally{await ctx.tracing.stop({path:"motion-proof/"+theme+"-"+reducedMotion+"-"+label+"-trace.zip"});await ctx.close();}
  }
 }
 }finally{if(browser)await browser.close();fixture.close();next.kill("SIGTERM");}
 if(errors)process.exitCode=1;
})().catch(e=>{console.error(e);process.exitCode=1;});