-- Qualification only. Depends on the delivery pilot for the shared active-account guard.
-- No migration, worker, public API or UI points to this schema.
begin;
create schema naxa_partner_authorization_pilot;
revoke all on schema naxa_partner_authorization_pilot from public,anon,authenticated,service_role;

create table naxa_partner_authorization_pilot.requests(
 id uuid primary key default gen_random_uuid(),reservation_id uuid not null unique,
 owner_id uuid not null,partner_id uuid not null,amount integer not null check(amount>0),
 revision integer not null default 1,ticket text unique,asked_at timestamptz not null,approval_by timestamptz not null,
 state text not null default 'pending_approval' check(state in ('pending_approval','ready_to_pay','declared','needs_review','cancelled')),
 check(approval_by=asked_at+interval '5 minutes')
);
create table naxa_partner_authorization_pilot.windows(
 request_id uuid not null references naxa_partner_authorization_pilot.requests(id),
 revision integer not null, intent_id uuid not null unique, approver uuid not null, method_id uuid not null,
 approved_at timestamptz not null,pay_by timestamptz not null, operator text not null check(operator in ('orange_money','mtn_momo')),
 snapshot jsonb not null,primary key(request_id,revision),check(pay_by=approved_at+interval '10 minutes')
);
create table naxa_partner_authorization_pilot.declarations(
 request_id uuid primary key references naxa_partner_authorization_pilot.requests(id),
 operator text not null,normalized_reference text not null,occurred_at timestamptz,
 amount integer not null check(amount>0),intent_id uuid,
 proof_source text not null check(proof_source in ('shared_sms','manual_entry')),sms_sha256 text,
 unique(operator,normalized_reference)
);
create table naxa_partner_authorization_pilot.claims(
 request_id uuid primary key references naxa_partner_authorization_pilot.requests(id),
 id uuid not null unique default gen_random_uuid(),reason text not null,note text not null
);
alter table naxa_partner_authorization_pilot.requests enable row level security;
alter table naxa_partner_authorization_pilot.windows enable row level security;
alter table naxa_partner_authorization_pilot.declarations enable row level security;
alter table naxa_partner_authorization_pilot.claims enable row level security;
revoke all on all tables in schema naxa_partner_authorization_pilot from public,anon,authenticated,service_role;

create function naxa_partner_authorization_pilot.is_receiver(actor uuid,partner uuid) returns boolean
language sql security invoker set search_path='' as $$
 select exists(select 1 from public.partner_members m join public.partners p on p.id=m.partner_id
  where m.user_id=actor and m.partner_id=partner and m.member_role in ('owner','manager') and p.status='active')
$$;

create function naxa_partner_authorization_pilot.order_ok(r naxa_partner_authorization_pilot.requests, minimum_expiry timestamptz)
returns boolean language sql security invoker set search_path='' as $$
 select exists(select 1 from public.universe_reservations o join public.partners p on p.id=o.partner_id
  where o.id=r.reservation_id and o.client_id=r.owner_id and o.partner_id=r.partner_id and p.status='active'
    and o.status in ('confirmed','ready') and o.total_fcfa=r.amount and o.expires_at>=minimum_expiry
    and o.payment_status not in ('declared','confirmed','manual_review'))
$$;

create function naxa_partner_authorization_pilot.read_request(key uuid) returns jsonb
language plpgsql security invoker set search_path='' as $$
declare actor uuid:=naxa_delivery_authorization_pilot.assert_actor(); r naxa_partner_authorization_pilot.requests;
 w naxa_partner_authorization_pilot.windows; conf public.naxa_universe_payment_confirmations;
 stage text; result jsonb;
begin
 select * into r from naxa_partner_authorization_pilot.requests where id=key;
 if not found or (actor<>r.owner_id and not naxa_partner_authorization_pilot.is_receiver(actor,r.partner_id)) then
   raise exception using errcode='42501',message='Dossier indisponible';end if;
 select * into w from naxa_partner_authorization_pilot.windows where request_id=key order by revision desc limit 1;
 select c.* into conf from public.naxa_universe_payment_confirmations c
  join naxa_partner_authorization_pilot.declarations d on d.intent_id=c.payment_intent_id
   and d.request_id=key and d.operator=c.canal and d.normalized_reference=c.reference_normalisee and d.amount=c.amount_fcfa
  join public.universe_reservations o on o.id=c.reservation_id and o.payment_status='confirmed'
  where c.reservation_id=r.reservation_id and c.partner_id=r.partner_id and c.client_id=r.owner_id
    and c.amount_fcfa=r.amount and c.confirmation_status='confirmed' and nullif(trim(c.receipt_number),'') is not null;
 stage:=case
  when conf.id is not null then 'financially_confirmed'
  when r.state='pending_approval' and r.approval_by<=clock_timestamp() then 'expired'
  when r.state='ready_to_pay' and w.pay_by<=clock_timestamp() then 'expired'
  when r.state='ready_to_pay' and not naxa_partner_authorization_pilot.order_ok(r,clock_timestamp()) then 'needs_review'
  when r.state='declared' and exists(select 1 from public.universe_reservations u where u.id=r.reservation_id and u.payment_status='manual_review') then 'needs_review'
  else r.state end;
 result:=jsonb_build_object('id',r.id,'revision',r.revision,'status',stage,'amount',r.amount,'currency','XAF',
   'approval_by',r.approval_by,'ticket',r.ticket,'claim_open',exists(select 1 from naxa_partner_authorization_pilot.claims where request_id=key));
 if stage='financially_confirmed' then result:=result||jsonb_build_object('receipt_number',conf.receipt_number);
 elsif stage='ready_to_pay' and actor=r.owner_id and not exists(select 1 from naxa_partner_authorization_pilot.claims where request_id=key)
   and exists(select 1 from public.naxa_universe_payment_intents i where i.id=w.intent_id and i.status='active' and i.expires_at>clock_timestamp()) then
   result:=result||jsonb_build_object('instructions',jsonb_build_object('operator',w.operator,'beneficiary',w.snapshot->>'merchant_name',
    'merchant_code',w.snapshot->>'merchant_code','approved_at',w.approved_at,'pay_by',w.pay_by));
 end if;
 return result;
end $$;

create function naxa_partner_authorization_pilot.request_payment(reservation uuid) returns jsonb
language plpgsql security invoker set search_path='' as $$
declare actor uuid:=naxa_delivery_authorization_pilot.assert_actor(); o public.universe_reservations;
 r naxa_partner_authorization_pilot.requests; t timestamptz:=clock_timestamp();
begin
 select * into o from public.universe_reservations where id=reservation and client_id=actor for update;
 if not found then raise exception using errcode='42501',message='Dossier indisponible';end if;
 select * into r from naxa_partner_authorization_pilot.requests where reservation_id=reservation;
 if found then return naxa_partner_authorization_pilot.read_request(r.id);end if;
 if o.payment_status<>'not_required' or exists(select 1 from public.naxa_universe_payment_intents
    where reservation_id=reservation and status in ('active','submitted','matched'))
 then raise exception using errcode='22023',message='Paiement déjà préparé ou déclaré';end if;
 insert into naxa_partner_authorization_pilot.requests(reservation_id,owner_id,partner_id,amount,asked_at,approval_by)
  values(reservation,actor,o.partner_id,o.total_fcfa,t,t+interval '5 minutes') returning * into r;
 if not naxa_partner_authorization_pilot.order_ok(r,t+interval '10 minutes') then
  raise exception using errcode='22023',message='Réservation non confirmée ou trop proche de son expiration';end if;
 return naxa_partner_authorization_pilot.read_request(r.id);
end $$;

create function naxa_partner_authorization_pilot.approve(key uuid,expected integer,method uuid) returns jsonb
language plpgsql security invoker set search_path='' as $$
declare actor uuid:=naxa_delivery_authorization_pilot.assert_actor(); r naxa_partner_authorization_pilot.requests;
 d public.naxa_merchant_payment_destinations; t timestamptz; intent jsonb;
begin
 select * into r from naxa_partner_authorization_pilot.requests where id=key for update;
 if not found or actor=r.owner_id then raise exception using errcode='42501',message='Dossier indisponible';end if;
 perform 1 from public.partner_members m join public.partners p on p.id=m.partner_id
  where m.user_id=actor and m.partner_id=r.partner_id and m.member_role in ('owner','manager') and p.status='active'
  for share of m,p;
 if not found then raise exception using errcode='42501',message='Dossier indisponible';end if;
 if r.revision=expected+1 and r.state='ready_to_pay' and exists(select 1 from naxa_partner_authorization_pilot.windows
   where request_id=key and revision=expected and approver=actor and method_id=method) then
   return naxa_partner_authorization_pilot.read_request(key);end if;
 perform 1 from public.universe_reservations where id=r.reservation_id for update;
 t:=clock_timestamp();
 if r.revision is distinct from expected or r.state<>'pending_approval' or t>=r.approval_by
   or not naxa_partner_authorization_pilot.order_ok(r,t+interval '10 minutes')
   or exists(select 1 from public.naxa_universe_payment_intents where reservation_id=r.reservation_id and status in ('active','submitted','matched'))
   then raise exception using errcode='22023',message='Demande expirée, modifiée ou intention déjà présente';end if;
 select * into d from public.naxa_merchant_payment_destinations where id=method and partner_id=r.partner_id and is_active for share;
 if not found or d.merchant_code !~ '^[0-9]{6}$' or nullif(trim(d.merchant_name),'') is null
   then raise exception using errcode='22023',message='Destination non autorisée';end if;
 intent:=public.naxa_universe_get_or_create_payment_intent(r.reservation_id,r.owner_id,d.canal);
 t:=clock_timestamp();
 if t>=r.approval_by or (intent->>'expected_amount')::integer is distinct from r.amount
   or intent#>>'{destination_snapshot,destination_id}' is distinct from d.id::text
   or intent#>>'{destination_snapshot,merchant_code}' is distinct from d.merchant_code
   or intent#>>'{destination_snapshot,merchant_name}' is distinct from d.merchant_name
   or (intent->>'expires_at')::timestamptz<t+interval '10 minutes' then
  raise exception using errcode='22023',message='Instantané ou fenêtre de paiement non confirmé';end if;
 insert into naxa_partner_authorization_pilot.windows values(key,expected,(intent->>'id')::uuid,actor,method,t,t+interval '10 minutes',d.canal,intent->'destination_snapshot');
 update naxa_partner_authorization_pilot.requests set revision=revision+1,state='ready_to_pay',
  ticket=coalesce(ticket,'NXP-P-'||replace(gen_random_uuid()::text,'-','')) where id=key;
 return naxa_partner_authorization_pilot.read_request(key);
end $$;

create function naxa_partner_authorization_pilot.restart_or_cancel(key uuid,expected integer,operation text,no_debit_attested boolean default false) returns jsonb
language plpgsql security invoker set search_path='' as $$
declare actor uuid:=naxa_delivery_authorization_pilot.assert_actor(); r naxa_partner_authorization_pilot.requests;
 w naxa_partner_authorization_pilot.windows; t timestamptz:=clock_timestamp();
begin
 select * into r from naxa_partner_authorization_pilot.requests where id=key for update;
 if not found or actor<>r.owner_id then raise exception using errcode='42501',message='Dossier indisponible';end if;
 if operation is null or operation not in ('reauthorize','cancel') or r.revision is distinct from expected or
   r.state not in ('pending_approval','ready_to_pay')
   or exists(select 1 from naxa_partner_authorization_pilot.declarations where request_id=key)
   or exists(select 1 from naxa_partner_authorization_pilot.claims where request_id=key)
   then raise exception using errcode='22023',message='Débit signalé ou action non disponible ; ne payez pas une seconde fois';end if;
 select * into w from naxa_partner_authorization_pilot.windows where request_id=key order by revision desc limit 1;
 if operation='reauthorize' and ((r.state='pending_approval' and r.approval_by>t)
    or (r.state='ready_to_pay' and w.pay_by>t)) then raise exception using errcode='22023',message='Fenêtre encore active';end if;
 perform 1 from public.universe_reservations where id=r.reservation_id for update;
 if r.state='ready_to_pay' then
   if no_debit_attested is not true then raise exception using errcode='22023',
    message='Indiquez explicitement si vous n’avez pas été débité ; en cas de doute, ouvrez une réclamation et ne repayez pas';end if;
   if not exists(select 1 from public.naxa_universe_payment_intents where id=w.intent_id and status='active')
      or not public.naxa_universe_cancel_payment_intent(r.reservation_id,r.owner_id) then
     raise exception using errcode='22023',message='Intention déjà déclarée ou différente';end if;
 end if;
 if operation='reauthorize' and not naxa_partner_authorization_pilot.order_ok(r,t+interval '10 minutes') then
  raise exception using errcode='22023',message='Réservation indisponible';end if;
 update naxa_partner_authorization_pilot.requests set revision=revision+1,asked_at=t,approval_by=t+interval '5 minutes',
  state=case when operation='cancel' then 'cancelled' else 'pending_approval' end where id=key;
 return naxa_partner_authorization_pilot.read_request(key);
end $$;

-- Isolated adapter expects canonical Web validation BEFORE a shared_sms classification.
-- It never accepts or approves merchant evidence; existing reconciliation is the only writer of receipts.
create function naxa_partner_authorization_pilot.declare_payment(key uuid,operator text,ref text,amount integer,
 occurred timestamptz,proof text,sms_digest text default null,payer text default null) returns jsonb
language plpgsql security invoker set search_path='' as $$
declare actor uuid:=naxa_delivery_authorization_pilot.assert_actor(); r naxa_partner_authorization_pilot.requests;
 w naxa_partner_authorization_pilot.windows; d naxa_partner_authorization_pilot.declarations;
 ref_norm text:=upper(regexp_replace(coalesce(ref,''),'[^A-Za-z0-9]','','g')); within_window boolean;
begin
 select * into r from naxa_partner_authorization_pilot.requests where id=key for update;
 if not found or actor<>r.owner_id then raise exception using errcode='42501',message='Dossier indisponible';end if;
 if r.ticket is null or r.state='cancelled' or operator is null or operator not in ('orange_money','mtn_momo')
   or length(ref_norm) not between 5 and 120 or trim(ref) !~ '^[[:alnum:][:space:]_./-]{5,120}$'
   or amount is null or amount<=0 or proof is null or proof not in ('shared_sms','manual_entry')
   or (occurred is not null and occurred>clock_timestamp())
   or (proof='shared_sms' and coalesce(sms_digest,'') !~ '^[0-9a-f]{64}$')
   or (proof='manual_entry' and sms_digest is not null) then raise exception using errcode='22023',message='Déclaration invalide';end if;
 select * into d from naxa_partner_authorization_pilot.declarations where request_id=key;
 if found then
   if d.operator=operator and d.normalized_reference=ref_norm and d.amount=amount and d.occurred_at is not distinct from occurred
     and d.proof_source=proof and d.sms_sha256 is not distinct from sms_digest then return naxa_partner_authorization_pilot.read_request(key);end if;
   raise exception using errcode='23505',message='Déclaration déjà reçue ; ne repayez pas';
 end if;
 select * into w from naxa_partner_authorization_pilot.windows where request_id=key order by revision desc limit 1;
 within_window:=coalesce(r.state='ready_to_pay' and w.operator=operator and occurred between w.approved_at and w.pay_by and amount=r.amount
   and naxa_partner_authorization_pilot.order_ok(r,clock_timestamp())
   and exists(select 1 from public.naxa_universe_payment_intents i where i.id=w.intent_id and i.status='active'
     and i.reservation_id=r.reservation_id and i.expires_at>clock_timestamp()),false);
 insert into naxa_partner_authorization_pilot.declarations values(key,operator,ref_norm,occurred,amount,
   case when within_window then w.intent_id end,proof,sms_digest);
 if within_window then
   if not public.naxa_universe_declare_payment(r.reservation_id,r.owner_id,operator,trim(ref),payer,amount,occurred,proof,
     '{}'::jsonb,sms_digest) then raise exception using errcode='22023',message='Déclaration non confirmée';end if;
 end if;
 update naxa_partner_authorization_pilot.requests set revision=revision+1,state=
   case when within_window and proof='shared_sms' then 'declared' else 'needs_review' end where id=key;
 return naxa_partner_authorization_pilot.read_request(key);
end $$;

create function naxa_partner_authorization_pilot.lookup_ticket(code text) returns jsonb
language sql security invoker set search_path='' as $$
 select naxa_partner_authorization_pilot.read_request((select id from naxa_partner_authorization_pilot.requests where ticket=code))
$$;
create function naxa_partner_authorization_pilot.open_claim(key uuid,reason text,note text) returns jsonb
language plpgsql security invoker set search_path='' as $$
declare actor uuid:=naxa_delivery_authorization_pilot.assert_actor(); r naxa_partner_authorization_pilot.requests; c naxa_partner_authorization_pilot.claims;
begin
 select * into r from naxa_partner_authorization_pilot.requests where id=key for update;
 if not found or actor<>r.owner_id then raise exception using errcode='42501',message='Dossier indisponible';end if;
 if r.ticket is null or reason is null or reason not in ('debit_not_confirmed','amount_mismatch','other') or length(coalesce(note,''))>1000
 then raise exception using errcode='22023',message='Réclamation invalide';end if;
 insert into naxa_partner_authorization_pilot.claims(request_id,reason,note) values(key,reason,coalesce(note,'')) on conflict do nothing;
 select * into c from naxa_partner_authorization_pilot.claims where request_id=key;
 if c.reason<>reason or c.note<>coalesce(note,'') then raise exception using errcode='23505',message='Réclamation déjà ouverte';end if;
 return jsonb_build_object('id',c.id,'status','open');
end $$;

revoke execute on all functions in schema naxa_partner_authorization_pilot from public,anon,authenticated,service_role;
commit;
