const test=require("node:test"),assert=require("node:assert/strict"),fs=require("node:fs"),ts=require("typescript");
const api={};new Function("exports","require",ts.transpileModule(fs.readFileSync("src/lib/backup/institutional-drive.ts","utf8"),{compilerOptions:{module:ts.ModuleKind.CommonJS,target:ts.ScriptTarget.ES2022}}).outputText)(api,require);
const id="f21d9ad2-9c94-48ed-96bf-27cdb7891788",actor="00000000-0000-4000-8000-000000000009";
const g={kind:"partner",organization:id,actor,driveId:"fixture-drive",folderId:"fixture-folder",keyB64:Buffer.alloc(32,7).toString("base64")};
test("institution grants pin actor, unique destination and key, never arbitrary personal drive",()=>{
 assert.deepEqual(api.institutionGrant(JSON.stringify([g]),"partner",id,actor),g);
 assert.equal(api.institutionGrant(JSON.stringify([g]),"partner",id,id),null);
 assert.equal(api.institutionGrant(JSON.stringify([g,{...g,organization:actor}]),"partner",id,actor),null);
 assert.throws(()=>api.verifySharedFolder({id:g.folderId,mimeType:"application/vnd.google-apps.folder",trashed:false,capabilities:{canAddChildren:true}},g));
 assert.doesNotThrow(()=>api.verifySharedFolder({id:g.folderId,driveId:g.driveId,mimeType:"application/vnd.google-apps.folder",trashed:false,capabilities:{canAddChildren:true}},g));
});
test("institution encrypted catalog preview rejects wrong organization, operation, alteration and extra sensitive fields",()=>{
 const row={id,name:"fixture",stock_quantity:2,price_fcfa:5,status:"active",patient_name:"excluded"};
 const projected=api.projectInstitutionRows("partner",[row]);
 assert.equal(projected[0].patient_name,undefined);
 const raw=api.sealInstitution(g,id,[row]);
 assert.equal(raw.includes("fixture"),false);
 assert.equal(api.previewInstitution(g,id,raw).rows,1);
 assert.throws(()=>api.previewInstitution({...g,organization:actor},id,raw));
 assert.throws(()=>api.previewInstitution(g,actor,raw));
 const env=JSON.parse(raw);env.tag=Buffer.alloc(16,1).toString("base64");
 assert.throws(()=>api.previewInstitution(g,id,Buffer.from(JSON.stringify(env))));
 assert.throws(()=>api.projectInstitutionRows("partner",Array(1001).fill(row)));
});
test("route is disabled by default and never accepts a destination or direct table mutation from the client",()=>{
 const route=fs.readFileSync("src/app/api/v1/backup/institutional/route.ts","utf8");
 assert.match(route,/NAXA_INSTITUTIONAL_DRIVE_ENABLED!==\"true\"/);
 assert.match(route,/authenticateSupabaseBearer/);
 assert.match(route,/eq\(spec.scope,organization\)/);
 assert.doesNotMatch(route,/supabaseAdmin|\.upsert\(|\.insert\(|\.update\(/);
});

test("institution restore preview compares identities and refuses implicit transaction writes",()=>{
 const a={id,name:"fixture",stock_quantity:2,price_fcfa:5,status:"active"};
 const b={...a,id:actor};
 const raw=api.sealInstitution(g,id,[a,b]);
 assert.deepEqual(api.previewInstitution(g,id,raw,[{...a,stock_quantity:3}]).diff,{unchanged:0,changed:1,missing:1,added:0,automaticWrites:0});
 assert.deepEqual(api.institutionRestoreDiff("partner",[a],[a,b]),{unchanged:1,changed:0,missing:0,added:1,automaticWrites:0});
});

test("private institutional storage derives distinct recovery keys and accepts no arbitrary path",async()=>{
 const phrase="synthetic institution recovery phrase";
 const a=await api.privateInstitutionGrant("partner",id,actor,id,phrase);
 const b=await api.privateInstitutionGrant("partner",id,actor,id,phrase);
 const c=await api.privateInstitutionGrant("partner",actor,actor,id,phrase);
 assert.equal(a.keyB64,b.keyB64);assert.notEqual(a.keyB64,c.keyB64);
 assert.equal(api.privateInstitutionPath("partner",id,id,id),"partner/"+id+"/"+id+".encrypted.json");
 assert.throws(()=>api.privateInstitutionPath("partner",id,id,"../other"));
 await assert.rejects(api.privateInstitutionGrant("partner",id,actor,id,"short"));
 const row={id,name:"fixture",stock_quantity:2,price_fcfa:5,status:"active"};
 const raw=api.sealInstitution(a,id,[row]);
 assert.equal(api.previewInstitution(b,id,raw).rows,1);
 assert.throws(()=>api.previewInstitution(c,id,raw));
});

test("catalog pagination cannot silently truncate at a provider page cap",async()=>{
 const rows=Array.from({length:1000},(_,i)=>({id:"00000000-0000-4000-8000-"+String(i+1).padStart(12,"0"),name:"fixture",stock_quantity:2,price_fcfa:5,status:"active"}));
 const reader=source=>async(after,limit)=>source.filter(x=>after===null||x.id>after).slice(0,Math.min(limit,73));
 assert.equal((await api.readInstitutionCatalog("partner",reader(rows))).length,1000);
 assert.deepEqual(await api.readInstitutionCatalog("partner",reader([])),[]);
 await assert.rejects(api.readInstitutionCatalog("partner",reader([...rows,{...rows[0],id:"00000000-0000-4000-8000-000000001001"}])),/INSTITUTION_SCOPE_LIMIT/);
 await assert.rejects(api.readInstitutionCatalog("partner",async()=>[rows[0]]),/INSTITUTION_CATALOG_ORDER_INVALID/);
 await assert.rejects(api.readInstitutionCatalog("partner",async()=>[rows[1],rows[0]]),/INSTITUTION_CATALOG_ORDER_INVALID/);
 const route=fs.readFileSync("src/app/api/v1/backup/institutional/route.ts","utf8");
 assert.match(route,/readInstitutionCatalog\(kind,async/);
 assert.match(route,/query\.gt\("id",after\)/);
});

test("exam restore plan binds archive, actor, organization, operation and exact reviewed metadata",()=>{
 const grant={...g,kind:"medical_exams"};
 const row={id,name:"Old exam",category:"old",price_fcfa:400,duration_minutes:10,status:"active"};
 const missing={...row,id:"00000000-0000-4000-8000-000000000011"};
 const live={...row,name:"Current exam",category:"new",price_fcfa:900,duration_minutes:20};
 const raw=api.sealInstitution(grant,id,[row,missing]);
 const plan=api.examMetadataRestorePlan(grant,id,raw,[live]);
 assert.deepEqual(plan.changes,[{id,expected:{name:"Current exam",category:"new"},target:{name:"Old exam",category:"old"}}]);
 assert.equal(plan.missing,1);
 assert.equal(plan.planSha256,api.examMetadataRestorePlan(grant,id,raw,[{...live,price_fcfa:5000}]).planSha256);
 assert.notEqual(plan.planSha256,api.examMetadataRestorePlan(grant,id,raw,[{...live,name:"Newer exam"}]).planSha256);
 assert.notEqual(plan.planSha256,api.examMetadataRestorePlan({...grant,actor:id},id,raw,[live]).planSha256);
 assert.throws(()=>api.examMetadataRestorePlan({...grant,organization:actor},id,raw,[live]));
 assert.throws(()=>api.examMetadataRestorePlan(grant,actor,raw,[live]));
 assert.throws(()=>api.examMetadataRestorePlan(grant,id,api.sealInstitution(grant,id,[{...row,name:"X"}]),[live]));
 assert.throws(()=>api.examMetadataRestorePlan(grant,id,api.sealInstitution(grant,id,[{...row,category:null}]),[live]));
 assert.deepEqual(api.examMetadataRestorePlan(grant,id,raw,[row]).changes,[]);
 const route=fs.readFileSync("src/app/api/v1/backup/institutional/route.ts","utf8");
 assert.match(route,/verifyRestoreMembership/);
 assert.match(route,/plan\.planSha256!==planSha256/);
 assert.match(route,/p_changes:plan\.changes/);
 assert.match(route,/consent!==true/);
 assert.doesNotMatch(route,/p_changes:input/);
});
