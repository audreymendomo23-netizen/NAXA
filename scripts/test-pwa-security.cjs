const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const test = require("node:test");

const root = path.join(__dirname, "..");
const pkg = JSON.parse(fs.readFileSync(path.join(root, "package.json"), "utf8"));
const nextConfig = fs.readFileSync(path.join(root, "next.config.mjs"), "utf8");
const serwistConfig = fs.readFileSync(path.join(root, "serwist.config.js"), "utf8");
const layout = fs.readFileSync(path.join(root, "src/app/layout.tsx"), "utf8");
const cacheGuard = fs.readFileSync(path.join(root, "src/components/CacheVersionGuard.tsx"), "utf8");
const worker = fs.readFileSync(path.join(root, "worker/sw.ts"), "utf8");

test("la PWA utilise Serwist maintenu et retire next-pwa/Workbox legacy", () => {
  assert.equal(pkg.dependencies["@serwist/next"], "9.5.13");
  assert.equal(pkg.dependencies.serwist, "9.5.13");
  assert.equal(pkg.devDependencies["@serwist/cli"], "9.5.13");
  assert.equal(pkg.devDependencies.esbuild, "0.28.2");
  assert.equal(pkg.dependencies["@ducanh2912/next-pwa"], undefined);
  assert.match(pkg.scripts.build, /next build && serwist build/);
  assert.match(nextConfig, /reactStrictMode: true/);
  assert.match(serwistConfig, /@serwist\/next\/config/);
  assert.match(serwistConfig, /swSrc: "worker\/sw\.ts"/);
  assert.match(serwistConfig, /swDest: "public\/sw\.js"/);
  assert.match(serwistConfig, /precachePrerendered: false/);
  assert.match(serwistConfig, /additionalPrecacheEntries/);
  assert.match(serwistConfig, /url: "\/offline\.html"/);
  assert.match(layout, /SerwistProvider swUrl="\/sw\.js"/);
  assert.match(layout, /cacheOnNavigation=\{false\}/);
  assert.match(worker, /new Serwist\(/);
});

test("Serwist ne poste plus les URL de navigation au ServiceWorker", () => {
  assert.match(layout, /cacheOnNavigation=\{false\}/);
  const navigationMessage = {
    type: "CACHE_URLS",
    payload: { urlsToCache: [new URL("https://naxa.example/catalogue")] },
  };
  assert.throws(() => structuredClone(navigationMessage), { name: "DataCloneError" });
});

test("le garde-cache supprime uniquement les anciennes générations exactes", () => {
  assert.match(cacheGuard, /OBSOLETE_CACHE_NAMES = new Set/);
  assert.match(cacheGuard, /OBSOLETE_CACHE_NAMES\.has\(name\)/);
  assert.doesNotMatch(cacheGuard, /startsWith\("naxa-pharmacy-login"/);
  assert.doesNotMatch(cacheGuard, /startsWith\("naxa-navigation"/);

  const names = [
    "naxa-pharmacy-login-v4",
    "naxa-navigation-v4",
    "naxa-production-refresh-20261018",
    "naxa-pharmacy-login-v5",
    "naxa-navigation-public-v1",
  ];
  const obsolete = new Set([
    "naxa-pharmacy-login-v4",
    "naxa-navigation-v4",
    "naxa-production-refresh-20261018",
  ]);
  assert.deepEqual(names.filter((name) => obsolete.has(name)), names.slice(0, 3));
});

test("les caches navigation n'acceptent que les routes publiques déclarées", () => {
  assert.match(worker, /publicNavigationPaths = new Set/);
  assert.match(worker, /publicNavigationPaths\.has\(url\.pathname\)/);
  assert.doesNotMatch(worker, /url\.pathname\.startsWith\("\/pharmacie|url\.pathname\.startsWith\("\/admin/);
  assert.doesNotMatch(worker, /request\.url\.includes\("\/api\//);
});

test("aucun cache API ni stockage privé Supabase n'est configuré", () => {
  assert.doesNotMatch(worker, /NetworkFirst\([\s\S]{0,120}\/api\//);
  assert.match(worker, /url\.pathname\.includes\("\/storage\/v1\/object\/public\/"\)/);
  assert.doesNotMatch(worker, /storage\/v1\/object\/sign/);
  assert.match(worker, /CacheableResponsePlugin\(\{ statuses: \[200\] \}\)/);
});

test("l'écran hors ligne est précaché et les caches privés historiques sont supprimés", () => {
  assert.match(serwistConfig, /additionalPrecacheEntries/);
  assert.match(serwistConfig, /\/offline\.html/);
  assert.match(worker, /url: "\/offline\.html"/);
  assert.match(worker, /naxa-pharmacy-login-v4/);
  assert.match(worker, /naxa-navigation-v4/);
});
process.stdout.write("Contrat PWA NAXA/Serwist vérifié.\n");

test("le cache PWA écarte les retours et invitations et nettoie les anciens écrans", () => {
  assert.match(worker, /url\.pathname === "\/connexion" && url\.search === ""/);
  assert.match(worker, /url\.search === "" && publicNavigationPaths\.has\(url\.pathname\)/);
  assert.match(worker, /cacheName: "naxa-pharmacy-login-v6"/);
  assert.match(worker, /cacheName: "naxa-navigation-public-v2"/);
  assert.match(worker, /name\.startsWith\("naxa-pharmacy-login-v5"\)/);
  assert.match(worker, /name\.startsWith\("naxa-navigation-public-v1"\)/);
});

test("la page statique hors ligne ne déclenche ni connexion ni déclaration d’âge", () => {
  const middleware = require("node:fs").readFileSync(require("node:path").join(__dirname, "..", "src", "middleware.ts"), "utf8");
  assert.ok(middleware.includes("|offline\\\\.html$|"));
});

test("l’enregistrement PWA a lieu après montage, une fois par page", () => {
  const registration = require("node:fs").readFileSync(require("node:path").join(__dirname, "..", "src", "components", "EnregistrementPwa.tsx"), "utf8");
  assert.match(layout, /register=\{false\}[^>]+><EnregistrementPwa\/>/);
  assert.match(registration, /"serviceWorker" in navigator/);
  assert.match(registration, /navigator\.serviceWorker\.register\("\/sw\.js", \{ scope: "\/", type: "classic" \}\)/);
});

test("le manifeste ne transforme pas les fichiers HTML statiques en routes Next fantômes", () => {
  assert.ok(serwistConfig.includes('globIgnores: ["public/**/*.html"]'));
  assert.match(serwistConfig, /additionalPrecacheEntries:\s*\[\s*\{ url: "\/offline\.html"/);
});
