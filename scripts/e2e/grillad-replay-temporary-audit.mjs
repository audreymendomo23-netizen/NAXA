// Temporary GRILLAD compatibility audit: read only, never resets passwords, no grants or migrations.
const target='https://pwfftcsjyeibxxqhwysw.supabase.co';
const raw=process.env.NAXA_STORAGE_E2E_URL||'',anon=process.env.NAXA_STORAGE_E2E_ANON_KEY,admin=process.env.NAXA_STORAGE_E2E_ADMIN_KEY;
const expected=[{name:'Promoteur',email:'naxa.e2e.promoteur@example.invalid',check:m=>m?.naxa_e2e_promoteur===true},{name:'Caisse',email:'naxa.e2e.caisse@example.invalid',check:m=>m?.naxa_e2e_fixture==='NAXA-E2E-PHARMACY-STAFF-20261115'&&m?.naxa_e2e_persona==='caisse'}];
async function main(){
 if(process.env.GITHUB_REPOSITORY!=='audreymendomo23-netizen/NAXA'||process.env.GITHUB_REF!=='refs/heads/work/grillad-replay-temporary-20261128'||raw.replace(/\/$/,'')!==target||!anon||!admin)throw Error('BLOCKED: Replay config or temporary branch authorization missing');
 console.log('PASS: NAXA runner secrets present; target pinned to Replay.');
 const found=new Map();
 for(let page=1;page<=20;page++){
  const res=await fetch(target+'/auth/v1/admin/users?page='+page+'&per_page=100',{headers:{apikey:admin,Authorization:'Bearer '+admin},redirect:'error',signal:AbortSignal.timeout(15000)});
  if(!res.ok)throw Error('BLOCKED: read-only Auth inventory HTTP '+res.status);
  const body=await res.json();if(!Array.isArray(body.users))throw Error('BLOCKED: unexpected Auth inventory');
  for(const u of body.users){const match=expected.find(e=>e.email===String(u.email||'').toLowerCase());if(match){if(found.has(match.name))throw Error('BLOCKED: duplicate fixture');found.set(match.name,u);}}
  if(body.users.length<100||found.size===expected.length)break;
 }
 let eligible=true;const ids=new Set(),phones=new Set();
 for(const e of expected){
  const u=found.get(e.name);const marked=!!u&&e.check(u.user_metadata);const verified=!!u?.phone_confirmed_at&&/^\+?[1-9]\d{7,14}$/.test(String(u?.phone||''));
  console.log(e.name+': fixture_exists='+Boolean(u)+' marker_valid='+marked+' auth_phone_confirmed='+verified);
  if(!marked||!verified||ids.has(u?.id)||phones.has(u?.phone))eligible=false;
  if(u){ids.add(u.id);phones.add(u.phone);}
 }
 let edge=false,rpcs=false;
 try{const res=await fetch(target+'/functions/v1/grillad',{method:'OPTIONS',headers:{apikey:anon,Origin:'http://127.0.0.1:4181','Access-Control-Request-Method':'POST','Access-Control-Request-Headers':'authorization,apikey,content-type'},redirect:'error',signal:AbortSignal.timeout(15000)});edge=res.status===204&&res.headers.get('access-control-allow-origin')==='http://127.0.0.1:4181';console.log('GRILLAD Edge HTTP '+res.status+'; expected browser CORS='+edge);}catch{console.log('GRILLAD Edge unreachable');}
 try{const res=await fetch(target+'/rest/v1/',{headers:{apikey:admin,Authorization:'Bearer '+admin,Accept:'application/openapi+json'},redirect:'error',signal:AbortSignal.timeout(15000)});if(res.ok){const data=await res.json();const names=['grillad_workspace','grillad_auth_begin','grillad_auth_finish','grillad_snapshot'];rpcs=names.every(k=>Object.hasOwn(data.paths||{},'/rpc/'+k));console.log('GRILLAD RPC contract visible='+rpcs);}else console.log('GRILLAD RPC inventory HTTP '+res.status);}catch{console.log('GRILLAD RPC inventory unavailable');}
 console.log('Read-only audit complete; no database writes, no password changes, no session created.');
 if(!eligible||!edge||!rpcs)throw Error('BLOCKED: prerequisites for genuine GRILLAD password login are not met; do not provision or deploy');
 console.log('PASS: prerequisites present; separate explicit grant/provisioning and same-job login remain required.');
}
main().catch(e=>{console.error(e.message?.startsWith('BLOCKED:')?e.message:'BLOCKED: unexpected read-only audit error');process.exitCode=1});
