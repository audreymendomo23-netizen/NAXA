import { randomUUID } from "node:crypto";
import type { SupabaseClient } from "@supabase/supabase-js";
import { configuredAndroidRelease } from "@/lib/android-release";
import { sendAndroidReleaseHint } from "@/lib/firebase/fcm";
import { isNotificationProduction } from "@/lib/notifications/policy";

// Called from the existing authenticated notification cron only.
// No release can be sent by a public GET or a normal application build.
export async function deliverConfiguredAndroidRelease(db:SupabaseClient){
  if(!isNotificationProduction()||process.env.NAXA_ANDROID_RELEASE_NOTIFY!=="true")return "disabled";
  const release=configuredAndroidRelease();
  if(!release)return "not_configured";
  try{
    const claim=randomUUID();
    const {data,error}=await db.rpc("naxa_android_release_claim",{p_version:release.versionCode,p_sha:release.sha256,p_claim:claim});
    if(error)return "ledger_unavailable";
    if(data!==true)return "already_claimed";
    const sent=await sendAndroidReleaseHint(release.versionCode);
    const finish=await db.rpc("naxa_android_release_finish",{p_version:release.versionCode,p_claim:claim,p_sent:sent});
    if(finish.error||finish.data!==true)return "finish_unconfirmed";
    return sent?"sent":"retry";
  }catch{return "unavailable";}
}
