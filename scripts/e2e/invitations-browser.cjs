
const assert=require("node:assert/strict"),http=require("node:http"),fs=require("node:fs"),{spawn}=require("node:child_process"),{createRequire}=require("node:module");
const app=createRequire(process.cwd()+"/package.json"),{chromium}=app("playwright");
const web="http://127.0.0.1:3650",db="http://127.0.0.1:3651",token="3".repeat(64);
const id="11111111-1111-4111-8111-111111111111", inv="22222222-2222-4222-8222-222222222222";
const enc=x=>Buffer.from(JSON.stringify(x)).toString("base64url");const exp=Math.floor(Date.now()/1000)+1800;
const u={id,email:"fixture@example.test",app_metadata:{provider:"email"},user_metadata:{},role:"authenticated",aud:"authenticated",created_at:"2026-01-01T00:00:00Z"};
const session={access_token:[enc({alg:"HS256",typ:"JWT"}),enc({sub:id,role:"authenticated",exp}),"fixture"].join("."),refresh_token:"fixture",expires_at:exp,expires_in:1800,token_type:"bearer",user:u};
const fixture=http.createServer((q,r)=>{
 r.setHeader("content-type","application/json");r.setHeader("access-control-allow-origin","*");r.setHeader("access-control-allow-headers","*");
 if(q.method==="OPTIONS")return r.end();
 if(q.url.startsWith("/auth/v1/user")) return r.end(JSON.stringify(u));
 r.end("[]");
}).listen(3651,"127.0.0.1");
const server=spawn(process.execPath,[app.resolve("next/dist/bin/next"),"dev","--webpack","-H","127.0.0.1","-p","3650"],{env:{...process.env,NEXT_PUBLIC_SUPABASE_URL:db,NEXT_PUBLIC_SUPABASE_ANON_KEY:"fixture",NEXT_TELEMETRY_DISABLED:"1"},stdio:"inherit"});
const open=async(p,path)=>{const r=await p.goto(web+path,{timeout:65000});assert.equal(r.status(),200);};
(async()=>{let browser;try{
 for(let i=0;i<90;i++){try{if((await fetch(web+"/",{signal:AbortSignal.timeout(3000)})).ok)break;}catch{}await new Promise(r=>setTimeout(r,500));}
 browser=await chromium.launch();const ctx=await browser.newContext({viewport:{width:390,height:850},serviceWorkers:"block"});
 const errors=[];const page=await ctx.newPage();page.on("request",r=>{if(r.url().includes(token)) errors.push("token in request URL");});
 let allowed=false, calls=0, rowStatus="pending", prepared=0, listReads=0;
 await ctx.route("**/api/invitations**",async r=>{
  const path=new URL(r.request().url()).pathname,method=r.request().method();
  if(path==="/api/invitations/accept"&&method==="POST"){
   calls++;assert.equal(r.request().postDataJSON().token,token);
   if(!allowed)return r.fulfill({status:403,json:{error:"not_allowed"}});
   rowStatus="accepted";return r.fulfill({json:{accepted:true,workspace:"pharmacy",establishmentId:id}});
  }
  if(path==="/api/invitations/"+inv+"/whatsapp"&&method==="POST"){
   prepared++;return r.fulfill({json:{maskedPhone:"••• 111",whatsappUrl:"https://wa.me/237600000111?text=Invitation%20fictive"}});
  }
  if(path==="/api/invitations"&&method==="GET"){
   listReads++;return r.fulfill({json:{canCreate:true,roles:[],invitations:[{id:inv,email:u.email,status:rowStatus,role:"promoteur",expiresAt:"2027-01-01T00:00:00Z"}]}});
  }
  return r.abort();
 });
 await ctx.route(web+"/boite-fictive",r=>r.fulfill({contentType:"text/html",body:"<a href='/invitation/acces#token="+token+"'>Ouvrir l’e-mail fictif</a>"}));
 await open(page,"/boite-fictive");await page.getByRole("link",{name:"Ouvrir l’e-mail fictif"}).click();
 await page.getByRole("link",{name:"Se connecter"}).waitFor();assert.equal(await page.getByRole("button",{name:"Accepter l’invitation"}).count(),0);
 assert(!page.url().includes(token));
 assert.equal(await page.getByRole("link",{name:"Se connecter"}).getAttribute("href"),"/connexion?retour=%2Finvitation%2Facces");
 const ageCheck=await page.waitForFunction(()=>sessionStorage.getItem("naxa-pending-access-invitation")!=="");
 assert(ageCheck);assert.equal(calls,0);
 await ctx.addCookies([{name:"naxa-age-status-v2",value:"adult",url:web},{name:"sb-127-auth-token",value:"base64-"+enc(session),url:web}]);
 await open(page,"/invitation/acces");
 const accept=page.getByRole("button",{name:"Accepter l’invitation"});
 await accept.click();await page.getByRole("alert").filter({hasText:"Cette invitation ne peut pas être acceptée"}).waitFor();
 assert.equal(await page.getByRole("link",{name:"Ouvrir mon espace"}).count(),0);
 allowed=true;await accept.click();await page.getByText("Invitation acceptée.",{exact:true}).waitFor();assert.equal(calls,2);
 assert.equal(await page.getByRole("link",{name:"Ouvrir mon espace"}).getAttribute("href"),"/pharmacie");
 assert.equal(await page.evaluate(()=>sessionStorage.getItem("naxa-pending-access-invitation")),null);
 await open(page,"/test-invitation-manager");
 await page.getByText("Acceptée",{exact:false}).waitFor();assert.equal(listReads,1);
 rowStatus="pending";
 await page.getByRole("button",{name:"Actualiser la liste"}).click();
 await page.getByRole("button",{name:"Préparer WhatsApp"}).click();
 await page.getByText("Rien n’a été envoyé.",{exact:false}).waitFor();
 assert.equal(prepared,1);assert.equal(rowStatus,"pending");
 assert.match(await page.getByRole("link",{name:"Ouvrir WhatsApp"}).getAttribute("href"),/^https:\/\/wa\.me\//);
 assert.deepEqual(errors,[]);
 await page.screenshot({path:"invitation-proof.png"});console.log("INVITATION_WEB_CHROMIUM_PASS synthetic age/connection/deny/accept/reload/whatsapp; no token URL");
 await ctx.close();
 } finally {if(browser)await browser.close();fixture.close();server.kill("SIGTERM");}
})().catch(e=>{console.error(e);process.exitCode=1;});
