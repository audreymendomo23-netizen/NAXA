"use strict";
const assert=require("node:assert/strict");
const {chromium}=require("playwright");
(async()=>{
 const origin="http://127.0.0.1:3000";
 const browser=await chromium.launch({headless:true});
 try{
  const ctx=await browser.newContext();
  await ctx.addCookies([{name:"naxa-age-status-v2",value:"adult",url:origin}]);
  const page=await ctx.newPage();
  await page.goto(origin+"/b00-runtime-probe.html");await page.waitForFunction(()=>Boolean(window.b00Client));
  const signIn=await page.evaluate(async()=>{const {data,error}=await window.b00Client.auth.signInWithPassword({email:"b00-runtime@example.invalid",password:"B00LocalFixtureOnly!2026"});return {error:error?.code,opaque:data.session?.refresh_token.startsWith("naxa_"),uid:data.user?.id};});
  assert.equal(signIn.error,undefined);assert.equal(signIn.opaque,true);assert.ok(signIn.uid);
  const initial=await ctx.request.get(origin+"/admin/b00-runtime-probe",{maxRedirects:0});
  assert.equal(initial.status(),200,"SSR and middleware accept registered browser session");
  assert.equal((await initial.json()).uid,signIn.uid);
  await page.reload();await page.waitForFunction(()=>Boolean(window.b00Client));
  const renewal=await page.evaluate(async()=>{const {data:before}=await window.b00Client.auth.getSession();const {data,error}=await window.b00Client.auth.refreshSession();return {ok:!error&&!!data.session,rotated:before.session?.refresh_token!==data.session?.refresh_token,opaque:data.session?.refresh_token.startsWith("naxa_")};});
  assert.deepEqual(renewal,{ok:true,rotated:true,opaque:true});
  assert.equal((await ctx.request.get(origin+"/admin/b00-runtime-probe",{maxRedirects:0})).status(),200);
  const revoke=await page.evaluate(async()=>{const {data}=await window.b00Client.auth.getSession();const r=await fetch("/api/v1/auth/family?operation=logout%3Alocal",{method:"POST",headers:{Authorization:"Bearer "+data.session.access_token}});return r.status;});
  assert.equal(revoke,204);
  const denied=await ctx.request.get(origin+"/admin/b00-runtime-probe",{maxRedirects:0});
  assert.ok([302,303,307,308,401].includes(denied.status()),"revoked SSR cookie denied");
  assert.equal(await page.evaluate(async()=>{const {data}=await window.b00Client.auth.getUser();return Boolean(data.user);}),false);
  console.log("NAXA_B00_BROWSER_SSR_PASS — browser SDK, rotation, cookies, middleware and revoked session denial");
 }finally{await browser.close()}
})().catch(e=>{console.error(e.message);process.exitCode=1});
