\set ON_ERROR_STOP on
-- Disposable fixture only; never point at a hosted database.
begin;
do $$
declare
 dossier uuid:='55555555-5555-4555-8555-555555555557';
 payer uuid:='11111111-1111-4111-8111-111111111111';
 receiver uuid:='22222222-2222-4222-8222-222222222222';
 site uuid:='44444444-4444-4444-8444-444444444444';
 request_row naxa_delivery_authorization_pilot.requests%rowtype;
 before_snapshot jsonb;
 after_snapshot jsonb;
 n_required integer;
begin
 select * into strict request_row from naxa_delivery_authorization_pilot.requests where reservation_id=dossier;
 assert request_row.ticket_code is not null, 'Expected fixture with one declared ticket';
 assert not exists(select 1 from public.naxa_delivery_payment_confirmations where reservation_id=dossier);
 perform set_config('test.role','authenticated',true);
 perform set_config('test.actor',receiver::text,true);
 assert (public.naxa_delivery_authorization_web_pilot('read',dossier)->>'receiver')::boolean;
 before_snapshot:=public.naxa_delivery_authorization_web_pilot('read',dossier);
 assert before_snapshot->'receipt'='null'::jsonb;
 begin
   perform public.naxa_delivery_authorization_web_pilot('confirm_manual',dossier,
    jsonb_build_object('ticket',request_row.ticket_code,'kind','merchant_statement','reference','TEST-MERCHANT-001','amount',6000));
   raise exception 'Manual path must remain disabled until independent proof and grant exist';
 exception when invalid_parameter_value then
   assert sqlerrm='Action indisponible';
 end;
 after_snapshot:=public.naxa_delivery_authorization_web_pilot('read',dossier);
 assert before_snapshot=after_snapshot, 'No partial transition on manual refusal';
 perform set_config('test.actor',payer::text,true);
 assert not (public.naxa_delivery_authorization_web_pilot('read',dossier)->>'receiver')::boolean;
 assert public.naxa_delivery_authorization_web_pilot('read',dossier)->'receipt'='null'::jsonb;
 assert not exists(select 1 from public.naxa_delivery_payment_confirmations where reservation_id=dossier);
 select count(*) into n_required from information_schema.columns where table_schema='public'
   and table_name='naxa_delivery_payment_confirmations' and is_nullable='NO'
   and column_name in ('merchant_evidence_id','payer_sms_sha256','merchant_sms_sha256');
 assert n_required=3, 'Receipt fixture schema no longer imposes dual SMS witness; re-evaluate manual design';
 assert exists(select 1 from pg_constraint c where c.conrelid='public.naxa_delivery_payment_confirmations'::regclass
   and c.conname='naxa_delivery_payment_confirmations_distinct_sms_ck');
 assert not has_table_privilege('authenticated','public.naxa_delivery_payment_confirmations','INSERT');
 assert not has_table_privilege('anon','public.naxa_delivery_payment_confirmations','INSERT');
 raise notice 'MANUAL_PAYMENT_NOT_ENABLED; REAL_DECLARATION_KEEPS_TICKET_WITHOUT_RECEIPT';
end $$;
rollback;
