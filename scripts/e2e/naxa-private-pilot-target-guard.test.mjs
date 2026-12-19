import assert from 'node:assert/strict';
import test from 'node:test';
import {PRODUCT_SHA,enforce,verifyAttestation,verifyAssetLinks} from './naxa-private-pilot-target-guard.mjs';
const base={candidate:PRODUCT_SHA,approvedSha:PRODUCT_SHA,approvedHost:'naxa-qa.naxa-pilot.workers.dev',approvedProject:'abcdefghijklmnopqrst',worker:'https://naxa-qa.naxa-pilot.workers.dev',supabase:'https://abcdefghijklmnopqrst.supabase.co',releaseCert:'a'.repeat(64),recipientCert:'b'.repeat(64),armed:'true'};
test('binds precisely to the two independently approved targets',()=>{
 const t=enforce(base);
 const at={candidateSha:PRODUCT_SHA,supabaseRef:base.approvedProject,mode:'private-pilot',externalEmail:false,externalPush:false,livePayments:false,cron:false,connectedInvitations:true,connectedBusinessApi:true};
 verifyAttestation(at,t);
 for(const p of [{mode:'production'},{supabaseRef:'eouwtuusnsuxaejsxknf'},{candidateSha:'1'.repeat(40)},{livePayments:true},{connectedBusinessApi:false},{connectedInvitations:false},{cron:true},{externalPush:true},{externalEmail:true}]) assert.throws(()=>verifyAttestation({...at,...p},t));
});
test('refuses both old targets and a client-visible redirect or disguised host',()=>{
 const old='naxa-plus.naxa-home.workers.dev',prod='eouwtuusnsuxaejsxknf';
 for(const p of [
   {approvedHost:old,worker:'https://'+old},
   {approvedProject:prod,supabase:'https://'+prod+'.supabase.co'},
   {worker:'http://'+base.approvedHost},{worker:base.worker+'/public'},{worker:base.worker+'?stage=pilot'},
   {worker:'https://'+base.approvedHost+'.example.invalid'},
   {worker:'https://'+base.approvedHost+'@evil.invalid'},{worker:'https://'+base.approvedHost+':443'},
   {supabase:'https://production.example.invalid'},{recipientCert:base.releaseCert},{armed:'false'},
   {approvedSha:'f'.repeat(40)},{candidate:'0'.repeat(40)}
 ])assert.throws(()=>enforce({...base,...p}));
});
test('App Links association rejects stale certificate, package, and another associated signer',()=>{
 const t=enforce(base);
 const a={relation:['delegate_permission/common.handle_all_urls'],target:{namespace:'android_app',package_name:'cm.naxa.app',sha256_cert_fingerprints:['AA:'.repeat(31)+'AA']}};
 verifyAssetLinks([a],t);
 const broken=(patch)=>[{...a,target:{...a.target,...patch}}];
 for(const invalid of [[],[a,a],broken({package_name:'cm.naxa.app.alpha4'}),broken({sha256_cert_fingerprints:[base.recipientCert]}),broken({sha256_cert_fingerprints:[base.releaseCert,base.recipientCert]})])assert.throws(()=>verifyAssetLinks(invalid,t));
});
