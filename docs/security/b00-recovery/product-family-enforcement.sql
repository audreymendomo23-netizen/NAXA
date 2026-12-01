-- CANDIDATE: separate activation, disposable stack only until all clients/RPCs are qualified.
-- No replacement of existing PostgREST hooks; fail if one exists.
begin;
do $$
begin
 if exists(select 1 from pg_db_role_setting s cross join lateral unnest(s.setconfig) c
 where (s.setrole=0 or s.setrole=(select oid from pg_roles where rolname='authenticator')) and c like 'pgrst.db_pre_request=%')
 or nullif(current_setting('pgrst.db_pre_request',true),'') is not null then
  raise exception 'Existing pre-request hook: manual composition required';
 end if;
end $$;
create function public.naxa_family_pre_request()
returns void language plpgsql security invoker set search_path=pg_catalog as $$
begin
 -- Keep privileged and public paths entirely outside the private-schema expression.
 if current_user='authenticated' then
   if not naxa_family.active() then
     raise sqlstate 'PT401' using message='NAXA_SESSION_REVOKED';
   end if;
 end if;
end $$;
revoke all on function public.naxa_family_pre_request() from public,anon,authenticated;
grant execute on function public.naxa_family_pre_request() to anon,authenticated,service_role;
alter role authenticator set pgrst.db_pre_request='public.naxa_family_pre_request';
-- Defense in depth for Storage, which does not use the PostgREST hook.
create policy naxa_b00_active_family on storage.objects as restrictive for all to authenticated
 using ((select naxa_family.active())) with check ((select naxa_family.active()));
-- Private-channel authorization; existing WebSocket subscriptions still need
-- explicit disconnect/revalidation, not established by this policy alone.
create policy naxa_b00_active_family on realtime.messages as restrictive for all to authenticated
 using ((select naxa_family.active())) with check ((select naxa_family.active()));
commit;
notify pgrst,'reload schema';
notify pgrst,'reload config';
