
const assert=require("node:assert/strict");
const ts=require("typescript");
const paths=["src/components/invitations/AccessInvitations.tsx","src/app/invitation/acces/AcceptAccessInvitation.tsx","src/app/invitation/acces/page.tsx","src/app/admin/pharmacies/[id]/page.tsx","src/app/admin/promoteurs/partenaires/[id]/page.tsx","src/app/centre-examens/personnel/page.tsx","src/middleware.ts"];
const files=Object.fromEntries(paths.map(path=>[path,require("node:fs").readFileSync(path,"utf8")])), modules={};
for(const [path,source] of Object.entries(files)){
 const r=ts.transpileModule(source,{fileName:path,reportDiagnostics:true,compilerOptions:{module:ts.ModuleKind.CommonJS,jsx:ts.JsxEmit.ReactJSX,target:ts.ScriptTarget.ES2022}});
 assert.deepEqual(r.diagnostics,[],path); modules[path]=r.outputText;
}
const jsx=(type,props)=>({type,props});
function setup(file,values) {
 const react={useEffect(){},useId(){return "fixture";},useState(initial){return [values.length?values.shift():initial,()=>{}]}};
 const fakeRequire=name=>name==="react"?react:{jsx,jsxs:jsx};
 const ex={}; new Function("require","exports",modules[file])(fakeRequire,ex);return ex;
}
const controls="src/components/invitations/AccessInvitations.tsx",accept="src/app/invitation/acces/AcceptAccessInvitation.tsx";
const details=x=>JSON.stringify(x);
function panel(values,kind="holder"){
 const ex=setup(controls,values);
 return ex.default({workspace:kind==="staff"?"medical_exams":"pharmacy",kind,establishmentId:"11111111-1111-4111-8111-111111111111"}).type({workspace:kind==="staff"?"medical_exams":"pharmacy",kind,establishmentId:"11111111-1111-4111-8111-111111111111"});
}
const ex=setup(controls,[]);
assert(ex.invitationHref("https://wa.me/237600000111?text=fixture"));
for(const wrong of ["https://wa.me.attacker.test/237600000111?text=x","https://wa.me/@evil","javascript:alert(1)"])assert.equal(ex.invitationHref(wrong),null);
assert(!details(panel([{canCreate:false,roles:[],invitations:[]}])).includes("Envoyer l’invitation par e-mail"));
const row={id:"11111111-1111-4111-8111-111111111111",email:"fictive@example.test",status:"pending",role:"promoteur"};
const opened=details(panel([{canCreate:true,roles:[],invitations:[row]},"","","","",false,0,null,{id:row.id,url:"https://wa.me/237600000111?text=fixture",phone:"••• 111"}]));
assert(opened.includes("Rien n’a été envoyé"));assert(opened.includes("Envoi non confirmé"));assert(opened.includes("Ouvrir WhatsApp"));
const expired=details(panel([{canCreate:true,roles:[],invitations:[{...row,status:"expired"}]}]));assert(expired.includes("Expirée"));assert(!expired.includes("Renvoyer l’e-mail"));assert(!expired.includes("Préparer WhatsApp"));
const staff=details(panel([{canCreate:true,roles:["comptable","root"],invitations:[]}],"staff"));assert(staff.includes("Comptabilité"));assert(!staff.includes('"root"'));
const secret="1".repeat(64);
const pending=details(setup(accept,[secret,true,false,"",null]).default({email:null}));
assert(pending.includes("Se connecter")&&pending.includes("Créer un compte"));assert(!pending.includes(secret)&&!pending.includes("Accepter l’invitation"));
const done=details(setup(accept,[secret,true,false,"","/pharmacie"]).default({email:"fictive@example.test"}));
assert(done.includes("Invitation acceptée")&&!done.includes(secret));
console.log("7 modules TS/TSX transpilés, 6 scénarios synthétiques Web PASS; aucun backend ni e-mail");
