\set ON_ERROR_STOP on
create role anon nologin;
create role authenticated nologin;
create role service_role nologin bypassrls;
create table public.pharmacies(id uuid primary key);
create table public.profiles(id uuid primary key);
insert into public.pharmacies values ('10000000-0000-4000-8000-000000000001'),('10000000-0000-4000-8000-000000000002');
insert into public.profiles values ('20000000-0000-4000-8000-000000000001');
\ir ../../supabase/qualification/naxa_dsf_registry.sql
do $$ begin
 if exists(select 1 from pg_class where relname in ('naxa_dsf_credentials','naxa_dsf_preparations','naxa_dsf_page_versions') and not relrowsecurity)
 or has_table_privilege('anon','public.naxa_dsf_credentials','select')
 or has_table_privilege('authenticated','public.naxa_dsf_preparations','select')
 or has_table_privilege('authenticated','public.naxa_dsf_page_versions','insert')
 or has_table_privilege('service_role','public.naxa_dsf_page_versions','update')
 or has_table_privilege('service_role','public.naxa_dsf_preparations','delete')
 then raise exception 'DSF_ACL';end if;
end $$;
set role service_role;
do $$
declare office uuid:='10000000-0000-4000-8000-000000000001'; other uuid:='10000000-0000-4000-8000-000000000002'; actor uuid:='20000000-0000-4000-8000-000000000001'; prep uuid; rejected boolean;
begin
 insert into public.naxa_dsf_credentials(pharmacie_id,sealed,updated_by) values(office,'v1.'||repeat('a',100),actor);
 insert into public.naxa_dsf_preparations(pharmacie_id,exercise,declaration_type,actor_id,summary) values(office,2026,'dsf',actor,'{"status":"draft_review_required","official":false,"submitted":false}') returning id into prep;
 insert into public.naxa_dsf_page_versions(preparation_id,pharmacie_id,model_version,page_code,revision,actor_id,field_values,missing_fields) values(prep,office,2020,'note2',1,actor,'{}','["numerodIdent"]');
 rejected:=false;begin insert into public.naxa_dsf_page_versions(preparation_id,pharmacie_id,model_version,page_code,revision,actor_id,field_values,missing_fields,locally_reviewed) values(prep,office,2020,'note2',2,actor,'{}','["numerodIdent"]',true);exception when check_violation then rejected:=true;end;if not rejected then raise exception 'DSF_MISSING_REVIEW';end if;
 rejected:=false;begin insert into public.naxa_dsf_page_versions(preparation_id,pharmacie_id,model_version,page_code,revision,actor_id,field_values,missing_fields) values(prep,other,2020,'note2',2,actor,'{}','[]');exception when foreign_key_violation then rejected:=true;end;if not rejected then raise exception 'DSF_SCOPE';end if;
 rejected:=false;begin insert into public.naxa_dsf_page_versions(preparation_id,pharmacie_id,model_version,page_code,revision,actor_id,field_values,missing_fields) values(prep,office,2020,'note2',1,actor,'{}','[]');exception when unique_violation then rejected:=true;end;if not rejected then raise exception 'DSF_REVISION';end if;
 insert into public.naxa_dsf_page_versions(preparation_id,pharmacie_id,model_version,page_code,revision,actor_id,field_values,missing_fields) values(prep,office,2020,'note2',2,actor,'{"numerodIdent":"SYNTHETIC"}','[]');
 insert into public.naxa_dsf_page_versions(preparation_id,pharmacie_id,model_version,page_code,revision,actor_id,field_values,missing_fields,locally_reviewed) values(prep,office,2020,'note2',3,actor,'{"numerodIdent":"SYNTHETIC"}','[]',true);
 rejected:=false;begin insert into public.naxa_dsf_preparations(pharmacie_id,exercise,declaration_type,actor_id,summary) values(office,2026,'dsf',actor,'{"status":"draft_review_required","official":false,"submitted":true}');exception when check_violation then rejected:=true;end;if not rejected then raise exception 'DSF_FAKE_SUBMISSION';end if;
 if (select count(*) from public.naxa_dsf_page_versions where preparation_id=prep)<>3 then raise exception 'DSF_HISTORY';end if;
end $$;
reset role;
select 'NAXA_DSF_LOCAL_REGISTRY_LAB_PASS' as result;

-- Reproduce the relevant column/role contracts on disposable PostgreSQL, no real data.
create table public.compta_periodes(id uuid primary key,pharmacie_id uuid,date_debut date,date_fin date,statut text);
create table public.compta_controles_cloture(pharmacie_id uuid,periode_id uuid,controle_code text,statut text,reference_preuve text,motif text,controle_par uuid,controle_le timestamptz);
create table public.compta_ecriture(id uuid primary key,pharmacie_id uuid,date_ecriture date);
create table public.compta_plan_comptable(id uuid primary key,pharmacie_id uuid,code text,statut text);
create table public.compta_ligne(ecriture_id uuid,pharmacie_id uuid,compte_id uuid,debit_fcfa bigint,credit_fcfa bigint);
create table public.compta_evenement(pharmacie_id uuid,date_evenement timestamptz,statut text);
create function public.naxa_active_role_pharmacy() returns uuid language sql stable as $$select nullif(current_setting('lab.office',true),'')::uuid$$;
create function public.compta_scope_autorise(p uuid) returns boolean language sql stable as $$select p=public.naxa_active_role_pharmacy() and current_setting('lab.role',true)='comptable'$$;
create function public.compta_ecriture_autorisee(p uuid) returns boolean language sql stable as $$select public.compta_scope_autorise(p) and current_setting('lab.write',true)='yes'$$;
do $$declare t text;begin foreach t in array array['compta_periodes','compta_controles_cloture','compta_ecriture','compta_plan_comptable','compta_ligne','compta_evenement'] loop
 execute format('alter table public.%I enable row level security',t);
 execute format('grant select on public.%I to authenticated',t);
 execute format('create policy scoped on public.%I for select to authenticated using (public.compta_scope_autorise(pharmacie_id))',t);
end loop;end$$;
insert into public.compta_periodes values
 ('40000000-0000-4000-8000-000000000001','10000000-0000-4000-8000-000000000001','2026-01-01','2026-12-31','cloturee');
insert into public.compta_controles_cloture values
 ('10000000-0000-4000-8000-000000000001','40000000-0000-4000-8000-000000000001','a_nouveaux','valide','LAB-OPENING-REFERENCE',null,'20000000-0000-4000-8000-000000000001','2027-01-01T00:00:00Z'),
 ('10000000-0000-4000-8000-000000000002','40000000-0000-4000-8000-000000000001','stock','valide','OTHER-OFFICE',null,'20000000-0000-4000-8000-000000000001','2027-01-01T00:00:00Z');
insert into public.compta_ecriture values
 ('50000000-0000-4000-8000-000000000001','10000000-0000-4000-8000-000000000001','2026-06-01'),
 ('50000000-0000-4000-8000-000000000002','10000000-0000-4000-8000-000000000001','2025-06-01'),
 ('50000000-0000-4000-8000-000000000003','10000000-0000-4000-8000-000000000002','2026-06-01');
insert into public.compta_plan_comptable values
 ('60000000-0000-4000-8000-000000000001','10000000-0000-4000-8000-000000000001','A','valide'),
 ('60000000-0000-4000-8000-000000000002','10000000-0000-4000-8000-000000000001','B','valide');
insert into public.compta_ligne values
 ('50000000-0000-4000-8000-000000000001','10000000-0000-4000-8000-000000000001','60000000-0000-4000-8000-000000000001',9007199254740993,0),
 ('50000000-0000-4000-8000-000000000001','10000000-0000-4000-8000-000000000001','60000000-0000-4000-8000-000000000002',0,9007199254740993),
 ('50000000-0000-4000-8000-000000000002','10000000-0000-4000-8000-000000000001','60000000-0000-4000-8000-000000000001',5,0),
 ('50000000-0000-4000-8000-000000000002','10000000-0000-4000-8000-000000000001','60000000-0000-4000-8000-000000000002',0,5);
insert into public.compta_evenement values ('10000000-0000-4000-8000-000000000001','2025-12-31 23:00:00+00','erreur');
\ir ../../supabase/qualification/naxa_dsf_accounting_snapshot.sql
do $$begin
 if has_function_privilege('anon','public.naxa_dsf_accounting_snapshot(uuid,integer)','execute') or has_function_privilege('service_role','public.naxa_dsf_accounting_snapshot(uuid,integer)','execute') then raise exception 'DSF_SNAPSHOT_ACL';end if;
end$$;
set role authenticated;
set lab.office='10000000-0000-4000-8000-000000000001';
set lab.role='comptable';
set lab.write='yes';
do $$declare s jsonb;denied boolean;begin
 s:=public.naxa_dsf_accounting_snapshot('10000000-0000-4000-8000-000000000001',2026);
 if s#>>'{years,0,totalDebitFcfa}' is distinct from '9007199254740993' or s#>>'{years,0,entryCount}' is distinct from '1' or s#>>'{years,0,invalidEntries}' is distinct from '0' or s#>>'{years,1,totalDebitFcfa}' is distinct from '5' or s#>>'{years,2,entryCount}' is distinct from '0' or s#>>'{years,0,pendingEvents}' is distinct from '1' then raise exception 'DSF_SNAPSHOT_TOTALS';end if;
 if jsonb_array_length(s#>'{years,0,closureControls}')<>1 or s#>>'{years,0,closureControls,0,reference}' is distinct from 'LAB-OPENING-REFERENCE' or jsonb_array_length(s#>'{years,1,closureControls}')<>0 then raise exception 'DSF_CLOSURE_EVIDENCE_SCOPE';end if;
 denied:=false;begin perform public.naxa_dsf_accounting_snapshot('10000000-0000-4000-8000-000000000002',2026);exception when insufficient_privilege then denied:=true;end;if not denied then raise exception 'DSF_SNAPSHOT_SCOPE';end if;
 perform set_config('lab.write','no',true);
 denied:=false;begin perform public.naxa_dsf_accounting_snapshot('10000000-0000-4000-8000-000000000001',2026);exception when insufficient_privilege then denied:=true;end;if not denied then raise exception 'DSF_SNAPSHOT_DELEGATION';end if;
 perform set_config('lab.write','yes',true);perform set_config('lab.role','promoteur',true);
 denied:=false;begin perform public.naxa_dsf_accounting_snapshot('10000000-0000-4000-8000-000000000001',2026);exception when insufficient_privilege then denied:=true;end;if not denied then raise exception 'DSF_SNAPSHOT_PROMOTER';end if;
end$$;
reset role;
select 'NAXA_DSF_COMPARATIVE_SNAPSHOT_LAB_PASS' as result;

-- DSF prefill rules and immutable audit of user overrides.
\ir ../../supabase/qualification/naxa_dsf_prefill.sql
do $$begin
 if has_table_privilege('anon','public.naxa_dsf_prefill_rules','select') or has_table_privilege('authenticated','public.naxa_dsf_prefill_rules','insert') or has_table_privilege('service_role','public.naxa_dsf_prefill_rules','delete') or has_table_privilege('service_role','public.naxa_dsf_page_versions','update')
 then raise exception 'DSF_PREFILL_ACL';end if;
end$$;
set role service_role;
do $$declare office uuid:='10000000-0000-4000-8000-000000000001';actor uuid:='20000000-0000-4000-8000-000000000001';prep uuid;begin
 select id into prep from public.naxa_dsf_preparations where pharmacie_id=office and exercise=2026;
 insert into public.naxa_dsf_prefill_rules(pharmacie_id,declaration_type,model_version,page_code,field_path,rule,validated_by) values(office,'dsf',2020,'identity','numerodIdent','{"kind":"identity","value":"SYNTHETIC","evidence":"fixture"}',actor);
 insert into public.naxa_dsf_page_versions(preparation_id,pharmacie_id,model_version,page_code,revision,actor_id,field_values,missing_fields,prefill_trace,override_reason) values(prep,office,2020,'note2',4,actor,'{"numerodIdent":"CORRECTED"}','[]','{"numerodIdent":{"origin":"manual_override","value":"CORRECTED","proposal":{"value":"SYNTHETIC"},"reason":"fixture correction"}}','fixture correction');
 if not exists(select 1 from public.naxa_dsf_page_versions where preparation_id=prep and revision=4 and prefill_trace#>>'{numerodIdent,proposal,value}'='SYNTHETIC' and field_values->>'numerodIdent'='CORRECTED') then raise exception 'DSF_PREFILL_TRACE';end if;
end$$;
reset role;
select 'NAXA_DSF_PREFILL_OVERRIDE_LAB_PASS' as result;

-- Workbook qualification on disposable PostgreSQL: simulate the storage schema/ACL.
create schema storage;
create table storage.buckets(id text primary key,name text,public boolean,file_size_limit bigint,allowed_mime_types text[]);
create table storage.objects(id uuid primary key,bucket_id text);
alter table storage.objects enable row level security;
grant usage on schema storage to anon,authenticated,service_role;
grant select,insert on storage.objects to authenticated;
create policy lab_existing_permissive on storage.objects for all to authenticated using(true) with check(true);
\ir ../../supabase/qualification/naxa_dsf_workbooks.sql
\ir ../../supabase/qualification/naxa_dsf_arithmetic_guard.sql
\ir ../../supabase/qualification/naxa_dsf_portal_evidence.sql
insert into storage.objects values('70000000-0000-4000-8000-000000000001','naxa-dsf-workbooks'),('70000000-0000-4000-8000-000000000002','other');
set role authenticated;
do $$begin
 if (select count(*) from storage.objects)<>1 or exists(select 1 from storage.objects where bucket_id='naxa-dsf-workbooks') or has_table_privilege('authenticated','public.naxa_dsf_workbook_imports','select') then raise exception 'DSF_EXCEL_ACL';end if;
end$$;
reset role;
set role service_role;
do $$declare office uuid:='10000000-0000-4000-8000-000000000001';other uuid:='10000000-0000-4000-8000-000000000002';actor uuid:='20000000-0000-4000-8000-000000000001';item uuid;h text;rejected boolean;full_set jsonb;bad_item uuid;model text;
begin
 foreach model in array array['normal','smt'] loop
 item:=gen_random_uuid();bad_item:=gen_random_uuid();h:=repeat(case when model='normal' then 'a' else 'c' end,64);
 insert into public.naxa_dsf_workbook_imports(id,pharmacie_id,exercise,template_id,sha256,object_path,metadata,actor_id) values(item,office,2026,model,h,office::text||'/'||item::text||'/'||case when model='normal' then 'DSF_Normal_VEROUILLE-09-03-2021.xlsx' else 'DSF_SMT_VEROUILLE-09-03-2021.xlsx' end,jsonb_build_object('sha256',h,'official',false,'submitted',false,'structureChecked',true,'compared',true,'formulaDifferences',0,'cachedErrors',0,'arithmetic',jsonb_build_object('mismatch',0),'statementChecks',jsonb_build_object('mismatch',0),'reconciliation',jsonb_build_object('mismatch',0)),actor);
 rejected:=false;begin insert into public.naxa_dsf_annex_revisions(import_id,pharmacie_id,sha256,actor_id,revision,decisions) values(item,other,h,actor,1,'[]');exception when foreign_key_violation then rejected:=true;end;if not rejected then raise exception 'DSF_EXCEL_SCOPE';end if;
 insert into public.naxa_dsf_annex_revisions values(item,office,h,1,'[]',actor,now(),false);
 begin insert into public.naxa_dsf_annex_revisions values(item,office,h,1,'[]',actor,now(),false);raise exception 'STALE';exception when serialization_failure then null;end;
 begin insert into public.naxa_dsf_annex_revisions values(item,office,h,2,'[]',actor,now(),true);raise exception 'INCOMPLETE';exception when check_violation then null;end;
 full_set:=(select jsonb_agg(jsonb_build_object('name',n,'decision','applicable','evidence','LAB')) from unnest(case when model='normal' then array['Note 1 ','NOTE 2','NOTE 3A','NOTE 3B','NOTE  3C','CO1-NOTE 3C ','NOTE 3D ','NOTE 3E ','NOTE 3F ','NOTE 4 ','NOTE 5 ','NOTE 6 ','NOTE 7 ','NOTE 8 ','NOTE 9 ','NOTE 10 ','NOTE 11 ','NOTE 12 ','NOTE 13 ','NOTE 14   ','NOTE 15A  ','NOTE 15B ','NOTE 16A ','NOTE 17  ','C1-NOTE 17 ','NOTE 19 ','NOTE 20 ','NOTE 23','NOTE 24','NOTE 25','C1-NOTE 25','C2-NOTE 25','NOTE 26','NOTE 28','C1-NOTE 28','C2-NOTE 28','NOTE 29','NOTE 30','NOTE 31','NOTE 32','NOTE 33','NOTE 34','NOTES STAT SOCIALE ET ENVI','NOTE 16B','NOTE 16B BIS','NOTE 16C','NOTE 18','NOTE 27A','C1-NOTE 27A','NOTE 27B','NOTE 35','NOTES STAT A CARACTERE COMMERCI','NOTE 21','NOTE 22','CF1','CF1 BIS','CF1 TER','CF1 QUATER','CF2','CF2 BIS','CF2  TER'] else array['NOTE 1','NOTE 2','NOTE 3','NOTE 4','NOTE 5','NOTE 6','T1 IMMOBILISATIONS','T1 BIS AMORTISSEMENT','T1 TER AMORTISSEMENT (ARD)','T2 CESSION ET IMMOBILISATION','T3 IMMO FINANCIERE','T4 EXTRAIT BALANCE FOURNISSEURS','T5','T6','T7','T8','T9'] end) n);
 if jsonb_array_length(full_set)<>(case when model='normal' then 61 else 17 end) then raise exception 'DSF_TEMPLATE_ANNEX_COUNT';end if;
 insert into public.naxa_dsf_workbook_imports(id,pharmacie_id,exercise,template_id,sha256,object_path,metadata,actor_id)
 select bad_item,office,exercise,template_id,h,replace(object_path,item::text,bad_item::text),jsonb_set(metadata,'{arithmetic,mismatch}','1'),actor
 from public.naxa_dsf_workbook_imports where id=item;
 begin insert into public.naxa_dsf_annex_revisions values(bad_item,office,h,1,full_set,actor,now(),true);raise exception 'BAD_CACHE';exception when check_violation then if sqlerrm<>'DSF_WORKBOOK_REVIEW_REQUIRED' then raise; end if;end;
 full_set:=jsonb_set(full_set,'{0,amounts}','{"annex":"9","ledger":"10","difference":"0"}');
 begin insert into public.naxa_dsf_annex_revisions values(item,office,h,2,full_set,actor,now(),false);raise exception 'FALSE_DELTA';exception when check_violation then if sqlerrm<>'DSF_ANNEX_MISMATCH' then raise; end if;end;
 full_set:=jsonb_set(full_set,'{0,amounts,difference}','"-1"');
 begin insert into public.naxa_dsf_annex_revisions values(item,office,h,2,full_set,actor,now(),true);raise exception 'GAP';exception when check_violation then if sqlerrm<>'DSF_ANNEX_MISMATCH' then raise; end if;end;
 insert into public.naxa_dsf_annex_revisions values(item,office,h,2,full_set,actor,now(),false);
 insert into public.naxa_dsf_annex_revisions values(item,office,h,3,jsonb_set(full_set,'{0,amounts}','{"annex":"9","ledger":"9","difference":"0"}'),actor,now(),true);
 if not exists(select 1 from public.naxa_dsf_workbook_reviews where import_id=item) then raise exception 'NO_REVIEW';end if;
 begin insert into public.naxa_dsf_annex_revisions values(item,office,h,4,'[]',actor,now(),false);raise exception 'SEALED';exception when serialization_failure then null;end;
 if has_table_privilege('authenticated','public.naxa_dsf_annex_revisions','select') or has_table_privilege('service_role','public.naxa_dsf_annex_revisions','update') then raise exception 'ANNEX_ACL';end if;
 if has_table_privilege('service_role','public.naxa_dsf_workbook_imports','update') or has_table_privilege('service_role','public.naxa_dsf_workbook_reviews','delete') then raise exception 'DSF_EXCEL_MUTABILITY';end if;
 begin insert into public.naxa_dsf_portal_evidence values(bad_item,office,h,1,repeat('d',64),actor,now());raise exception 'UNREVIEWED';exception when foreign_key_violation then null;end;
 begin insert into public.naxa_dsf_portal_evidence values(item,other,h,1,repeat('d',64),actor,now());raise exception 'CROSS';exception when foreign_key_violation then null;end;
 begin insert into public.naxa_dsf_portal_evidence values(item,office,h,1,h,actor,now());raise exception 'WRONG_FILE';exception when check_violation then null;end;
 insert into public.naxa_dsf_portal_evidence values(item,office,h,1,repeat('d',64),actor,now());
 begin insert into public.naxa_dsf_portal_evidence values(item,office,h,1,repeat('b',64),actor,now());raise exception 'STALE';exception when serialization_failure then null;end;
 insert into public.naxa_dsf_portal_evidence values(item,office,h,2,repeat('b',64),actor,now());
 if (select count(*) from public.naxa_dsf_portal_evidence where import_id=item)<>2 or has_table_privilege('anon','public.naxa_dsf_portal_evidence','select') or has_table_privilege('authenticated','public.naxa_dsf_portal_evidence','insert') or has_table_privilege('service_role','public.naxa_dsf_portal_evidence','update') then raise exception 'EVIDENCE_ACL';end if;
 raise notice 'NAXA_DSF_MANUAL_PORTAL_%_SYNTHETIC_PASS',upper(model);
 end loop;
end$$;
reset role;
select 'NAXA_DSF_EXCEL_PRIVATE_REGISTRY_LAB_PASS' as result;
