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
test("route is disabled by default and never accepts a destination or restore mutation from the client",()=>{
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
