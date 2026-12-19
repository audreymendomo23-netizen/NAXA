import { NextResponse } from "next/server";
import { accountingExport } from "@/lib/compta/accounting-export";
import { supabaseServer } from "@/lib/supabase/server";

export const dynamic = "force-dynamic";
export const runtime = "nodejs";

export async function GET(request: Request) {
  const sb = supabaseServer();
  const { data: auth, error: authError } = await sb.auth.getUser();
  if (authError || !auth.user) return NextResponse.json({ error: "authentification_requise" }, { status: 401 });
  return accountingExport(request, sb, auth.user.id);
}
