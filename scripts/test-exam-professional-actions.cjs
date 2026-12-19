const {test}=require("node:test");
const assert=require("node:assert/strict");
const fs=require("node:fs");
const ts=require("typescript");
const {File}=require("node:buffer");
const code=ts.transpileModule(fs.readFileSync("src/lib/examens/professional-actions.ts","utf8"),{compilerOptions:{module:ts.ModuleKind.CommonJS,target:ts.ScriptTarget.ES2022}}).outputText;
const center="11111111-1111-4111-8111-111111111111";
const other="22222222-2222-4222-8222-222222222222";
const id="33333333-3333-4333-8333-333333333333";
const owner={id};
const caps={
 directeur:["staff_manage","security_manage","finance_approve"],
 technicien_laboratoire:["results_draft"],
 accueil:[]
};
const exported={};
new Function("require","exports","File",code)(name=>{
 if(name==="@/lib/auth/professional-target") return {normalizeProfessionalTarget:x=>x,resolveProfessionalTarget:async()=>({username:"exemple"})};
 if(name==="@/lib/supabase/server")return {supabaseAdmin:()=>({})};
 if(name==="@/lib/examens/access")return {EXAM_ROLE_CAPABILITIES:caps};
 if(name==="@/lib/examens/draft-access")return {examCenterStatusAllows:status=>status==="active"};
 return require(name);
},exported,File);
function fake(role) {
 const writes=[];
 const sb={from(table){
   const f={};
   let update;
   const q={
     select(){return q}, eq(k,v){f[k]=v;return q}, is(k,v){f[k]=v;return q},
     update(data){update=data; return q},
     async insert(row){writes.push(["insert",table,row]);return {error:null};},
     async maybeSingle(){
       if (table==="profiles") return {data:{actif:true}};
       if (table==="exam_centers") return {data:{status:"active"}};
       if (table==="exam_results")return {data:f.center_id===center&&f.status==="draft"?{id}:null};
       if(update&&f.id===id&&f.center_id===center){writes.push(["update",table,update]);return {data:{id}};}
       return {data:null};
     },
     then(cb){return Promise.resolve({data:table==="exam_staff_assignments"&&f.center_id===center&&f.user_id===id&&
       f.is_active===true&&f.active_role===true&&f.revoked_at===null?[{role_key:role}]:[]}).then(cb);}
   };return q;
 },storage:{from(bucket){return {async upload(key){writes.push(["upload",bucket,key]);return {error:null};}}}},
 async rpc(op,args){writes.push([op,args]);return {data:op==="exam_revoke_staff_assignment"?true:{assigned:true,center_id:center}};}};
 return {sb,writes};
}
function form(values){const result=new FormData();for(const [k,v] of Object.entries(values))result.set(k,v);return result;}
test("wrong role and other center cannot mutate",async()=>{
 const denied=fake("accueil");const manager=fake("directeur");
 await assert.rejects(exported.postExamAccountingEvent(denied.sb,owner,form({center_id:center,entry_id:id})),exported.ExamActionRefused);
 await assert.rejects(exported.transitionExamIncident(manager.sb,owner,form({center_id:other,incident_id:id,state:"CLOTURE"})),exported.ExamActionRefused);
 assert.equal(denied.writes.length+manager.writes.length,0);
});
test("only same center draft gets a private attachment and no publication write",async()=>{
 const draft=fake("technicien_laboratoire");
 const attachment=form({center_id:center,result_id:id});
 attachment.append("file",new Blob(["%PDF-1.7"],{type:"application/pdf"}),"test.pdf");
 await exported.uploadExamResultFile(draft.sb,owner,attachment);
 assert.equal(draft.writes.length,2);
 assert.deepEqual(draft.writes.map(x=>x.slice(0,2)),[["upload","exam-results"],["insert","exam_result_files"]]);
 assert.ok(draft.writes[0][2].startsWith(center+"/"+id+"/"));
});
test("staff and incident and accounting use only existing scoped actions",async()=>{
 const manager=fake("directeur");
 await exported.assignExamStaff(manager.sb,owner,form({center_id:center,identifier:"example",role_key:"caissier"}));
 await exported.revokeExamStaff(manager.sb,owner,form({center_id:center,assignment_id:id}));
 await exported.transitionExamIncident(manager.sb,owner,form({center_id:center,incident_id:id,state:"CLOTURE"}));
 await exported.postExamAccountingEvent(manager.sb,owner,form({center_id:center,entry_id:id}));
 assert.deepEqual(manager.writes.map(x=>x[0]),["exam_assign_existing_staff","exam_revoke_staff_assignment","update","update"]);
});
