// Only official, signed NAXA APKs hosted on the same application origin.
export type AndroidRelease={packageName:"cm.naxa.app";versionCode:number;versionName:string;notes:string[];sizeBytes:number;sha256:string;apkPath:string;publishedAt:string};
export function parseAndroidRelease(raw:unknown):AndroidRelease|null{
  if(!raw||typeof raw!=="object"||Array.isArray(raw))return null;
  const x=raw as Record<string,unknown>;
  if(x.packageName!=="cm.naxa.app"||!Number.isSafeInteger(x.versionCode)||Number(x.versionCode)<1||
    typeof x.versionName!=="string"||!/^\d+\.\d+\.\d+(?:[-.][A-Za-z0-9.]+)?$/.test(x.versionName)||x.versionName.length>40||
    !Array.isArray(x.notes)||x.notes.length<1||x.notes.length>12||x.notes.some(n=>typeof n!=="string"||!n.trim()||n.length>240)||
    !Number.isSafeInteger(x.sizeBytes)||Number(x.sizeBytes)<1024||Number(x.sizeBytes)>250*1024*1024||
    typeof x.sha256!=="string"||! /^[a-f0-9]{64}$/.test(x.sha256)||
    typeof x.apkPath!=="string"||!/^\/downloads\/android\/naxa-[A-Za-z0-9._-]+\.apk$/.test(x.apkPath)||
    typeof x.publishedAt!=="string"||!Number.isFinite(Date.parse(x.publishedAt))||Date.parse(x.publishedAt)>Date.now())return null;
  return {packageName:"cm.naxa.app",versionCode:Number(x.versionCode),versionName:x.versionName,
    notes:x.notes as string[],sizeBytes:Number(x.sizeBytes),sha256:x.sha256,apkPath:x.apkPath,publishedAt:x.publishedAt};
}
export function configuredAndroidRelease():AndroidRelease|null{
  try{return parseAndroidRelease(JSON.parse(process.env.NAXA_ANDROID_RELEASE_JSON??"null"))}catch{return null}
}
