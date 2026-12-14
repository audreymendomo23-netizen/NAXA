"use strict";
const assert=require("node:assert/strict"),fs=require("node:fs"),ts=require("typescript"),{randomUUID}=require("node:crypto"),{createClient}=require("@supabase/supabase-js");
const url="https://pwfftcsjyeibxxqhwysw.supabase.co";
const key=process.env.NAXA_REPLAY_ADMIN_KEY,anon=process.env.NAXA_REPLAY_ANON_KEY;
if(process.env.NAXA_REPLAY_URL!==url||!key||!anon||key===anon||key.startsWith("sb_publishable_"))throw Error("REPLAY_ONLY");
const opts={auth:{persistSession:false,autoRefreshToken:false,detectSessionInUrl:false}};
const admin=createClient(url,key,{...opts,...(key.startsWith("sb_secret_")?{global:{fetch:(input,init)=>{const headers=new Headers(init?.headers);headers.delete("Authorization");headers.set("apikey",key);return fetch(input,{...init,headers})}}}:{})});
const publicClient=createClient(url,anon,opts);
const api={};new Function("exports","require",ts.transpileModule(fs.readFileSync("src/lib/backup/institutional-drive.ts","utf8"),{compilerOptions:{module:ts.ModuleKind.CommonJS,target:ts.ScriptTarget.ES2022}}).outputText)(api,require);
const vault={};new Function("exports","require",ts.transpileModule(fs.readFileSync("src/lib/backup/institutional-private.ts","utf8"),{compilerOptions:{module:ts.ModuleKind.CommonJS,target:ts.ScriptTarget.ES2022}}).outputText)(vault,(name)=>name==="@/lib/supabase/server"?{supabaseAdmin:()=>admin}:name==="@/lib/backup/institutional-drive"?api:require(name));
const bucket=vault.institutionPrivateBucket,org=randomUUID(),op=randomUUID(),actor=randomUUID(),row={id:randomUUID(),name:"synthetic catalog",stock_quantity:2,price_fcfa:5,status:"active"};
const objectPath=api.privateInstitutionPath("partner",org,op,op);
async function main(){
 const list=await admin.storage.listBuckets();assert.ifError(list.error);
 if(!list.data.some(x=>x.id===bucket)){const create=await admin.storage.createBucket(bucket,{public:false,fileSizeLimit:3*1024*1024,allowedMimeTypes:["application/json"]});assert.ifError(create.error);}
 const b=await admin.storage.getBucket(bucket);assert.ifError(b.error);assert.equal(b.data.public,false);
 const phrase="synthetic "+randomUUID()+" recovery phrase";
 const grant=await api.privateInstitutionGrant("partner",org,actor,op,phrase);
 const raw=api.sealInstitution(grant,op,[row]);
 assert.equal(await vault.privateInstitutionRead(grant,op,op),null);
 const result=await vault.privateInstitutionUpload(grant,op,op,raw);
 assert.equal(result.rows,1);
 const again=await vault.privateInstitutionUpload(grant,op,op,api.sealInstitution(grant,op,[{...row,stock_quantity:99}]));
 assert.equal(result.sha256,again.sha256);
 const bytes=await vault.privateInstitutionRead(grant,op,op);assert.ok(bytes.equals(raw));
 const history=await vault.privateInstitutionList("partner",org,0);assert.equal(history.archives.length,1);assert.equal(history.archives[0].operation,op);
 assert.equal((await vault.privateInstitutionList("partner",randomUUID(),0)).archives.length,0);
 await assert.rejects(vault.privateInstitutionList("partner","../other",0));
 console.log("INSTITUTION_PRIVATE_REPLAY_HISTORY_RECOVERY_PASS");
 const denied=await publicClient.storage.from(bucket).download(objectPath);assert.ok(denied.error);
 const publicUrl=url+"/storage/v1/object/public/"+bucket+"/"+objectPath;
 const response=await fetch(publicUrl,{redirect:"error"});assert.ok(!response.ok);
 const wrong=await api.privateInstitutionGrant("partner",org,actor,op,"wrong "+randomUUID()+" phrase");
 assert.throws(()=>api.previewInstitution(wrong,op,bytes));
 assert.throws(()=>api.privateInstitutionPath("partner",org,op,randomUUID()));
 console.log("INSTITUTION_PRIVATE_REPLAY_ENCRYPTED_READBACK_IDEMPOTENT_PUBLIC_DENIAL_PASS");
}
(async()=>{try{await main()}finally{const removed=await admin.storage.from(bucket).remove([objectPath]);assert.ifError(removed.error);const list=await admin.storage.from(bucket).list("partner/"+org);assert.ifError(list.error);assert.equal(list.data.length,0);console.log("INSTITUTION_PRIVATE_REPLAY_FIXTURE_CLEANUP_PASS")}})().catch(()=>{console.error("INSTITUTION_PRIVATE_REPLAY_FAILED");process.exitCode=1});
