
create function private.qa_first_receipt_lock_failure() returns trigger language plpgsql as $test$
begin
 if exists(select 1 from naxa_delivery_authorization_pilot.canonical_ingestion_work
           where kind='merchant_credit' and attempts=0) then
   raise lock_not_available using message='Fixture transient lock on first scheduled credit run';
 end if;
 return new;
end
$test$;
create trigger qa_first_receipt_lock_failure before insert on public.naxa_delivery_payment_confirmations
for each row execute function private.qa_first_receipt_lock_failure();

do $$
begin
 perform set_config('test.role','service_role',true);
 insert into public.naxa_payment_evidence_intake values
    ('88888888-8888-4888-8888-888888888888','pharmacie','44444444-4444-4444-8444-444444444444','orange_money','sms_receiver','merchant_credit',true,'manual_review','fictif77abc',6000,
    repeat('c',64),'600000001','600000002',
    (select payment_occurred_at from public.naxa_delivery_payment_records limit 1),clock_timestamp());
 assert not exists(select 1 from public.naxa_delivery_payment_confirmations);
end $$;