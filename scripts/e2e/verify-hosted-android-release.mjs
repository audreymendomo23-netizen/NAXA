// Read-only hosted release qualification. No publish, no Firebase send, no credentials.
import { createHash } from "node:crypto";
import { mkdtemp, open, rm } from "node:fs/promises";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { execFileSync } from "node:child_process";
import assert from "node:assert/strict";
import { parseAndroidRelease } from "../../src/lib/android-release.ts";

const origin="https://naxa-plus.naxa-home.workers.dev";
const expected=process.env.NAXA_ANDROID_SIGNING_CERT_SHA256;
const previous=process.env.NAXA_ANDROID_PREVIOUS_VERSION_CODE;
assert.match(expected||"",/^[a-fA-F0-9]{64}$/);
assert.match(previous||"",/^[0-9]+$/);
const temp=await mkdtemp(join(tmpdir(),"naxa-hosted-release-"));
try {
  const response=await fetch(origin+"/api/v1/android-release",{redirect:"error",cache:"no-store",signal:AbortSignal.timeout(30000)});
  assert.ok(response.ok,"Official release manifest unavailable");
  const bytes=await response.arrayBuffer();
  assert.ok(bytes.byteLength<=65536,"Oversize manifest");
  const release=parseAndroidRelease(JSON.parse(new TextDecoder().decode(bytes)).release);
  assert.ok(release,"No valid official release configured");
  assert.ok(release.versionCode>Number(previous),"Release version is not newer");
  const apkURL=new URL(release.apkPath,origin);
  assert.equal(apkURL.origin,origin);
  const apk=await fetch(apkURL,{redirect:"error",cache:"no-store",signal:AbortSignal.timeout(480000)});
  assert.ok(apk.ok&&apk.body,"Official APK unavailable");
  const length=apk.headers.get("content-length");
  if(length!==null)assert.equal(Number(length),release.sizeBytes);
  const file=join(temp,"release.apk"), out=await open(file,"wx",0o600);
  let total=0;
  const digest=createHash("sha256");
  try {
    for await(const chunk of apk.body){
      total+=chunk.length;
      assert.ok(total<=release.sizeBytes,"APK larger than declared");
      digest.update(chunk);
      await out.writeFile(chunk);
    }
  }finally{await out.close()}
  assert.equal(total,release.sizeBytes);
  assert.equal(digest.digest("hex"),release.sha256);
  execFileSync("bash",["scripts/e2e/verify-direct-android-apk.sh",file,expected,previous,String(release.versionCode),release.versionName],{stdio:"inherit"});
  console.log("NAXA_HOSTED_OFFICIAL_APK_MANIFEST_PASS");
}finally{await rm(temp,{recursive:true,force:true})}
