-- Only a user-reported fingerprint, never proof of acceptance by the DGI.
begin;
create table public.naxa_dsf_portal_evidence (
 import_id uuid not null references public.naxa_dsf_workbook_reviews(import_id) on delete restrict,
 pharmacie_id uuid not null,
 sha256 text not null,
 revision integer not null check(revision>0),
 receipt_sha256 text not null check(receipt_sha256 ~ '^[0-9a-f]{64}$' and receipt_sha256<>sha256),
 actor_id uuid not null references public.profiles(id) on delete restrict,
 recorded_at timestamptz not null default now(),
 primary key(import_id,revision),
 foreign key(import_id,pharmacie_id,sha256) references public.naxa_dsf_workbook_imports(id,pharmacie_id,sha256) on delete restrict
);
alter table public.naxa_dsf_portal_evidence enable row level security;
revoke all on public.naxa_dsf_portal_evidence from public,anon,authenticated,service_role;
grant select,insert on public.naxa_dsf_portal_evidence to service_role;
create function public.naxa_dsf_portal_revision_guard() returns trigger
language plpgsql security invoker set search_path='' as $guard$
begin
 if new.revision<>coalesce((select max(revision) from public.naxa_dsf_portal_evidence where import_id=new.import_id),0)+1
 then raise exception 'DSF_PORTAL_CONFLICT' using errcode='40001';end if;
 return new;
end $guard$;
revoke all on function public.naxa_dsf_portal_revision_guard() from public,anon,authenticated,service_role;
create trigger naxa_dsf_portal_check before insert on public.naxa_dsf_portal_evidence
for each row execute function public.naxa_dsf_portal_revision_guard();
commit;
