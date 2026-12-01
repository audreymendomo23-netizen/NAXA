-- Candidate isolated in the B00 laboratory, NOT a production migration.
-- Inspired by Jobly's persistent device revocation and Loyable's atomic claim.
begin;
create schema naxa_b00_lab;
revoke all on schema naxa_b00_lab from public, anon, authenticated;
grant usage on schema naxa_b00_lab to authenticated, service_role;
create table naxa_b00_lab.families (
  session_id uuid primary key,
  user_id uuid not null references auth.users(id) on delete cascade,
  revoked_at timestamptz
);
create table naxa_b00_lab.refresh_history (
  token_hash text primary key check (token_hash ~ '^[0-9a-f]{64}$'),
  session_id uuid not null references naxa_b00_lab.families(session_id) on delete cascade,
  expires_at timestamptz not null,
  consumed_at timestamptz
);
create unique index one_active_refresh_per_family on naxa_b00_lab.refresh_history(session_id) where consumed_at is null;
alter table naxa_b00_lab.families enable row level security;
alter table naxa_b00_lab.refresh_history enable row level security;
revoke all on all tables in schema naxa_b00_lab from public,anon,authenticated;
grant select,insert,update on all tables in schema naxa_b00_lab to service_role;

-- The gateway passes hashes of opaque *application* refresh tokens, never
-- the Supabase refresh token. A consumed token is retained until expiry so
-- a later replay can identify and invalidate the entire family.
create function naxa_b00_lab.claim_refresh(p_hash text,p_next_hash text)
returns text language plpgsql security invoker set search_path=pg_catalog,naxa_b00_lab as $$
declare sid uuid; family naxa_b00_lab.families%rowtype; token naxa_b00_lab.refresh_history%rowtype;
begin
  if p_hash is null or p_next_hash is null or p_hash !~ '^[0-9a-f]{64}$' or p_next_hash !~ '^[0-9a-f]{64}$' or p_hash=p_next_hash then return 'DENIED'; end if;
  select session_id into sid from naxa_b00_lab.refresh_history where token_hash=p_hash;
  if not found then return 'DENIED'; end if;
  select * into family from naxa_b00_lab.families where session_id=sid for update;
  if not found or family.revoked_at is not null then return 'REVOKED'; end if;
  select * into token from naxa_b00_lab.refresh_history where token_hash=p_hash;
  if not found then return 'DENIED'; end if;
  if token.consumed_at is not null then
    -- A duplicate concurrent request is rejected, not granted a second token.
    -- After the grace period a consumed-token replay terminates this family.
    if token.consumed_at > clock_timestamp()-interval '10 seconds' then return 'CONFLICT'; end if;
    update naxa_b00_lab.families set revoked_at=clock_timestamp() where session_id=sid;
    return 'REVOKED';
  end if;
  if token.expires_at <= clock_timestamp() then return 'EXPIRED'; end if;
  update naxa_b00_lab.refresh_history set consumed_at=clock_timestamp() where token_hash=p_hash;
  insert into naxa_b00_lab.refresh_history(token_hash,session_id,expires_at) values(p_next_hash,sid,token.expires_at);
  return 'ROTATED';
end $$;
revoke all on function naxa_b00_lab.claim_refresh(text,text) from public,anon,authenticated;
grant execute on function naxa_b00_lab.claim_refresh(text,text) to service_role;

-- Narrow, read-only SECURITY DEFINER in non-exposed schema: JWT identity
-- comes from PostgREST's verified claims, not an arbitrary caller parameter.
create function naxa_b00_lab.session_allowed()
returns boolean language sql stable security definer set search_path=pg_catalog,naxa_b00_lab as $$
  select auth.uid() is not null and exists (
    select 1 from naxa_b00_lab.families f join auth.sessions s on s.id=f.session_id and s.user_id=f.user_id
    where f.user_id=auth.uid() and f.session_id::text=auth.jwt()->>'session_id'
      and f.revoked_at is null and (s.not_after is null or s.not_after>now())
  )
$$;
revoke all on function naxa_b00_lab.session_allowed() from public,anon,authenticated;
grant execute on function naxa_b00_lab.session_allowed() to authenticated;

-- Synthetic protected data only. Existing NAXA tables/RPC/Storage untouched.
create table public.naxa_b00_lab_probe(id integer primary key, owner_id uuid not null references auth.users(id));
alter table public.naxa_b00_lab_probe enable row level security;
revoke all on public.naxa_b00_lab_probe from public,anon,authenticated;
grant select on public.naxa_b00_lab_probe to authenticated;
create policy own_probe on public.naxa_b00_lab_probe for select to authenticated using (owner_id=(select auth.uid()));
create policy active_family on public.naxa_b00_lab_probe as restrictive for select to authenticated using ((select naxa_b00_lab.session_allowed()));
commit;
notify pgrst,'reload schema';
