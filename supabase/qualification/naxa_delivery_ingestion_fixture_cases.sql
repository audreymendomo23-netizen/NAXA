\set ON_ERROR_STOP on
do $$
declare
 payer uuid:='11111111-1111-4111-8111-111111111111';
 receiver uuid:='22222222-2222-4222-8222-222222222222';
 site uuid:='44444444-4444-4444-8444-444444444444';
 dossier uuid:='55555555-5555-4555-8555-555555555555';
 other_dossier uuid:='55555555-5555-4555-8555-555555555556';
 race_dossier uuid:='55555555-5555-4555-8555-555555555557';
 legacy uuid:='55555555-5555-4555-8555-555555555558';
 legacy_intent uuid:='99999999-9999-4999-8999-999999999991';
 method uuid:='66666666-6666-4666-8666-666666666666';
 witness uuid:='77777777-7777-4777-8777-777777777777';
 changed_witness uuid:='77777777-7777-4777-8777-777777777778';
 race_witness uuid:='77777777-7777-4777-8777-777777777779';
 merchant uuid:='88888888-8888-4888-8888-888888888888';
 req uuid;
 race_req uuid;
 altered_req uuid;
 payload jsonb;
 reply jsonb;
 received timestamptz;
 denied int:=0;
begin
 insert into auth.users values(payer,now()),(receiver,now());
 insert into public.profiles values(payer,true,true,'client',null),(receiver,true,true,'gestionnaire_stock',site);
 insert into public.pharmacies values(site,true,null);
 insert into public.reservations(id,mode,client_id,pharmacie_id,commande_statut,livraison_confirmee_stock_at,expires_at,paiement_statut,total,frais_livraison)
 select d,'commande',payer,site,'acceptee',now(),now()+interval '48 hours','a_verifier',5000,1000 from unnest(array[dossier,other_dossier,race_dossier,legacy]) d;
 insert into public.naxa_merchant_payment_destinations
    (id,pharmacie_id,is_active,canal,merchant_name,merchant_code,merchant_phone)
    values(method,site,true,'orange_money','Destination fictive','123456','237600000002');
 insert into naxa_delivery_authorization_pilot.web_enrolment(reservation_id) values(dossier),(other_dossier),(race_dossier);
 perform set_config('test.actor',payer::text,true);
 perform set_config('test.role','authenticated',true);
 payload:=public.naxa_delivery_authorization_web_pilot('request',dossier);
 req:=(payload#>>'{state,id}')::uuid;
 perform set_config('test.actor',receiver::text,true);
 perform public.naxa_delivery_authorization_web_pilot('approve',dossier,jsonb_build_object('revision',1,'method',method));
 received:=clock_timestamp();
 perform set_config('test.actor',payer::text,true);
 payload:=public.naxa_delivery_authorization_web_pilot('declare',dossier,jsonb_build_object(
   'operator','orange_money','reference','FICTIF-77/abc','occurred_at',received));
 assert payload#>>'{state,status}'='declared' and payload->'receipt'='null'::jsonb;
 assert not exists(select 1 from public.naxa_delivery_payment_records);
 insert into naxa_delivery_authorization_pilot.canonical_payer_witness values
   (witness,req,payer,site,'orange_money',6000,'FICTIF77ABC',received,'237600000001',repeat('a',64)),
   (changed_witness,req,payer,site,'orange_money',6000,'FICTIF77ABC',received,'237600000001',repeat('b',64));

 begin perform public.naxa_delivery_pilot_bind_canonical(req,witness);
 exception when insufficient_privilege then denied:=denied+1; end;
 perform set_config('test.role','service_role',true);
 begin perform public.naxa_delivery_pilot_bind_canonical(req,witness);
 exception when insufficient_privilege then denied:=denied+1; end;
 update naxa_delivery_authorization_pilot.canonical_qualification_toggle set enabled=true;
 payload:=public.naxa_delivery_pilot_bind_canonical(req,witness);
 assert payload->>'status'='waiting_for_canonical_match' and payload->'receipt'='null'::jsonb;
 assert payload=public.naxa_delivery_pilot_bind_canonical(req,witness);
 begin perform public.naxa_delivery_pilot_bind_canonical(req,changed_witness);
 exception when unique_violation then denied:=denied+1; end;
 assert denied=3;
 assert (select count(*) from public.naxa_delivery_payment_records where reservation_id=dossier)=1;
 assert (select count(*) from public.naxa_delivery_payment_intents where reservation_id=dossier)=1;
 assert not exists(select 1 from naxa_delivery_authorization_pilot.canonical_insert_permit);
 assert public.naxa_delivery_pilot_match_canonical(req)->>'status'='waiting_for_merchant_sms';
 assert not exists(select 1 from public.naxa_delivery_payment_confirmations);
 insert into public.naxa_payment_evidence_intake values
    (merchant,'pharmacie',site,'orange_money','sms_receiver','merchant_credit',true,'manual_review','fictif77abc',6000,
    repeat('c',64),'600000001','600000002',received,clock_timestamp());
 assert not exists (select 1 from public.naxa_delivery_payment_confirmations where reservation_id=dossier);
 assert (select count(*) from naxa_delivery_authorization_pilot.canonical_ingestion_work where request_id=req)=2;
 begin
   perform public.naxa_delivery_pilot_process_ingestion((select id from naxa_delivery_authorization_pilot.canonical_ingestion_work where request_id=req and kind='merchant_credit'));
   raise exception 'Un rapprochement dans la transaction d’arrivée a passé';
 exception when object_not_in_prerequisite_state then null; end;
 assert not exists(select 1 from public.naxa_delivery_payment_confirmations where reservation_id=dossier);
end $$;

do $$
declare
 payer uuid:='11111111-1111-4111-8111-111111111111';
 receiver uuid:='22222222-2222-4222-8222-222222222222';
 site uuid:='44444444-4444-4444-8444-444444444444';
 dossier uuid:='55555555-5555-4555-8555-555555555555';
 other_dossier uuid:='55555555-5555-4555-8555-555555555556';
 race_dossier uuid:='55555555-5555-4555-8555-555555555557';
 legacy uuid:='55555555-5555-4555-8555-555555555558';
 legacy_intent uuid:='99999999-9999-4999-8999-999999999991';
 method uuid:='66666666-6666-4666-8666-666666666666';
 witness uuid:='77777777-7777-4777-8777-777777777777';
 changed_witness uuid:='77777777-7777-4777-8777-777777777778';
 race_witness uuid:='77777777-7777-4777-8777-777777777779';
 merchant uuid:='88888888-8888-4888-8888-888888888888';
 req uuid;
 race_req uuid;
 altered_req uuid;
 payload jsonb;
 reply jsonb;
 received timestamptz;
 denied int:=0;
begin
 perform set_config('test.actor',payer::text,true);
 perform set_config('test.role','service_role',true);
 select id into req from naxa_delivery_authorization_pilot.requests where reservation_id=dossier;
 assert req is not null;
 denied:=3;
 reply:=public.naxa_delivery_pilot_process_ingestion((select id from naxa_delivery_authorization_pilot.canonical_ingestion_work where request_id=req and kind='merchant_credit'));
 assert reply->>'status'='financially_confirmed_waiting_pos' and reply->>'receipt_number' like 'NAXA-LIV-%';
 assert reply->>'receipt_number'=public.naxa_delivery_pilot_process_ingestion((select id from naxa_delivery_authorization_pilot.canonical_ingestion_work where request_id=req and kind='merchant_credit'))->>'receipt_number';
 assert reply->>'receipt_number'=public.naxa_delivery_pilot_bind_canonical(req,witness)#>>'{receipt,receipt_number}';
 perform set_config('test.role','authenticated',true);
 assert reply->>'receipt_number'=public.naxa_delivery_authorization_web_pilot('read',dossier)#>>'{receipt,number}';
 assert (select paiement_statut from public.reservations where id=dossier)='a_verifier';
 assert not exists(select 1 from public.notifications);
 assert not has_function_privilege('authenticated','public.naxa_delivery_pilot_bind_canonical(uuid,uuid)','EXECUTE');
 assert not has_function_privilege('authenticated','public.naxa_delivery_pilot_match_canonical(uuid)','EXECUTE');

 -- An updated destination must not yield any second or substitute intention.
 altered_req:=(public.naxa_delivery_authorization_web_pilot('request',other_dossier)#>>'{state,id}')::uuid;
 perform set_config('test.actor',receiver::text,true);
 perform public.naxa_delivery_authorization_web_pilot('approve',other_dossier,jsonb_build_object('revision',1,'method',method));
 received:=clock_timestamp();
 perform set_config('test.actor',payer::text,true);
 perform public.naxa_delivery_authorization_web_pilot('declare',other_dossier,jsonb_build_object(
   'operator','orange_money','reference','FICTIF-NEW','occurred_at',received));
 insert into naxa_delivery_authorization_pilot.canonical_payer_witness values
   ('77777777-7777-4777-8777-777777777780',altered_req,payer,site,'orange_money',6000,'FICTIFNEW',received,'237600000001',repeat('d',64));
 update public.naxa_merchant_payment_destinations set updated_at=clock_timestamp(),merchant_phone='237600000003' where id=method;
 perform set_config('test.role','service_role',true);
 begin perform public.naxa_delivery_pilot_bind_canonical(altered_req,'77777777-7777-4777-8777-777777777780');
 exception when invalid_parameter_value then denied:=denied+1;end;
 assert denied=4 and not exists(select 1 from public.naxa_delivery_payment_intents where reservation_id=other_dossier);

 -- Seed a legitimate unbound ticket for two separate callers in the workflow.
 perform set_config('test.role','authenticated',true);
 race_req:=(public.naxa_delivery_authorization_web_pilot('request',race_dossier)#>>'{state,id}')::uuid;
 perform set_config('test.actor',receiver::text,true);
 perform public.naxa_delivery_authorization_web_pilot('approve',race_dossier,jsonb_build_object('revision',1,'method',method));
 received:=clock_timestamp();
 perform set_config('test.actor',payer::text,true);
 perform public.naxa_delivery_authorization_web_pilot('declare',race_dossier,jsonb_build_object(
   'operator','orange_money','reference','FICTIF-RACE','occurred_at',received));
 insert into naxa_delivery_authorization_pilot.canonical_payer_witness values
   (race_witness,race_req,payer,site,'orange_money',6000,'FICTIFRACE',received,'237600000001',repeat('e',64));
 -- The historical non-pilot path remains synchronous at the same arrival boundary.
 perform set_config('test.role','service_role',true);
 insert into public.naxa_delivery_payment_intents(id,reservation_id,pharmacie_id,client_id,canal,expected_amount,
  destination_id,destination_snapshot,status,expires_at)
 values(legacy_intent,legacy,site,payer,'orange_money',6000,method,
  '{"merchant_phone":"237600000003","merchant_code":"123456"}','active',clock_timestamp()+interval '1 hour');
 insert into public.naxa_delivery_payment_records(reservation_id,pharmacie_id,client_id,mode,expected_amount,reference,payer_number,
  declared_amount,payment_occurred_at,proof_source,sms_payload_sha256,payment_intent_id,status,declared_by,declared_at)
 values(legacy,site,payer,'orange_money',6000,'LEGACY-TEST','237600000001',6000,clock_timestamp(),'shared_sms',
  repeat('f',64),legacy_intent,'declared',payer,clock_timestamp());
 assert not exists(select 1 from public.naxa_delivery_payment_confirmations where reservation_id=legacy);
 insert into public.naxa_payment_evidence_intake values
    ('88888888-8888-4888-8888-888888888889','pharmacie',site,'orange_money','sms_receiver','merchant_credit',true,'manual_review',
    'LEGACYTEST',6000,repeat('0',64),'600000001','600000003',clock_timestamp(),clock_timestamp());
 assert exists(select 1 from public.naxa_delivery_payment_confirmations where reservation_id=legacy and receipt_number like 'NAXA-LIV-%');
 raise notice 'NAXA_AUTHORIZED_INGESTION_LOCAL_PASS';
end $$;
