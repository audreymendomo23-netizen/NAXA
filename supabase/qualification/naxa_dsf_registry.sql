-- Isolated qualification candidate, not an applied migration.
begin;
create table public.naxa_dsf_credentials (
 pharmacie_id uuid primary key references public.pharmacies(id) on delete restrict,
 sealed text not null check(length(sealed) between 80 and 17000 and sealed like 'v1.%'),
 updated_by uuid not null references public.profiles(id) on delete restrict,
 updated_at timestamptz not null default now()
);
create table public.naxa_dsf_preparations (
 id uuid primary key default gen_random_uuid(),
 pharmacie_id uuid not null references public.pharmacies(id) on delete restrict,
 exercise integer not null check(exercise between 2000 and 2100),
 declaration_type text not null check(declaration_type in ('dsf','dsfstp','obnlpda')),
 actor_id uuid not null references public.profiles(id) on delete restrict,
 summary jsonb not null check(jsonb_typeof(summary)='object' and octet_length(summary::text)<=16384 and summary->>'status' is not distinct from 'draft_review_required' and summary->'official' is not distinct from 'false'::jsonb and summary->'submitted' is not distinct from 'false'::jsonb),
 created_at timestamptz not null default now()
);
create index naxa_dsf_preparations_scope on public.naxa_dsf_preparations(pharmacie_id,exercise,created_at desc);
alter table public.naxa_dsf_credentials enable row level security;
alter table public.naxa_dsf_preparations enable row level security;
revoke all on public.naxa_dsf_credentials,public.naxa_dsf_preparations from public,anon,authenticated,service_role;
grant select,insert,update,delete on public.naxa_dsf_credentials to service_role;
grant select,insert on public.naxa_dsf_preparations to service_role;
-- Immutable local page revisions. Scope cannot be changed by an insert.
alter table public.naxa_dsf_preparations add unique(id,pharmacie_id);
create table public.naxa_dsf_page_versions (
 preparation_id uuid not null,
 pharmacie_id uuid not null,
 model_version integer not null,
 page_code text not null check(page_code ~ '^[A-Za-z0-9_-]{1,128}
 revision integer not null check(revision>0),
 actor_id uuid not null references public.profiles(id) on delete restrict,
 field_values jsonb not null check(jsonb_typeof(field_values)='object' and octet_length(field_values::text)<=131072),
 missing_fields jsonb not null check(jsonb_typeof(missing_fields)='array'),
 locally_reviewed boolean not null default false check(not locally_reviewed or jsonb_array_length(missing_fields)=0),
 created_at timestamptz not null default now(),
 primary key(preparation_id,model_version,page_code,revision),
 foreign key(preparation_id,pharmacie_id) references public.naxa_dsf_preparations(id,pharmacie_id) on delete restrict
);
alter table public.naxa_dsf_page_versions enable row level security;
revoke all on public.naxa_dsf_page_versions from public,anon,authenticated,service_role;
grant select,insert on public.naxa_dsf_page_versions to service_role;
commit;
),
 revision integer not null check(revision>0),
 actor_id uuid not null references public.profiles(id) on delete restrict,
 field_values jsonb not null check(jsonb_typeof(field_values)='object' and octet_length(field_values::text)<=131072),
 missing_fields jsonb not null check(jsonb_typeof(missing_fields)='array'),
 locally_reviewed boolean not null default false check(not locally_reviewed or jsonb_array_length(missing_fields)=0),
 created_at timestamptz not null default now(),
 primary key(preparation_id,model_version,page_code,revision),
 foreign key(preparation_id,pharmacie_id) references public.naxa_dsf_preparations(id,pharmacie_id) on delete restrict
);
alter table public.naxa_dsf_page_versions enable row level security;
revoke all on public.naxa_dsf_page_versions from public,anon,authenticated,service_role;
grant select,insert on public.naxa_dsf_page_versions to service_role;
commit;
