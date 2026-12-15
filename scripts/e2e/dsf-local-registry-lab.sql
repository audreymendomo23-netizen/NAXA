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
