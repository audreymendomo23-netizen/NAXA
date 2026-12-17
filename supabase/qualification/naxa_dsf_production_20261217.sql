-- NAXA+ DSF manual only. Apply only to the already compared production target.
-- Six Replay-qualified components, one transaction. No real dossier, no DGI call.
begin;
set local lock_timeout='1500ms';
set local statement_timeout='25s';
do $pre$
begin
 if current_database() <> 'postgres'
 or (select count(*) from pg_class c join pg_namespace n on n.oid=c.relnamespace where n.nspname='public' and c.relname in ('pharmacies','profiles','compta_ecriture','compta_ligne','compta_plan_comptable','compta_evenement','compta_periodes','compta_controles_cloture') and c.relrowsecurity) <> 8
 or to_regprocedure('public.naxa_active_role_pharmacy(uuid)') is null
 or to_regprocedure('public.compta_scope_autorise(uuid)') is null
 or to_regprocedure('public.compta_ecriture_autorisee(uuid)') is null
 or exists(select 1 from pg_class c join pg_namespace n on n.oid=c.relnamespace where n.nspname='public' and c.relname like 'naxa_dsf_%')
 or exists(select 1 from storage.buckets where id='naxa-dsf-workbooks')
 then raise exception 'NAXA_DSF_PRECONDITION_FAILED'; end if;
 if (select md5(pg_get_functiondef(to_regprocedure('public.naxa_active_role_pharmacy(uuid)')))) is distinct from 'fccfdf2d8cf6b74eae13f60323cd4ddf'
 or (select md5(pg_get_functiondef(to_regprocedure('public.compta_scope_autorise(uuid)')))) is distinct from 'c8b62a5ec88b10f5fe33003245e0ba83'
 or (select md5(pg_get_functiondef(to_regprocedure('public.compta_ecriture_autorisee(uuid)')))) is distinct from '224115edf902ee8dab376a60963520f6'
 then raise exception 'NAXA_DSF_SCOPE_DEFINITION_CHANGED'; end if;
end $pre$;

-- Isolated qualification candidate, not an applied migration.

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
 page_code text not null check(page_code ~ '^[A-Za-z0-9_-]{1,128}$'),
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


-- Isolated candidate after naxa_dsf_registry.sql and naxa_dsf_accounting_snapshot.sql.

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


-- Candidate: one consistent, user-RLS annual accounting snapshot.
-- No new financial rule, no privilege escalation, no source writes.

create function public.naxa_dsf_accounting_snapshot(p_pharmacie uuid,p_year integer)
returns jsonb language plpgsql stable security invoker set search_path='' as $fn$
declare result jsonb;
begin
 if p_year is null or p_year not between 2000 and 2100 then raise exception 'DSF_YEAR_INVALID' using errcode='22023';end if;
 if p_pharmacie is null or public.naxa_active_role_pharmacy() is distinct from p_pharmacie or public.compta_scope_autorise(p_pharmacie) is distinct from true or public.compta_ecriture_autorisee(p_pharmacie) is distinct from true then
  raise exception 'DSF_ACCOUNTING_ACCESS_DENIED' using errcode='42501';
 end if;
 with years as (select generate_series(p_year-2,p_year) as y),
 entries as materialized (
  select e.id,extract(year from e.date_ecriture)::integer as y
  from public.compta_ecriture e where e.pharmacie_id=p_pharmacie and e.date_ecriture>=make_date(p_year-2,1,1) and e.date_ecriture<make_date(p_year+1,1,1)
 ),
 lines as materialized (
  select e.y,e.id as entry_id,l.compte_id,l.debit_fcfa,l.credit_fcfa,a.code,a.statut
  from entries e join public.compta_ligne l on l.ecriture_id=e.id and l.pharmacie_id=p_pharmacie
  left join public.compta_plan_comptable a on a.id=l.compte_id and a.pharmacie_id=p_pharmacie
 ),
 entry_checks as (
  select e.y,e.id,count(l.entry_id) as n,coalesce(sum(l.debit_fcfa),0) as d,coalesce(sum(l.credit_fcfa),0) as c,
   count(*) filter(where l.entry_id is not null and (l.code is null or l.statut is distinct from 'valide' or l.debit_fcfa<0 or l.credit_fcfa<0 or (l.debit_fcfa>0)=(l.credit_fcfa>0))) as invalid
  from entries e left join lines l on l.entry_id=e.id group by e.y,e.id
 ),
 entry_totals as (
  select y,count(*) as n,sum(d) as d,sum(c) as c,count(*) filter(where n<2 or d<=0 or d<>c or invalid>0) as invalid from entry_checks group by y
 ),
 account_totals as (
  select y,compte_id,code,sum(debit_fcfa) as d,sum(credit_fcfa) as c from lines group by y,compte_id,code
 ),
 accounts as (
  select y,count(*) as n,jsonb_agg(jsonb_build_object('accountId',compte_id,'code',code,'debitFcfa',d::text,'creditFcfa',c::text) order by code,compte_id) as rows from account_totals group by y
 ),
 event_totals as (
  select extract(year from date_evenement at time zone 'Africa/Douala')::integer as y,count(*) filter(where statut is distinct from 'traite') as pending
  from public.compta_evenement where pharmacie_id=p_pharmacie and date_evenement>=make_timestamptz(p_year-2,1,1,0,0,0,'Africa/Douala') and date_evenement<make_timestamptz(p_year+1,1,1,0,0,0,'Africa/Douala') group by 1
 )
 select jsonb_build_object('pharmacy',p_pharmacie,'year',p_year,'years',jsonb_agg(jsonb_build_object(
  'year',y.y,'entryCount',coalesce(e.n,0),'invalidEntries',coalesce(e.invalid,0),'totalDebitFcfa',coalesce(e.d,0)::text,'totalCreditFcfa',coalesce(e.c,0)::text,'pendingEvents',coalesce(v.pending,0),
  'accounts',coalesce(a.rows,'[]'::jsonb),
  'closureControls',coalesce((select jsonb_agg(jsonb_build_object('periodId',p.id,'code',c.controle_code,'status',c.statut,'reference',c.reference_preuve,'reason',c.motif,'actor',c.controle_par,'checkedAt',c.controle_le) order by p.id,c.controle_code)
   from public.compta_periodes p join public.compta_controles_cloture c on c.periode_id=p.id and c.pharmacie_id=p.pharmacie_id
   where p.pharmacie_id=p_pharmacie and p.date_fin=make_date(y.y,12,31) and p.date_debut>=make_date(y.y,1,1) and p.statut='cloturee'),'[]'::jsonb),
  'periods',coalesce((select jsonb_agg(jsonb_build_object('id',p.id,'date_debut',p.date_debut,'date_fin',p.date_fin,'statut',p.statut) order by p.date_debut,p.id) from public.compta_periodes p where p.pharmacie_id=p_pharmacie and p.date_debut<=make_date(y.y,12,31) and p.date_fin>=make_date(y.y,1,1)),'[]'::jsonb)
 ) order by y.y desc)) into result
 from years y left join entry_totals e on e.y=y.y left join accounts a on a.y=y.y left join event_totals v on v.y=y.y;
 if octet_length(result::text)>2097152 then raise exception 'DSF_SNAPSHOT_TOO_LARGE' using errcode='54000';end if;
 return result;
end
$fn$;
revoke all on function public.naxa_dsf_accounting_snapshot(uuid,integer) from public,anon,authenticated,service_role;
grant execute on function public.naxa_dsf_accounting_snapshot(uuid,integer) to authenticated;
alter table public.naxa_dsf_preparations add column accounting_snapshot jsonb
 check(accounting_snapshot is null or (jsonb_typeof(accounting_snapshot)='object' and octet_length(accounting_snapshot::text)<=2097152));


-- Isolated qualification candidate: private immutable Excel imports, not official declarations.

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


-- Replay qualification after naxa_dsf_workbooks.sql. No existing rows rewritten.

create function public.naxa_dsf_arithmetic_guard() returns trigger
language plpgsql security invoker set search_path='' as $guard$
declare entry jsonb; pair jsonb;
begin
 if new.sealed and not exists(
  select 1 from public.naxa_dsf_workbook_imports i
  where i.id=new.import_id and i.pharmacie_id=new.pharmacie_id and i.sha256=new.sha256
    and i.metadata @> '{"arithmetic":{"mismatch":0},"statementChecks":{"mismatch":0},"reconciliation":{"mismatch":0}}'::jsonb
 ) then raise exception 'DSF_WORKBOOK_REVIEW_REQUIRED' using errcode='23514'; end if;
 for entry in select value from jsonb_array_elements(new.decisions) loop
  if not (entry ? 'amounts') then continue; end if;
  pair:=entry->'amounts';
  if entry->>'decision' is distinct from 'applicable'
    or jsonb_typeof(pair->'annex') is distinct from 'string'
    or jsonb_typeof(pair->'ledger') is distinct from 'string'
    or jsonb_typeof(pair->'difference') is distinct from 'string'
    or (pair->>'annex') !~ '^(0|-?[1-9][0-9]{0,14})$'
    or (pair->>'ledger') !~ '^(0|-?[1-9][0-9]{0,14})$'
  then raise exception 'DSF_ANNEX_INVALID' using errcode='23514'; end if;
  if pair->>'difference' is distinct from ((pair->>'annex')::bigint-(pair->>'ledger')::bigint)::text
     or (new.sealed and pair->>'difference'<>'0')
  then raise exception 'DSF_ANNEX_MISMATCH' using errcode='23514'; end if;
 end loop;
 return new;
end $guard$;
revoke all on function public.naxa_dsf_arithmetic_guard() from public,anon,authenticated,service_role;
create trigger naxa_dsf_amounts_check before insert on public.naxa_dsf_annex_revisions
for each row execute function public.naxa_dsf_arithmetic_guard();


-- Only a user-reported fingerprint, never proof of acceptance by the DGI.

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


do $post$
declare t regclass;
begin
 foreach t in array array['public.naxa_dsf_credentials'::regclass,'public.naxa_dsf_preparations'::regclass,'public.naxa_dsf_page_versions'::regclass,'public.naxa_dsf_prefill_rules'::regclass,'public.naxa_dsf_workbook_imports'::regclass,'public.naxa_dsf_workbook_reviews'::regclass,'public.naxa_dsf_annex_revisions'::regclass,'public.naxa_dsf_portal_evidence'::regclass] loop
  if not (select relrowsecurity from pg_class where oid=t)
  or has_table_privilege('anon',t,'select,insert,update,delete')
  or has_table_privilege('authenticated',t,'select,insert,update,delete')
  then raise exception 'NAXA_DSF_ACL_FAILED'; end if;
 end loop;
 if not exists(select 1 from storage.buckets where id='naxa-dsf-workbooks' and not public and file_size_limit=6291456)
 or not exists(select 1 from pg_policies where schemaname='storage' and tablename='objects' and policyname='naxa_dsf_workbook_objects_deny_direct' and permissive='RESTRICTIVE')
 or has_function_privilege('anon','public.naxa_dsf_accounting_snapshot(uuid,integer)','execute')
 or not has_function_privilege('authenticated','public.naxa_dsf_accounting_snapshot(uuid,integer)','execute')
 or (select prosecdef from pg_proc where oid='public.naxa_dsf_accounting_snapshot(uuid,integer)'::regprocedure)
 then raise exception 'NAXA_DSF_POSTCONDITION_FAILED'; end if;
end $post$;
commit;
