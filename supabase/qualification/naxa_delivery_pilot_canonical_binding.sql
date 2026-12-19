-- QUALIFICATION ONLY: Apply after the isolated delivery Web pilot and canonical migrations.
-- No grant to browsers, finance/coercion action, notification creation or production migration.
begin;
create table naxa_delivery_authorization_pilot.canonical_qualification_toggle (
  singleton boolean primary key check (singleton),
  enabled boolean not null default false
);
insert into naxa_delivery_authorization_pilot.canonical_qualification_toggle values(true,false);

-- Trusted qualification harness only, no public/merchant/customer RPC writes this table.
-- A typed transaction reference, known SMS sender or browser declaration is not witness evidence.
create table naxa_delivery_authorization_pilot.canonical_payer_witness (
  id uuid primary key,
  request_id uuid not null references naxa_delivery_authorization_pilot.requests(id),
  payer_id uuid not null,
  site_id uuid not null,
  operator text not null check (operator in ('orange_money','mtn_momo')),
  amount integer not null check (amount>0),
  reference text not null,
  occurred_at timestamptz not null,
  payer_number text not null check (payer_number ~ '^[0-9]{8,15}$'),
  proof_sha256 text not null unique check(proof_sha256 ~ '^[0-9a-f]{64}$')
);

create table naxa_delivery_authorization_pilot.canonical_binding (
  request_id uuid primary key references naxa_delivery_authorization_pilot.requests(id),
  reservation_id uuid not null unique references public.reservations(id),
  ticket text not null unique,
  witness_id uuid not null unique references naxa_delivery_authorization_pilot.canonical_payer_witness(id),
  canal text not null check(canal in ('orange_money','mtn_momo')),
  reference_normalisee text not null check (reference_normalisee ~ '^[A-Z0-9]{5,120}$'),
  intent_id uuid not null unique references public.naxa_delivery_payment_intents(id) deferrable initially deferred,
  record_id uuid not null unique references public.naxa_delivery_payment_records(id) deferrable initially deferred,
  bound_at timestamptz not null default clock_timestamp(),
  unique(canal,reference_normalisee)
);
create table naxa_delivery_authorization_pilot.canonical_insert_permit (
  backend_pid integer not null,
  transaction_id xid8 not null,
  reservation_id uuid not null references naxa_delivery_authorization_pilot.canonical_binding(reservation_id),
  purpose text not null check(purpose in ('bind','match')),
  primary key(backend_pid,transaction_id,reservation_id,purpose)
);
revoke all on all tables in schema naxa_delivery_authorization_pilot from public,anon,authenticated,service_role;

create function naxa_delivery_authorization_pilot.canonical_ref(s text) returns text
language sql immutable strict set search_path='' as $$
  select upper(regexp_replace(trim(s),'[^A-Za-z0-9]','','g'));
$$;

-- INSERT serializes with enrolment under reservations.id. UPDATE deliberately does NOT
-- acquire that lock while holding record/evidence/intent: matcher and POS keep their existing order.
create or replace function naxa_delivery_authorization_pilot.block_legacy() returns trigger
language plpgsql security definer set search_path='' as $$
declare
  k uuid;
  b naxa_delivery_authorization_pilot.canonical_binding%rowtype;
  i jsonb;
  n jsonb;
  mutable text[];
begin
  if tg_op='DELETE' then k:=old.reservation_id; else k:=new.reservation_id; end if;
  if tg_op='INSERT' then
    perform 1 from public.reservations where id=k for update;
  elsif tg_op='UPDATE' and new.reservation_id is distinct from old.reservation_id then
    -- Control old and new ownership to avoid changing the binding key while holding a legacy row.
    if exists(select 1 from naxa_delivery_authorization_pilot.web_enrolment
      where reservation_id in (new.reservation_id,old.reservation_id))
    then raise exception using errcode='55000',message='Identité de règlement immuable'; end if;
  end if;
  if not exists(select 1 from naxa_delivery_authorization_pilot.web_enrolment where reservation_id=k) then
    if tg_op='DELETE' then return old;else return new;end if;
  end if;
  select * into b from naxa_delivery_authorization_pilot.canonical_binding where reservation_id=k;
  if not found or tg_op='DELETE' then
    raise exception using errcode='55000',message='Commande réservée au parcours pilote';
  end if;
  n:=to_jsonb(new);
  if tg_table_name='naxa_delivery_payment_intents' then
    if (n->>'id')::uuid is distinct from b.intent_id then
      raise exception using errcode='55000',message='Intention différente du ticket';
    end if;
    if tg_op='UPDATE' then
      i:=to_jsonb(old);
      mutable:=array['status','updated_at','submitted_at','matched_at'];
      if n->>'status' not in (i->>'status','matched') then
        raise exception using errcode='55000',message='Intention liée : changement incompatible';
      end if;
    end if;
  elsif tg_table_name='naxa_delivery_payment_records' then
    if (n->>'id')::uuid is distinct from b.record_id or (n->>'payment_intent_id')::uuid is distinct from b.intent_id or
       naxa_delivery_authorization_pilot.canonical_ref(n->>'reference') is distinct from b.reference_normalisee then
      raise exception using errcode='55000',message='Preuve différente du ticket';
    end if;
    if tg_op='UPDATE' then
      i:=to_jsonb(old);
      mutable:=array['status','sms_match_status','merchant_sms_evidence_id','sms_matched_at',
        'validated_by','validated_at','caisse_session_id','vente_id','cash_change','updated_at'];
      if n->>'status' not in (i->>'status','paid') then
        raise exception using errcode='55000',message='Preuve liée : changement incompatible';
      end if;
    end if;
  else raise exception using errcode='55000',message='Règlement inconnu';
  end if;
  if tg_op='INSERT' then
    if auth.role() is distinct from 'service_role' or not exists(
      select 1 from naxa_delivery_authorization_pilot.canonical_insert_permit p
      where p.backend_pid=pg_backend_pid() and p.transaction_id=pg_current_xact_id() and p.reservation_id=k and p.purpose='bind'
    ) then raise exception using errcode='55000',message='Écriture de pont non autorisée';end if;
  elsif (n-mutable) is distinct from (i-mutable) then
    raise exception using errcode='55000',message='La preuve de paiement liée est immuable';
  end if;
  return new;
end $$;
create trigger naxa_delivery_pilot_keep_bound_intent before delete on public.naxa_delivery_payment_intents
  for each row execute function naxa_delivery_authorization_pilot.block_legacy();
create trigger naxa_delivery_pilot_keep_bound_record before delete on public.naxa_delivery_payment_records
  for each row execute function naxa_delivery_authorization_pilot.block_legacy();

create function naxa_delivery_authorization_pilot.guard_bound_reservation() returns trigger
language plpgsql security definer set search_path='' as $$
declare
  bound naxa_delivery_authorization_pilot.canonical_binding%rowtype;
  expected_mode text;
  has_binding boolean;
begin
  if not exists(select 1 from naxa_delivery_authorization_pilot.web_enrolment where reservation_id=old.id) then return new;end if;
  if new.paiement_mode is not distinct from old.paiement_mode and new.paiement_ref is not distinct from old.paiement_ref
     and new.paiement_statut is not distinct from old.paiement_statut then return new;end if;
  select * into bound from naxa_delivery_authorization_pilot.canonical_binding where reservation_id=old.id;
  has_binding:=found;
  expected_mode:=case when bound.canal='mtn_momo' then 'mtn_marchand' else 'orange_money' end;
  if has_binding and auth.role() is not distinct from 'service_role' and exists(
    select 1 from naxa_delivery_authorization_pilot.canonical_insert_permit p
    where p.backend_pid=pg_backend_pid() and p.transaction_id=pg_current_xact_id() and p.reservation_id=old.id and p.purpose='bind'
  ) and new.paiement_mode is not distinct from expected_mode
    and new.paiement_ref is not distinct from bound.reference_normalisee
    and new.paiement_statut is not distinct from 'a_verifier' then
    return new;
  end if;
  if has_binding and new.paiement_mode is not distinct from old.paiement_mode and new.paiement_ref is not distinct from old.paiement_ref
     and new.paiement_statut is not distinct from 'effectue' and exists(
       select 1 from public.naxa_delivery_payment_records pr
       join public.naxa_delivery_payment_confirmations c on c.payment_record_id=pr.id
       where pr.id=bound.record_id and pr.reservation_id=old.id and pr.status='paid' and pr.vente_id is not null
         and c.reservation_id=old.id and c.payment_intent_id=bound.intent_id
     ) then return new;end if;
  raise exception using errcode='55000',message='Moyen ou état de règlement réservé au ticket pilote';
end $$;
create trigger naxa_delivery_pilot_guard_bound_reservation before update of paiement_mode,paiement_ref,paiement_statut on public.reservations
  for each row execute function naxa_delivery_authorization_pilot.guard_bound_reservation();

create function public.naxa_delivery_pilot_bind_canonical(p_request uuid,p_witness uuid) returns jsonb
language plpgsql security definer set search_path='' as $$
declare
  k uuid;
  o public.reservations%rowtype;
  r naxa_delivery_authorization_pilot.requests%rowtype;
  d naxa_delivery_authorization_pilot.declarations%rowtype;
  w naxa_delivery_authorization_pilot.windows%rowtype;
  proof naxa_delivery_authorization_pilot.canonical_payer_witness%rowtype;
  dest public.naxa_merchant_payment_destinations%rowtype;
  b naxa_delivery_authorization_pilot.canonical_binding%rowtype;
  intent uuid:=gen_random_uuid();
  record_key uuid:=gen_random_uuid();
  ref text;
  result jsonb;
begin
  if auth.role() is distinct from 'service_role' or not exists(
    select 1 from naxa_delivery_authorization_pilot.canonical_qualification_toggle where singleton and enabled
  ) then raise exception using errcode='42501',message='Pont de qualification désactivé'; end if;

  select reservation_id into k from naxa_delivery_authorization_pilot.requests where id=p_request;
  select * into o from public.reservations where id=k for update;
  if not found then raise exception using errcode='22023',message='Commande inconnue';end if;
  perform 1 from naxa_delivery_authorization_pilot.web_enrolment where reservation_id=k and enabled for share;
  if not found then raise exception using errcode='42501',message='Commande hors qualification';end if;
  select * into r from naxa_delivery_authorization_pilot.requests where id=p_request and reservation_id=k for share;
  if not found then raise exception using errcode='22023',message='Demande inconnue';end if;

  select * into b from naxa_delivery_authorization_pilot.canonical_binding where reservation_id=k;
  if found then
    if b.request_id is distinct from p_request or b.witness_id is distinct from p_witness then
      raise exception using errcode='23505',message='Une preuve différente est déjà liée';
    end if;
    select jsonb_build_object('receipt_number',c.receipt_number,'confirmed_at',c.confirmed_at) into result
       from public.naxa_delivery_payment_confirmations c where c.reservation_id=k and c.payment_record_id=b.record_id
        and c.payment_intent_id=b.intent_id and c.reference_normalisee=b.reference_normalisee;
    return jsonb_build_object('status',case when result is null then 'waiting_for_canonical_match' else 'canonical_receipt' end,
      'intent_id',b.intent_id,'record_id',b.record_id,'receipt',result);
  end if;

  if r.state is distinct from 'declared' or r.ticket_code is null
    or exists(select 1 from naxa_delivery_authorization_pilot.claims where request_id=p_request)
  then raise exception using errcode='22023',message='Déclaration absente, tardive ou en réclamation'; end if;
  perform naxa_delivery_authorization_pilot.assert_open_order(r);

  select * into d from naxa_delivery_authorization_pilot.declarations where request_id=p_request;
  select * into proof from naxa_delivery_authorization_pilot.canonical_payer_witness where id=p_witness and request_id=p_request for share;
  if not found or proof.payer_id is distinct from r.owner_id or proof.site_id is distinct from r.site_id or
     proof.operator is distinct from d.operator or proof.amount is distinct from r.amount or
     proof.occurred_at is distinct from d.occurred_at then
    raise exception using errcode='22023',message='Témoin de débit non concordant';
  end if;
  ref:=naxa_delivery_authorization_pilot.canonical_ref(proof.reference);
  if ref is null or length(ref) not between 5 and 120 or ref is distinct from naxa_delivery_authorization_pilot.canonical_ref(d.reference) then
    raise exception using errcode='22023',message='Référence différente du ticket';
  end if;

  select * into w from naxa_delivery_authorization_pilot.windows where request_id=p_request order by previous_revision desc limit 1;
  if not found or w.operator is distinct from proof.operator or proof.occurred_at not between w.approved_at and w.pay_by
     or clock_timestamp()>=w.pay_by then
    raise exception using errcode='22023',message='Fenêtre expirée ou différente : réclamation';
  end if;
  select * into dest from public.naxa_merchant_payment_destinations where id=w.method_id and pharmacie_id=r.site_id
    and partner_id is null and is_active for share;
  if not found or dest.canal is distinct from w.operator or dest.merchant_code is distinct from w.destination
     or dest.merchant_name is distinct from w.beneficiary or dest.updated_at is null or dest.updated_at>w.approved_at
     or dest.merchant_code !~ '^[0-9]{6}$' or length(regexp_replace(coalesce(dest.merchant_phone,''),'[^0-9]','','g')) not between 8 and 15
  then raise exception using errcode='22023',message='Destinataire modifié : réclamation';end if;
  if exists(select 1 from public.naxa_delivery_payment_intents where reservation_id=k) or
     exists(select 1 from public.naxa_delivery_payment_records where reservation_id=k)
  then raise exception using errcode='55000',message='Commande déjà engagée'; end if;

  insert into naxa_delivery_authorization_pilot.canonical_binding
    (request_id,reservation_id,ticket,witness_id,canal,reference_normalisee,intent_id,record_id)
    values(p_request,k,r.ticket_code,p_witness,proof.operator,ref,intent,record_key);
  insert into naxa_delivery_authorization_pilot.canonical_insert_permit values(pg_backend_pid(),pg_current_xact_id(),k,'bind');

  insert into public.naxa_delivery_payment_intents(id,reservation_id,pharmacie_id,client_id,canal,expected_amount,
    destination_id,destination_snapshot,status,created_at,expires_at,submitted_at)
    values(intent,k,r.site_id,r.owner_id,proof.operator,r.amount,dest.id,
      jsonb_build_object('destination_id',dest.id,'merchant_name',dest.merchant_name,'merchant_phone',dest.merchant_phone,
      'merchant_code',dest.merchant_code,'canal',dest.canal,'captured_at',w.approved_at),
      'submitted',w.approved_at,w.pay_by,clock_timestamp());
  insert into public.naxa_delivery_payment_records(id,reservation_id,pharmacie_id,client_id,mode,expected_amount,
    reference,payer_number,declared_amount,payment_occurred_at,proof_source,field_sources,sms_payload_sha256,
    payment_intent_id,status,declared_by,declared_at)
    values(record_key,k,r.site_id,r.owner_id,case when proof.operator='mtn_momo' then 'mtn_marchand' else 'orange_money' end,
      r.amount,ref,proof.payer_number,proof.amount,proof.occurred_at,'shared_sms',
      '{"reference":"sms_extracted","amount":"sms_extracted","sms":"recognized_complete_payer_debit"}',
      proof.proof_sha256,intent,'declared',r.owner_id,clock_timestamp());
  update public.reservations
    set paiement_mode=case when proof.operator='mtn_momo' then 'mtn_marchand' else 'orange_money' end,
        paiement_ref=ref,paiement_statut='a_verifier' where id=k;
  delete from naxa_delivery_authorization_pilot.canonical_insert_permit
    where backend_pid=pg_backend_pid() and transaction_id=pg_current_xact_id() and reservation_id=k and purpose='bind';
  return jsonb_build_object('status','waiting_for_canonical_match','intent_id',intent,'record_id',record_key,'receipt',null);
end $$;

-- A receipt insert has a reservation FK. Prevent the old record-first matcher from
-- waiting on that FK for a pilot row while POS holds the reservation and waits for the record.
create function naxa_delivery_authorization_pilot.guard_pilot_receipt() returns trigger
language plpgsql security definer set search_path='' as $$
begin
  if not exists(select 1 from naxa_delivery_authorization_pilot.web_enrolment where reservation_id=new.reservation_id)
    then return new;end if;
  if auth.role() is distinct from 'service_role' or not exists(
    select 1 from naxa_delivery_authorization_pilot.canonical_binding b
    join naxa_delivery_authorization_pilot.canonical_insert_permit p on p.reservation_id=b.reservation_id
    where b.reservation_id=new.reservation_id and b.record_id=new.payment_record_id
      and b.intent_id=new.payment_intent_id and b.canal=new.canal and b.reference_normalisee=new.reference_normalisee
      and p.backend_pid=pg_backend_pid() and p.transaction_id=pg_current_xact_id() and p.purpose='match'
  ) then raise exception using errcode='55000',message='Le rapprochement pilote exige le verrou commun avant le rapprochement';end if;
  return new;
end $$;
create trigger naxa_delivery_pilot_guard_receipt before insert on public.naxa_delivery_payment_confirmations
  for each row execute function naxa_delivery_authorization_pilot.guard_pilot_receipt();

create function public.naxa_delivery_pilot_match_canonical(p_request uuid) returns jsonb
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
revoke execute on function public.naxa_delivery_pilot_match_canonical(uuid) from public,anon,authenticated,service_role;
grant execute on function public.naxa_delivery_pilot_match_canonical(uuid) to service_role;

revoke execute on function public.naxa_delivery_pilot_bind_canonical(uuid,uuid) from public,anon,authenticated,service_role;
grant execute on function public.naxa_delivery_pilot_bind_canonical(uuid,uuid) to service_role;
revoke execute on all functions in schema naxa_delivery_authorization_pilot from public,anon,authenticated,service_role;
commit;
