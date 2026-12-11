-- Atomic reconciliation: preserve legacy resolver semantics, move internal call sites out of public RPC.
set local lock_timeout='5s';
set local statement_timeout='60s';
do $reconcile$
declare f record; old_definition text; n integer; occurrences integer; rewritten integer:=0; expected text;
begin
  select pg_get_functiondef('public.naxa_business_function(uuid)'::regprocedure) into old_definition;
  if md5(old_definition)<>'82b9e78859a4110c7bb7f6ed0da6e97f' then raise exception 'Resolver changed; re-audit required'; end if;
  if to_regprocedure('private.naxa_business_function_legacy_internal(uuid)') is not null then raise exception 'Internal resolver already exists'; end if;
  select count(*) into n from pg_proc p join pg_namespace ns on ns.oid=p.pronamespace where ns.nspname in ('public','private') and p.prosrc like '%public.naxa_business_function(%';
  select count(*) into occurrences from pg_proc p join pg_namespace ns on ns.oid=p.pronamespace cross join lateral regexp_matches(p.prosrc,'public\.naxa_business_function\([^)]*\)','g') m where ns.nspname in ('public','private');
  if n<>89 or occurrences<>127 or exists(select 1 from pg_proc p join pg_namespace ns on ns.oid=p.pronamespace where ns.nspname in ('public','private') and p.prosrc like '%public.naxa_business_function(%' and (not p.prosecdef or pg_get_userbyid(p.proowner)<>'postgres' or p.prokind<>'f')) then raise exception 'Unexpected internal caller inventory'; end if;
  if exists(select 1 from pg_depend where refobjid='public.naxa_business_function(uuid)'::regprocedure) then raise exception 'Unexpected direct dependency'; end if;
  execute replace(old_definition,'FUNCTION public.naxa_business_function(','FUNCTION private.naxa_business_function_legacy_internal(');
  execute 'revoke all on function private.naxa_business_function_legacy_internal(uuid) from public,anon,authenticated,service_role';
  for f in select p.oid,pg_get_functiondef(p.oid) definition from pg_proc p join pg_namespace ns on ns.oid=p.pronamespace where ns.nspname in ('public','private') and p.prosrc like '%public.naxa_business_function(%' loop
    execute replace(f.definition,'public.naxa_business_function(','private.naxa_business_function_legacy_internal(');
    rewritten:=rewritten+1;
  end loop;
  if rewritten<>89 then raise exception 'Unexpected rewrite count'; end if;
end $reconcile$;
create or replace function public.naxa_business_function(p_profile uuid default auth.uid())
returns text language sql stable security definer set search_path=''
as $function$
  select case when p_profile is not null and p_profile=(select auth.uid())
    then private.naxa_business_function_legacy_internal(p_profile) else null end
$function$;
revoke all on function public.naxa_business_function(uuid) from public,anon;
grant execute on function public.naxa_business_function(uuid) to authenticated,service_role;
do $verify$
declare r record; other_id uuid; expected text; checked integer:=0;
begin
  if has_function_privilege('authenticated','private.naxa_business_function_legacy_internal(uuid)','EXECUTE') or has_function_privilege('anon','private.naxa_business_function_legacy_internal(uuid)','EXECUTE') or has_function_privilege('anon','public.naxa_business_function(uuid)','EXECUTE') then raise exception 'Resolver ACL regression'; end if;
  for r in select id from public.profiles loop
    expected:=private.naxa_business_function_legacy_internal(r.id);
    perform set_config('request.jwt.claim.sub',r.id::text,true);
    if public.naxa_business_function() is distinct from expected or public.naxa_business_function(r.id) is distinct from expected then raise exception 'Self scope regression'; end if;
    select id into other_id from public.profiles where id<>r.id limit 1;
    if other_id is not null and public.naxa_business_function(other_id) is not null then raise exception 'Cross profile scope regression'; end if;
    checked:=checked+1;
  end loop;
  perform set_config('request.jwt.claim.sub','',true);
  if checked=0 then raise exception 'No profiles to verify'; end if;
  if public.naxa_business_function(gen_random_uuid()) is not null then raise exception 'Unauthenticated lookup regression'; end if;
end $verify$;
