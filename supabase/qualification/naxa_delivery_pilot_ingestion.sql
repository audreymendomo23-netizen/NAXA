-- QUALIFICATION ONLY — routing from the existing SQL arrival triggers.
-- The application HTTP route and handset code are unchanged. No hook is installed on hosted systems.
begin;
create table naxa_delivery_authorization_pilot.canonical_ingestion_work(
  id uuid primary key default gen_random_uuid(),
  request_id uuid not null references naxa_delivery_authorization_pilot.canonical_binding(request_id),
  kind text not null check(kind in ('payer_record','merchant_credit')),
  source_row uuid not null,
  queued_at timestamptz not null default clock_timestamp(),
  queued_xid xid8 not null default pg_current_xact_id(),
  processed_at timestamptz,
  outcome text,
  unique(request_id,kind,source_row)
);
revoke all on naxa_delivery_authorization_pilot.canonical_ingestion_work from public,anon,authenticated,service_role;
create or replace function public.naxa_delivery_pilot_match_canonical(p_request uuid) returns jsonb
language plpgsql security definer set search_path='' as $$
declare
  b naxa_delivery_authorization_pilot.canonical_binding%rowtype;
  r public.reservations%rowtype;
  canonical jsonb;
  matched jsonb;
begin
  if auth.role() is distinct from 'service_role' or not exists(
    select 1 from naxa_delivery_authorization_pilot.canonical_qualification_toggle where singleton and enabled
  ) then raise exception using errcode='42501',message='Pont de qualification désactivé';end if;
  select * into b from naxa_delivery_authorization_pilot.canonical_binding where request_id=p_request;
  if not found then raise exception using errcode='22023',message='Aucune preuve canonique liée';end if;
  -- Match the canonical reference-first lock ordering (reentrant inside the core matcher).
  perform pg_advisory_xact_lock(hashtextextended(b.reference_normalisee,0));
  select * into r from public.reservations where id=b.reservation_id for update;
  if not found then raise exception using errcode='22023',message='Commande inconnue';end if;
  perform 1 from naxa_delivery_authorization_pilot.web_enrolment where reservation_id=r.id and enabled for share;
  if not found then raise exception using errcode='42501',message='Commande hors qualification';end if;
  select jsonb_build_object('status','financially_confirmed_waiting_pos','receipt_number',c.receipt_number,
    'confirmation_id',c.id,'payment_record_id',c.payment_record_id,'confirmed_at',c.confirmed_at) into canonical
    from public.naxa_delivery_payment_confirmations c where c.reservation_id=r.id and c.payment_record_id=b.record_id
      and c.payment_intent_id=b.intent_id and c.reference_normalisee=b.reference_normalisee;
  if canonical is not null then return canonical;end if;
  insert into naxa_delivery_authorization_pilot.canonical_insert_permit values(pg_backend_pid(),pg_current_xact_id(),r.id,'match');
  matched:=public.naxa_match_delivery_payment_sms(r.pharmacie_id,b.reference_normalisee);
  delete from naxa_delivery_authorization_pilot.canonical_insert_permit
    where backend_pid=pg_backend_pid() and transaction_id=pg_current_xact_id() and reservation_id=r.id and purpose='match';
  if matched->>'status'='financially_confirmed_waiting_pos' and (
    (matched->>'payment_record_id')::uuid is distinct from b.record_id or not exists(
      select 1 from public.naxa_delivery_payment_confirmations c where c.reservation_id=r.id
        and c.payment_intent_id=b.intent_id and c.payment_record_id=b.record_id and c.receipt_number=matched->>'receipt_number'
    )) then raise exception using errcode='55000',message='Reçu canonique différent du ticket';end if;
  return matched;
end $$;
create or replace function private.naxa_match_delivery_sms_on_arrival()
returns trigger
language plpgsql
security definer
set search_path = ''
as $function$
declare
  request_key uuid;
  normalized text;
begin
  if tg_table_schema <> 'public' then
    return new;
  end if;

  if tg_table_name = 'naxa_delivery_payment_records' then
    if new.status = 'declared'
       and new.mode in ('mtn_marchand','orange_money')
       and new.reference is not null
       and length(upper(regexp_replace(trim(new.reference), '[^A-Za-z0-9]', '', 'g'))) between 5 and 120 then
      select b.request_id into request_key from naxa_delivery_authorization_pilot.canonical_binding b
        where b.reservation_id=new.reservation_id and b.record_id=new.id and b.intent_id=new.payment_intent_id;
      if found then
        insert into naxa_delivery_authorization_pilot.canonical_ingestion_work(request_id,kind,source_row)
          values(request_key,'payer_record',new.id) on conflict do nothing;
        return new;
      end if;
      if new.payment_intent_id is not null then
        update public.naxa_delivery_payment_intents
        set status='submitted',
            submitted_at=coalesce(submitted_at,now()),
            updated_at=now()
        where id=new.payment_intent_id and status='active';
      end if;
      perform public.naxa_match_delivery_payment_sms(new.pharmacie_id, new.reference);
    end if;
    return new;
  end if;

  if tg_table_name = 'naxa_payment_evidence_intake' then
    if new.workspace_type = 'pharmacie'
       and new.source_type = 'sms_receiver'
       and new.direction = 'merchant_credit'
       and new.success is true
       and new.transaction_reference is not null
       and length(upper(regexp_replace(trim(new.transaction_reference), '[^A-Za-z0-9]', '', 'g'))) between 5 and 120 then
      normalized:=naxa_delivery_authorization_pilot.canonical_ref(new.transaction_reference);
      select b.request_id into request_key from naxa_delivery_authorization_pilot.canonical_binding b
        join naxa_delivery_authorization_pilot.requests r on r.id=b.request_id
        where b.canal=new.canal and b.reference_normalisee=normalized and r.site_id=new.workspace_id;
      if found then
        insert into naxa_delivery_authorization_pilot.canonical_ingestion_work(request_id,kind,source_row)
          values(request_key,'merchant_credit',new.id) on conflict do nothing;
        return new;
      end if;
      perform public.naxa_match_delivery_payment_sms(new.workspace_id, new.transaction_reference);
    end if;
    return new;
  end if;

  return new;
end;
$function$;

create function public.naxa_delivery_pilot_process_ingestion(p_work uuid) returns jsonb
language plpgsql security definer set search_path='' as $$
declare
  job naxa_delivery_authorization_pilot.canonical_ingestion_work%rowtype;
  answer jsonb;
begin
  if auth.role() is distinct from 'service_role' or not exists(
    select 1 from naxa_delivery_authorization_pilot.canonical_qualification_toggle where singleton and enabled
  ) then raise exception using errcode='42501',message='Ingestion de qualification désactivée';end if;
  -- Read the job without holding its row lock. The original evidence insertion has committed.
  -- The matcher serialises equivalent work under the canonical reference lock.
  select * into job from naxa_delivery_authorization_pilot.canonical_ingestion_work where id=p_work;
  if not found then raise exception using errcode='22023',message='Aucun signal de qualification';end if;
  if job.queued_xid=pg_current_xact_id() then
    raise exception using errcode='55000',message='Attendre le commit du signal avant le rapprochement';
  end if;
  answer:=public.naxa_delivery_pilot_match_canonical(job.request_id);
  update naxa_delivery_authorization_pilot.canonical_ingestion_work
    set processed_at=clock_timestamp(),outcome=answer->>'status' where id=p_work;
  return answer;
end $$;
revoke execute on function public.naxa_delivery_pilot_process_ingestion(uuid) from public,anon,authenticated,service_role;
grant execute on function public.naxa_delivery_pilot_process_ingestion(uuid) to service_role;
revoke all on function private.naxa_match_delivery_sms_on_arrival() from public,anon,authenticated;
grant execute on function private.naxa_match_delivery_sms_on_arrival() to service_role;
commit;
