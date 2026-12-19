-- From read-only Replay-2 pg_get_functiondef(private.is_admin()), with matching ACL.
begin;
CREATE OR REPLACE FUNCTION private.is_admin()
 RETURNS boolean
 LANGUAGE sql
 STABLE SECURITY DEFINER
 SET search_path TO ''
AS $function$
  select exists (
    select 1
    from public.profiles p
    where p.id = auth.uid()
      and p.actif is true
      and private.naxa_business_function(p.id) = 'admin'
  )
$function$;
revoke all on function private.is_admin() from public,anon,authenticated,service_role;
grant execute on function private.is_admin() to authenticated,service_role;
commit;
