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
create function public.naxa_dsf_annex_guard() returns trigger language plpgsql security definer set search_path='' as $guard$
declare names text[];
begin
 select case when template_id='normal' then array['Note 1 ','NOTE 2','NOTE 3A','NOTE 3B','NOTE  3C','CO1-NOTE 3C ','NOTE 3D ','NOTE 3E ','NOTE 3F ','NOTE 4 ','NOTE 5 ','NOTE 6 ','NOTE 7 ','NOTE 8 ','NOTE 9 ','NOTE 10 ','NOTE 11 ','NOTE 12 ','NOTE 13 ','NOTE 14   ','NOTE 15A  ','NOTE 15B ','NOTE 16A ','NOTE 17  ','C1-NOTE 17 ','NOTE 19 ','NOTE 20 ','NOTE 23','NOTE 24','NOTE 25','C1-NOTE 25','C2-NOTE 25','NOTE 26','NOTE 28','C1-NOTE 28','C2-NOTE 28','NOTE 29','NOTE 30','NOTE 31','NOTE 32','NOTE 33','NOTE 34','NOTES STAT SOCIALE ET ENVI','NOTE 16B','NOTE 16B BIS','NOTE 16C','NOTE 18','NOTE 27A','C1-NOTE 27A','NOTE 27B','NOTE 35','NOTES STAT A CARACTERE COMMERCI','NOTE 21','NOTE 22','CF1','CF1 BIS','CF1 TER','CF1 QUATER','CF2','CF2 BIS','CF2  TER'] else array['NOTE 1','NOTE 2','NOTE 3','NOTE 4','NOTE 5','NOTE 6','T1 IMMOBILISATIONS','T1 BIS AMORTISSEMENT','T1 TER AMORTISSEMENT (ARD)','T2 CESSION ET IMMOBILISATION','T3 IMMO FINANCIERE','T4 EXTRAIT BALANCE FOURNISSEURS','T5','T6','T7','T8','T9'] end into names
 from public.naxa_dsf_workbook_imports where id=new.import_id and pharmacie_id=new.pharmacie_id and sha256=new.sha256;
 if names is null then raise exception 'DSF_ANNEX_SCOPE' using errcode='23503';end if;
 if (select count(distinct entry->>'name') from jsonb_array_elements(new.decisions) entry
  where entry->>'name'=any(names) and entry->>'decision' in ('applicable','excluded')
  and jsonb_typeof(entry->'evidence')='string' and length(btrim(entry->>'evidence')) between 3 and 300)<>jsonb_array_length(new.decisions)
 then raise exception 'DSF_ANNEX_INVALID' using errcode='23514';end if;
 if new.revision<>coalesce((select max(revision) from public.naxa_dsf_annex_revisions where import_id=new.import_id),0)+1
 or exists(select 1 from public.naxa_dsf_workbook_reviews where import_id=new.import_id)
 then raise exception 'DSF_ANNEX_CONFLICT' using errcode='40001';end if;
 if new.sealed then
  if not exists(select 1 from public.naxa_dsf_workbook_imports i where i.id=new.import_id and i.pharmacie_id=new.pharmacie_id and i.sha256=new.sha256
   and jsonb_array_length(new.decisions)=cardinality(names)
   and i.metadata->>'compared'='true' and i.metadata->>'formulaDifferences'='0' and i.metadata->>'cachedErrors'='0')
  then raise exception 'DSF_ANNEX_INCOMPLETE' using errcode='23514';end if;
  insert into public.naxa_dsf_workbook_reviews(import_id,pharmacie_id,sha256,reviewed_by) values(new.import_id,new.pharmacie_id,new.sha256,new.actor_id);
 end if;
 return new;
end$guard$;
revoke all on function public.naxa_dsf_annex_guard() from public,anon,authenticated,service_role;
create trigger naxa_dsf_annex_check before insert on public.naxa_dsf_annex_revisions for each row execute function public.naxa_dsf_annex_guard();
commit;
