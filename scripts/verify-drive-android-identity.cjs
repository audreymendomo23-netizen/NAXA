#!/usr/bin/env node
"use strict";
// Offline evidence checker. No login, secret, network or mutation.
// Inputs: signed APK, trusted SHA-256, Google-services export with Android OAuth
// client, and explicit confirmation of the Google project ID from its owner.
const fs=require("node:fs");
const {execFileSync}=require("node:child_process");
const path=require("node:path");
function norm(value,length){
 const v=String(value||"").replace(/:/g,"").toLowerCase();
 if(!new RegExp("^[0-9a-f]{"+length+"}$").test(v))throw Error("Invalid fingerprint");
 return v;
}
function verifyIdentity({badging,report,expectedSha256,config,project}){
 if(!project||config?.project_info?.project_id!==project)throw Error("Google project mismatch");
 if(!/^package: name='cm\.naxa\.app' /m.test(badging)||/^application-debuggable/m.test(badging))throw Error("Official non-debug package required");
 if(!/^Verified using v[23] scheme .*: true$/m.test(report))throw Error("APK v2/v3 signature not verified");
 const certs=[...report.matchAll(/^Signer #\d+ certificate SHA-256 digest: (.+)$/gm)];
 const sha1s=[...report.matchAll(/^Signer #\d+ certificate SHA-1 digest: (.+)$/gm)];
 if(certs.length!==1||sha1s.length!==1||norm(certs[0][1],64)!==norm(expectedSha256,64))throw Error("Official certificate mismatch");
 const sha1=norm(sha1s[0][1],40);
 const entries=(config.client||[]).filter(c=>c.client_info?.android_client_info?.package_name==="cm.naxa.app");
 if(entries.length!==1)throw Error("Official Firebase package missing or ambiguous");
 const matches=(entries[0].oauth_client||[]).filter(c=>c.client_type===1&&c.android_info?.package_name==="cm.naxa.app"&&String(c.android_info?.certificate_hash||"").replace(/:/g,"").toLowerCase()===sha1&&typeof c.client_id==="string"&&c.client_id.endsWith(".apps.googleusercontent.com"));
 if(matches.length!==1)throw Error("Matching Android OAuth client not established by export");
 return {package:"cm.naxa.app",project,sha1,sha256:norm(expectedSha256,64)};
}
if(require.main===module){
 try{
  const [apk,expectedSha256,configFile,project]=process.argv.slice(2);
  if(!apk||!expectedSha256||!configFile||!project)throw Error("Usage: node scripts/verify-drive-android-identity.cjs APK TRUSTED_SHA256 GOOGLE_SERVICES_JSON GOOGLE_PROJECT_ID");
  const sdk=process.env.ANDROID_HOME||process.env.ANDROID_SDK_ROOT||"/usr/local/lib/android/sdk";
  const tools=path.join(sdk,"build-tools","35.0.0");
  const report=execFileSync(path.join(tools,"apksigner"),["verify","--verbose","--print-certs",apk],{encoding:"utf8"});
  const badging=execFileSync(path.join(tools,"aapt"),["dump","badging",apk],{encoding:"utf8"});
  console.log("NAXA_DRIVE_ANDROID_IDENTITY_MATCH "+JSON.stringify(verifyIdentity({badging,report,expectedSha256,config:JSON.parse(fs.readFileSync(configFile,"utf8")),project})));
 }catch(error){console.error("NAXA_DRIVE_ANDROID_IDENTITY_NOT_PROVEN: "+error.message);process.exitCode=1;}
}
module.exports={verifyIdentity};
