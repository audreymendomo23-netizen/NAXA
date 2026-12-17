-- Replay candidate only. Run after naxa_iam_revocation_guard_candidate.sql.
-- The refresh broker must HMAC the refresh token on the server, before
-- the token leaves the trusted boundary, and bind it to verified claims.
-- The provider code is accepted only from a trusted server observing GoTrue.
begin;

create table naxa_iam_guard.refresh_binding (
  fingerprint text primary key check (fingerprint ~ '^[0-9a-f]{64}$'),
  session_id uuid not null,
  user_id uuid not null,
  registered_at timestamptz not null default pg_catalog.now()
);
alter table naxa_iam_guard.refresh_binding enable row level security;
revoke all on naxa_iam_guard.refresh_binding from public, anon, authenticated, service_role;

create function public.naxa_iam_record_refresh_binding(p_fingerprint text,p_user_id uuid,p_session_id uuid)
returns boolean language plpgsql security definer set search_path=pg_catalog as $$
begin
  if p_fingerprint is null or p_fingerprint !~ '^[0-9a-f]{64}$'
     or p_user_id is null or p_session_id is null then return false; end if;
  -- Same lock as the signal handler so binding and revocation are ordered.
  perform pg_catalog.pg_advisory_xact_lock(pg_catalog.hashtextextended(p_session_id::text, 23120));
  if exists(select 1 from naxa_iam_guard.revoked_session where session_id=p_session_id)
    then return false; end if;
  insert into naxa_iam_guard.refresh_binding(fingerprint,user_id,session_id)
  select p_fingerprint,s.user_id,s.id from auth.sessions s
  where s.id=p_session_id and s.user_id=p_user_id
    and (s.not_after is null or s.not_after>pg_catalog.now())
  on conflict (fingerprint) do nothing;
  return exists(select 1 from naxa_iam_guard.refresh_binding
    where fingerprint=p_fingerprint and session_id=p_session_id and user_id=p_user_id);
end $$;

create function public.naxa_iam_accept_refresh_reuse_signal(p_fingerprint text,p_provider_code text)
returns boolean language plpgsql security definer set search_path=pg_catalog as $$
declare v_binding naxa_iam_guard.refresh_binding%rowtype;
begin
  if p_provider_code is distinct from 'refresh_token_already_used'
     or p_fingerprint is null or p_fingerprint !~ '^[0-9a-f]{64}$' then return false; end if;
  select * into v_binding from naxa_iam_guard.refresh_binding where fingerprint=p_fingerprint;
  if not found then return false; end if;
  perform pg_catalog.pg_advisory_xact_lock(pg_catalog.hashtextextended(v_binding.session_id::text, 23120));
  return naxa_iam_guard.revoke_session(v_binding.user_id,v_binding.session_id);
end $$;

revoke all on function public.naxa_iam_record_refresh_binding(text,uuid,uuid),
  public.naxa_iam_accept_refresh_reuse_signal(text,text) from public,anon,authenticated,service_role;
grant execute on function public.naxa_iam_record_refresh_binding(text,uuid,uuid),
  public.naxa_iam_accept_refresh_reuse_signal(text,text) to service_role;

-- Restrictive checks compose with existing permissions; they grant no access.
-- Keep service-role routes and signed URL lifetimes as a separate release gate.
create policy naxa_priv_exam_results_session_guard on public.exam_results
as restrictive for all to authenticated
using (naxa_iam_guard.current_session_allowed())
with check (naxa_iam_guard.current_session_allowed());
create policy naxa_priv_exam_result_files_session_guard on public.exam_result_files
as restrictive for all to authenticated
using (naxa_iam_guard.current_session_allowed())
with check (naxa_iam_guard.current_session_allowed());
create policy naxa_priv_storage_session_guard on storage.objects
as restrictive for all to authenticated
using (bucket_id not in ('exam-results','naxa-dsf-workbooks','naxa-institutional-archives')
  or naxa_iam_guard.current_session_allowed())
with check (bucket_id not in ('exam-results','naxa-dsf-workbooks','naxa-institutional-archives')
  or naxa_iam_guard.current_session_allowed());
-- Narrow, invoker-only bridge for native bearer routes. No user or session argument.
create function public.naxa_iam_current_session_allowed()
returns boolean language sql stable security invoker set search_path=pg_catalog as $check$
  select naxa_iam_guard.current_session_allowed();
$check$;
revoke all on function public.naxa_iam_current_session_allowed() from public,anon,authenticated,service_role;
grant execute on function public.naxa_iam_current_session_allowed() to authenticated;
commit;
