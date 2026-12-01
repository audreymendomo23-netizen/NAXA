"use strict";
const assert=require("node:assert/strict");
const fs=require("node:fs");
const {chromium}=require("playwright");
const {readAccessTokenFromCookies}=require("./read-ssr-access-token.cjs");
const origin="http://127.0.0.1:3000",replay="https://pwfftcsjyeibxxqhwysw.supabase.co";
assert.equal(process.env.NAXA_STORAGE_E2E_URL,replay);
const password=fs.readFileSync(process.env.NAXA_STORAGE_E2E_ADMIN_PASSWORD_FILE,"utf8");
const username="e2e_admin_261104",anon=process.env.NAXA_STORAGE_E2E_ANON_KEY;
const pages=[
 [11,"/admin/promoteurs","Dossiers Promoteurs & pharmacies","Liste des dossiers pharmacies"],
 [12,"/admin/promoteurs","Dossiers Promoteurs & pharmacies","Suspensions disciplinaires Promoteurs"],
 [13,"/admin/abonnements-partenaires","Règlements d’abonnements partenaires"],
 [14,"/admin/geolocalisation","Géolocalisation des pharmacies","Garde-fous de qualité"],
 [18,"/admin/rappels-lots","Avis réseau de rappel de lot","Historique et accusés de réception"]
];
async function revoke(token){
 const r=await fetch(replay+"/auth/v1/logout?scope=local",{method:"POST",headers:{apikey:anon,Authorization:"Bearer "+token}});
 assert.ok(r.ok,"local fixture logout HTTP "+r.status);
}
(async()=>{
 // Provider-level password verification distinguishes bad credentials from app guards.
 const provider=await fetch(replay+"/auth/v1/token?grant_type=password",{method:"POST",headers:{apikey:anon,"Content-Type":"application/json"},body:JSON.stringify({email:process.env.NAXA_STORAGE_E2E_ADMIN_EMAIL,password})});
 assert.ok(provider.ok,"provider password HTTP "+provider.status);
 const pair=await provider.json();
 try{
  assert.ok(pair.access_token&&pair.user?.id,"provider session missing");
  assert.notEqual(pair.user.user_metadata?.naxa_signup_pending,true,"fixture still pending");
  console.log("ADMIN_PROVIDER_PASSWORD_PASS");
 }finally{if(pair.access_token)await revoke(pair.access_token);}
 const browser=await chromium.launch({headless:true});
 let token;
 const guest=await browser.newContext(),ctx=await browser.newContext({viewport:{width:1440,height:900}});
 try{
  for(const c of [guest,ctx])await c.addCookies([{name:"naxa-age-status-v2",value:"adult",url:origin}]);
  const denied=await guest.request.get(origin+"/admin/promoteurs",{maxRedirects:0});
  assert.ok([302,303,307,308].includes(denied.status()),"guest Admin route must redirect");
  assert.equal(new URL(denied.headers().location,origin).pathname,"/connexion");
  assert.equal((await guest.request.get(origin+"/api/v1/auth/session")).status(),401);
  console.log("ADMIN_GUEST_DENIAL_PASS");
  const bad=await guest.request.post(origin+"/api/auth/login",{data:{username,password:password+"wrong",espace:null,remember:false}});
  assert.equal(bad.status(),401,"bad password must be rejected");
  assert.equal((await guest.cookies()).some(c=>/^sb-.*-auth-token(?:\.\d+)?$/.test(c.name)),false);
  console.log("ADMIN_WRONG_PASSWORD_DENIAL_PASS");
  // API contract is checked on an independent HTTP context. The UI uses a
  // full document navigation, which can release the CDP response body.
  // Do not intercept, delay or mock the real login request.
  const apiContext=await browser.newContext();
  let apiToken;
  try {
   const apiLogin=await apiContext.request.post(origin+"/api/auth/login",{data:{username,password,espace:null,remember:false},timeout:45000});
   assert.equal(apiLogin.status(),200,"Admin API login HTTP "+apiLogin.status());
   const loginData=await apiLogin.json();
   assert.equal(loginData.ok,true);
   assert.equal(loginData.espace,"admin");
   apiToken=readAccessTokenFromCookies(await apiContext.cookies());
   const apiSession=await apiContext.request.get(origin+"/api/v1/auth/session",{headers:{Authorization:"Bearer "+apiToken}});
   assert.equal(apiSession.status(),200,"Admin API session HTTP "+apiSession.status());
   const apiData=await apiSession.json();
   assert.equal(apiData.user.id,pair.user.id);
   assert.equal(apiData.profile.role,"admin");
   assert.equal(apiData.profile.activeRole,"admin");
   assert.equal(apiData.profile.activeWorkspace,"admin");
   console.log("ADMIN_API_CONTRACT_PASS");
  } finally {
   try {
    if(!apiToken){try{apiToken=readAccessTokenFromCookies(await apiContext.cookies());}catch{/* no issued session */}}
    if(apiToken)await revoke(apiToken);
   }finally{await apiContext.close();}
  }
  const page=await ctx.newPage();
  await page.goto(origin+"/connexion?retour="+encodeURIComponent("/admin/promoteurs"));
  await page.locator("#username").fill(username);
  await page.locator("#password").fill(password);
  const responsePromise=page.waitForResponse(r=>new URL(r.url()).pathname==="/api/auth/login"&&r.request().method()==="POST",{timeout:60000});
  await page.getByRole("button",{name:"Connexion",exact:true}).click();
  const response=await responsePromise;
  assert.equal(response.status(),200,"application Admin login HTTP "+response.status());
  console.log("ADMIN_UI_LOGIN_HTTP_200");
  await page.waitForURL(u=>u.pathname==="/admin/promoteurs",{timeout:60000,waitUntil:"domcontentloaded"});
  token=readAccessTokenFromCookies(await ctx.cookies());
  const session=await ctx.request.get(origin+"/api/v1/auth/session",{headers:{Authorization:"Bearer "+token}});
  assert.equal(session.status(),200,"native session endpoint HTTP "+session.status());
  const data=await session.json();
  assert.equal(data.user.id,pair.user.id);
  assert.equal(data.profile.role,"admin");assert.equal(data.profile.activeRole,"admin");assert.equal(data.profile.activeWorkspace,"admin");
  console.log("ADMIN_LOGIN_SSR_ROLE_PASS");
  let successes=0;
  for(const [n,path,title,sub] of pages){
   try{
    const r=await page.goto(origin+path,{waitUntil:"domcontentloaded",timeout:45000});
    assert.ok(r?.ok(),"document HTTP "+r?.status());
    assert.equal(new URL(page.url()).pathname,path,"unexpected redirect");
    await page.getByRole("heading",{name:title,exact:true}).first().waitFor({timeout:20000});
    if(sub)await page.getByRole("heading",{name:sub,exact:true}).first().waitFor({timeout:20000});
    if(n===18)await page.getByRole("button",{name:"Actualiser",exact:true}).click({timeout:15000});
    successes++;console.log("B1_ADMIN "+n+" PASS");
   }catch(e){console.error("B1_ADMIN "+n+" FAIL — "+String(e.message).split("\n")[0].slice(0,200));}
  }
  const reloaded=await page.reload({waitUntil:"domcontentloaded"});
  assert.ok(reloaded?.ok(),"reload HTTP "+reloaded?.status());
  assert.equal(new URL(page.url()).pathname,"/admin/rappels-lots","session survives reload");
  await page.getByRole("heading",{name:"Avis réseau de rappel de lot",exact:true}).waitFor({timeout:20000});
  console.log("ADMIN_SSR_RELOAD_PASS");
  console.log("B1_ADMIN_SUMMARY "+successes+"/5");
  assert.equal(successes,5,"Admin page coverage incomplete");
 }finally{
  try{
   if(!token){try{token=readAccessTokenFromCookies(await ctx.cookies());}catch{/* no issued session */}}
   if(token)await revoke(token);
  }finally{await guest.close();await ctx.close();await browser.close();}
 }
})().catch(e=>{console.error("ADMIN_AUTH_FAIL — "+String(e.message).split("\n")[0].slice(0,220));process.exitCode=1;});
