
const assert=require("node:assert/strict"),http=require("node:http"),fs=require("node:fs"),{spawn}=require("node:child_process"),{createRequire}=require("node:module");
const app=createRequire(process.cwd()+"/package.json"),{chromium}=app("playwright");
const web="http://localhost:3650",db="http://127.0.0.1:3651",token="3".repeat(64);
const id="11111111-1111-4111-8111-111111111111", inv="22222222-2222-4222-8222-222222222222";
const enc=x=>Buffer.from(JSON.stringify(x)).toString("base64url");const exp=Math.floor(Date.now()/1000)+1800;
const u={id,email:"fixture@example.test",app_metadata:{provider:"email"},user_metadata:{},role:"authenticated",aud:"authenticated",created_at:"2026-01-01T00:00:00Z"};
const session={access_token:[enc({alg:"HS256",typ:"JWT"}),enc({sub:id,role:"authenticated",exp}),"fixture"].join("."),refresh_token:"fixture",expires_at:exp,expires_in:1800,token_type:"bearer",user:u};
let allowed=false, calls=0, rowStatus="pending", prepared=0, listReads=0;
const fixture=http.createServer((q,r)=>{
 if(q.url.startsWith("/rest/v1/rpc/naxa_invitation_command") && q.method==="POST"){
  let raw="";q.on("data",c=>raw+=c);q.on("end",()=>{
   r.setHeader("content-type","application/json");
   const {p_action:action,p_payload:payload}=JSON.parse(raw);
   if(action==="accept"){calls++;assert.equal(payload.token,token);
    if(!allowed){r.statusCode=403;return r.end(JSON.stringify({message:"not allowed",code:"42501"}));}
    rowStatus="accepted";return r.end(JSON.stringify({accepted:true,workspace:"pharmacy",establishmentId:id}));}
   if(action==="list"){listReads++;return r.end(JSON.stringify({canCreate:true,roles:[],invitations:[{id:inv,email:u.email,status:rowStatus,role:"promoteur",expiresAt:"2027-01-01T00:00:00Z"}]}));}
   if(action==="create"){return r.end(JSON.stringify({invitation:{id:inv,email:u.email,status:"pending",role:"promoteur",expiresAt:"2027-01-01T00:00:00Z"},delivery:{email:u.email,token:"7".repeat(64),generation:id}}));}
   if(action==="whatsapp"){prepared++;return r.end(JSON.stringify({phone:"237600000111",token:"7".repeat(64)}));}
   r.statusCode=404;r.end("{}");
  });return;
 }
 r.setHeader("content-type","application/json");r.setHeader("access-control-allow-origin","*");r.setHeader("access-control-allow-headers","*");
 if(q.method==="OPTIONS")return r.end();
 if(q.url.startsWith("/auth/v1/user")) return r.end(JSON.stringify(u));
 r.end("[]");
}).listen(3651,"127.0.0.1");
const server=spawn(process.execPath,[app.resolve("next/dist/bin/next"),"dev","--webpack","-H","localhost","-p","3650"],{env:{...process.env,NEXT_PUBLIC_SUPABASE_URL:db,NEXT_PUBLIC_SUPABASE_ANON_KEY:"fixture",NEXT_PUBLIC_SITE_URL:"https://invitations.example.test",NEXT_TELEMETRY_DISABLED:"1"},stdio:"inherit"});
const within=(value,ms,label)=>{let timer;return Promise.race([value,new Promise((_,reject)=>{timer=setTimeout(()=>reject(Error(label+" timeout "+ms)),ms);})]).finally(()=>clearTimeout(timer));};
const open=async(p,path)=>{const r=await p.goto(web+path,{timeout:65000});assert.equal(r.status(),200);};
(async()=>{let browser;try{
 for(let i=0;i<90;i++){try{if((await fetch(web+"/",{signal:AbortSignal.timeout(3000)})).ok)break;}catch{}await new Promise(r=>setTimeout(r,500));}
 browser=await chromium.launch();const ctx=await browser.newContext({viewport:{width:390,height:850},serviceWorkers:"block"});
 const errors=[];const page=await ctx.newPage();page.on("request",r=>{if(r.url().includes(token)) errors.push("token in request URL");});
 await ctx.route(web+"/boite-fictive",r=>r.fulfill({contentType:"text/html; charset=utf-8",body:"<a id=\"mail\" href='/invitation/acces#token="+token+"'>Ouvrir l’e-mail fictif</a>"}));
 await open(page,"/boite-fictive");await page.locator("a#mail").click();
 await page.getByRole("link",{name:"Se connecter"}).waitFor();assert.equal(await page.getByRole("button",{name:"Accepter l’invitation"}).count(),0);
 assert(!page.url().includes(token));
 assert.equal(await page.getByRole("link",{name:"Se connecter"}).getAttribute("href"),"/connexion?retour=%2Finvitation%2Facces");
 const ageCheck=await page.waitForFunction(()=>Boolean(sessionStorage.getItem("naxa-pending-access-invitation")));
 assert(ageCheck);assert.equal(calls,0);
 await ctx.addCookies([{name:"naxa-age-status-v2",value:"adult",url:web},{name:"sb-127-auth-token",value:"base64-"+enc(session),url:web}]);
 console.log("CLIENT_NAV", new URL(page.url()).origin); await open(page,"/invitation/acces");
 page.setDefaultTimeout(12000);
 page.on("pageerror",error=>console.log("PAGE_ERROR",error.name));
 page.on("requestfailed",request=>console.log("REQUEST_FAILED",new URL(request.url()).pathname,request.failure()?.errorText));
 const accept=page.getByRole("button",{name:"Accepter l’invitation"});
 const refused=page.waitForResponse(r=>new URL(r.url()).pathname==="/api/invitations/accept"&&r.request().method()==="POST",{timeout:14000}); console.log("REFUSAL_START"); const [,refusal]=await Promise.all([accept.click({timeout:12000}),refused]); console.log("REFUSAL_HTTP",refusal.status(),"RPC count",calls); assert.equal(refusal.status(),403);assert.equal(calls,1);await page.getByRole("alert").filter({hasText:"Cette invitation ne peut pas être acceptée"}).waitFor();
 assert.equal(await page.getByRole("link",{name:"Ouvrir mon espace"}).count(),0);
 allowed=true;const accepted=page.waitForResponse(r=>new URL(r.url()).pathname==="/api/invitations/accept"&&r.request().method()==="POST",{timeout:14000}); console.log("ACCEPT_START"); const [,approval]=await Promise.all([accept.click({timeout:12000}),accepted]); console.log("ACCEPT_HTTP",approval.status(),"RPC count",calls);assert.equal(approval.status(),200);await page.getByText("Invitation acceptée.",{exact:true}).waitFor();assert.equal(calls,2);
 assert.equal(await page.getByRole("link",{name:"Ouvrir mon espace"}).getAttribute("href"),"/pharmacie");
 assert.equal(await page.evaluate(()=>sessionStorage.getItem("naxa-pending-access-invitation")),null);
 await open(page,"/test-invitation-manager");
 await page.getByText("Acceptée",{exact:false}).waitFor();assert.equal(listReads,1);
 rowStatus="pending";
 await page.getByRole("button",{name:"Envoyer l’invitation par e-mail"}).click();
 await page.locator('p[role="status"]').filter({hasText:"Envoi non confirmé"}).waitFor();
 await page.getByRole("button",{name:"Préparer WhatsApp"}).click();
 await page.getByText("Rien n’a été envoyé.",{exact:false}).waitFor();
 assert.equal(prepared,1);assert.equal(rowStatus,"pending");
 const wa = new URL(await page.getByRole("link",{name:"Ouvrir WhatsApp"}).getAttribute("href"));
 assert.equal(wa.origin,"https://wa.me");
 assert.equal(wa.pathname,"/237600000111");
 assert.ok(wa.searchParams.get("text").includes("https://invitations.example.test/invitation/acces#token="+"7".repeat(64)));
 assert.equal(new URL(page.url()).origin,web); // aucune navigation vers WhatsApp
 assert.deepEqual(errors,[]);
 await page.screenshot({path:"invitation-proof.png"});console.log("INVITATION_WEB_CHROMIUM_PASS synthetic age/connection/deny/accept/reload/whatsapp; no token URL");
 await ctx.close();
 } finally { fixture.closeAllConnections();fixture.close();server.kill("SIGTERM"); if(browser)await within(browser.close(),6000,"Browser shutdown").catch(()=>{}); }
})().catch(e=>{console.error(e);process.exitCode=1;});
