-- Stage independent partner subscription storage and real notification routines. Financial activation is separate.
do $guard$ begin
  if exists(select 1 from public.admin_partner_dossiers where universe_slug in ('parapharmacie','examens','prestations')) then
    raise exception 'Existing partner dossiers require historical access reconciliation before staging';
  end if;
end $guard$;
create table public.partner_subscriptions (
  partner_id uuid primary key references public.admin_partner_dossiers(partner_id) on delete cascade,
  universe_slug text not null check (universe_slug in ('parapharmacie','examens','prestations')),
  monthly_fee_fcfa bigint not null check (monthly_fee_fcfa > 0),
  status text not null default 'pending_payment'
    check (status in ('pending_payment','active','expired','cancelled')),
  period_start date,
  due_date date,
  first_confirmed_payment_at timestamptz,
  last_confirmed_payment_at timestamptz,
  legacy_access_until date,
  reminder_5d_sent_at timestamptz,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  constraint partner_subscriptions_period_pair_check
    check ((period_start is null) = (due_date is null)),
  constraint partner_subscriptions_period_order_check
    check (period_start is null or period_start <= due_date)
);

create table public.partner_subscription_payments (
  id uuid primary key default gen_random_uuid(),
  partner_id uuid not null references public.partner_subscriptions(partner_id) on delete cascade,
  amount_fcfa bigint not null check (amount_fcfa > 0),
  canal text not null check (canal in ('orange_money','mtn_momo')),
  payer_account text not null check (length(trim(payer_account)) between 3 and 120),
  transaction_reference text not null check (length(trim(transaction_reference)) between 5 and 160),
  reference_normalisee text not null,
  paid_at timestamptz not null,
  proof_path text,
  destination_snapshot jsonb not null,
  destination_snapshot_at timestamptz not null default now(),
  status text not null default 'pending' check (status in ('pending','confirmed','refused')),
  submitted_by uuid not null references auth.users(id) on delete restrict,
  submitted_at timestamptz not null default now(),
  confirmed_by uuid references auth.users(id) on delete restrict,
  confirmed_at timestamptz,
  refused_by uuid references auth.users(id) on delete restrict,
  refused_at timestamptz,
  refusal_reason text,
  period_start date,
  period_end date,
  receipt_number text unique,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  constraint partner_subscription_payment_decision_check check (
    (status='pending' and confirmed_at is null and refused_at is null)
    or (status='confirmed' and confirmed_at is not null and confirmed_by is not null and refused_at is null)
    or (status='refused' and refused_at is not null and refused_by is not null and confirmed_at is null)
  )
);

create unique index partner_subscription_payment_reference_uq
  on public.partner_subscription_payments(reference_normalisee);
create unique index partner_subscription_one_pending_uq
  on public.partner_subscription_payments(partner_id) where status='pending';
create index partner_subscription_due_idx
  on public.partner_subscriptions(due_date) where status='active';

alter table public.partner_subscriptions enable row level security;
alter table public.partner_subscription_payments enable row level security;
revoke all on public.partner_subscriptions, public.partner_subscription_payments from public, anon;
grant select on public.partner_subscriptions, public.partner_subscription_payments to authenticated;

create policy partner_subscriptions_member_read
on public.partner_subscriptions for select to authenticated
using (
  public.is_admin()
  or exists (
    select 1 from public.partner_members pm
    join public.profiles p on p.id=pm.user_id and p.actif is true
    where pm.partner_id=partner_subscriptions.partner_id
      and pm.user_id=(select auth.uid())
  )
);

create policy partner_subscription_payments_member_read
on public.partner_subscription_payments for select to authenticated
using (
  public.is_admin()
  or exists (
    select 1 from public.partner_members pm
    join public.profiles p on p.id=pm.user_id and p.actif is true
    where pm.partner_id=partner_subscription_payments.partner_id
      and pm.user_id=(select auth.uid())
      and pm.member_role in ('owner','manager')
  )
);

create index if not exists partner_subscription_payments_partner_created_idx
  on public.partner_subscription_payments(partner_id,created_at desc);
create index if not exists partner_subscription_payments_submitted_by_idx
  on public.partner_subscription_payments(submitted_by);
create index if not exists partner_subscription_payments_confirmed_by_idx
  on public.partner_subscription_payments(confirmed_by);
create index if not exists partner_subscription_payments_refused_by_idx
  on public.partner_subscription_payments(refused_by);

alter table public.partner_subscription_payments
  add column if not exists payer_candidate_id uuid
    references public.naxa_partner_payment_notification_candidates(id) on delete restrict,
  add column if not exists merchant_capture_event_id uuid
    references public.naxa_admin_payment_capture_events(id) on delete restrict,
  add column if not exists confirmation_source text;

create unique index if not exists partner_subscription_payment_payer_candidate_uq
  on public.partner_subscription_payments(payer_candidate_id) where payer_candidate_id is not null;
create unique index if not exists partner_subscription_payment_merchant_event_uq
  on public.partner_subscription_payments(merchant_capture_event_id) where merchant_capture_event_id is not null;

alter table public.partner_subscription_payments
  add constraint partner_subscription_payment_confirmation_source_check
  check (
    (status<>'confirmed' and confirmation_source is null)
    or (status='confirmed' and confirmation_source in ('manual_admin','paired_sms'))
  );

create or replace function public.synchroniser_validite_abonnements_partenaires()
returns integer
language plpgsql
security definer
set search_path=''
as $fn$
declare n integer;
begin
  update public.partner_subscriptions
  set status='expired',updated_at=now()
  where status='active' and due_date<((now() at time zone 'Africa/Douala')::date);
  get diagnostics n=row_count;
  return n;
end;
$fn$;

create or replace function public.emettre_rappels_abonnements_partenaires_5j()
returns integer
language plpgsql
security definer
set search_path=''
as $fn$
declare
  s record;
  n integer:=0;
begin
  for s in
    select ps.partner_id,ps.due_date,ps.monthly_fee_fcfa,d.promoteur_id,pa.name
    from public.partner_subscriptions ps
    join public.admin_partner_dossiers d on d.partner_id=ps.partner_id
    join public.partners pa on pa.id=ps.partner_id and pa.status='active'
    join public.profiles p on p.id=d.promoteur_id and p.actif=true
    where ps.status='active'
      and ps.first_confirmed_payment_at is not null
      and ps.due_date=((now() at time zone 'Africa/Douala')::date+5)
      and ps.reminder_5d_sent_at is null
    for update of ps skip locked
  loop
    insert into public.notifications(user_id,type,titre,corps,related_entity_id)
    values(s.promoteur_id,'partner_subscription_due_5d',
      'Échéance de votre abonnement dans 5 jours',
      'L’abonnement de '||s.name||' arrive à échéance le '||
        to_char(s.due_date,'DD/MM/YYYY')||'. Montant mensuel : '||
        s.monthly_fee_fcfa::text||' FCFA. Le renouvellement sera pris en compte uniquement après confirmation effective du paiement par NAXA.',
      s.partner_id);
    update public.partner_subscriptions set reminder_5d_sent_at=now(),updated_at=now()
    where partner_id=s.partner_id and reminder_5d_sent_at is null;
    n:=n+1;
  end loop;
  return n;
end;
$fn$;

create or replace function public.enqueue_notification_email()
returns trigger
language plpgsql
security definer
set search_path=''
as $fn$
begin
  if new.user_id is not null and new.type in (
    'abonnement_echeance_5j',
    'abonnement_echeance_5j_admin',
    'abonnement_reglement_a_verifier',
    'abonnement_reglement_soumis',
    'abonnement_reglement_confirme',
    'abonnement_reglement_refuse',
    'partner_subscription_payment_submitted',
    'partner_subscription_payment_admin_review',
    'partner_subscription_payment_confirmed',
    'partner_subscription_payment_refused',
    'partner_subscription_due_5d'
  ) then
    insert into private.notification_email_outbox(notification_id,user_id)
    values(new.id,new.user_id)
    on conflict(notification_id,channel) do nothing;
  end if;
  return new;
end;
$fn$;

revoke all on function public.synchroniser_validite_abonnements_partenaires() from public,anon,authenticated;
grant execute on function public.synchroniser_validite_abonnements_partenaires() to service_role;
revoke all on function public.emettre_rappels_abonnements_partenaires_5j() from public,anon,authenticated;
grant execute on function public.emettre_rappels_abonnements_partenaires_5j() to service_role;


-- Stage only: no direct client access, no payment RPC, no financial lifecycle trigger.
revoke all on public.partner_subscriptions,public.partner_subscription_payments from public,anon,authenticated;
