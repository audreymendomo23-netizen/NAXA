import { NextResponse } from "next/server";
import { configuredAndroidRelease } from "@/lib/android-release";
export const dynamic="force-dynamic";
export async function GET(){
  return NextResponse.json({release:configuredAndroidRelease()},{headers:{"Cache-Control":"no-store"}});
}
