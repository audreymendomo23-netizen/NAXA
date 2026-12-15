-- Isolated qualification candidate: private immutable Excel imports, not official declarations.
begin;
insert into storage.buckets(id,name,public,file_size_limit,allowed_mime_types)
values('naxa-dsf-workbooks','naxa-dsf-workbooks',false,6291456,array['application/vnd.openxmlformats-officedocument.spreadsheetml.sheet']);
create policy naxa_dsf_workbook_objects_deny_direct on storage.objects as restrictive for all to anon,authenticated
using(bucket_id<>'naxa-dsf-workbooks') with check(bucket_id<>'naxa-dsf-workbooks');
create table public.naxa_dsf_workbook_imports(
 id uuid primary key,pharmacie_id uuid not null references public.pharmacies(id) on delete restrict,
 exercise integer not null check(exercise between 2000 and 2100),template_id text not null check(template_id in ('normal','smt')),
 sha256 text not null check(sha256 ~ '^[0-9a-f]{64}$'),
 object_path text not null unique,metadata jsonb not null check(jsonb_typeof(metadata)='object' and octet_length(metadata::text)<=16384 and metadata->>'sha256' is not distinct from sha256 and metadata->'official' is not distinct from 'false'::jsonb and metadata->'submitted' is not distinct from 'false'::jsonb and metadata->'structureChecked' is not distinct from 'true'::jsonb),
 actor_id uuid not null references public.profiles(id) on delete restrict,created_at timestamptz not null default now(),
 check(object_path=pharmacie_id::text||'/'||id::text||'/'||case when template_id='normal' then 'DSF_Normal_VEROUILLE-09-03-2021.xlsx' else 'DSF_SMT_VEROUILLE-09-03-2021.xlsx' end),
 unique(id,pharmacie_id,sha256)
);
create index naxa_dsf_workbook_scope on public.naxa_dsf_workbook_imports(pharmacie_id,created_at desc);
create table public.naxa_dsf_workbook_reviews(
 import_id uuid primary key,pharmacie_id uuid not null,sha256 text not null,
 reviewed_by uuid not null references public.profiles(id) on delete restrict,reviewed_at timestamptz not null default now(),
 foreign key(import_id,pharmacie_id,sha256) references public.naxa_dsf_workbook_imports(id,pharmacie_id,sha256) on delete restrict
);
alter table public.naxa_dsf_workbook_imports enable row level security;
alter table public.naxa_dsf_workbook_reviews enable row level security;
revoke all on public.naxa_dsf_workbook_imports,public.naxa_dsf_workbook_reviews from public,anon,authenticated,service_role;
grant select,insert on public.naxa_dsf_workbook_imports,public.naxa_dsf_workbook_reviews to service_role;
commit;
