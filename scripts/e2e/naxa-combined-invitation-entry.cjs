const assert=require("node:assert/strict");
const {chromium}=require(process.env.PLAYWRIGHT_CORE_PATH);
(async()=>{
 const base="http://127.0.0.1:3138", path="/invitation/acces", token="ab".repeat(32);
 const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH,args:["--no-sandbox"]});
 try {
  const ctx=await browser.newContext({locale:"fr-FR",serviceWorkers:"block"});
  await ctx.route("**/*", r=>new URL(r.request().url()).origin===base?r.continue():r.abort());
  const p=await ctx.newPage();
  await p.goto(base+path+"#token="+token);
  const link=p.getByRole("link",{name:"Se connecter",exact:true});
  await link.waitFor({state:"visible"});
  assert.equal(p.url(),base+path);
  assert.equal(await p.getByRole("button",{name:"Accepter l’invitation"}).count(),0);
  assert.equal(await link.getAttribute("href"),"/connexion?retour=%2Finvitation%2Facces");
  await ctx.addCookies([{name:"naxa-age-status-v2",value:"adult",url:base}]);
  await p.evaluate(()=>localStorage.setItem("naxa-home-age-declaration-v1", JSON.stringify({confirmed:true,at:Date.now()})));
  await link.click();
  await p.waitForURL(url=>url.pathname==="/connexion"&&url.searchParams.get("retour")===path);
  await p.locator("[data-naxa-login-page] #username").waitFor({state:"visible"});
  // Simulates browser return; no external IdP or real user is contacted.
  await p.goto(base+path);
  await p.getByRole("link",{name:"Se connecter",exact:true}).waitFor({state:"visible"});
  assert.equal(await p.evaluate(()=>sessionStorage.getItem("naxa-pending-access-invitation")),token);
  assert(!p.url().includes(token));
  console.log("PASS Chromium: invitation sans cookie d’âge, fragment effacé, entrée connexion distincte, retour local conserve l’invitation");
 } finally { await browser.close(); }
})().catch(e=>{console.error(e);process.exitCode=1});
