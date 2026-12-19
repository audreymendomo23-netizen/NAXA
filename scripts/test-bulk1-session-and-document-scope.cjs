"use strict";
const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const read = name => fs.readFileSync(path.join(__dirname, "..", name), "utf8");

test("B1 : le shell diffère les appels Auth hors du callback, invalide les lectures obsolètes et refuse les profils inactifs", () => {
  const s = read("src/components/ParcoursClientShell.tsx");
  assert.match(s, /window\.setTimeout\(\(\) => \{ void synchroniserCompte\(version\); \}, 0\)/);
  assert.match(s, /const version = \+\+revision/);
  assert.match(s, /actif && version === revision/);
  assert.match(s, /if \(!courant\(version\) \|\| error \|\| activeRoleError \|\| !profile \|\| profile\.actif !== true\) return/);
  assert.match(s, /programmerSynchronisation\(event === "SIGNED_OUT"\)/);
  assert.match(s, /profile\.role === "client" && activeRole === "client"/);
});
test("B1 : le profil de navigation ne lance pas de requête Supabase sous le verrou Auth", () => {
  const s = read("src/components/BottomNav.tsx");
  assert.match(s, /authTimer=window\.setTimeout/);
  assert.match(s, /version!==revision/);
  assert.match(s, /event!=="SIGNED_OUT"/);
});
test("B1 : connexion SSR remonte le contexte authentifié après réception des cookies", () => {
  const s = read("src/components/auth/ConnexionFormulaire.tsx");
  assert.match(read("src/app/(auth)/connexion/page.tsx"), /export \{ default \} from "\.\.\/\.\.\/page"/);
  assert.match(s, /const retour = safeInternalPath\(/);
  assert.match(s, /window\.location\.replace\(destination\)/);
});
for (const p of ["src/app/pharmacie/comptable/documents/page.tsx","src/app/pharmacie/comptable/rapports-exports/page.tsx","src/app/pharmacie/comptable/journal-audit/page.tsx"]) {
  test("B1 : documents et export utilisent le poste Comptable actif : " + p, () => {
    const s=read(p);
    assert.match(s, /sb\.rpc\("naxa_active_role_pharmacy"\)/);
    assert.match(s, /activeRole !== "comptable"/);
    assert.match(s, /profile\.actif !== true/);
    assert.doesNotMatch(s, /profile\.pharmacie_id/);
    assert.match(s, /sb\.rpc\("compta_scope_autorise"/);
    assert.match(s, /p_pharmacie: pharmacieId/);
    assert.match(s, /permissionError \|\| allowed !== true/);
  });
}


test("B1 : l’export Web s’authentifie par session et l’export Android par jeton vérifié avant la même garde", () => {
  const web=read("src/app/api/pharmacie/comptable/exports/route.ts");
  const native=read("src/app/api/v1/pharmacie/comptable/exports/route.ts");
  const guard=read("src/lib/compta/accounting-export.ts");
  for(const source of [web,native]) {
    assert.match(source, /import \{ accountingExport \} from "@\/lib\/compta\/accounting-export"/);
    assert.doesNotMatch(source, /\.from\(|supabaseAdmin\(/);
  }
  assert.match(web, /const sb = supabaseServer\(\);\s*const \{ data: auth, error: authError \} = await sb\.auth\.getUser\(\);\s*if \(authError \|\| !auth\.user\) return [^\n]*status: 401[^\n]*\n\s*return accountingExport\(request, sb, auth\.user\.id\);/);
  assert.match(native, /const auth = await authenticateSupabaseBearer\(request\);\s*if \(!auth\.ok\) return/);
  assert.match(native, /if \(!office \|\| !uuid\.test\(office\)\)\s*return [^\n]*status:403/);
  assert.match(native, /accountingExport\(request, auth\.supabase, auth\.user\.id, office\)/);
  assert.match(guard, /sb\.from\("profiles"\)\.select\("actif"\)\.eq\("id", userId\)/);
  assert.match(guard, /sb\.rpc\("naxa_business_function"\)/);
  assert.match(guard, /sb\.rpc\("naxa_active_role_pharmacy"\)/);
  assert.match(guard, /if \(profileError \|\| roleError \|\| pharmacyError \|\| !profile \|\| profile\.actif !== true[\s\S]{0,150}activeRole !== "comptable" \|\| typeof pharmacieId !== "string" \|\| !pharmacieId\)/);
  assert.doesNotMatch(guard, /profile\.pharmacie_id/);
  assert.match(guard, /if \(expectedOffice !== undefined && expectedOffice !== pharmacieId\)\s*return [^\n]*status: 403/);
  assert.match(guard, /sb\.rpc\("compta_scope_autorise", \{ p_pharmacie: pharmacieId \}\);\s*if \(permissionError \|\| allowed !== true\)/);
  const checkedAt=guard.indexOf("if (permissionError || allowed !== true)");
  const firstDataRead=guard.indexOf('sb.from("pharmacies")');
  assert.ok(checkedAt>=0 && firstDataRead>checkedAt, "les données de l’officine ne sont consultées qu’après le contrôle");
  for(const table of ["ventes","depenses","tresorerie_mouvements","compta_ecriture","compta_ligne","compta_plan_comptable"]) {
    assert.match(guard,new RegExp('sb\\.from\\("'+table+'"\\)[^;]*?\\.eq\\("pharmacie_id", pharmacieId\\)'));
  }
});

test("B1 : accès Promoteur bloqué avant les lectures du tableau, agrégats parallèles et scopes conservés", () => {
  const s=read("src/app/pharmacie/promoteur/page.tsx");
  assert.ok(s.indexOf("if (shouldShowAccessStatus)") < s.indexOf("const dashboardLoadStarted"));
  assert.match(s, /const roleControlPromise = Promise\.all\(/);
  assert.match(s, /\] = await roleControlPromise/);
  assert.match(s, /\.in\("pharmacie_id", scopedIds\)/);
  assert.match(s, /NAXA_PROMOTEUR_DASHBOARD_SLOW/);
});
test("B1 : navigation Promoteur sans préchargement massif de pages dynamiques", () => {
  assert.match(read("src/components/pharmacie/NavPromoteur.tsx"), /href=\{entry\.href\} prefetch=\{false\}/);
  assert.match(read("src/app/pharmacie/promoteur/layout.tsx"), /href=\{href\} prefetch=\{false\}/);
});
test("B1 : changements Auth et menu déclenchent leur vraie recette Replay", () => {
  const s=read(".github/workflows/naxa-replay-promoteur-secret-safe-v2.yml");
  for(const p of ["src/components/ParcoursClientShell.tsx","src/components/BottomNav.tsx","src/app/(auth)/connexion/page.tsx","src/components/auth/ConnexionFormulaire.tsx","src/app/page.tsx"])assert.ok(s.includes('      - "'+p+'"'));
  assert.match(s, /run_browser_check scripts\/e2e\/verify-universe-menu-browser\.cjs/);
});
