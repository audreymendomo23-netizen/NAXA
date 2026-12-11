-- Targeted reconciliation phase A: source 20261104140000 and 20261211062000.
-- Production currently lacks these additive credit structures. No RPC is installed,
-- no existing role function is replaced, no data is migrated, no existing bucket is changed.
-- Run once under the controlled release procedure, not as a normal replay migration.
begin;
set local lock_timeout = '5s';
set local statement_timeout = '30s';
do $guard$
begin
  if to_regclass('private.native_patient_credit_requests') is not null
     or exists(select 1 from storage.buckets where id='credit-marketplace-justificatifs')
     or exists(select 1 from information_schema.columns where table_schema='public' and table_name='client_credit_requests' and column_name='origine')
     or exists(select 1 from public.client_credit_requests) then
    raise exception 'Phase A prerequisites changed: reconcile before applying';
  end if;
end;
$guard$;
alter table public.client_credit_requests
  add column if not exists origine text not null default 'caisse',
  add column if not exists telephone_demande text,
  add column if not exists date_remboursement date,
  add column if not exists justificatif_path text,
  add column if not exists panier_items jsonb,
  add column if not exists reservation_id uuid references public.reservations(id) on delete restrict;

alter table public.reservations
  add column if not exists credit_request_id uuid references public.client_credit_requests(id) on delete restrict,
  add column if not exists stock_decremented boolean not null default true,
  add column if not exists stock_restored boolean not null default false,
  add column if not exists consumed_by_vente_id uuid,
  add column if not exists consumed_at timestamptz,
  add column if not exists preparation_statut text,
  add column if not exists preparation_demarre_le timestamptz,
  add column if not exists prete_au_retrait_le timestamptz;

create unique index if not exists reservations_credit_request_unique
  on public.reservations(credit_request_id) where credit_request_id is not null;
create unique index if not exists client_credit_requests_reservation_unique
  on public.client_credit_requests(reservation_id) where reservation_id is not null;
create index if not exists client_credit_marketplace_pending_idx
  on public.client_credit_requests(client_id,pharmacie_id,statut,created_at desc);

alter table public.client_credit_requests drop constraint if exists client_credit_requests_origine_check;
alter table public.client_credit_requests add constraint client_credit_requests_origine_check
  check (origine in ('caisse','marketplace'));

insert into storage.buckets(id,name,public,file_size_limit,allowed_mime_types)
values ('credit-marketplace-justificatifs','credit-marketplace-justificatifs',false,10485760,
        array['application/pdf','image/jpeg','image/png','image/webp'])
on conflict(id) do update set public=false,file_size_limit=excluded.file_size_limit,
  allowed_mime_types=excluded.allowed_mime_types;

drop policy if exists credit_marketplace_proof_insert_own on storage.objects;
create policy credit_marketplace_proof_insert_own on storage.objects
for insert to authenticated with check (
  bucket_id='credit-marketplace-justificatifs'
  and (storage.foldername(name))[1]=(select auth.uid())::text
);
drop policy if exists credit_marketplace_proof_read_own on storage.objects;
create policy credit_marketplace_proof_read_own on storage.objects
for select to authenticated using (
  bucket_id='credit-marketplace-justificatifs'
  and (storage.foldername(name))[1]=(select auth.uid())::text
);
drop policy if exists credit_marketplace_proof_delete_own on storage.objects;
create policy credit_marketplace_proof_delete_own on storage.objects
for delete to authenticated using (
  bucket_id='credit-marketplace-justificatifs'
  and (storage.foldername(name))[1]=(select auth.uid())::text
);

-- Native Patient credit: preserve the existing Marketplace decision and stock engine.
-- A request is identified by the exact private proof path, not by mutable cart state.
create table private.native_patient_credit_requests (
  client_id uuid not null references auth.users(id) on delete cascade,
  proof_path text not null,
  pharmacie_id uuid not null,
  payload_digest text,
  result_id uuid,
  abandoned boolean not null default false,
  created_at timestamptz not null default now(),
  primary key (client_id, proof_path),
  check (not abandoned or result_id is null)
);
alter table private.native_patient_credit_requests enable row level security;
revoke all on private.native_patient_credit_requests from public, anon, authenticated;


commit;
