-- Isolated candidate after naxa_dsf_registry.sql and naxa_dsf_accounting_snapshot.sql.
begin;
create table public.naxa_dsf_prefill_rules (
 pharmacie_id uuid not null references public.pharmacies(id) on delete restrict,
 declaration_type text not null check(declaration_type in ('dsf','dsfstp','obnlpda')),
 model_version integer not null,
 page_code text not null,
 field_path text not null check(length(field_path) between 1 and 200),
 rule_id uuid not null unique default gen_random_uuid(),
 rule jsonb not null check(jsonb_typeof(rule)='object' and octet_length(rule::text)<=8192),
 validated_by uuid not null references public.profiles(id) on delete restrict,
 validated_at timestamptz not null default now(),
 primary key(pharmacie_id,declaration_type,model_version,page_code,field_path)
);
alter table public.naxa_dsf_prefill_rules enable row level security;
revoke all on public.naxa_dsf_prefill_rules from public,anon,authenticated,service_role;
grant select,insert,update on public.naxa_dsf_prefill_rules to service_role;
alter table public.naxa_dsf_page_versions add column prefill_trace jsonb not null default '{}'::jsonb
 check(jsonb_typeof(prefill_trace)='object' and octet_length(prefill_trace::text)<=1048576),
 add column override_reason text not null default '' check(length(override_reason)<=1000);
commit;
