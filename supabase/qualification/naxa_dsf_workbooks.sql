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
create table public.naxa_dsf_annex_revisions(
 import_id uuid not null, pharmacie_id uuid not null, sha256 text not null,
 revision integer not null check(revision>0), decisions jsonb not null
 check(jsonb_typeof(decisions)='array' and jsonb_array_length(decisions)<=61 and octet_length(decisions::text)<=98304),
 actor_id uuid not null references public.profiles(id), created_at timestamptz not null default now(),
 sealed boolean not null default false, primary key(import_id,revision),
 foreign key(import_id,pharmacie_id,sha256) references public.naxa_dsf_workbook_imports(id,pharmacie_id,sha256)
);
alter table public.naxa_dsf_annex_revisions enable row level security;
revoke all on public.naxa_dsf_annex_revisions from public,anon,authenticated,service_role;
grant select,insert on public.naxa_dsf_annex_revisions to service_role;
revoke insert on public.naxa_dsf_workbook_reviews from service_role;
create function public.naxa_dsf_annex_guard() returns trigger language plpgsql security definer set search_path='' as $
begin
 if new.revision<>coalesce((select max(revision) from public.naxa_dsf_annex_revisions where import_id=new.import_id),0)+1
 or exists(select 1 from public.naxa_dsf_workbook_reviews where import_id=new.import_id)
 then raise exception 'DSF_ANNEX_CONFLICT' using errcode='40001';end if;
 if new.sealed then
  if not exists(select 1 from public.naxa_dsf_workbook_imports i where i.id=new.import_id and i.pharmacie_id=new.pharmacie_id and i.sha256=new.sha256
   and jsonb_array_length(new.decisions)=case when i.template_id='normal' then 61 else 17 end
   and i.metadata->>'compared'='true' and i.metadata->>'formulaDifferences'='0' and i.metadata->>'cachedErrors'='0')
  then raise exception 'DSF_ANNEX_INCOMPLETE' using errcode='23514';end if;
  insert into public.naxa_dsf_workbook_reviews(import_id,pharmacie_id,sha256,reviewed_by) values(new.import_id,new.pharmacie_id,new.sha256,new.actor_id);
 end if;
 return new;
end$;
revoke all on function public.naxa_dsf_annex_guard() from public,anon,authenticated,service_role;
create trigger naxa_dsf_annex_check before insert on public.naxa_dsf_annex_revisions for each row execute function public.naxa_dsf_annex_guard();
commit;
