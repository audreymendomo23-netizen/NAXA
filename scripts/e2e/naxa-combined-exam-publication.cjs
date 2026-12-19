const assert=require('node:assert/strict'), {build}=require('esbuild'),{createClient}=require('@supabase/supabase-js');
const base='http://127.0.0.1:3000',center='44444444-4444-4444-8444-444444444444',id='33333333-3333-4333-8333-333333333333';
const proof=async()=>await (await fetch(base+'/test-proof')).json();
const make=actor=>createClient(base,'fixture-only',{auth:{persistSession:false,autoRefreshToken:false},global:{headers:{Authorization:'Bearer fixture-'+actor}}});
(async()=>{
 if(process.argv[2]==='verify'){
  const p=await proof();assert.equal(p.publicWrites,1);assert.equal(p.audit,2);assert.deepEqual(p.downloads,['application/pdf','image/png']);
  const {data,error}=await make('pro').from('exam_results').select('id,status');assert.ifError(error);assert.deepEqual(data,[{id,status:'published'}]);console.log('EXAM_SHARED_WEB_PUBLISH_ANDROID_READ_WEB_REREAD_PASS');return;
 }
 globalThis.supabaseForFixture=()=>{const sb=make(globalThis.fixtureActor);sb.auth.getUser=()=>fetch(base+'/auth/v1/user',{headers:{Authorization:'Bearer fixture-'+globalThis.fixtureActor}}).then(async r=>({data:{user:await r.json()},error:null}));return sb;};
 const pieces={'server-only':'export {};','@/lib/supabase/server':'export const supabaseServer=()=>globalThis.supabaseForFixture(); export const supabaseAdmin=()=>{throw Error("no admin fixture")}', 'next/navigation':'export const redirect=location=>{throw Object.assign(Error("redirect"),{location})}', 'next/cache':'export const revalidatePath=()=>{}','@/lib/ai/exam-summary':'export const examOperationsSuggestion=()=>{throw Error("no model fixture")}'};
 const {outputFiles}=await build({entryPoints:['src/app/centre-examens/actions.ts'],bundle:true,format:'cjs',platform:'node',packages:'external',write:false,plugins:[{name:'isolated-next-session',setup(b){b.onResolve({filter:/.*/},a=>pieces[a.path]?{path:a.path,namespace:'fake'}:undefined);b.onLoad({filter:/.*/,namespace:'fake'},a=>({contents:pieces[a.path],loader:'js'}));}}]});
 const m={exports:{}};new Function('module','exports','require',outputFiles[0].text)(m,m.exports,require);
 const action=async actor=>{globalThis.fixtureActor=actor;const form=new FormData();for(const [key,value] of Object.entries({center_id:center,result_id:id,next_status:'published'}))form.set(key,value);try{await m.exports.transitionExamResult(form);}catch(e){if(e.location)return e.location;throw e;}throw Error('No redirect');};
 assert.equal((await proof()).state,'validated');
 for(const actor of ['away','role'])assert.match(await action(actor),/erreur=action/);
 assert.equal((await proof()).publicWrites,0);
 assert.match(await action('pro'),/ok=resultat/);
 assert.equal((await proof()).state,'published');assert.equal((await proof()).publicWrites,1);
 console.log('ACTUAL_WEB_PUBLICATION_ACTION_PASS_PLUS_ROLE_AND_SITE_DENIAL');
})().catch(e=>{console.error(e);process.exitCode=1;});
