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

-- Same synthetic lab: direct inserts cannot bypass the guarded contract.
do $$ begin
 if has_table_privilege('service_role','public.naxa_fiscal_sale_drafts','insert') or
    has_table_privilege('service_role','public.naxa_fiscal_dossier_versions','insert') or
    has_function_privilege('authenticated','public.naxa_fiscal_restore_draft_batch(uuid,jsonb)','execute') or
    has_function_privilege('anon','public.naxa_fiscal_restore_draft_batch(uuid,jsonb)','execute')
 then raise exception 'FISCAL_RESTORE_ACL'; end if;
end $$;
set role service_role;
do $$
declare org uuid:='10000000-0000-4000-8000-000000000001'; other uuid:='10000000-0000-4000-8000-000000000002'; sale uuid:='30000000-0000-4000-8000-000000000001'; new_sale uuid:='30000000-0000-4000-8000-000000000002'; rollback_sale uuid:='30000000-0000-4000-8000-000000000003'; d jsonb:='{"status":"draft_review_required","numberAssigned":false,"dgiCertified":false,"grossXaf":1000}'; e jsonb; n jsonb; roll jsonb; result jsonb; rejected boolean;
begin
 e:=jsonb_build_object('venteId',sale,'dossierRevision',2,'sourceSha256',repeat('a',64),'draft',d);
 n:=e||jsonb_build_object('venteId',new_sale);
 roll:=e||jsonb_build_object('venteId',rollback_sale);
 result:=public.naxa_fiscal_restore_draft_batch(org,jsonb_build_array(e,n));
 if result->>'inserted'<>'1' or result->>'unchanged'<>'1' or result->'officialFiscalCompliance' is distinct from 'false'::jsonb then raise exception 'restore result'; end if;
 result:=public.naxa_fiscal_restore_draft_batch(org,jsonb_build_array(e,n));
 if result->>'inserted'<>'0' or result->>'unchanged'<>'2' then raise exception 'restore retry'; end if;
 rejected:=false;
 begin perform public.naxa_fiscal_restore_draft_batch(org,jsonb_build_array(roll,e||jsonb_build_object('sourceSha256',repeat('b',64)))); exception when others then rejected:=sqlerrm='FISCAL_SOURCE_CONFLICT'; end;
 if not rejected or exists(select 1 from public.naxa_fiscal_sale_drafts where pharmacie_id=org and vente_id=rollback_sale) then raise exception 'atomic rollback'; end if;
 rejected:=false;
 begin perform public.naxa_fiscal_restore_draft_batch(org,jsonb_build_array(roll,roll)); exception when others then rejected:=sqlerrm='FISCAL_DUPLICATE_BATCH_SALE'; end;
 if not rejected or exists(select 1 from public.naxa_fiscal_sale_drafts where pharmacie_id=org and vente_id=rollback_sale) then raise exception 'duplicate rollback'; end if;
 rejected:=false;
 begin perform public.naxa_fiscal_restore_draft_batch(other,jsonb_build_array(e)); exception when others then rejected:=sqlerrm='FISCAL_DOSSIER_MISSING'; end;
 if not rejected then raise exception 'restore cross org'; end if;
 rejected:=false;
 begin perform public.naxa_fiscal_restore_draft_batch(org,jsonb_build_array(roll||jsonb_build_object('pharmacieId',other))); exception when others then rejected:=sqlerrm='FISCAL_INVALID_BATCH_ENTRY'; end;
 if not rejected then raise exception 'foreign org field'; end if;
 rejected:=false;
 begin perform public.naxa_fiscal_restore_draft_batch(org,jsonb_build_array(roll||jsonb_build_object('draft',d-'dgiCertified'))); exception when others then rejected:=sqlerrm='FISCAL_INVALID_DRAFT'; end;
 if not rejected then raise exception 'missing certification flag'; end if;
end $$;
reset role;
select 'NAXA_FISCAL_DRAFT_RESTORE_LAB_PASS' as result;
