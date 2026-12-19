const http=require('node:http'),assert=require('node:assert/strict');
const base='http://127.0.0.1:39190'; let enabled=true;
const fixture=http.createServer((req,res)=>{res.setHeader('content-type','application/json');
 if(req.url.includes('/rpc/get_universe_public_status'))return res.end(JSON.stringify([{slug:'examens',enabled}]));
 if(req.url.startsWith('/auth/')){res.statusCode=401;return res.end('{"message":"anonymous"}');}res.end('[]');});
(async()=>{await new Promise(r=>fixture.listen(39191,'127.0.0.1',r)); const out=[];
async function run(n,p,c,fn){try{const r=await fetch(base+p,{redirect:'manual',headers:c?{cookie:'naxa-age-status-v2=adult'}:{},signal:AbortSignal.timeout(40000)});const l=r.headers.get('location');const u=l?new URL(l,base):null;
const row={n,p,status:r.status,to:u ? u.pathname+u.search : null};try{fn(r.status,u,await r.text());row.pass=true;}catch(e){row.pass=false;row.error=e.message.slice(0,320)}out.push(row);}catch(e){out.push({n,p,pass:false,error:e.message});}}
await run('Conditions publiques','/conditions-utilisation',false,(s,l,b)=>{assert.equal(s,200);assert.match(b,/conditions générales d(?:’|'|&#x27;|&apos;)utilisation/i);});
await run('Retour après vérification d’âge','/pharmacie/caisse',false,(s,l)=>{assert.equal(s,307);assert.equal(l.pathname,'/');assert.equal(l.searchParams.get('retourAge'),'/pharmacie/caisse');});
for(const p of ['/client/ordonnances','/pharmacie/caisse','/pharmacie/gestionnaire-stock','/admin/univers','/centre-examens/agenda','/equipe-support'])await run('Accès sans session',p,true,(s,l)=>{assert.equal(s,307);assert.equal(l.pathname,'/connexion');assert.equal(l.searchParams.get('retour'),p);});
enabled=false;
await run('Univers examens désactivé','/examens',true,(s,l)=>{assert.equal(s,307);assert.equal(l.pathname,'/');assert.equal(l.searchParams.get('universVerrouille'),'examens');});
console.log(JSON.stringify(out,null,2));fixture.close();if(out.some(x=>!x.pass))process.exitCode=1;})().catch(e=>{console.error(e);fixture.close();process.exitCode=1;});
