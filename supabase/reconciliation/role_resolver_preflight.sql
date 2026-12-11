-- Read-only: identify role resolver dependencies, no patient records retrieved.
select n.nspname schema,p.proname name,pg_get_function_identity_arguments(p.oid) args,
  regexp_matches(p.prosrc,'public\.naxa_business_function\([^)]*\)','g') call
from pg_proc p join pg_namespace n on n.oid=p.pronamespace
where n.nspname in ('public','private') and p.prosrc like '%public.naxa_business_function(%'
order by schema,name,args;

select n.nspname schema,p.proname name,pg_get_function_identity_arguments(p.oid) args,
  p.prosecdef security_definer,has_function_privilege('anon',p.oid,'EXECUTE') anon_exec,
  has_function_privilege('authenticated',p.oid,'EXECUTE') auth_exec,
  md5(pg_get_functiondef(p.oid)) definition_hash
from pg_proc p join pg_namespace n on n.oid=p.pronamespace
where n.nspname in ('public','private') and p.proname in
 ('naxa_business_function','naxa_has_privilege','naxa_scope_allows','naxa_active_role_pharmacy',
  'naxa_can_manage_team_member','naxa_has_active_professional_assignment','naxa_select_active_role','is_admin')
order by schema,name,args;

select n.nspname schema,c.relname name,c.relrowsecurity rls,
  has_table_privilege('anon',c.oid,'SELECT,INSERT,UPDATE,DELETE') anon_access,
  has_table_privilege('authenticated',c.oid,'SELECT,INSERT,UPDATE,DELETE') auth_access
from pg_class c join pg_namespace n on n.oid=c.relnamespace
where n.nspname='private' and c.relname in ('native_patient_reservation_requests','native_patient_credit_requests');
