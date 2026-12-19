const assert = require('node:assert/strict');
const { readFileSync } = require('node:fs');
const { test } = require('node:test');
const ts = require('typescript');
const source = readFileSync('src/components/auth/PortailEntree.tsx', 'utf8');
const file = ts.createSourceFile('page.tsx', source, ts.ScriptTarget.Latest, true, ts.ScriptKind.TSX);
const home = file.statements.find(n => ts.isFunctionDeclaration(n) && n.name?.text === 'PortailEntree');
const startup = home.body.statements.find(n => ts.isFunctionDeclaration(n) && n.name?.text === 'initialiserAccueil');
const code = ts.transpileModule(startup.getText(file), {compilerOptions:{target:ts.ScriptTarget.ES2022}}).outputText;
function fixture({age='adult', destination=null, selected='pharmacie', query='', role=null, available=true, pathname='/'}={}) {
  const events=[];
  const fn = new Function('ageStatus','enregistrerCookieAge','setAgeGate','destinationApresAge','window','setSelectionEcosystemeVisible','lireEcosystemeSelectionne','fetch','ECOSYSTEME_PAR_ID','setStartupReady','supabaseBrowser','signInOnly',code+';return initialiserAccueil;')(
    ()=>age, value=>events.push(['cookie',value]), value=>events.push(['age',value]), ()=>destination,
    {location:{pathname,search:query,replace:value=>events.push(['redirect',value])}},
    value=>events.push(['selector',value]), ()=>selected,
    async()=>({ok:true,json:async()=>({universes:{[selected]:available}})}),{examens:{href:'/examens'}},
    value=>events.push(['ready',value]),
    ()=>({auth:{getSession:async()=>({data:{session:role?{user:{id:'fixture'}}:null}})},from:()=>({select:()=>({eq:()=>({maybeSingle:async()=>({data:{role}})})})})}),
    pathname==='/connexion'
  );
  return {events,run:fn};
}
test('startup has no animation overlay or timer; effect calls initialization directly',()=>{
  assert.ok(!/IntroNaxa|introVisible|terminerAnimationOuverture|setTimeout|requestAnimationFrame/.test(source));
  assert.match(source,/void initialiserAccueil\(\)\.finally/);
  assert.match(source,/startupReady && !ageGate && !selectionEcosystemeVisible && <main data-naxa-public-home/);
});
test('missing and minor declarations still block access',async()=>{
  for (const age of ['missing','minor']) {
    const f=fixture({age}); await f.run();
    assert.deepEqual(f.events,age==='minor'?[['cookie',false],['age','minor']]:[['age','required']]);
  }
});
test('adult redirect and forced or initial universe selection are preserved',async()=>{
  for (const [options,expected] of [[{destination:'/resultats?q=test'},['redirect','/resultats?q=test']],[{query:'?choisirEcosysteme=1'},['selector',true]]]) {
    const f=fixture(options); await f.run(); assert.deepEqual(f.events,[['cookie',true],expected]);
  }
});
test('saved universe is checked and public pharmacy is immediately ready',async()=>{
  for (const [options,expected] of [[{selected:'examens'},['redirect','/examens']],[{selected:'examens',available:false},['selector',true]],[{selected:null},['ready',true]],[{},['ready',true]],[{role:'client'},['ready',true]]]) {
    const f=fixture(options); await f.run();
    assert.deepEqual(f.events,[['cookie',true],expected,...(options.role?[['redirect','/client']]:[])]);
  }
});

test('public layout uses viewport height, separates authentication and keeps responsive universe columns',()=>{
  const header=readFileSync('src/components/EnTeteAccueil.tsx','utf8');
  const selector=readFileSync('src/components/SelectionEcosysteme.tsx','utf8');
  assert.match(source,/data-naxa-login-page=[^>]+? className="flex min-h-screen min-h-\[100dvh\] w-full/);
  assert.match(source,/const signInOnly = vue === "connexion"/);
  assert.match(source,/!signInOnly && <div data-naxa-public-search/);
  assert.match(source,/signInOnly \? <div data-naxa-public-quick data-naxa-public-login/);
  assert.match(source,/setLangue=\{setLangue\} publicWide/);
  assert.match(source,/<footer className="mt-auto w-full/);
  assert.match(header,/publicWide \? "w-full min-w-0/);
  assert.match(selector,/grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3/);
  assert.doesNotMatch(selector,/max-w-3xl/);
});

test('public home omits requested footer links, attribution and process strip but retains search and warning',()=>{
  assert.doesNotMatch(source,/tel:11[789]|wa\.me\/237681972237|t\.pharmacienCta|t\.builtWith|iconesEtapes|t\.etapes|<ol\b/);
  assert.match(source,/<Recherche langue=\{langue\} flat \/>/);
  assert.doesNotMatch(source,/recherchesFrequentes/);
  assert.match(source,/t\.avertissement/);
  assert.match(source,/href="\/gardes"/);
});

test('HexaMotion replaces public decorative cards without weakening the universe gate',()=>{
  const header=readFileSync('src/components/EnTeteAccueil.tsx','utf8');
  const selector=readFileSync('src/components/SelectionEcosysteme.tsx','utf8');
  const motion=readFileSync('src/components/HexaMotionBackground.tsx','utf8');
  assert.match(source,/<HexaMotionBackground active=\{startupReady && !ageGate\}/);
  assert.match(source,/aria-label=\{langue === "en" \? "Public search" : "Recherche publique"\} className="min-w-0 py-4/);
  assert.ok(source.includes('href="#recherche-pharmacie"'));
  assert.ok(source.includes('id="recherche-pharmacie" tabIndex={-1}'));
  assert.ok(source.includes('href="/connexion" data-naxa-sign-in-link'));
  assert.ok(source.includes('id="connexion-naxa" tabIndex={-1}'));
  assert.ok(!source.includes('href="#connexion-naxa"'));
  assert.match(header,/style=\{publicWide \? undefined : \{ backgroundImage:/);
  assert.doesNotMatch(selector,/backgroundImage|shadow-md|rounded-2xl/);
  assert.match(selector,/disabled=\{waiting \|\| locked\}/);
  assert.match(selector,/onClick=\{\(\) => onSelect\(item.id\)\}/);
  assert.match(motion,/data-naxa-hexa-motion aria-hidden="true" className="pointer-events-none fixed inset-0 -z-10/);
  assert.match(motion,/prefers-reduced-motion: reduce/);
  assert.match(motion,/!document.hidden/);
  assert.match(motion,/cancelAnimationFrame/);
  assert.match(motion,/data-naxa-motion-toggle/);
  assert.match(motion,/1000\/24/);
});

test('direct sign-in URL preserves auth query and never redirects via a saved universe',async()=>{
  const f=fixture({pathname:'/connexion',selected:'examens',query:'?retour=%2Fadmin&espace=pharmacie&redirectionRole=1'});
  await f.run(); assert.deepEqual(f.events,[['cookie',true],['ready',true]]);
});
test('distinct route entries use one guarded shell without mixing public search and sign-in',()=>{
  const login=readFileSync('src/components/auth/ConnexionFormulaire.tsx','utf8');
  const auth=readFileSync('src/app/(auth)/connexion/page.tsx','utf8');
  const publicHome=readFileSync('src/app/page.tsx','utf8');
  assert.match(source,/<ConnexionFormulaire langue=\{langue\} \/>/);
  assert.match(source,/<Recherche langue=\{langue\} flat \/>/);
  assert.match(auth,/<PortailEntree vue="connexion" \/>/);
  assert.match(publicHome,/<PortailEntree vue="public" \/>/);
  assert.doesNotMatch(auth,/export \{ default \}/);
  assert.match(login,/fetch\("\/api\/auth\/login"/);
  assert.match(login,/naxa_business_function/);
  assert.match(login,/\/api\/auth\/google\?next=/);
  assert.match(login,/mot-de-passe-oublie\?retour=/);
  assert.match(login,/window.location.replace\(destination\)/);
});

test('family footer uses distinct pharmacy and institutional marks and exact Loyable typography',()=>{
  const css=readFileSync('src/app/globals.css','utf8');
  assert.match(source,/data-naxa-centered-workspace className="mx-auto grid w-full max-w-\[1040px\]/);
  assert.match(source,/data-naxa-family-footer[\s\S]*?<NaxaBrandMark taille=\{34\} animate=\{false\}[\s\S]*?Copyright © 2026 NAXA, All rights reserved[\s\S]*?src="\/naxa-sticker-logo.png" alt="NAXA"/);
  assert.match(css,/@font-face\{font-family:Manrope;src:url\('\/fonts\/loyable-manrope.ttf'\)/);
  assert.match(css,/\.naxa-family-footer\{direction:ltr;display:grid;grid-template-columns:minmax\(0,1fr\) auto minmax\(0,1fr\)/);
  assert.ok(readFileSync('public/fonts/loyable-manrope.ttf').length>100000);
  assert.ok(readFileSync('public/naxa-sticker-logo.png').length>10000);
  assert.match(source,/id="naxa-motion-control"/);
});

test('public entry has no presentation cards, including conditional catalog and scanner surfaces',()=>{
  const search=readFileSync('src/components/Recherche.tsx','utf8');
  const css=readFileSync('src/app/globals.css','utf8');
  assert.match(source,/<Recherche langue=\{langue\} flat \/>/);
  assert.doesNotMatch(source,/className="carte\b/);
  assert.match(search,/flat \? "border-b border-naxa-green-100 py-3"/);
  assert.match(search,/flat \? "w-full max-w-sm space-y-4 py-6" : "carte/);
  assert.match(search,/flat \? "max-h-\[85dvh\] w-full max-w-xl space-y-3 overflow-y-auto py-6" : "carte/);
  assert.match(css,/\[data-naxa-public-home\] :is\(\[data-naxa-centered-workspace\][^\n]*background:transparent!important;border:0!important;border-radius:0!important;box-shadow:none!important/);
});
