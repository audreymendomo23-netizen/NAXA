import { NextResponse } from "next/server";
import { accountingExport } from "@/lib/compta/accounting-export";
import { authenticateSupabaseBearer } from "@/lib/supabase/bearer-auth";
import { uuid } from "@/lib/supabase/android-finance";

export const dynamic = "force-dynamic";
export const runtime = "nodejs";

export async function GET(request: Request) {
  const auth = await authenticateSupabaseBearer(request);
  if (!auth.ok) return NextResponse.json({error:auth.code},{status:auth.status,headers:{"Cache-Control":"no-store"}});
  const office = new URL(request.url).searchParams.get("pharmacie_id");
  if (!office || !uuid.test(office))
    return NextResponse.json({error:"acces_refuse"},{status:403,headers:{"Cache-Control":"no-store"}});
  const response = await accountingExport(request, auth.supabase, auth.user.id, office);
  response.headers.set("Cache-Control","private, no-store");
  response.headers.set("Vary","Authorization");
  return response;
}
