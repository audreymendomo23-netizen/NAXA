import { NextRequest, NextResponse } from "next/server";
import { authenticateSupabaseBearer } from "@/lib/supabase/bearer-auth";
import { supabaseAdmin, supabaseServer } from "@/lib/supabase/server";
import {
  calculerMatriceRoutiere,
  calculerTarifLivraison,
  determinerZoneLivraison,
  estCoordonneeCamerounaise,
  creerLienGoogleMaps,
} from "@/lib/server/delivery-routing";

export const runtime = "nodejs";
export const dynamic = "force-dynamic";

type QuoteInput = { pharmacieId?: unknown; latitude?: unknown; longitude?: unknown };

type QuoteUser = { ok: true; userId: string } | { ok: false; status: 401 | 403 | 503 };

async function authenticateQuoteUser(request: NextRequest): Promise<QuoteUser> {
  if (!request.headers.has("authorization")) {
    const { data: { user }, error } = await supabaseServer().auth.getUser();
    return error || !user ? { ok: false, status: 401 } : { ok: true, userId: user.id };
  }

  const bearer = await authenticateSupabaseBearer(request);
  if (!bearer.ok) return { ok: false, status: bearer.status };
  const [profile, businessFunction] = await Promise.all([
    bearer.supabase.from("profiles").select("actif,role,age_verified").eq("id", bearer.user.id).maybeSingle(),
    bearer.supabase.rpc("naxa_business_function"),
  ]);
  if (profile.error || businessFunction.error) return { ok: false, status: 503 };
  if (profile.data?.actif !== true || profile.data.role !== "client"
    || profile.data.age_verified !== true || businessFunction.data !== "client") {
    return { ok: false, status: 403 };
  }
  return { ok: true, userId: bearer.user.id };
}

export async function POST(request: NextRequest) {
  const auth = await authenticateQuoteUser(request);
  if (!auth.ok) {
    const error = auth.status === 503 ? "La vérification de votre compte est momentanément indisponible."
      : auth.status === 403 ? "Un compte client vérifié est nécessaire pour calculer une livraison."
      : "Connectez-vous pour calculer une livraison.";
    return NextResponse.json({ ok: false, error }, {
      status: auth.status, headers: { "Cache-Control": "no-store" },
    });
  }
  const { userId } = auth;
  let input: QuoteInput | null;
  try { input = await request.json() as QuoteInput | null; }
  catch { return NextResponse.json({ ok: false, error: "Demande de devis invalide." }, { status: 400 }); }

  const pharmacieId = typeof input?.pharmacieId === "string" ? input.pharmacieId : "";
  const client = { lat: input?.latitude, lng: input?.longitude };
  if (!/^[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}$/i.test(pharmacieId)
    || typeof client.lat !== "number" || typeof client.lng !== "number"
    || !estCoordonneeCamerounaise({ lat: client.lat, lng: client.lng })) {
    return NextResponse.json({ ok: false, error: "Pharmacie ou position GPS invalide." }, { status: 400 });
  }
  const coordinates = { lat: client.lat, lng: client.lng };

  const db = supabaseAdmin() as any;
  const { data: pharmacy, error: pharmacyError } = await db.from("pharmacies")
    .select("id,nom,ville,quartier,lat,lng,actif,visible_recherche,archivee_le,livraison_active,rayon_livraison_km")
    .eq("id", pharmacieId)
    .maybeSingle();

  if (pharmacyError || !pharmacy || pharmacy.actif !== true || pharmacy.visible_recherche !== true
    || pharmacy.archivee_le !== null || pharmacy.livraison_active !== true
    || !estCoordonneeCamerounaise({ lat: Number(pharmacy.lat), lng: Number(pharmacy.lng) })) {
    return NextResponse.json({ ok: false, error: "Cette pharmacie ne propose pas actuellement une livraison géolocalisée." }, { status: 409 });
  }

  try {
    const { data: slot, error: slotError } = await db.rpc("naxa_reserve_api_rate_limit", {
      p_key: "naxa_delivery_routes",
      p_interval_ms: 250,
      p_max_wait_ms: 1500,
    });
    if (slotError || !slot) throw new Error("ROUTE_RATE_LIMIT_BUSY");

    const [route] = await calculerMatriceRoutiere(
      [{ lat: Number(pharmacy.lat), lng: Number(pharmacy.lng) }],
      coordinates,
    );
    if (!route) {
      return NextResponse.json({ ok: false, error: "Aucun itinéraire routier praticable n'a été trouvé entre vous et cette pharmacie." }, { status: 422 });
    }
    const km = Math.round(route.distanceKm * 100) / 100;
    if (km > Number(pharmacy.rayon_livraison_km)) {
      return NextResponse.json({
        ok: false,
        error: "Cette adresse est à " + km.toLocaleString("fr-FR") + " km par la route, au-delà du rayon de "
          + pharmacy.rayon_livraison_km + " km de la pharmacie.",
      }, { status: 422 });
    }

    const { data: zonesData, error: zonesError } = await db
      .from("naxa_delivery_tariff_zones")
      .select("id,nom,zone_type,centre_latitude,centre_longitude,rayon_km,supplement_fcfa")
      .eq("actif", true);
    if (zonesError) throw new Error("DELIVERY_ZONE_RULES_UNAVAILABLE");

    const zone = determinerZoneLivraison(coordinates, (zonesData ?? []) as Array<{
      id: string; nom: string; zone_type: "periurbaine" | "eloignee" | "difficile";
      centre_latitude: number; centre_longitude: number; rayon_km: number; supplement_fcfa: number;
    }>);
    const zoneType = zone?.zone_type ?? "standard";
    const zoneSupplement = Number(zone?.supplement_fcfa ?? 0);
    const frais = calculerTarifLivraison(km, zoneType, zoneSupplement);
    const now = new Date();
    const expire = new Date(now.getTime() + 10 * 60 * 1000);
    await db.from("naxa_delivery_quotes")
      .update({ expire_le: now.toISOString() })
      .eq("client_id", userId)
      .eq("pharmacie_id", pharmacy.id)
      .is("consomme_le", null)
      .gt("expire_le", now.toISOString());

    const { data: quote, error: quoteError } = await db.from("naxa_delivery_quotes")
      .insert({
        client_id: userId,
        pharmacie_id: pharmacy.id,
        latitude_client: client.lat,
        longitude_client: client.lng,
        latitude_pharmacie: Number(pharmacy.lat),
        longitude_pharmacie: Number(pharmacy.lng),
        distance_routiere_km: km,
        duree_minutes: route.dureeMinutes,
        frais_livraison: frais,
        zone_id: zone?.id ?? null,
        zone_type: zoneType,
        zone_nom_snapshot: zone?.nom ?? null,
        zone_supplement_fcfa: zoneSupplement,
        formule_version: "progressive_zones_v1",
        fournisseur_itineraire: route.fournisseur,
        calcule_le: now.toISOString(),
        expire_le: expire.toISOString(),
      })
      .select("id")
      .single();
    if (quoteError || !quote) throw new Error("DELIVERY_QUOTE_SAVE_FAILED");

    return NextResponse.json({
      ok: true,
      quoteId: quote.id,
      km,
      minutes: route.dureeMinutes,
      frais,
      fournisseur: route.fournisseur,
      calculeLe: now.toISOString(),
      expireLe: expire.toISOString(),
      googleMapsUrl: creerLienGoogleMaps(coordinates, { lat: Number(pharmacy.lat), lng: Number(pharmacy.lng) }),
      traffic: "Non inclus dans le temps estimé.",
    }, { headers: { "Cache-Control": "private, no-store" } });
  } catch (error) {
    console.error("[NAXA] Devis routier indisponible", error);
    return NextResponse.json({
      ok: false,
      error: "Le calcul routier est momentanément indisponible. Aucun tarif approximatif ne sera appliqué.",
    }, { status: 503, headers: { "Cache-Control": "no-store" } });
  }
}
