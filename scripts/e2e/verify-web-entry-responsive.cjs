// Local test only. Run against a development or production build connected to a fictional backend.
const assert = require("node:assert/strict");
const { chromium } = require(process.env.PLAYWRIGHT_CORE_PATH || "playwright-core");

async function run() {
  const origin = new URL(process.env.NAXA_LOCAL_URL || "http://127.0.0.1:3138");
  assert.ok(["127.0.0.1", "localhost"].includes(origin.hostname), "Local fixture only");
  const browser = await chromium.launch({ executablePath: process.env.CHROMIUM_PATH || undefined, args: ["--no-sandbox"] });
  try {
    const login = "[data-naxa-login-page]";
    const home = "[data-naxa-public-home]";
    for (const viewport of [{width: 320, height: 568}, {width: 390, height: 844}, {width: 768, height: 1024}, {width: 1280, height: 800}, {width: 844, height: 390}]) {
      const ctx = await browser.newContext({ viewport, locale: "fr-FR", reducedMotion: "reduce" });
      await ctx.route("**/*", route => new URL(route.request().url()).origin === origin.origin ? route.continue() : route.abort());
      await ctx.addCookies([{ name:"naxa-age-status-v2", value:"adult", url:origin.origin }]);
      await ctx.addInitScript(() => {
        localStorage.setItem("naxa-home-age-declaration-v1", JSON.stringify({ confirmed:true, at:Date.now() }));
        localStorage.setItem("naxa-langue", "fr");
      });
      const page = await ctx.newPage();
      await page.goto(origin.href);
      await page.locator(home).waitFor({state:"visible"});
      assert.equal(await page.locator("#username").count(), 0);
      await page.locator("[data-naxa-public-search]").waitFor({state:"visible"});
      await checkWidth(page, home);
      await page.locator("[data-naxa-sign-in-link]").click();
      await page.waitForURL(u => u.pathname === "/connexion");
      await page.locator(`${login} #username`).waitFor({state:"visible"});
      assert.equal(await page.locator("[data-naxa-public-search]").count(), 0);
      assert.equal(await page.getByRole("heading", { level:1, name:"Votre espace NAXA+" }).count(), 1);
      await checkWidth(page, login);
      await page.goBack();
      await page.locator(home).waitFor({state:"visible"});

      const direct = new URL("/connexion?espace=client&retour=%2Fclient", origin);
      await page.goto(direct.href);
      await page.locator(`${login} #password`).waitFor({state:"visible"});
      assert.equal(new URL(page.url()).search, direct.search);
      await page.getByRole("link", {name:"Continuer en visiteur", exact:true}).click();
      await page.locator(home).waitFor({state:"visible"});
      const manifest = await page.evaluate(async () => (await fetch(document.querySelector('link[rel="manifest"]').href)).json());
      assert.equal(manifest.start_url, "/");
      assert.equal(manifest.display, "standalone");
      console.log(`PASS entrée Web ${viewport.width}x${viewport.height}, rôle/retour + manifest PWA`);
      await ctx.close();
    }
    if (process.env.NAXA_CHECK_SW === "1") {
      const ctx = await browser.newContext({ viewport:{width:390,height:844}, locale:"fr-FR", reducedMotion:"reduce" });
      await ctx.addCookies([{name:"naxa-age-status-v2",value:"adult",url:origin.origin}]);
      await ctx.addInitScript(() => {
        localStorage.setItem("naxa-home-age-declaration-v1", JSON.stringify({confirmed:true,at:Date.now()}));
      });
      const page = await ctx.newPage();
      const swEvidence = [];
      ctx.on("serviceworker", worker => swEvidence.push(["worker",new URL(worker.url()).pathname]));
      ctx.on("requestfailed", req => {
        if (req.serviceWorker()) swEvidence.push(["failed", new URL(req.url()).pathname,req.failure()?.errorText]);
      });
      ctx.on("response", res => {
        if (res.request().serviceWorker() && res.status() >= 400) swEvidence.push(["error", new URL(res.url()).pathname,res.status()]);
      });
      page.on("console", msg => {
        if (msg.text().startsWith("Mode hors ligne indisponible")) swEvidence.push(["registration", msg.text()]);
      });
      await page.addInitScript(() => {
        window.__swStates = [];
        navigator.serviceWorker.addEventListener("controllerchange", () => window.__swStates.push("controlling"));
      });
      await page.goto(origin.href);
      await page.locator(home).waitFor({state:"visible"});
      // La précache statique ne doit pas rediriger le worker.
      const anonymous = await browser.newContext();
      const fallback = await anonymous.request.get(new URL("/offline.html", origin).href, {maxRedirects:0});
      assert.equal(fallback.status(), 200, "Offline fallback is a public static asset");
      await anonymous.close();
      await page.waitForFunction(() => !!navigator.serviceWorker.controller, undefined, {timeout:30000}).catch(async error => {
        const registrations = await page.evaluate(async () => (await navigator.serviceWorker.getRegistrations()).map(r => ({scope:r.scope, active:r.active?.state, waiting:r.waiting?.state, installing:r.installing?.state})));
        const evidence = await page.evaluate(async () => {
          const response = await fetch("/sw.js", {cache:"no-store"});
          const result = { status:response.status, url:response.url, mime:response.headers.get("content-type"), registration:null };
          try {
            await navigator.serviceWorker.register("/sw.js");
            result.registration = "accepted";
          } catch (e) {
            result.registration = String(e);
          }
          return result;
        });
        throw new Error(`Service worker absent : ${JSON.stringify({registrations,evidence,swEvidence})}`, {cause:error});
      });
      await page.goto(new URL("/connexion", origin).href);
      await page.locator(`${login} #username`).waitFor({state:"visible"});
      const query = new URL("/connexion?espace=client&retour=%2Fclient", origin);
      await page.goto(query.href);
      await page.locator(`${login} #username`).waitFor({state:"visible"});
      const cacheNames = await page.evaluate(() => caches.keys());
      assert.ok(cacheNames.includes("naxa-pharmacy-login-v6"), "Login shell actually entered the PWA cache");
      const leaks = await page.evaluate(async href => {
        const hits = await Promise.all((await caches.keys()).map(async name => !!(await (await caches.open(name)).match(href))));
        return hits.some(Boolean);
      },query.href);
      assert.equal(leaks, false, "No personalized navigation URL in Cache Storage");
      console.log("PASS PWA worker actif et retour de connexion jamais conservé dans les caches");
      await ctx.close();
    }
  } finally {
    await browser.close();
  }
}
async function checkWidth(page, selector) {
  assert.ok(await page.locator(selector).evaluate(el => {
    const width = document.documentElement.clientWidth;
    const box = el.getBoundingClientRect();
    return document.documentElement.scrollWidth <= width + 1 && box.x >= 0 && box.right <= width + 1;
  }), `No horizontal overflow: ${selector}`);
}

run().catch(error => { console.error(error); process.exitCode = 1; });
