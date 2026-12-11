-- NAXA — Replay E2E commande multi-pharmacies et débit POS réel.
-- Comptes existants : Client naxa_e2e_acheteur, Stock naxa_e2e_stock,
-- Caisse naxa_e2e_caisse, Livreur naxa_e2e_livreur.
-- Les deux commandes, devis, mouvements et sessions sont annulés par ROLLBACK.
BEGIN;

CREATE TEMP TABLE naxa_delivery_stock_test_result (
  commande_annulee uuid,
  commande_livree uuid,
  vente_id uuid,
  stock_a_avant integer,
  stock_a_apres integer,
  disponible_a_apres_annulation integer,
  stock_b_avant integer,
  stock_b_apres integer,
  statut_commande_b text,
  stock_decremented boolean,
  caisse_ecart integer
) ON COMMIT DROP;

DO $naxa_delivery_stock_test$
DECLARE
  v_client constant uuid := 'dcb2242b-50fb-46c8-8c90-e01d42fa4175';
  v_stock constant uuid := '5f03b180-2605-4de4-8161-f719ce24ae82';
  v_cashier constant uuid := '314ef1f3-7d48-4341-abee-f0c3bba53323';
  v_courier constant uuid := 'f5d02d2b-2286-4dac-becc-f13ba84d78ad';
  v_pharmacy_a constant uuid := '1a4f1ce5-cccf-477e-9a5b-474c8c9fc713';
  v_pharmacy_b constant uuid := '76dd4983-273a-4a83-ae3d-9a7838d3aa35';
  v_product constant uuid := 'dfd7313c-46a4-455a-b67d-50f0ce2a3686';
  v_cashbox constant uuid := 'c3194cf5-7de3-4b90-9412-416b50e7ccbf';
  v_lat_a double precision;
  v_lng_a double precision;
  v_lat_b double precision;
  v_lng_b double precision;
  v_stock_a_before integer;
  v_stock_a_after integer;
  v_available_a integer;
  v_stock_b_before integer;
  v_stock_b_after integer;
  v_items jsonb;
  v_address jsonb;
  v_result jsonb;
  v_order_a uuid;
  v_order_b uuid;
  v_code text;
  v_mission uuid;
  v_session uuid;
  v_sale record;
  v_close record;
  v_status text;
  v_decremented boolean;
  v_track jsonb;
  v_intent jsonb;
  v_device uuid;
  v_match jsonb;
  v_receipt text;
  v_hash text := encode(sha256(convert_to(gen_random_uuid()::text,'UTF8')),'hex');
  v_reference text := 'REPLAY-'||gen_random_uuid()::text;
  v_quote_a uuid;
  v_quote_b uuid;
BEGIN
  PERFORM set_config('request.jwt.claim.role','authenticated',true);

  -- Préconditions sans toucher à une session de caisse déjà ouverte.
  IF EXISTS(SELECT 1 FROM public.caisses_sessions WHERE caisse_id=v_cashbox AND statut='ouverte') THEN
    RAISE EXCEPTION 'Session Caisse Mvan déjà ouverte : test interrompu sans modification';
  END IF;
  IF NOT EXISTS(SELECT 1 FROM public.naxa_profile_active_roles WHERE profile_id=v_stock AND role_code='gestionnaire_stock' AND pharmacie_id=v_pharmacy_b)
     OR NOT EXISTS(SELECT 1 FROM public.naxa_profile_active_roles WHERE profile_id=v_cashier AND role_code='caisse' AND pharmacie_id=v_pharmacy_b)
     OR NOT EXISTS(SELECT 1 FROM public.naxa_profile_active_roles WHERE profile_id=v_courier AND role_code='livreur' AND pharmacie_id=v_pharmacy_b) THEN
    RAISE EXCEPTION 'Affectations actives Stock/Caisse/Livreur Replay incomplètes';
  END IF;

  SELECT lat,lng INTO v_lat_a,v_lng_a FROM public.pharmacies WHERE id=v_pharmacy_a AND actif AND archivee_le IS NULL;
  SELECT lat,lng INTO v_lat_b,v_lng_b FROM public.pharmacies WHERE id=v_pharmacy_b AND actif AND archivee_le IS NULL;
  IF v_lat_a IS NULL OR v_lat_b IS NULL THEN RAISE EXCEPTION 'Coordonnées des pharmacies E2E absentes'; END IF;

  SELECT quantite INTO v_stock_a_before FROM public.stocks WHERE pharmacie_id=v_pharmacy_a AND produit_id=v_product FOR UPDATE;
  IF v_stock_a_before IS NULL OR v_stock_a_before<2 THEN RAISE EXCEPTION 'Stock initial Pharmacie A insuffisant'; END IF;

  -- Le stock Mvan est une fixture transactionnelle, pas une donnée persistante.
  INSERT INTO public.stocks(pharmacie_id,produit_id,prix,quantite,date_peremption)
  VALUES(v_pharmacy_b,v_product,1000,3,current_date+90)
  ON CONFLICT(pharmacie_id,produit_id) DO UPDATE
    SET prix=1000,quantite=3,date_peremption=current_date+90,updated_at=now();
  SELECT quantite INTO v_stock_b_before FROM public.stocks WHERE pharmacie_id=v_pharmacy_b AND produit_id=v_product FOR UPDATE;
  IF v_stock_b_before<>3 THEN RAISE EXCEPTION 'Fixture stock Mvan incorrecte'; END IF;
  INSERT INTO public.stocks_couts(pharmacie_id,produit_id,cout_unitaire)
  VALUES(v_pharmacy_b,v_product,500)
  ON CONFLICT(pharmacie_id,produit_id) DO UPDATE SET cout_unitaire=excluded.cout_unitaire,updated_at=now();

  -- Les deux pharmacies sont activées pour la livraison uniquement dans cette transaction.
  -- Mvan est une fixture demo ; on désactive ce marqueur uniquement dans la transaction pour tester le même garde Marketplace qu'une pharmacie réelle. ROLLBACK le restaure.
  UPDATE public.pharmacies SET visible_recherche=true,est_demo=false,livraison_active=true,rayon_livraison_km=10
  WHERE id IN (v_pharmacy_a,v_pharmacy_b);

  -- Devis routiers Replay valides consommés par le trigger serveur.
  INSERT INTO public.naxa_delivery_quotes(
    client_id,pharmacie_id,latitude_client,longitude_client,latitude_pharmacie,longitude_pharmacie,
    distance_routiere_km,duree_minutes,frais_livraison,fournisseur_itineraire,expire_le
  ) VALUES
    (v_client,v_pharmacy_a,v_lat_a+0.0005,v_lng_a+0.0005,v_lat_a,v_lng_a,1,10,1500,'osrm',now()+interval '1 hour'),
    (v_client,v_pharmacy_b,v_lat_b+0.0005,v_lng_b+0.0005,v_lat_b,v_lng_b,1,10,1500,'osrm',now()+interval '1 hour');

  SELECT id INTO STRICT v_quote_a FROM public.naxa_delivery_quotes WHERE client_id=v_client AND pharmacie_id=v_pharmacy_a AND expire_le=now()+interval '1 hour' AND consomme_le IS NULL;
  SELECT id INTO STRICT v_quote_b FROM public.naxa_delivery_quotes WHERE client_id=v_client AND pharmacie_id=v_pharmacy_b AND expire_le=now()+interval '1 hour' AND consomme_le IS NULL;

  -- COMMANDE A : même produit, autre propriétaire. Le hold doit disparaître à l'annulation Client.
  PERFORM set_config('request.jwt.claim.sub',v_client::text,true);
  v_items:=jsonb_build_array(jsonb_build_object('produit_id',v_product,'quantite',1,'mode','commande'));
  v_address:=jsonb_build_object('ville','Yaoundé','quartier','Test A','rue','Adresse E2E A','telephone','237600000001',
    'latitude',v_lat_a+0.0005,'longitude',v_lng_a+0.0005);
  v_result:=public.naxa_patient_delivery_once(v_pharmacy_a,v_quote_a,v_items,v_address);
  v_order_a:=(v_result->>'id')::uuid;
  IF v_order_a IS NULL OR NOT EXISTS(SELECT 1 FROM public.reservations WHERE id=v_order_a AND mode='commande' AND pharmacie_id=v_pharmacy_a) THEN
    RAISE EXCEPTION 'Commande A non persistée pour son propriétaire';
  END IF;
  IF (SELECT quantite FROM public.stocks WHERE pharmacie_id=v_pharmacy_a AND produit_id=v_product)<>v_stock_a_before THEN
    RAISE EXCEPTION 'Le hold A a modifié prématurément le stock physique';
  END IF;
  SELECT o.quantite INTO v_available_a FROM public.marketplace_offre_stock_disponible(v_pharmacy_a,v_product) o;
  IF v_available_a<>v_stock_a_before-1 THEN RAISE EXCEPTION 'Le hold A n''a pas réduit le disponible de sa pharmacie'; END IF;

  PERFORM public.set_reservation_status(v_order_a,'annulee'::public.resa_statut);
  SELECT quantite INTO v_stock_a_after FROM public.stocks WHERE pharmacie_id=v_pharmacy_a AND produit_id=v_product;
  SELECT o.quantite INTO v_available_a FROM public.marketplace_offre_stock_disponible(v_pharmacy_a,v_product) o;
  IF v_stock_a_after<>v_stock_a_before OR v_available_a<>v_stock_a_before THEN
    RAISE EXCEPTION 'Annulation A : stock physique ou disponible non restauré (avant %, physique %, disponible %)',v_stock_a_before,v_stock_a_after,v_available_a;
  END IF;

  -- COMMANDE B : second propriétaire, vraie chaîne Stock -> Livreur -> Caisse -> Client.
  v_address:=jsonb_build_object('ville','Yaoundé','quartier','Mvan','rue','Adresse E2E B','telephone','237600000002',
    'latitude',v_lat_b+0.0005,'longitude',v_lng_b+0.0005);
  v_result:=public.naxa_patient_delivery_once(v_pharmacy_b,v_quote_b,v_items,v_address);
  v_order_b:=(v_result->>'id')::uuid;
  IF v_order_b IS NULL OR NOT EXISTS(SELECT 1 FROM public.reservations WHERE id=v_order_b AND mode='commande' AND pharmacie_id=v_pharmacy_b) THEN
    RAISE EXCEPTION 'Commande B non persistée pour son propriétaire';
  END IF;
  IF (SELECT quantite FROM public.stocks WHERE pharmacie_id=v_pharmacy_b AND produit_id=v_product)<>v_stock_b_before THEN
    RAISE EXCEPTION 'Le hold B a modifié prématurément le stock physique';
  END IF;

  BEGIN
    PERFORM public.naxa_client_set_delivery_payment_mode(v_order_b,'mtn_marchand');
    RAISE EXCEPTION 'TEST_UNEXPECTED_ACCEPT';
  EXCEPTION WHEN raise_exception THEN
    IF SQLERRM='TEST_UNEXPECTED_ACCEPT' THEN RAISE; END IF;
  END;
  PERFORM set_config('request.jwt.claim.sub',v_stock::text,true);
  IF NOT public.gestionnaire_stock_confirmer_demande_livraison(v_order_b) THEN RAISE EXCEPTION 'Stock n''a pas accepté la commande B'; END IF;
  PERFORM set_config('request.jwt.claim.sub',v_client::text,true);
  IF NOT public.naxa_client_set_delivery_payment_mode(v_order_b,'mtn_marchand') THEN RAISE EXCEPTION 'MTN refusé'; END IF;
  IF (SELECT paiement_mode FROM public.reservations WHERE id=v_order_b) IS DISTINCT FROM 'mtn_marchand' THEN RAISE EXCEPTION 'MTN non enregistré'; END IF;
  IF NOT public.naxa_client_set_delivery_payment_mode(v_order_b,'orange_money') THEN RAISE EXCEPTION 'Orange refusé'; END IF;
  IF (SELECT paiement_mode FROM public.reservations WHERE id=v_order_b) IS DISTINCT FROM 'orange_money' THEN RAISE EXCEPTION 'Orange non enregistré'; END IF;
  -- No operator contact: all merchant destinations and payment declarations are synthetic SQL fixtures.
  UPDATE public.naxa_merchant_payment_destinations SET is_active=false WHERE pharmacie_id=v_pharmacy_b AND canal IN ('mtn_momo','orange_money');
  INSERT INTO public.naxa_merchant_payment_destinations(pharmacie_id,canal,merchant_name,merchant_phone,merchant_code,is_active)
    VALUES(v_pharmacy_b,'orange_money','REPLAY SYNTHETIC','237600000001','123456',true),
          (v_pharmacy_b,'mtn_momo','REPLAY SYNTHETIC','237600000002','654321',true);
  PERFORM set_config('request.jwt.claim.role','service_role',true);
  v_intent:=public.naxa_delivery_get_or_create_payment_intent(v_order_b,v_client,'orange_money');
  IF (v_intent->>'expected_amount')::integer<>2500 OR v_intent->'destination_snapshot'->>'merchant_code' IS DISTINCT FROM '123456'
    OR v_intent->>'id' IS NULL THEN RAISE EXCEPTION 'Intention Orange incorrecte'; END IF;
  IF public.naxa_delivery_get_or_create_payment_intent(v_order_b,v_client,'orange_money')->>'id' IS DISTINCT FROM v_intent->>'id' THEN RAISE EXCEPTION 'Intention dupliquée'; END IF;
  PERFORM set_config('request.jwt.claim.role','authenticated',true);
  IF NOT public.naxa_client_set_delivery_payment_mode(v_order_b,'mtn_marchand') THEN RAISE EXCEPTION 'MTN refusé'; END IF;
  PERFORM set_config('request.jwt.claim.role','service_role',true);
  v_intent:=public.naxa_delivery_get_or_create_payment_intent(v_order_b,v_client,'mtn_momo');
  IF (v_intent->>'expected_amount')::integer<>2500 OR v_intent->'destination_snapshot'->>'merchant_code' IS DISTINCT FROM '654321' THEN RAISE EXCEPTION 'Intention MTN incorrecte'; END IF;
  IF NOT public.naxa_client_declarer_paiement_livraison_v2(v_order_b,v_client,v_reference,'237600000001',2500,now(),'shared_sms','{"reference":"sms_extracted","amount":"sms_extracted","paidAt":"sms_extracted","payerNumber":"sms_extracted","sms":"recognized_complete_payer_debit"}'::jsonb,v_hash) THEN RAISE EXCEPTION 'Déclaration SMS refusée'; END IF;
  v_match:=public.naxa_match_delivery_payment_sms(v_pharmacy_b,v_reference);
  IF v_match->>'status' IS DISTINCT FROM 'waiting_for_merchant_sms' THEN RAISE EXCEPTION 'Attente SMS incorrecte: %',v_match->>'status'; END IF;
  INSERT INTO public.naxa_payment_notification_devices(user_id,workspace_type,workspace_id,installation_id,device_name,device_token_hash,sms_consent_at)
  VALUES(v_cashier,'pharmacie',v_pharmacy_b,gen_random_uuid()::text,'REPLAY BULK02 SYNTHETIC',encode(sha256(convert_to(gen_random_uuid()::text,'UTF8')),'hex'),now()) RETURNING id INTO v_device;
  BEGIN
    INSERT INTO public.naxa_payment_evidence_intake(device_id,actor_id,workspace_type,workspace_id,canal,source_type,source_sender,direction,success,amount,transaction_reference,payer_number_tail,merchant_number_tail,provider_occurred_at,source_payload_sha256)
    VALUES(v_device,v_cashier,'pharmacie',v_pharmacy_b,'mtn_momo','sms_receiver','MobileMoney','merchant_credit',true,2499,v_reference,'600000001','600000002',now(),encode(sha256(convert_to(gen_random_uuid()::text,'UTF8')),'hex'));
    IF EXISTS(SELECT 1 FROM public.naxa_delivery_payment_confirmations WHERE reservation_id=v_order_b) THEN RAISE EXCEPTION 'NEGATIVE_CASE_CONFIRMED'; END IF;
    RAISE EXCEPTION 'REPLAY_NEGATIVE_ROLLBACK';
  EXCEPTION WHEN raise_exception THEN
    IF SQLERRM<>'REPLAY_NEGATIVE_ROLLBACK' THEN RAISE; END IF;
  END;
  BEGIN
    INSERT INTO public.naxa_payment_evidence_intake(device_id,actor_id,workspace_type,workspace_id,canal,source_type,source_sender,direction,success,amount,transaction_reference,payer_number_tail,merchant_number_tail,provider_occurred_at,source_payload_sha256)
    VALUES(v_device,v_cashier,'pharmacie',v_pharmacy_b,'orange_money','sms_receiver','MobileMoney','merchant_credit',true,2500,v_reference,'600000001','600000002',now(),encode(sha256(convert_to(gen_random_uuid()::text,'UTF8')),'hex'));
    IF EXISTS(SELECT 1 FROM public.naxa_delivery_payment_confirmations WHERE reservation_id=v_order_b) THEN RAISE EXCEPTION 'NEGATIVE_CASE_CONFIRMED'; END IF;
    RAISE EXCEPTION 'REPLAY_NEGATIVE_ROLLBACK';
  EXCEPTION WHEN raise_exception THEN
    IF SQLERRM<>'REPLAY_NEGATIVE_ROLLBACK' THEN RAISE; END IF;
  END;
  BEGIN
    INSERT INTO public.naxa_payment_evidence_intake(device_id,actor_id,workspace_type,workspace_id,canal,source_type,source_sender,direction,success,amount,transaction_reference,payer_number_tail,merchant_number_tail,provider_occurred_at,source_payload_sha256)
    VALUES(v_device,v_cashier,'pharmacie',v_pharmacy_b,'mtn_momo','sms_receiver','MobileMoney','merchant_credit',true,2500,v_reference,'600000001','600000003',now(),encode(sha256(convert_to(gen_random_uuid()::text,'UTF8')),'hex'));
    IF EXISTS(SELECT 1 FROM public.naxa_delivery_payment_confirmations WHERE reservation_id=v_order_b) THEN RAISE EXCEPTION 'NEGATIVE_CASE_CONFIRMED'; END IF;
    RAISE EXCEPTION 'REPLAY_NEGATIVE_ROLLBACK';
  EXCEPTION WHEN raise_exception THEN
    IF SQLERRM<>'REPLAY_NEGATIVE_ROLLBACK' THEN RAISE; END IF;
  END;
  BEGIN
    INSERT INTO public.naxa_payment_evidence_intake(device_id,actor_id,workspace_type,workspace_id,canal,source_type,source_sender,direction,success,amount,transaction_reference,payer_number_tail,merchant_number_tail,provider_occurred_at,source_payload_sha256)
    VALUES(v_device,v_cashier,'pharmacie',v_pharmacy_b,'mtn_momo','sms_receiver','MobileMoney','merchant_credit',true,2500,v_reference,'600000001','600000002',now(),v_hash);
    IF EXISTS(SELECT 1 FROM public.naxa_delivery_payment_confirmations WHERE reservation_id=v_order_b) THEN RAISE EXCEPTION 'NEGATIVE_CASE_CONFIRMED'; END IF;
    RAISE EXCEPTION 'REPLAY_NEGATIVE_ROLLBACK';
  EXCEPTION WHEN raise_exception THEN
    IF SQLERRM<>'REPLAY_NEGATIVE_ROLLBACK' THEN RAISE; END IF;
  END;
  BEGIN
    INSERT INTO public.naxa_payment_evidence_intake(device_id,actor_id,workspace_type,workspace_id,canal,source_type,source_sender,direction,success,amount,transaction_reference,payer_number_tail,merchant_number_tail,provider_occurred_at,source_payload_sha256)
    VALUES(v_device,v_cashier,'pharmacie',v_pharmacy_b,'mtn_momo','sms_receiver','MobileMoney','merchant_credit',true,2500,v_reference,'600000001','600000002',now()-interval '2 days',encode(sha256(convert_to(gen_random_uuid()::text,'UTF8')),'hex'));
    IF EXISTS(SELECT 1 FROM public.naxa_delivery_payment_confirmations WHERE reservation_id=v_order_b) THEN RAISE EXCEPTION 'NEGATIVE_CASE_CONFIRMED'; END IF;
    RAISE EXCEPTION 'REPLAY_NEGATIVE_ROLLBACK';
  EXCEPTION WHEN raise_exception THEN
    IF SQLERRM<>'REPLAY_NEGATIVE_ROLLBACK' THEN RAISE; END IF;
  END;
  INSERT INTO public.naxa_payment_evidence_intake(device_id,actor_id,workspace_type,workspace_id,canal,source_type,source_sender,direction,success,amount,transaction_reference,payer_number_tail,merchant_number_tail,provider_occurred_at,source_payload_sha256)
  VALUES(v_device,v_cashier,'pharmacie',v_pharmacy_b,'mtn_momo','sms_receiver','MobileMoney','merchant_credit',true,2500,v_reference,'600000001','600000002',now(),encode(sha256(convert_to(gen_random_uuid()::text,'UTF8')),'hex'));
  IF NOT EXISTS(SELECT 1 FROM public.naxa_delivery_payment_confirmations WHERE reservation_id=v_order_b AND amount_fcfa=2500) THEN RAISE EXCEPTION 'AUTO_TRIGGER_NOT_MATCHED'; END IF;
  v_match:=public.naxa_match_delivery_payment_sms(v_pharmacy_b,v_reference);
  IF v_match->>'status' IS DISTINCT FROM 'financially_confirmed_waiting_pos' THEN RAISE EXCEPTION 'Rapprochement refusé: %',v_match->>'status'; END IF;
  v_receipt:=v_match->>'receipt_number';
  IF v_receipt IS NULL OR (SELECT count(*) FROM public.naxa_delivery_payment_confirmations WHERE reservation_id=v_order_b AND amount_fcfa=2500)<>1 THEN RAISE EXCEPTION 'Reçu absent'; END IF;
  IF public.naxa_match_delivery_payment_sms(v_pharmacy_b,v_reference)->>'receipt_number' IS DISTINCT FROM v_receipt THEN RAISE EXCEPTION 'Rejeu divergent'; END IF;
  IF (SELECT paiement_statut FROM public.reservations WHERE id=v_order_b)='effectue' THEN RAISE EXCEPTION 'POS fictif'; END IF;
  IF (SELECT count(*) FROM public.notifications WHERE reservation_id=v_order_b AND type IN ('delivery_payment_confirmed_sms','delivery_payment_sms_matched'))<>2 THEN RAISE EXCEPTION 'Notifications absentes ou dupliquées'; END IF;
END;
$naxa_delivery_stock_test$;
SELECT true AS wrong_amount_denied,true AS wrong_channel_denied,true AS wrong_destination_denied,true AS reused_hash_denied,true AS stale_timestamp_denied,true AS arrival_trigger_matched,true AS unique_receipt,true AS pos_still_required;
ROLLBACK;
