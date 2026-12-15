const test=require("node:test"),assert=require("node:assert/strict"),fs=require("node:fs"),ts=require("typescript");
const api={};new Function("exports","require",ts.transpileModule(fs.readFileSync("src/lib/fiscal/engine.ts","utf8"),{compilerOptions:{module:ts.ModuleKind.CommonJS,target:ts.ScriptTarget.ES2022}}).outputText)(api,require);
const id="00000000-0000-4000-8000-000000000001",other="00000000-0000-4000-8000-000000000002";
const r={productId:id,version:"synthetic-1",legalReference:"fixture only",effectiveFrom:"2026-01-01",effectiveUntil:"2027-01-01",kind:"taxable",rateBasisPoints:1925,reviewed:true};
test("mixed reviewed line rules reconcile gross net VAT without assigning official number",()=>{
 const x=api.calculateFiscalDraft([{productId:id,grossXaf:11925},{productId:other,grossXaf:5000}],[r,{...r,productId:other,kind:"exempt",rateBasisPoints:0}],"2026-12-15");
 assert.equal(x.grossXaf,16925);assert.equal(x.netXaf,15000);assert.equal(x.vatXaf,1925);assert.equal(x.numberAssigned,false);assert.equal(x.dgiCertified,false);
});
test("no fallback tax or exemption, rejects overlap, expiry and unreviewed",()=>{
 for(const rules of [[],[r,r],[{...r,reviewed:false}],[{...r,effectiveUntil:"2026-12-15"}]])assert.throws(()=>api.calculateFiscalDraft([{productId:id,grossXaf:1000}],rules,"2026-12-15"));
});
test("expiry and OCR are advisory only",()=>{
 assert.equal(api.fiscalExpiry("2026-12-18","2026-12-15").state,"urgent");
 assert.equal(api.fiscalExpiry(null,"2026-12-15").state,"no_expiry_recorded");
 assert.equal(api.fiscalExpiry("2026-12-14","2026-12-15").state,"expired");
 const x=api.fiscalOcrCandidates("NIU : SYNTHETIC\nRCCM : DEMO");
 assert.equal(x.authenticityVerified,false);assert.equal(x.candidates.length,2);
});
test("fiscal dossier route retains exact scope and no source file or identity",()=>{
 const x=fs.readFileSync("src/app/api/v1/fiscal/dossier/route.ts","utf8");
 assert.match(x,/compta_scope_autorise/);assert.match(x,/my_pharmacies/);assert.match(x,/eq\("pharmacie_id",pharmacy\)/);
 assert.doesNotMatch(x,/createSignedUrl|\.download\(|\.update\(|\.insert\(/);
});

test("existing administrative evidence is not fiscal identity validation",()=>{
 const row={id,type_document:"niu",version:1,statut_validation:"valide",recu_le:"2026-12-01",valide_le:"2026-12-02"};
 const x=api.summarizeFiscalEvidence([row],true);
 assert.equal(x.evidence[0].state,"administrative_validated");
 assert.equal(x.evidence[0].officialAuthenticityVerified,false);
 assert.equal(x.evidence[0].expiryVerified,false);
 assert.equal(x.identityValidated,false);
 assert.equal(x.officialFiscalCompliance,false);
 assert.equal(x.evidence[1].state,"missing");
 assert.equal(api.summarizeFiscalEvidence([{...row,valide_le:null}],true).evidence[0].state,"review_required");
 assert.equal(api.summarizeFiscalEvidence([row,{...row,id:other,version:2}],true).evidence[0].state,"ambiguous");
 assert.equal(api.summarizeFiscalEvidence([row,{...row,version:2,statut_validation:"rejete"}],true).evidence[0].state,"rejected");
 assert.equal(api.summarizeFiscalEvidence([row,row],true).evidence[0].state,"ambiguous");
 assert.equal(api.summarizeFiscalEvidence([row],false).evidence[0].state,"incomplete_source");
});
