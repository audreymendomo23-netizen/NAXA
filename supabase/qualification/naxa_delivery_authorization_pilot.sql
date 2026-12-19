-- Experimental isolated SQL only: not a migration nor exposed to PostgREST.
-- Invoke using the local qualification harness. Older delivery functions are untouched.
begin;
create schema naxa_delivery_authorization_pilot;
revoke all on schema naxa_delivery_authorization_pilot from public, anon, authenticated, service_role;

create table naxa_delivery_authorization_pilot.requests (
  id uuid primary key default gen_random_uuid(),
  reservation_id uuid not null unique,
  site_id uuid not null,
  owner_id uuid not null,
  amount integer not null check(amount>0),
  ticket_code text unique,
  requested_at timestamptz not null,
  approval_by timestamptz not null,
  revision integer not null default 1 check(revision>0),
  cancellation_reason text,
  state text not null default 'pending_approval' check(state in ('pending_approval','ready_to_pay','declared','needs_review','cancelled')),
  check(approval_by=requested_at+interval '300 seconds')
);
create table naxa_delivery_authorization_pilot.windows (
  request_id uuid not null references naxa_delivery_authorization_pilot.requests(id),
  previous_revision integer not null,
  method_id uuid not null,
  approver_id uuid not null,
  approved_at timestamptz not null,
  pay_by timestamptz not null,
  operator text not null check(operator in ('orange_money','mtn_momo')),
  beneficiary text not null,
  destination text not null,
  primary key(request_id,previous_revision),
  check(pay_by=approved_at+interval '600 seconds')
);
create table naxa_delivery_authorization_pilot.declarations (
  request_id uuid primary key references naxa_delivery_authorization_pilot.requests(id),
  operator text not null check(operator in ('orange_money','mtn_momo')),
  reference text not null,
  occurred_at timestamptz,
  source text not null check(source in ('manual','sms_user_consent','receipt')),
  declared_at timestamptz not null,
  unique(operator,reference)
);
create table naxa_delivery_authorization_pilot.claims (
  id uuid primary key default gen_random_uuid(),
  request_id uuid not null unique references naxa_delivery_authorization_pilot.requests(id),
  reason text not null check(reason in ('not_confirmed','amount_mismatch','other')),
  comment text not null check(char_length(comment)<=1000),
  opened_at timestamptz not null
);
alter table naxa_delivery_authorization_pilot.requests enable row level security;
alter table naxa_delivery_authorization_pilot.windows enable row level security;
alter table naxa_delivery_authorization_pilot.declarations enable row level security;
alter table naxa_delivery_authorization_pilot.claims enable row level security;
revoke all on all tables in schema naxa_delivery_authorization_pilot from public, anon, authenticated, service_role;

create function naxa_delivery_authorization_pilot.assert_actor() returns uuid
language plpgsql security invoker set search_path='' as $$
declare actor uuid:=auth.uid();
begin
  if actor is null or not exists(
    select 1 from public.profiles p join auth.users u on u.id=p.id
    where p.id=actor and p.actif is true and p.age_verified is true and u.email_confirmed_at is not null
  ) then raise exception using errcode='42501',message='Dossier indisponible'; end if;
  return actor;
end $$;

create function naxa_delivery_authorization_pilot.receiver(actor uuid, site uuid) returns boolean
language sql security invoker set search_path='' as $$
  select coalesce(public.naxa_business_function(actor) in ('gestionnaire_stock','magasinier')
    and public.naxa_scope_allows(actor,site,'PHARMACIE'),false)
    and exists(select 1 from public.pharmacies p where p.id=site and p.actif and p.archivee_le is null)
$$;

create function naxa_delivery_authorization_pilot.assert_open_order(request naxa_delivery_authorization_pilot.requests) returns void
language plpgsql security invoker set search_path='' as $$
begin
  if not exists(select 1 from public.reservations o where o.id=request.reservation_id
    and o.mode='commande' and o.client_id=request.owner_id and o.pharmacie_id=request.site_id
    and o.commande_statut in ('acceptee','preparation','livreur_assigne','en_livraison')
    and o.livraison_confirmee_stock_at is not null
    and o.expires_at>clock_timestamp() and o.paiement_statut is distinct from 'effectue'
    and (o.total+coalesce(o.frais_livraison,0))=request.amount)
    or exists(select 1 from public.naxa_delivery_payment_records e where e.reservation_id=request.reservation_id)
    or exists(select 1 from public.naxa_delivery_payment_confirmations e where e.reservation_id=request.reservation_id)
  then raise exception using errcode='22023',message='Commande modifiée ou paiement existant'; end if;
end $$;

create function naxa_delivery_authorization_pilot.read_request(key uuid) returns jsonb
language plpgsql security invoker set search_path='' as $$
declare
  actor uuid:=naxa_delivery_authorization_pilot.assert_actor();
  at_time timestamptz:=clock_timestamp();
  request naxa_delivery_authorization_pilot.requests%rowtype;
  window_row naxa_delivery_authorization_pilot.windows%rowtype;
  result jsonb;
  status text;
begin
  select * into request from naxa_delivery_authorization_pilot.requests r where r.id=key;
  if not found or (actor<>request.owner_id and not naxa_delivery_authorization_pilot.receiver(actor,request.site_id))
    then raise exception using errcode='42501',message='Dossier indisponible'; end if;
  select * into window_row from naxa_delivery_authorization_pilot.windows w
    where w.request_id=key order by w.previous_revision desc limit 1;
  status:=case when request.state='pending_approval' and request.approval_by<=at_time then 'expired'
    when request.state='ready_to_pay' and window_row.pay_by<=at_time then 'expired' else request.state end;
  result:=jsonb_build_object('id',request.id,'revision',request.revision,'status',status,'amount',request.amount,'currency','XAF',
    'approval_by',request.approval_by,'ticket_code_status',case when request.ticket_code is null then 'not_issued' when request.state='cancelled' then 'lookup_only' else 'issued' end);
  if request.ticket_code is not null then result:=result||jsonb_build_object('ticket_code',request.ticket_code);end if;
  if status='ready_to_pay' and actor=request.owner_id then
    begin
      perform naxa_delivery_authorization_pilot.assert_open_order(request);
      result:=result||jsonb_build_object('instructions',jsonb_build_object(
       'operator',window_row.operator,'destination',window_row.destination,'destination_type','merchant_code',
       'beneficiary_name',window_row.beneficiary,'approved_at',window_row.approved_at,'pay_by',window_row.pay_by));
    exception when invalid_parameter_value then
      result:=result||jsonb_build_object('status','needs_review');
    end;
  end if;
  return result;
end $$;

create function naxa_delivery_authorization_pilot.request_payment(reservation uuid) returns jsonb
language plpgsql security invoker set search_path='' as $$
declare
  actor uuid:=naxa_delivery_authorization_pilot.assert_actor();
  at_time timestamptz:=clock_timestamp();
  order_row public.reservations%rowtype;
  request naxa_delivery_authorization_pilot.requests%rowtype;
begin
  select * into order_row from public.reservations o where o.id=reservation and o.client_id=actor and o.mode='commande' for update;
  if not found then raise exception using errcode='42501',message='Dossier indisponible'; end if;
  select * into request from naxa_delivery_authorization_pilot.requests r where r.reservation_id=reservation;
  if found then return naxa_delivery_authorization_pilot.read_request(request.id); end if;
  insert into naxa_delivery_authorization_pilot.requests(reservation_id,site_id,owner_id,amount,requested_at,approval_by)
    values(reservation,order_row.pharmacie_id,actor,order_row.total+coalesce(order_row.frais_livraison,0),at_time,at_time+interval '300 seconds')
    returning * into request;
  perform naxa_delivery_authorization_pilot.assert_open_order(request);
  return naxa_delivery_authorization_pilot.read_request(request.id);
end $$;

create function naxa_delivery_authorization_pilot.approve(key uuid, expected integer, method uuid) returns jsonb
language plpgsql security invoker set search_path='' as $$
declare
  actor uuid:=naxa_delivery_authorization_pilot.assert_actor();
  at_time timestamptz;
  request naxa_delivery_authorization_pilot.requests%rowtype;
  destination_row public.naxa_merchant_payment_destinations%rowtype;
begin
  select * into request from naxa_delivery_authorization_pilot.requests r where r.id=key for update;
  if not found or not naxa_delivery_authorization_pilot.receiver(actor,request.site_id)
    then raise exception using errcode='42501',message='Dossier indisponible'; end if;
  if request.revision=expected+1 and request.state='ready_to_pay' and exists(
    select 1 from naxa_delivery_authorization_pilot.windows w where w.request_id=key
     and w.previous_revision=expected and w.method_id=method and w.approver_id=actor
  ) then return naxa_delivery_authorization_pilot.read_request(key); end if;
  at_time:=clock_timestamp();
  if request.state<>'pending_approval' or request.revision<>expected or request.approval_by<=at_time
    then raise exception using errcode='22023',message='Demande expirée ou modifiée'; end if;
  perform naxa_delivery_authorization_pilot.assert_open_order(request);
  select * into destination_row from public.naxa_merchant_payment_destinations d
    where d.id=method and d.pharmacie_id=request.site_id and d.partner_id is null and d.is_active for share;
  if not found then raise exception using errcode='22023',message='Moyen de paiement indisponible';end if;
  at_time:=clock_timestamp();
  if request.approval_by<=at_time then raise exception using errcode='22023',message='Demande expirée';end if;
  insert into naxa_delivery_authorization_pilot.windows(request_id,previous_revision,method_id,approver_id,approved_at,pay_by,operator,beneficiary,destination)
    values(key,expected,method,actor,at_time,at_time+interval '600 seconds',destination_row.canal,destination_row.merchant_name,destination_row.merchant_code);
  update naxa_delivery_authorization_pilot.requests
    set state='ready_to_pay',revision=revision+1,ticket_code=coalesce(ticket_code,'NXP-'||replace(gen_random_uuid()::text,'-','')) where id=key;
  return naxa_delivery_authorization_pilot.read_request(key);
end $$;

create function naxa_delivery_authorization_pilot.reauthorize(key uuid, expected integer) returns jsonb
language plpgsql security invoker set search_path='' as $$
declare
  actor uuid:=naxa_delivery_authorization_pilot.assert_actor();
  at_time timestamptz;
  request naxa_delivery_authorization_pilot.requests%rowtype;
  expires timestamptz;
begin
  select * into request from naxa_delivery_authorization_pilot.requests r where r.id=key for update;
  if not found or actor<>request.owner_id then raise exception using errcode='42501',message='Dossier indisponible';end if;
  at_time:=clock_timestamp();
  if request.state='pending_approval' then expires:=request.approval_by;
  elsif request.state='ready_to_pay' then
    select max(w.pay_by) into expires from naxa_delivery_authorization_pilot.windows w where w.request_id=key;
  end if;
  if request.revision<>expected or expires is null or expires>at_time
    or exists(select 1 from naxa_delivery_authorization_pilot.declarations d where d.request_id=key)
    then raise exception using errcode='22023',message='Demande active ou déjà modifiée';end if;
  perform naxa_delivery_authorization_pilot.assert_open_order(request);
  update naxa_delivery_authorization_pilot.requests
    set requested_at=at_time,approval_by=at_time+interval '300 seconds',revision=revision+1,state='pending_approval' where id=key;
  return naxa_delivery_authorization_pilot.read_request(key);
end $$;

create function naxa_delivery_authorization_pilot.declare_payment(key uuid, p_operator text, ref text, occurred timestamptz, proof_source text) returns jsonb
language plpgsql security invoker set search_path='' as $$
declare
  actor uuid:=naxa_delivery_authorization_pilot.assert_actor();
  request naxa_delivery_authorization_pilot.requests%rowtype;
  current_proof naxa_delivery_authorization_pilot.declarations%rowtype;
  normalized text:=lower(trim(ref));
  within_window boolean;
begin
  select * into request from naxa_delivery_authorization_pilot.requests r where r.id=key for update;
  if not found or actor<>request.owner_id then raise exception using errcode='42501',message='Dossier indisponible';end if;
  if request.ticket_code is null or request.state='cancelled' or proof_source not in ('manual','sms_user_consent','receipt') or proof_source is null
    or p_operator not in ('orange_money','mtn_momo') or p_operator is null
    or normalized is null or char_length(normalized) not between 1 and 128
    or (occurred is not null and occurred>clock_timestamp()) then
    raise exception using errcode='22023',message='Déclaration invalide';end if;
  select * into current_proof from naxa_delivery_authorization_pilot.declarations d where d.request_id=key;
  if found then
    if current_proof.reference=normalized and current_proof.operator=p_operator
      and current_proof.occurred_at is not distinct from occurred and current_proof.source=proof_source
      then return naxa_delivery_authorization_pilot.read_request(key);end if;
    raise exception using errcode='23505',message='Une déclaration existe déjà';
  end if;
  select exists(select 1 from naxa_delivery_authorization_pilot.windows w where w.request_id=key
    and w.operator=p_operator and occurred between w.approved_at and w.pay_by)
    and not exists(select 1 from public.naxa_delivery_payment_records e where e.reservation_id=request.reservation_id)
    and not exists(select 1 from public.naxa_delivery_payment_confirmations e where e.reservation_id=request.reservation_id) into within_window;
  -- Even an outside-window report is retained in review, never an encashment verdict.
  insert into naxa_delivery_authorization_pilot.declarations values(key,p_operator,normalized,occurred,proof_source,clock_timestamp());
  update naxa_delivery_authorization_pilot.requests set state=case when within_window then 'declared' else 'needs_review' end,
    revision=revision+1 where id=key;
  return naxa_delivery_authorization_pilot.read_request(key);
end $$;

create function naxa_delivery_authorization_pilot.cancel(key uuid, expected integer, reason text) returns jsonb
language plpgsql security invoker set search_path='' as $$
declare
  actor uuid:=naxa_delivery_authorization_pilot.assert_actor();
  request naxa_delivery_authorization_pilot.requests%rowtype;
begin
  select * into request from naxa_delivery_authorization_pilot.requests r where r.id=key for update;
  if not found or actor<>request.owner_id then raise exception using errcode='42501',message='Dossier indisponible';end if;
  if request.state='cancelled' and request.revision=expected+1 and request.cancellation_reason=trim(reason)
    then return naxa_delivery_authorization_pilot.read_request(key);end if;
  if request.state not in ('pending_approval','ready_to_pay') or request.revision<>expected
    or reason is null or char_length(trim(reason)) not between 1 and 500
    or exists(select 1 from naxa_delivery_authorization_pilot.declarations d where d.request_id=key)
    then raise exception using errcode='22023',message='Annulation incompatible';end if;
  perform naxa_delivery_authorization_pilot.assert_open_order(request);
  update naxa_delivery_authorization_pilot.requests set state='cancelled',cancellation_reason=trim(reason),
    revision=revision+1 where id=key;
  return naxa_delivery_authorization_pilot.read_request(key);
end $$;

create function naxa_delivery_authorization_pilot.lookup_ticket(code text) returns jsonb
language plpgsql security invoker set search_path='' as $$
declare key uuid;
begin
  perform naxa_delivery_authorization_pilot.assert_actor();
  select r.id into key from naxa_delivery_authorization_pilot.requests r where r.ticket_code=code;
  return naxa_delivery_authorization_pilot.read_request(key);
end $$;

create function naxa_delivery_authorization_pilot.open_claim(key uuid, reason text, note text) returns jsonb
language plpgsql security invoker set search_path='' as $$
declare
  actor uuid:=naxa_delivery_authorization_pilot.assert_actor();
  request naxa_delivery_authorization_pilot.requests%rowtype;
  complaint naxa_delivery_authorization_pilot.claims%rowtype;
begin
  select * into request from naxa_delivery_authorization_pilot.requests r where r.id=key for update;
  if not found or actor<>request.owner_id then raise exception using errcode='42501',message='Dossier indisponible';end if;
  if request.ticket_code is null or reason is null or reason not in ('not_confirmed','amount_mismatch','other')
    or length(coalesce(note,''))>1000 then raise exception using errcode='22023',message='Réclamation invalide';end if;
  insert into naxa_delivery_authorization_pilot.claims(request_id,reason,comment,opened_at)
    values(key,reason,coalesce(note,''),clock_timestamp()) on conflict(request_id) do nothing;
  select * into strict complaint from naxa_delivery_authorization_pilot.claims c where c.request_id=key;
  if complaint.reason<>reason or complaint.comment<>coalesce(note,'') then
    raise exception using errcode='23505',message='Une réclamation existe déjà';end if;
  return jsonb_build_object('id',complaint.id,'payment_request_id',key,'status','open');
end $$;

revoke execute on all functions in schema naxa_delivery_authorization_pilot from public, anon, authenticated, service_role;
commit;
