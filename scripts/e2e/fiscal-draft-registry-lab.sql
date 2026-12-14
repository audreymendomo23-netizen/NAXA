\set ON_ERROR_STOP on
create role anon nologin;
create role authenticated nologin;
create role service_role nologin bypassrls;
\ir ../../supabase/qualification/naxa_fiscal_draft_registry.sql
do $$ begin
 if has_table_privilege('authenticated','public.naxa_fiscal_dossier_versions','select') or
 has_table_privilege('anon','public.naxa_fiscal_sale_drafts','insert') or
 has_table_privilege('service_role','public.naxa_fiscal_sale_drafts','update') or
 has_table_privilege('service_role','public.naxa_fiscal_dossier_versions','delete') or
 has_function_privilege('authenticated','public.naxa_fiscal_append_dossier(uuid,uuid,bigint,jsonb)','execute') then raise exception 'ACL'; end if;
end $$;
set role service_role;
do $$
declare org uuid:='10000000-0000-4000-8000-000000000001'; other uuid:='10000000-0000-4000-8000-000000000002'; actor uuid:='20000000-0000-4000-8000-000000000001'; sale uuid:='30000000-0000-4000-8000-000000000001'; d jsonb:='{"status":"draft_review_required","numberAssigned":false,"dgiCertified":false,"grossXaf":1000}'; rejected boolean;
begin
 if public.naxa_fiscal_append_dossier(org,actor,0,'{"status":"review_required"}')<>1 then raise exception 'revision'; end if;
 if public.naxa_fiscal_append_dossier(org,actor,1,'{"status":"human_review_required"}')<>2 then raise exception 'revision'; end if;
 rejected:=false; begin perform public.naxa_fiscal_append_dossier(org,actor,1,'{}'); exception when others then rejected:=sqlerrm='FISCAL_STALE_REVISION'; end; if not rejected then raise exception 'stale'; end if;
 if public.naxa_fiscal_register_draft(org,sale,2,repeat('a',64),d)<>'registered' then raise exception 'register'; end if;
 if public.naxa_fiscal_register_draft(org,sale,2,repeat('a',64),d)<>'already_registered' then raise exception 'retry'; end if;
 rejected:=false; begin perform public.naxa_fiscal_register_draft(org,sale,2,repeat('b',64),d); exception when others then rejected:=sqlerrm='FISCAL_SOURCE_CONFLICT'; end; if not rejected then raise exception 'conflict'; end if;
 rejected:=false; begin perform public.naxa_fiscal_register_draft(other,sale,2,repeat('a',64),d); exception when others then rejected:=sqlerrm='FISCAL_DOSSIER_MISSING'; end; if not rejected then raise exception 'cross org'; end if;
 rejected:=false; begin perform public.naxa_fiscal_register_draft(org,sale,2,repeat('a',64),d||'{"invoiceNumber":"FAKE"}'); exception when others then rejected:=sqlerrm='FISCAL_INVALID_DRAFT'; end; if not rejected then raise exception 'fake official'; end if;
end $$;
reset role;
select 'NAXA_FISCAL_DRAFT_REGISTRY_LAB_PASS' as result;
