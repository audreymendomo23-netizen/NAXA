"use strict";
const test=require("node:test"),assert=require("node:assert/strict"),fs=require("node:fs"),path=require("node:path"),ts=require("typescript");
const read=p=>fs.readFileSync(path.join(__dirname,"..",p),"utf8");
const compiled=ts.transpileModule(read("src/lib/examens/draft-access.ts"),{compilerOptions:{module:ts.ModuleKind.CommonJS,target:ts.ScriptTarget.ES2022}}).outputText;
const ex={};new Function("exports",compiled)(ex);
const {isExamDraftSetupPath,hasExamDraftSetupAccess,examCenterStatusAllows}=ex;
const director={center_id:"a",role_key:"directeur"},draft={id:"a",status:"draft"};
function client(assignments=[director],center=draft,error=null){
 return {from(table){const q={select(){return q},eq(){return q},is(){return q},maybeSingle(){return Promise.resolve({data:center,error})},then(resolve,reject){return Promise.resolve({data:assignments,error:table==="exam_staff_assignments"?error:null}).then(resolve,reject)}};return q}};
}
test("only the two exact setup paths are exceptions",()=>{for(const p of ["/centre-examens","/centre-examens/personnel"])assert.equal(isExamDraftSetupPath(p),true);for(const p of ["/examens","/centre-examens/comptabilite","/centre-examens/agenda","/centre-examens/personnel/extra","/prestations"])assert.equal(isExamDraftSetupPath(p),false)});
test("active director and RLS-visible draft",async()=>{assert.equal(await hasExamDraftSetupAccess(client(),"u",null),true)});
test("denies ordinary staff, mismatched centre, ambiguous assignments and inaccessible centre",async()=>{for(const [sb,requested] of [[client([{center_id:"a",role_key:"accueil"}]),null],[client(),"b"],[client([director,{center_id:"b",role_key:"directeur"}]),null],[client([director],null),null],[client([director],{id:"a",status:"active"}),null],[client([director],draft,{code:"42501"}),null]])assert.equal(await hasExamDraftSetupAccess(sb,"u",requested),false)});
test("only draft director staff_manage, all other draft capabilities denied",()=>{assert.equal(examCenterStatusAllows("draft","directeur",["staff_manage"]),true);for(const [role,caps] of [["directeur",["finance_read"]],["directeur",["staff_manage","results_draft"]],["accueil",["staff_manage"]],["directeur",[]]])assert.equal(examCenterStatusAllows("draft",role,caps),false);assert.equal(examCenterStatusAllows("active","comptable",["finance_read"]),true);assert.equal(examCenterStatusAllows("suspended","directeur",["staff_manage"]),false)});
for(const slug of ["creances-bordereaux","rejets-relances","rapprochements","clotures","journal-ventes","profil","service"])test("active accounting scope preserved: "+slug,()=>{const s=read("src/app/pharmacie/comptable/"+slug+"/page.tsx");assert.match(s,/sb\.rpc\("naxa_active_role_pharmacy"\)/);assert.match(s,/activeRole !== "comptable"/);assert.match(s,/sb\.rpc\("compta_scope_autorise"/);assert.doesNotMatch(s,/profile\.pharmacie_id|p_privilege:\s*"MANAGE_ACCOUNTING"/);assert.match(s,/permissionError \|\| allowed !== true/)});
