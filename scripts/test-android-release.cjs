const test=require("node:test");
const assert=require("node:assert/strict");
const fs=require("node:fs");
const ts=require("typescript");
const read=p=>fs.readFileSync(p,"utf8");
const code=ts.transpileModule(read("src/lib/android-release.ts"),{compilerOptions:{module:ts.ModuleKind.CommonJS,target:ts.ScriptTarget.ES2022}}).outputText;
const api={};new Function("exports","require",code)(api,require);
const valid={packageName:"cm.naxa.app",versionCode:8,versionName:"0.5.1-alpha",notes:["Nouvelle version"],sizeBytes:1024,sha256:"a".repeat(64),apkPath:"/downloads/android/naxa-8.apk",publishedAt:"2026-01-01T00:00:00Z"};
test("official release contract denies alternate origins, packages, malformed metadata and future publication",()=>{
 assert.deepEqual(api.parseAndroidRelease(valid),valid);
 for(const change of [{apkPath:"https://example.invalid/a.apk"},{apkPath:"/downloads/android/naxa-x.apk?x=1"},{apkPath:"/downloads/android/../a.apk"},{packageName:"cm.naxa.app.alpha4"},{versionCode:0},{versionCode:1.2},{sha256:"bad"},{sizeBytes:300*1024*1024},{notes:[]},{publishedAt:"2099-01-01T00:00:00Z"}])
   assert.equal(api.parseAndroidRelease({...valid,...change}),null);
});
test("public manifest cannot send push and native installer requires bounded official digest and same signer",()=>{
 const route=read("src/app/api/v1/android-release/route.ts");
 assert.doesNotMatch(route,/sendAndroidReleaseHint|supabaseAdmin/);
 const apk=read("android/app/src/main/java/cm/naxa/app/NaxaAppUpdate.kt");
 assert.match(apk,/installedSigners==signatures\(candidate\)/);
 assert.match(apk,/candidate\.packageName==context\.packageName/);
 assert.match(apk,/version\(candidate\)>version\(current\)/);
 assert.match(apk,/total==release\.bytes/);
 assert.match(apk,/followRedirects\(false\)/);
 assert.match(apk,/canRequestPackageInstalls\(\)/);
 const sender=read("src/lib/notifications/android-release-delivery.ts");
 assert.match(sender,/isNotificationProduction\(\)/);
 assert.match(sender,/NAXA_ANDROID_RELEASE_NOTIFY/);
 assert.ok(sender.indexOf("naxa_android_release_claim")<sender.indexOf("await sendAndroidReleaseHint"));
});

test("public device release consent is separate from private account registration and enforced at receipt",()=>{
 const registration=read("android/app/src/main/java/cm/naxa/app/FcmRegistrationRepository.kt");
 assert.doesNotMatch(registration,/subscribeToTopic|unsubscribeFromTopic/);
 const consent=read("android/app/src/main/java/cm/naxa/app/NaxaReleaseConsent.kt");
 assert.match(consent,/subscribeToTopic\(TOPIC\)/);
 assert.match(consent,/unsubscribeFromTopic\(TOPIC\)/);
 assert.match(consent,/releaseNotificationAllowed\(enabled\(context\)/);
 assert.match(consent,/isNewReleaseNotice\(code,p.getLong\(LAST,0L\)\)/);
 const service=read("android/app/src/main/java/cm/naxa/app/NaxaFirebaseMessagingService.kt");
 assert.ok(service.indexOf("NaxaReleaseConsent.sync(this)")<service.indexOf("repository.owner() ?: return"));
 assert.match(service,/NaxaReleaseConsent.publishOnce\(this,release.code\)/);
 const main=read("android/app/src/main/java/cm/naxa/app/MainActivity.kt");
 assert.ok((main.match(/NativeReleaseSettingsButton\(\)/g)||[]).length>=4);
});
