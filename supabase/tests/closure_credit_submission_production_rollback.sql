BEGIN;
DO $verify$
DECLARE
 c constant uuid := (select id from public.profiles where actif and age_verified and role::text='client' limit 1);
 p constant uuid := gen_random_uuid();
 prod constant uuid := gen_random_uuid();
 proof text := c::text||'/'||gen_random_uuid()::text||'.pdf';
 retired text := c::text||'/'||gen_random_uuid()::text||'.pdf';
 items jsonb := jsonb_build_array(jsonb_build_object('produit_id',prod,'quantite',1));
 ref uuid; before_qty integer; after_qty integer;
BEGIN
 IF NOT EXISTS(select 1 from public.profiles where id=c and actif and age_verified and role::text='client') THEN RAISE EXCEPTION 'Fixture client absente'; END IF;
 IF EXISTS(select 1 from public.client_credit_requests where client_id=c and statut in ('en_attente','approuvee') and consumed_at is null) OR EXISTS(select 1 from public.client_credits where client_id=c and actif and solde>0) THEN RAISE EXCEPTION 'Fixture occupée'; END IF;
 IF NOT EXISTS(select 1 from storage.buckets where id='credit-marketplace-justificatifs' and not public and file_size_limit=10485760) THEN RAISE EXCEPTION 'Bucket privé absent'; END IF;
 IF has_function_privilege('anon','public.naxa_patient_credit_submit_once(uuid,text,jsonb,text,date)','EXECUTE') OR NOT has_function_privilege('authenticated','public.naxa_patient_credit_submit_once(uuid,text,jsonb,text,date)','EXECUTE') OR has_table_privilege('authenticated','private.native_patient_credit_requests','SELECT') THEN RAISE EXCEPTION 'ACL non conformes'; END IF;
 INSERT INTO public.pharmacies(id,nom,lat,lng,actif,visible_recherche,est_demo) VALUES(p,'QUALIFICATION ROLLBACK '||p::text,3.87,11.52,true,true,false);
 INSERT INTO public.produits(id,nom) VALUES(prod,'QUALIFICATION ROLLBACK '||prod::text);
 INSERT INTO public.stocks(pharmacie_id,produit_id,prix,quantite,date_peremption) VALUES(p,prod,1000,5,current_date+90);
 INSERT INTO public.client_credits(client_id,pharmacie_id,created_by,plafond) VALUES(c,p,c,10000);
 SELECT quantite INTO before_qty FROM public.stocks WHERE pharmacie_id=p AND produit_id=prod;
 IF coalesce(before_qty,0)<1 THEN RAISE EXCEPTION 'Stock fixture absent'; END IF;
 -- Metadata fixture only; no actual object uploaded. All database rows rolled back.
 INSERT INTO storage.objects(bucket_id,name,metadata) VALUES('credit-marketplace-justificatifs',proof,'{"mimetype":"application/pdf","size":16}'::jsonb);
 PERFORM set_config('request.jwt.claim.role','authenticated',true);
 PERFORM set_config('request.jwt.claim.sub',c::text,true);
 ref:=public.naxa_patient_credit_submit_once(p,proof,items,'237600000001',current_date+2);
 IF ref IS NULL OR NOT EXISTS(select 1 from public.client_credit_requests where id=ref and client_id=c and pharmacie_id=p and statut='en_attente' and reservation_id is null and justificatif_path=proof) THEN RAISE EXCEPTION 'Demande réelle absente'; END IF;
 IF public.naxa_patient_credit_submit_once(p,proof,items,'237600000001',current_date+2) IS DISTINCT FROM ref OR public.naxa_patient_credit_submit_once(p,proof) IS DISTINCT FROM ref THEN RAISE EXCEPTION 'Rejeu non idempotent'; END IF;
 IF (select count(*) from public.client_credit_requests where client_id=c and justificatif_path=proof)<>1 THEN RAISE EXCEPTION 'Demande dupliquée'; END IF;
 SELECT quantite INTO after_qty FROM public.stocks WHERE pharmacie_id=p AND produit_id=prod;
 IF after_qty IS DISTINCT FROM before_qty THEN RAISE EXCEPTION 'Débit prématuré'; END IF;
 BEGIN
 PERFORM public.naxa_patient_credit_submit_once(p,proof,items,'237600000002',current_date+2);
 RAISE EXCEPTION 'Payload modifié accepté';
 EXCEPTION WHEN sqlstate '22023' THEN NULL; END;
 IF public.naxa_patient_credit_submit_once(p,retired) IS NOT NULL THEN RAISE EXCEPTION 'Reprise inexistante'; END IF;
 BEGIN
 PERFORM public.naxa_patient_credit_submit_once(p,retired,items,'237600000001',current_date+2);
 RAISE EXCEPTION 'Soumission tardive acceptée';
 EXCEPTION WHEN sqlstate '22023' THEN NULL; END;
 BEGIN
 PERFORM public.naxa_patient_credit_submit_once(gen_random_uuid(),proof);
 RAISE EXCEPTION 'Changement de pharmacie accepté';
 EXCEPTION WHEN sqlstate '22023' THEN NULL; END;
 PERFORM set_config('request.jwt.claim.sub','eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee',true);
 BEGIN
 PERFORM public.naxa_patient_credit_submit_once(p,proof);
 RAISE EXCEPTION 'Accès hors client accepté';
 EXCEPTION WHEN sqlstate '42501' THEN NULL; END;
END;
$verify$;
SELECT true AS credit_created,true AS same_reference,true AS one_request,true AS no_stock_debit,true AS changed_payload_refused,true AS abandoned_refused,true AS pharmacy_isolated,true AS client_isolated,true AS acl_private;
ROLLBACK;
