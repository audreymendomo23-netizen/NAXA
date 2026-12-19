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
  assert.match(source,/startupReady && !ageGate && !selectionEcosystemeVisible && \(\s*<main data-naxa-public-home/);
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

test('public layout is responsive, retains role entrances and separates authentication',()=>{
  const selector=readFileSync('src/components/SelectionEcosysteme.tsx','utf8');
  assert.match(source,/min-h-screen w-full min-w-0/);
  assert.match(source,/const signInOnly = vue === "connexion"/);
  assert.match(source,/\{signInOnly \? \(\s*<section id="connexion-naxa"/);
  assert.match(source,/\)\s*:\s*\(\s*<section id="recherche-pharmacie"/);
  assert.match(source,/lg:grid-cols-\[/);
  assert.match(source,/href="\/connexion\?espace=client"/);
  assert.match(source,/href="\/connexion\?espace=pharmacie"/);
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

test('entry preserves focusable search, explicit login and the gated universe picker',()=>{
  const selector=readFileSync('src/components/SelectionEcosysteme.tsx','utf8');
  const motion=readFileSync('src/components/HexaMotionBackground.tsx','utf8');
  assert.ok(source.includes('id="recherche-pharmacie" tabIndex={-1}'));
  assert.match(source,/href=\{signInOnly \? "\/" : "\/connexion"\} data-naxa-sign-in-link/);
  assert.ok(!source.includes('href="#connexion-naxa"'));
  assert.match(source,/selectionEcosystemeVisible && !ageGate/);
  assert.doesNotMatch(selector,/backgroundImage|shadow-md|rounded-2xl/);
  assert.match(selector,/disabled=\{waiting \|\| locked\}/);
  assert.match(selector,/onClick=\{\(\) => onSelect\(item.id\)\}/);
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

test('family footer preserves the two NAXA marks and the Manrope font asset',()=>{
  const css=readFileSync('src/app/globals.css','utf8');
  assert.match(source,/data-naxa-centered-workspace/);
  assert.match(source,/data-naxa-family-footer[\s\S]*?<NaxaBrandMark taille=\{34\} animate=\{false\}[\s\S]*?© 2026 NAXA[\s\S]*?src="\/naxa-sticker-logo.png" alt="NAXA"/);
  assert.match(css,/@font-face\{font-family:Manrope;src:url\('\/fonts\/loyable-manrope.ttf'\)/);
  assert.ok(readFileSync('public/fonts/loyable-manrope.ttf').length>100000);
  assert.ok(readFileSync('public/naxa-sticker-logo.png').length>10000);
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
