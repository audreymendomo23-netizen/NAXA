-- Replay uniquement. Les identifiants de fixture sont ceux de 20261117144000_delivery_pos_stock_debit_replay.sql.
-- Le test annule tous les changements de données.
BEGIN;
DO $verify$
DECLARE
  client constant uuid := 'dcb2242b-50fb-46c8-8c90-e01d42fa4175';
  pharmacy constant uuid := '1a4f1ce5-cccf-477e-9a5b-474c8c9fc713';
  product constant uuid := 'dfd7313c-46a4-455a-b67d-50f0ce2a3686';
  lat double precision;
  lng double precision;
  quote uuid;
  cancelled_quote uuid;
  order_id uuid;
  available_before integer;
  available_after integer;
  items jsonb := jsonb_build_array(jsonb_build_object('produit_id',product,'quantite',1));
  address jsonb := jsonb_build_object('ville','Yaoundé','quartier','Essai Replay','rue','Adresse fictive','telephone','237600000001');
  result jsonb;
BEGIN
  IF has_function_privilege('anon','public.naxa_patient_delivery_once(uuid,uuid,jsonb,jsonb)','EXECUTE')
    OR NOT has_function_privilege('authenticated','public.naxa_patient_delivery_once(uuid,uuid,jsonb,jsonb)','EXECUTE')
  THEN RAISE EXCEPTION 'ACL RPC inattendues'; END IF;
  PERFORM set_config('request.jwt.claim.role','authenticated',true);
  PERFORM set_config('request.jwt.claim.sub',client::text,true);
  IF public.naxa_business_function() IS DISTINCT FROM 'client' THEN RAISE EXCEPTION 'Client Replay de test absent'; END IF;
  UPDATE public.pharmacies SET visible_recherche=true,est_demo=false,livraison_active=true,rayon_livraison_km=10
  WHERE id=pharmacy AND actif AND archivee_le IS NULL
  RETURNING pharmacies.lat,pharmacies.lng INTO lat,lng;
  IF lat IS NULL OR lng IS NULL THEN RAISE EXCEPTION 'Pharmacie Replay de test absente'; END IF;
  SELECT o.quantite INTO available_before FROM public.marketplace_offre_stock_disponible(pharmacy,product) o;
  IF coalesce(available_before,0)<1 THEN RAISE EXCEPTION 'Fixture stock de livraison absente'; END IF;

  INSERT INTO public.naxa_delivery_quotes(client_id,pharmacie_id,latitude_client,longitude_client,latitude_pharmacie,longitude_pharmacie,distance_routiere_km,duree_minutes,frais_livraison,fournisseur_itineraire)
  VALUES(client,pharmacy,lat+0.0005,lng+0.0005,lat,lng,1,10,1500,'osrm') RETURNING id INTO quote;
  result := public.naxa_patient_delivery_once(pharmacy,quote,items,address);
  order_id := (result->>'id')::uuid;
  IF order_id IS NULL OR NOT EXISTS(SELECT 1 FROM public.reservations WHERE id=order_id AND mode='commande' AND paiement_mode IS NULL AND delivery_quote_id=quote AND client_id=client)
  THEN RAISE EXCEPTION 'Commande, lien au devis ou paiement initial incorrect'; END IF;
  IF public.naxa_patient_delivery_once(pharmacy,quote,items,address) IS DISTINCT FROM result OR
     public.naxa_patient_delivery_once(pharmacy,quote) IS DISTINCT FROM result
  THEN RAISE EXCEPTION 'Rejeu du même devis non idempotent'; END IF;
  PERFORM set_config('naxa_test.order_id',order_id::text,true);
  SELECT o.quantite INTO available_after FROM public.marketplace_offre_stock_disponible(pharmacy,product) o;
  IF available_after IS DISTINCT FROM (available_before-1) THEN RAISE EXCEPTION 'Le hold ne correspond pas à une seule unité'; END IF;

  INSERT INTO public.naxa_delivery_quotes(client_id,pharmacie_id,latitude_client,longitude_client,latitude_pharmacie,longitude_pharmacie,distance_routiere_km,duree_minutes,frais_livraison,fournisseur_itineraire)
  VALUES(client,pharmacy,lat+0.0006,lng+0.0006,lat,lng,1,10,1500,'osrm') RETURNING id INTO cancelled_quote;
  IF public.naxa_patient_delivery_once(pharmacy,cancelled_quote) IS DISTINCT FROM '{"id":null}'::jsonb
  THEN RAISE EXCEPTION 'La reprise signale une commande qui n’existe pas'; END IF;
  BEGIN
    PERFORM public.naxa_patient_delivery_once(pharmacy,cancelled_quote,items,address);
    RAISE EXCEPTION 'Une demande tardive a été acceptée';
  EXCEPTION WHEN sqlstate '22023' THEN NULL;
  END;
END;
$verify$;
SET LOCAL ROLE authenticated;
DO $check_visibility$
DECLARE v_order uuid:=current_setting('naxa_test.order_id')::uuid;
BEGIN
  IF NOT EXISTS(select 1 from public.reservations where id=v_order and mode='commande') THEN
    RAISE EXCEPTION 'Suivi de la commande invisible pour son client';
  END IF;
  PERFORM count(*) FROM public.reservation_events WHERE reservation_id=v_order;
  PERFORM set_config('request.jwt.claim.sub','eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee',true);
  IF EXISTS(select 1 from public.reservations where id=v_order) THEN
    RAISE EXCEPTION 'Lecture de commande hors compte';
  END IF;
  IF EXISTS(select 1 from public.reservation_events where reservation_id=v_order) THEN
    RAISE EXCEPTION 'Lecture de chronologie hors compte';
  END IF;
END;
$check_visibility$;
RESET ROLE;
SELECT true AS commande_devis_exact, true AS rejeu_meme_reference, true AS hold_unique, true AS reprise_rejette_demande_tardive, true AS acl, true AS isolation_suivi;
ROLLBACK;
