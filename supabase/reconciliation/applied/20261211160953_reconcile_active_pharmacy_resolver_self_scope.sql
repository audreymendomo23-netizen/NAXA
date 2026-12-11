set local lock_timeout='5s';
set local statement_timeout='60s';
do $reconcile$
declare f record; old_definition text; n integer; rewritten integer:=0;
begin
 select pg_get_functiondef('public.naxa_active_role_pharmacy(uuid)'::regprocedure) into old_definition;
 if md5(old_definition)<>'57b47bde0ce68dbd789be30f0f7dae9c' or to_regprocedure('private.naxa_active_role_pharmacy_legacy_internal(uuid)') is not null then raise exception 'Active pharmacy resolver changed'; end if;
 select count(*) into n from pg_proc p join pg_namespace ns on ns.oid=p.pronamespace where ns.nspname in ('public','private') and p.prosrc like '%public.naxa_active_role_pharmacy(%';
 if n<>34 or exists(select 1 from pg_proc p join pg_namespace ns on ns.oid=p.pronamespace where ns.nspname in ('public','private') and p.prosrc like '%public.naxa_active_role_pharmacy(%' and (not p.prosecdef or pg_get_userbyid(p.proowner)<>'postgres' or p.prokind<>'f')) then raise exception 'Unexpected callers'; end if;
 if exists(select 1 from pg_depend where refobjid='public.naxa_active_role_pharmacy(uuid)'::regprocedure) then raise exception 'Unexpected direct dependency'; end if;
 execute replace(old_definition,'FUNCTION public.naxa_active_role_pharmacy(','FUNCTION private.naxa_active_role_pharmacy_legacy_internal(');
 execute 'revoke all on function private.naxa_active_role_pharmacy_legacy_internal(uuid) from public,anon,authenticated,service_role';
 for f in select p.oid,pg_get_functiondef(p.oid) definition from pg_proc p join pg_namespace ns on ns.oid=p.pronamespace where ns.nspname in ('public','private') and p.prosrc like '%public.naxa_active_role_pharmacy(%' loop
   execute replace(f.definition,'public.naxa_active_role_pharmacy(','private.naxa_active_role_pharmacy_legacy_internal(');
   rewritten:=rewritten+1;
 end loop;
 if rewritten<>34 then raise exception 'Unexpected rewrite count'; end if;
end $reconcile$;
create or replace function public.naxa_active_role_pharmacy(p_profile uuid default auth.uid())
returns uuid language sql stable security definer set search_path=''
as $function$
 select case when p_profile is not null and p_profile=(select auth.uid()) then private.naxa_active_role_pharmacy_legacy_internal(p_profile) else null end
$function$;
revoke all on function public.naxa_active_role_pharmacy(uuid) from public,anon;
grant execute on function public.naxa_active_role_pharmacy(uuid) to authenticated,service_role;
do $verify$
declare r record; other_id uuid; expected uuid; checked integer:=0;
begin
 if has_function_privilege('authenticated','private.naxa_active_role_pharmacy_legacy_internal(uuid)','EXECUTE') or has_function_privilege('anon','private.naxa_active_role_pharmacy_legacy_internal(uuid)','EXECUTE') then raise exception 'Raw resolver ACL regression'; end if;
 for r in select id from public.profiles loop
   expected:=private.naxa_active_role_pharmacy_legacy_internal(r.id);
   perform set_config('request.jwt.claim.sub',r.id::text,true);
   if public.naxa_active_role_pharmacy() is distinct from expected or public.naxa_active_role_pharmacy(r.id) is distinct from expected then raise exception 'Self pharmacy regression'; end if;
   select id into other_id from public.profiles where id<>r.id limit 1;
   if other_id is not null and public.naxa_active_role_pharmacy(other_id) is not null then raise exception 'Cross pharmacy disclosure'; end if;
   checked:=checked+1;
 end loop;
 perform set_config('request.jwt.claim.sub','',true);
 if checked=0 or public.naxa_active_role_pharmacy(gen_random_uuid()) is not null then raise exception 'Missing scope validation'; end if;
end $verify$;
