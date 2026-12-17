-- Replay candidate only. Not an automatic migration.
-- This is a deny gate, not a signal detector. Do not promote independently:
-- the trusted refresh flow and private resource policies must call it.
-- No Supabase Auth table is changed. No JWT or refresh token is stored.
begin;

create schema naxa_iam_guard;
revoke all on schema naxa_iam_guard from public, anon, authenticated, service_role;
grant usage on schema naxa_iam_guard to authenticated, service_role;

create table naxa_iam_guard.revoked_session (
  session_id uuid primary key,
  user_id uuid not null,
  revoked_at timestamptz not null default pg_catalog.now()
);
alter table naxa_iam_guard.revoked_session enable row level security;
revoke all on naxa_iam_guard.revoked_session from public, anon, authenticated, service_role;

-- An authenticated caller can test only its own signed session claim.
-- Intended as a restrictive policy predicate, never as a replacement for tenant policy.
create function naxa_iam_guard.current_session_allowed()
returns boolean
language sql stable security definer
set search_path = pg_catalog
as $$
  select case
    when auth.uid() is null
      or coalesce(auth.jwt()->>'session_id', '') !~* '^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}$'
    then false
    else exists (
      select 1 from auth.sessions as s
      where s.id = (auth.jwt()->>'session_id')::uuid
        and s.user_id = auth.uid()
        and (s.not_after is null or s.not_after > pg_catalog.now())
        and not exists (
          select 1 from naxa_iam_guard.revoked_session as r
          where r.session_id = s.id
        )
    )
  end;
$$;
revoke all on function naxa_iam_guard.current_session_allowed() from public, anon, authenticated, service_role;
grant execute on function naxa_iam_guard.current_session_allowed() to authenticated;

-- Service only. Called after attribution from a trusted server signal, never
-- from a client-provided user/session pair. First revocation remains immutable.
create function naxa_iam_guard.revoke_session(p_user_id uuid, p_session_id uuid)
returns boolean
language plpgsql security definer
set search_path = pg_catalog
as $$
begin
  if p_user_id is null or p_session_id is null then return false; end if;
  if exists (select 1 from naxa_iam_guard.revoked_session as r
             where r.session_id = p_session_id and r.user_id = p_user_id) then
    return true;
  end if;
  insert into naxa_iam_guard.revoked_session(session_id, user_id)
  select s.id, s.user_id from auth.sessions as s
    where s.id = p_session_id and s.user_id = p_user_id
  on conflict (session_id) do nothing;
  return exists (select 1 from naxa_iam_guard.revoked_session as r
                 where r.session_id = p_session_id and r.user_id = p_user_id);
end;
$$;
revoke all on function naxa_iam_guard.revoke_session(uuid,uuid) from public, anon, authenticated, service_role;
grant execute on function naxa_iam_guard.revoke_session(uuid,uuid) to service_role;

commit;
