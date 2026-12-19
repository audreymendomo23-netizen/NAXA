const assert=require("node:assert/strict"), {spawn}=require("node:child_process"), fs=require("node:fs"),{createRequire}=require("node:module");
const requireApp=createRequire(process.cwd()+"/package.json"), {chromium}=requireApp("playwright");
const port=3634, origin="http://127.0.0.1:"+port;
const uid="aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa", id="bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb", pharmacy="cccccccc-cccc-4ccc-8ccc-cccccccccccc";
const user={id:uid,email:"patient@fixture.test",app_metadata:{provider:"email"},user_metadata:{},role:"authenticated",aud:"authenticated",created_at:"2026-01-01T00:00:00Z"};
const enc=(j)=>Buffer.from(JSON.stringify(j)).toString("base64url"), exp=Math.floor(Date.now()/1000)+3600;
const session={access_token:[enc({alg:"HS256",typ:"JWT"}),enc({sub:uid,exp,role:"authenticated",aud:"authenticated"}),"test"].join("."),refresh_token:"fixture",expires_at:exp,expires_in:3600,token_type:"bearer",user};
const next=spawn(process.execPath,[requireApp.resolve("next/dist/bin/next"),"dev","--webpack","-H","127.0.0.1","-p",String(port)],{stdio:"inherit",env:{...process.env,NEXT_PUBLIC_SUPABASE_URL:"https://build-test.supabase.co",NEXT_PUBLIC_SUPABASE_ANON_KEY:"fixture",NEXT_TELEMETRY_DISABLED:"1"}});
async function ready(){
 for(let i=0;i<90;i++) { try{const r=await fetch(origin+"/", {signal:AbortSignal.timeout(2000)});if(r.ok)return;}catch{} await new Promise(r=>setTimeout(r,500)); }
 throw Error("Next ne répond pas");
}
const name="Médicament recette";
const row={pharmacie_id:pharmacy,nom:"Pharmacie recette",lat:4.04,lng:9.7,adresse:"Douala",quartier:"Centre",distance_km:1.2,trouves:1,total_prix:1200,items:[{produit_id:id,nom:name,dosage:"100 mg",prix:1200}]};
const initialPath="/resultats?q=recette";
(async()=>{let browser;try{
  await ready();
  fs.mkdirSync("favorites-proof",{recursive:true});
  browser=await chromium.launch({headless:true});
  for(const mode of [{theme:"jour",reducedMotion:"no-preference"},{theme:"nuit",reducedMotion:"reduce"}]){
   let saved=null, writes=0, fail=false, hold;
   const ctx=await browser.newContext({viewport:{width:390,height:914},reducedMotion:mode.reducedMotion,colorScheme:mode.theme==="nuit"?"dark":"light",serviceWorkers:"block"});
   await ctx.tracing.start({screenshots:true,snapshots:true});
   await ctx.addCookies([{name:"naxa-age-status-v2",value:"adult",url:origin},{name:"sb-build-test-auth-token",value:"base64-"+enc(session),url:origin}]);
   await ctx.addInitScript(t=>localStorage.setItem("naxa-theme-night-v1",t==="nuit"?"night":"day"),mode.theme);
   await ctx.route("https://build-test.supabase.co/**",async r=>{
    const {pathname}=new URL(r.request().url()), method=r.request().method();
    const headers={"access-control-allow-origin":"*","access-control-allow-headers":"*","access-control-allow-methods":"GET,POST,DELETE,OPTIONS"};
    if(method==="OPTIONS")return r.fulfill({status:204,headers});
    const send=(json,status=200)=>r.fulfill({json,status,headers});
    if(pathname==="/auth/v1/user")return send(user);
    if(pathname==="/rest/v1/rpc/search_pharmacies")return send([row]);
    if(pathname==="/rest/v1/pharmacies")return send([{id:pharmacy,ville:"Douala",visible_recherche:true,est_demo:false,archivee_le:null}]);
    if(pathname==="/rest/v1/favoris_client"){
     if(method==="POST"){
      if(fail){if(hold)await hold;return send({message:"fixture refused"},500);}
      const data=r.request().postDataJSON();saved=Array.isArray(data)?data[0]:data;writes++;return send([]);
     }
     if(method==="DELETE"){saved=null;writes++;return send([]);}
     return send(saved?[saved]:[]);
    }
    return send([]);
   });
   await ctx.route("**/api/medicaments/recherche?**",r=>r.fulfill({json:{results:[]}}));
   const page=await ctx.newPage();
   try{
    const response=await page.goto(origin+initialPath,{timeout:65000});assert.equal(response.status(),200);assert.equal(new URL(page.url()).pathname,"/resultats");
    const add=page.getByRole("button",{name:"Ajouter "+name+" aux favoris",exact:true});
    const remove=page.getByRole("button",{name:"Retirer "+name+" des favoris",exact:true});
    const shot=async label=>page.screenshot({path:"favorites-proof/"+mode.theme+"-"+label+".png"});
    await add.waitFor();assert.equal(await add.getAttribute("aria-pressed"),"false");

    const expand=page.getByRole("button",{name:"Rechercher dans NAXA",exact:true});
    await expand.waitFor();const panel=page.locator('div[data-naxa-client-search][data-open]');
    await expand.focus();await page.keyboard.press("Enter");await panel.locator('form').waitFor();
    const first=await panel.locator("form").evaluate(async el=>{
      const out=[];for(let i=0;i<12;i++){await new Promise(requestAnimationFrame);const s=getComputedStyle(el);out.push([s.clipPath,s.opacity,s.transitionDuration]);}
      return out;
    });
    console.log("SEARCH_FRAME_VALUES",JSON.stringify(first));
    if(mode.reducedMotion==="reduce") assert(first.every(v=>v[0]===first[0][0]&&v[2]==="0s"));
    else assert(new Set(first.map(v=>v[0])).size>2);
    await page.keyboard.press("Escape");
    await page.waitForFunction(()=>document.activeElement?.getAttribute("aria-label")==="Rechercher dans NAXA");
    await expand.focus();await page.keyboard.press("Enter");await page.keyboard.press("Escape");
    await page.waitForFunction(()=>document.querySelector('div[data-naxa-client-search][data-open]')?.dataset.open==="false");
    await page.evaluate(name=>{
      const samples=[];window.motionHeartFrames=samples;
      const tick=()=>{const svg=[...document.querySelectorAll('button[aria-label]')].find(b=>b.getAttribute('aria-label').includes(name)&&b.querySelector('svg[data-selected]'))?.querySelector('svg[data-selected]');
        const fill=svg?.querySelector('g[clip-path] > g');if(!fill)return;
        if(svg.dataset.selected==="true"){const s=getComputedStyle(fill);samples.push([s.transform,s.transitionDuration]);}
        if(samples.length<16) requestAnimationFrame(tick);
      };requestAnimationFrame(tick);
    },name);
    await add.click();await remove.waitFor();
    await page.waitForFunction(()=>window.motionHeartFrames?.length===16);
    const heart=await page.evaluate(()=>window.motionHeartFrames);
    console.log("HEART_FRAME_VALUES",JSON.stringify(heart));
    if(mode.reducedMotion==="reduce") assert(heart.every(v=>v[0]===heart[0][0]&&v[1]==="0s"));
    else assert(new Set(heart.map(v=>v[0])).size>2 && heart.every(v=>v[1]==="0.8s"));
    await shot("motion-ui");
    console.log("SEARCH_HEART_MOTION_PASS",mode.theme,mode.reducedMotion);
   }finally{await ctx.tracing.stop({path:"favorites-proof/"+mode.theme+"-trace.zip"});await ctx.close();}
  }
 }finally{if(browser)await browser.close();next.kill("SIGTERM");}})().catch(e=>{console.error(e);process.exitCode=1;});
