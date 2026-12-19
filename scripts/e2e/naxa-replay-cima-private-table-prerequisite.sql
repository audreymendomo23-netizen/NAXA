-- QA only. Exact bounded schema DDL from ledger 20261112004214 plus exact ADD COLUMN
-- statements from 20261112004310/20261112004332; no batch, no workers, no rows.
begin;
create table if not exists private.medicaments_cima_bdpm_jobs (
  cis text primary key,
  nom text not null,
  forme text,
  substances_actives text,
  statut text not null default 'a_traiter'
    check (statut in ('a_traiter','en_cours','a_reessayer','correspondance_forte','a_verifier','sans_correspondance','echec')),
  request_id bigint,
  tentatives integer not null default 0,
  prochaine_tentative timestamptz not null default now(),
  score numeric(5,4),
  nregistro text,
  nom_cima text,
  forme_cima text,
  dosage_cima text,
  substance_cima text,
  image_boite_url text,
  image_forme_url text,
  donnees_cima jsonb,
  erreur text,
  traite_le timestamptz,
  updated_at timestamptz not null default now()
);

create index if not exists medicaments_cima_bdpm_jobs_statut_idx
  on private.medicaments_cima_bdpm_jobs(statut, prochaine_tentative);

create index if not exists medicaments_cima_bdpm_jobs_request_idx
  on private.medicaments_cima_bdpm_jobs(request_id) where request_id is not null;

alter table private.medicaments_cima_bdpm_jobs enable row level security;

revoke all on private.medicaments_cima_bdpm_jobs from anon, authenticated;

alter table private.medicaments_cima_bdpm_jobs add column if not exists terme_recherche text;
alter table private.medicaments_cima_bdpm_jobs add column if not exists dose_concordante boolean;
do $verify$
declare t oid:='private.medicaments_cima_bdpm_jobs'::regclass; c jsonb; m jsonb;
begin
 select jsonb_agg(jsonb_build_object('attname',a.attname,'format_type',format_type(a.atttypid,a.atttypmod),'attnotnull',a.attnotnull,'default_expr',pg_get_expr(d.adbin,d.adrelid)) order by a.attnum) into c
 from pg_attribute a left join pg_attrdef d on d.adrelid=a.attrelid and d.adnum=a.attnum where a.attrelid=t and a.attnum>0 and not a.attisdropped;
 select jsonb_build_object('rls',relrowsecurity,'acl',relacl::text,'columns',jsonb_array_length(c),
  'constraints',(select jsonb_agg(jsonb_build_object('name',conname,'ddl',pg_get_constraintdef(oid,true)) order by conname) from pg_constraint where conrelid=t),
  'indexes',(select jsonb_agg(jsonb_build_object('name',ci.relname,'primary',i.indisprimary,'ddl',pg_get_indexdef(i.indexrelid)) order by ci.relname) from pg_index i join pg_class ci on ci.oid=i.indexrelid where i.indrelid=t),
  'policy_count',(select count(*) from pg_policy where polrelid=t),
  'trigger_count',(select count(*) from pg_trigger where tgrelid=t and not tgisinternal)) into m from pg_class where oid=t;
 if c is distinct from $columns$[{"attname":"cis","format_type":"text","attnotnull":true,"default_expr":null},{"attname":"nom","format_type":"text","attnotnull":true,"default_expr":null},{"attname":"forme","format_type":"text","attnotnull":false,"default_expr":null},{"attname":"substances_actives","format_type":"text","attnotnull":false,"default_expr":null},{"attname":"statut","format_type":"text","attnotnull":true,"default_expr":"'a_traiter'::text"},{"attname":"request_id","format_type":"bigint","attnotnull":false,"default_expr":null},{"attname":"tentatives","format_type":"integer","attnotnull":true,"default_expr":"0"},{"attname":"prochaine_tentative","format_type":"timestamp with time zone","attnotnull":true,"default_expr":"now()"},{"attname":"score","format_type":"numeric(5,4)","attnotnull":false,"default_expr":null},{"attname":"nregistro","format_type":"text","attnotnull":false,"default_expr":null},{"attname":"nom_cima","format_type":"text","attnotnull":false,"default_expr":null},{"attname":"forme_cima","format_type":"text","attnotnull":false,"default_expr":null},{"attname":"dosage_cima","format_type":"text","attnotnull":false,"default_expr":null},{"attname":"substance_cima","format_type":"text","attnotnull":false,"default_expr":null},{"attname":"image_boite_url","format_type":"text","attnotnull":false,"default_expr":null},{"attname":"image_forme_url","format_type":"text","attnotnull":false,"default_expr":null},{"attname":"donnees_cima","format_type":"jsonb","attnotnull":false,"default_expr":null},{"attname":"erreur","format_type":"text","attnotnull":false,"default_expr":null},{"attname":"traite_le","format_type":"timestamp with time zone","attnotnull":false,"default_expr":null},{"attname":"updated_at","format_type":"timestamp with time zone","attnotnull":true,"default_expr":"now()"},{"attname":"terme_recherche","format_type":"text","attnotnull":false,"default_expr":null},{"attname":"dose_concordante","format_type":"boolean","attnotnull":false,"default_expr":null}]$columns$::jsonb
  or m is distinct from $metadata${"acl":"{postgres=arwdDxtm/postgres}","rls":true,"columns":22,"indexes":[{"ddl":"CREATE UNIQUE INDEX medicaments_cima_bdpm_jobs_pkey ON private.medicaments_cima_bdpm_jobs USING btree (cis)","name":"medicaments_cima_bdpm_jobs_pkey","primary":true},{"ddl":"CREATE INDEX medicaments_cima_bdpm_jobs_request_idx ON private.medicaments_cima_bdpm_jobs USING btree (request_id) WHERE (request_id IS NOT NULL)","name":"medicaments_cima_bdpm_jobs_request_idx","primary":false},{"ddl":"CREATE INDEX medicaments_cima_bdpm_jobs_statut_idx ON private.medicaments_cima_bdpm_jobs USING btree (statut, prochaine_tentative)","name":"medicaments_cima_bdpm_jobs_statut_idx","primary":false}],"constraints":[{"ddl":"PRIMARY KEY (cis)","name":"medicaments_cima_bdpm_jobs_pkey"},{"ddl":"CHECK (statut = ANY (ARRAY['a_traiter'::text, 'en_cours'::text, 'a_reessayer'::text, 'correspondance_forte'::text, 'a_verifier'::text, 'sans_correspondance'::text, 'echec'::text]))","name":"medicaments_cima_bdpm_jobs_statut_check"}],"policy_count":0,"trigger_count":0}$metadata$::jsonb then
   raise exception 'CIMA protected schema differs from expected deployed metadata';
 end if;
 if exists(select 1 from private.medicaments_cima_bdpm_jobs) then raise exception 'CIMA QA relation must stay empty'; end if;
end
$verify$;
commit;
