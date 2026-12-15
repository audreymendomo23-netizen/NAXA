"use strict";
const {test}=require("node:test");
const assert=require("node:assert/strict");
const {verifyIdentity}=require("./verify-drive-android-identity.cjs");
const sha1="a".repeat(40),sha256="b".repeat(64);
function fixture(){return {badging:"package: name='cm.naxa.app' versionCode='1'",report:"Verified using v2 scheme (APK Signature Scheme v2): true\nSigner #1 certificate SHA-256 digest: "+sha256+"\nSigner #1 certificate SHA-1 digest: "+sha1,expectedSha256:sha256,project:"test-project",config:{project_info:{project_id:"test-project"},client:[{client_info:{android_client_info:{package_name:"cm.naxa.app"}},oauth_client:[{client_type:1,client_id:"synthetic.apps.googleusercontent.com",android_info:{package_name:"cm.naxa.app",certificate_hash:sha1}}]}]}};}
test("accepts matching synthetic official identity",()=>assert.equal(verifyIdentity(fixture()).sha1,sha1));
test("refuses unrelated package, debug APK and unsigned APK",()=>{
 for(const change of [x=>x.badging=x.badging.replace("cm.naxa.app","cm.naxa.app.alpha4"),x=>x.badging+="\napplication-debuggable",x=>x.report=x.report.replace(": true",": false")]){
  const x=fixture();change(x);assert.throws(()=>verifyIdentity(x));
 }
});
test("refuses wrong trusted signing certificate, mismatched or missing OAuth binding",()=>{
 for(const change of [x=>x.expectedSha256="c".repeat(64),x=>x.config.client[0].oauth_client[0].android_info.certificate_hash="c".repeat(40),x=>x.config.client[0].oauth_client=[],x=>x.project="other"]){
  const x=fixture();change(x);assert.throws(()=>verifyIdentity(x));
 }
});
test("refuses ambiguous OAuth clients or multiple APK signers",()=>{
 const x=fixture();x.config.client[0].oauth_client.push(x.config.client[0].oauth_client[0]);assert.throws(()=>verifyIdentity(x));
 const y=fixture();y.report+="\nSigner #2 certificate SHA-256 digest: "+sha256;assert.throws(()=>verifyIdentity(y));
});
