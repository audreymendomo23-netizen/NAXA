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
 assert (select count(*) from naxa_delivery_authorization_pilot.canonical_ingestion_work)=1;
 assert public.naxa_delivery_pilot_dispatch_ingestion()->>'visited'='0';
end $$;

do $$
declare x jsonb;
begin
 perform set_config('test.role','authenticated',true);
 begin perform public.naxa_delivery_pilot_dispatch_ingestion();
   raise exception 'dispatch accepted outside service role';
 exception when insufficient_privilege then null;end;
 perform set_config('test.role','service_role',true);
 x:=public.naxa_delivery_pilot_dispatch_ingestion();
 assert x->>'completed'='1';
 assert not exists(select 1 from public.naxa_delivery_payment_confirmations);
 assert exists(select 1 from naxa_delivery_authorization_pilot.canonical_ingestion_work
   where kind='payer_record' and attempts=1 and outcome='waiting_for_merchant_sms');
end $$;
do $$
begin
 perform set_config('test.role','service_role',true);
 insert into public.naxa_payment_evidence_intake values
    ('88888888-8888-4888-8888-888888888888','pharmacie','44444444-4444-4444-8444-444444444444','orange_money','sms_receiver','merchant_credit',true,'manual_review','fictif77abc',6000,
    repeat('c',64),'600000001','600000002',
    (select payment_occurred_at from public.naxa_delivery_payment_records limit 1),clock_timestamp());
 assert public.naxa_delivery_pilot_dispatch_ingestion()->>'visited'='0';
 assert not exists(select 1 from public.naxa_delivery_payment_confirmations);
end $$;
create function private.qa_raise_transient_receipt() returns trigger
language plpgsql as $test$
begin
 if current_setting('test.receipt_transient',true)='yes' then
   raise lock_not_available using message='Fixture temporary lock during receipt insert';
 end if;
 return new;
end
$test$;
create trigger qa_raise_transient_receipt before insert on public.naxa_delivery_payment_confirmations
for each row execute function private.qa_raise_transient_receipt();
do $$
declare x jsonb;
begin
 perform set_config('test.role','service_role',true);
 perform set_config('test.receipt_transient','yes',true);
 x:=public.naxa_delivery_pilot_dispatch_ingestion();
 assert x->>'retried'='1' and x->>'completed'='0';
 assert exists(select 1 from naxa_delivery_authorization_pilot.canonical_ingestion_work where kind='merchant_credit'
   and attempts=1 and last_sqlstate='55P03' and outcome='retry_scheduled' and processed_at is null);
 assert not exists(select 1 from public.naxa_delivery_payment_confirmations);
 assert public.naxa_delivery_pilot_dispatch_ingestion()->>'visited'='0';
end $$;
-- Deterministically advance only the fixture job's clock boundary without sleeping.
update naxa_delivery_authorization_pilot.canonical_ingestion_work set not_before=clock_timestamp() where kind='merchant_credit';
do $$
begin
 perform set_config('test.role','service_role',true);
 assert public.naxa_delivery_pilot_dispatch_ingestion()->>'completed'='1';
 assert exists(select 1 from naxa_delivery_authorization_pilot.canonical_ingestion_work where kind='merchant_credit'
   and attempts=2 and last_sqlstate is null and outcome='financially_confirmed_waiting_pos');
 assert (select count(*) from public.naxa_delivery_payment_confirmations where receipt_number like 'NAXA-LIV-%')=1;
 assert public.naxa_delivery_pilot_dispatch_ingestion()->>'visited'='0';
 assert not exists(select 1 from public.notifications);
end $$;
