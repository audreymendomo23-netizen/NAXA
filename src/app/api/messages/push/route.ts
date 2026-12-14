import { NextResponse } from "next/server";
import { supabaseServer, supabaseAdmin } from "@/lib/supabase/server";

export const runtime = "nodejs";
export const dynamic = "force-dynamic";
type Body = { filId?: string; messageId?: string };

/**
 * Compatibility endpoint for existing clients. Both messaging RPCs already insert
 * a durable notification in the same transaction; the phone outbox trigger owns
 * remote delivery. Never send a second remote push for the same message here.
 * Realtime in-app updates remain independent.
 */
export async function POST(request: Request) {
  try {
    const session = supabaseServer();
    const { data: auth, error: authError } = await session.auth.getUser();
    if (authError || !auth.user) return NextResponse.json({ error: "Connexion requise." }, { status: 401 });
    const body = await request.json() as Body;
    if (!body.filId || !body.messageId) return NextResponse.json({ error: "Conversation ou message manquant." }, { status: 400 });
    const admin = supabaseAdmin();
    const [{ data: fil }, { data: message }] = await Promise.all([
      admin.from("fils_messages").select("id,client_id,pharmacie_id").eq("id", body.filId).maybeSingle(),
      admin.from("messages_pharmacie").select("id,fil_id,expediteur").eq("id", body.messageId).eq("fil_id", body.filId).maybeSingle(),
    ]);
    if (!fil || !message) return NextResponse.json({ error: "Message introuvable." }, { status: 404 });
    if (!(fil.client_id === auth.user.id && message.expediteur === "client")) {
      if (message.expediteur !== "pharmacie") return NextResponse.json({ error: "Accès refusé." }, { status: 403 });
      const { data: myPharmacies, error } = await session.rpc("my_pharmacies");
      const allowed = Array.isArray(myPharmacies) && myPharmacies.some((row: { pharmacie_id?: string; id?: string }) => (row.pharmacie_id ?? row.id) === fil.pharmacie_id);
      if (error || !allowed) return NextResponse.json({ error: "Accès refusé." }, { status: 403 });
    }
    return NextResponse.json({ ok: true, mode: "scheduled", sent: 0, fcmSent: 0, fcmFailed: 0 }, { status: 202 });
  } catch {
    return NextResponse.json({ error: "Notification indisponible pour le moment." }, { status: 500 });
  }
}
