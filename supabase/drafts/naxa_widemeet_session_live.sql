-- Candidate only; never apply to NAXA production without approval and qualification.
begin;
create function public.naxa_widemeet_session_live(p_user uuid,p_session uuid)
returns boolean language sql stable security definer set search_path=pg_catalog,auth as $$
 select exists(select 1 from auth.sessions s where s.user_id=p_user and s.id=p_session and s.aal::text='aal2' and (s.not_after is null or s.not_after>now()))
$$;
revoke all on function public.naxa_widemeet_session_live(uuid,uuid) from public,anon,authenticated;
grant execute on function public.naxa_widemeet_session_live(uuid,uuid) to service_role;
commit;
