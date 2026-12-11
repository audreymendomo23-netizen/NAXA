import { NextResponse } from "next/server";
import { authenticateSupabaseBearer } from "@/lib/supabase/bearer-auth";
import { supabaseAdmin, supabaseServer } from "@/lib/supabase/server";

export const runtime = "nodejs";
export const dynamic = "force-dynamic";

export async function GET(
  request: Request,
  { params }: { params: Promise<{ reservationId: string }> },
) {
  try {
    const { reservationId } = await params;
    if (!/^[0-9a-f-]{36}$/i.test(reservationId)) {
      return NextResponse.json({ error: "Commande invalide." }, { status: 400 });
    }

    // An explicit Bearer header must never fall back to a cookie session.
    const bearer = request.headers.has("authorization") ? await authenticateSupabaseBearer(request) : null;
    if (bearer && !bearer.ok) return NextResponse.json({ error: "Session Client indisponible." }, { status: bearer.status, headers: { "Cache-Control": "no-store" } });
    const sb = bearer?.ok ? bearer.supabase : supabaseServer();
    const auth = bearer?.ok ? { user: bearer.user } : (await sb.auth.getUser()).data;
    if (!auth.user) return NextResponse.json({ error: "Connexion Client requise." }, { status: 401 });
    if (bearer?.ok) {
      const [profile, businessFunction] = await Promise.all([
        sb.from("profiles").select("actif,role,age_verified").eq("id", auth.user.id).maybeSingle(),
        sb.rpc("naxa_business_function"),
      ]);
      if (profile.error || businessFunction.error) return NextResponse.json({ error: "Vérification Client indisponible." }, { status: 503 });
      if (profile.data?.actif !== true || profile.data.role !== "client" || profile.data.age_verified !== true || businessFunction.data !== "client") {
        return NextResponse.json({ error: "Compte Client vérifié requis." }, { status: 403 });
      }
    }

    if (bearer?.ok) {
      const { data: order, error: orderError } = await sb.from("reservations")
        .select("id").eq("id", reservationId).eq("client_id", auth.user.id).eq("mode", "commande").maybeSingle();
      if (orderError) return NextResponse.json({ error: "Commande indisponible." }, { status: 503 });
      if (!order) return NextResponse.json({ error: "Commande introuvable." }, { status: 404 });
    }
    const db = supabaseAdmin();
    const { data: confirmation, error } = await db
      .from("naxa_delivery_payment_confirmations")
      .select("id,receipt_number,canal,transaction_reference,amount_fcfa,destination_snapshot,payer_number_tail,merchant_number_tail,payer_occurred_at,payer_declared_at,merchant_occurred_at,merchant_received_at,confirmed_at")
      .eq("reservation_id", reservationId)
      .eq("client_id", auth.user.id)
      .maybeSingle();

    if (error) {
      return NextResponse.json({ error: "Reçu de rapprochement indisponible." }, { status: 503 });
    }

    if (confirmation) {
      const snapshot = confirmation.destination_snapshot && typeof confirmation.destination_snapshot === "object"
        ? confirmation.destination_snapshot as Record<string, unknown>
        : {};
      return NextResponse.json({
        status: "financially_confirmed_waiting_pos",
        confirmation: {
          id: confirmation.id,
          receiptNumber: confirmation.receipt_number,
          channel: confirmation.canal,
          transactionReference: confirmation.transaction_reference,
          amount: confirmation.amount_fcfa,
          merchantName: typeof snapshot.merchant_name === "string" ? snapshot.merchant_name : null,
          merchantPhone: typeof snapshot.merchant_phone === "string" ? snapshot.merchant_phone : null,
          payerNumberTail: confirmation.payer_number_tail,
          providerOccurredAt: confirmation.merchant_occurred_at ?? confirmation.payer_occurred_at,
          merchantSmsReceivedAt: confirmation.merchant_received_at,
          confirmedAt: confirmation.confirmed_at,
        },
      }, { headers: { "Cache-Control": "no-store" } });
    }

    const { data: paymentRecord, error: paymentError } = await db
      .from("naxa_delivery_payment_records")
      .select("status,sms_match_status,reference,declared_at")
      .eq("reservation_id", reservationId)
      .eq("client_id", auth.user.id)
      .maybeSingle();

    if (paymentError) {
      return NextResponse.json({ error: "État du rapprochement indisponible." }, { status: 503 });
    }

    const status = paymentRecord?.sms_match_status === "manual_review"
      ? "manual_review"
      : paymentRecord?.sms_match_status === "awaiting_merchant_sms"
        ? "awaiting_merchant_sms"
        : paymentRecord ? "awaiting_pair" : "not_submitted";

    return NextResponse.json({
      status,
      transactionReference: paymentRecord?.reference ?? null,
      declaredAt: paymentRecord?.declared_at ?? null,
    }, { headers: { "Cache-Control": "no-store" } });
  } catch {
    return NextResponse.json({ error: "Lecture de la confirmation indisponible." }, { status: 503 });
  }
}
