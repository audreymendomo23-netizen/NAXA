-- CANDIDAT DE QUALIFICATION, PAS UNE MIGRATION PRODUCTION.
-- Registre interne à raccorder aux provisionneurs et au garde d'accès avant mise en service.
-- Ne contient ni code provisoire en clair, ni mot de passe, ni autorisation métier.
begin;
create schema naxa_iam_internal;
revoke all on schema naxa_iam_internal from public, anon, authenticated;
grant usage on schema naxa_iam_internal to service_role;

create table naxa_iam_internal.aliases (
  alias text primary key check (alias ~ '^[a-z0-9][a-z0-9._-]{2,29}$'),
  account_id uuid not null,
  state text not null check (state in ('reserved','active','retired')),
  created_at timestamptz not null default clock_timestamp()
);
create table naxa_iam_internal.challenges (
  id uuid primary key,
  account_id uuid not null unique,
  initial_alias text not null references naxa_iam_internal.aliases(alias),
  revision bigint not null default 0 check (revision >= 0),
  state text not null default 'issued' check (state in ('issued','setup','applying','completed','locked')),
  attempts integer not null default 0 check (attempts between 0 and 5),
  code_digest text check (code_digest ~ '^[a-f0-9]{64}$'),
  code_expires_at timestamptz not null,
  invitation_expires_at timestamptz not null,
  grant_digest text check (grant_digest ~ '^[a-f0-9]{64}$'),
  grant_expires_at timestamptz,
  personal_alias text references naxa_iam_internal.aliases(alias),
  check (code_expires_at <= invitation_expires_at),
  check ((state = 'issued') = (code_digest is not null)),
  check ((state = 'setup' and grant_digest is not null and grant_expires_at is not null)
    or (state <> 'setup' and grant_digest is null and grant_expires_at is null)),
  check (grant_expires_at is null or grant_expires_at <= invitation_expires_at),
  check ((state in ('applying','completed')) = (personal_alias is not null))
);
alter table naxa_iam_internal.aliases enable row level security;
alter table naxa_iam_internal.challenges enable row level security;
revoke all on all tables in schema naxa_iam_internal from public, anon, authenticated;
grant select, insert, update on naxa_iam_internal.aliases, naxa_iam_internal.challenges to service_role;

-- The server supplies only digests. Compare-and-swap is performed in the database;
-- concurrent/stale requests cannot consume the same challenge or increment a stale revision.
create function naxa_iam_internal.exchange_code(
  p_id uuid, p_revision bigint, p_code_digest text, p_grant_digest text
) returns text language plpgsql security invoker set search_path = pg_catalog as $$
declare
  c naxa_iam_internal.challenges%rowtype;
  t timestamptz;
begin
  select * into c from naxa_iam_internal.challenges where id=p_id for update;
  if not found then return 'denied'; end if;
  t := clock_timestamp();
  if p_revision is null or c.revision<>p_revision or c.state<>'issued' or c.attempts>=5
    or t>=c.code_expires_at or t>=c.invitation_expires_at then return 'denied'; end if;
  if p_code_digest is null or p_code_digest<>c.code_digest then
    update naxa_iam_internal.challenges set revision=revision+1, attempts=attempts+1,
      state=case when attempts+1>=5 then 'locked' else 'issued' end,
      code_digest=case when attempts+1>=5 then null else code_digest end
      where id=p_id;
    return 'denied';
  end if;
  if p_grant_digest is null or p_grant_digest !~ '^[a-f0-9]{64}$' then
    raise exception 'Invalid server grant';
  end if;
  update naxa_iam_internal.challenges set revision=revision+1, attempts=attempts+1,
    state='setup', code_digest=null, grant_digest=p_grant_digest,
    grant_expires_at=least(invitation_expires_at,t+interval '5 minutes') where id=p_id;
  return 'setup';
end;
$$;

-- Only reserves the operation and alias. It MUST NOT confer a Supabase session or
-- business permissions. Existing-account provisioning, alias backfill and hooks
-- across profiles/support_agents must be qualified before this candidate is installed.
create function naxa_iam_internal.claim_setup(
  p_id uuid, p_revision bigint, p_grant_digest text, p_alias text
) returns text language plpgsql security invoker set search_path = pg_catalog as $$
declare
  c naxa_iam_internal.challenges%rowtype;
  reserved_id uuid;
  t timestamptz;
begin
  if p_alias is null or p_alias !~ '^[a-z0-9][a-z0-9._-]{2,29}$' then return 'denied'; end if;
  select * into c from naxa_iam_internal.challenges where id=p_id for update;
  if not found then return 'denied'; end if;
  t := clock_timestamp();
  if p_revision is null or c.revision<>p_revision or c.state<>'setup' or p_grant_digest is null
    or c.grant_digest<>p_grant_digest or t>=c.grant_expires_at or t>=c.invitation_expires_at then
    return 'denied'; end if;
  if p_alias=c.initial_alias then
    select account_id into reserved_id from naxa_iam_internal.aliases
      where alias=p_alias and state='reserved' for update;
    if reserved_id is distinct from c.account_id then return 'denied'; end if;
  else
    insert into naxa_iam_internal.aliases(alias,account_id,state)
      values (p_alias,c.account_id,'reserved') on conflict(alias) do nothing;
    if not found then return 'alias_unavailable'; end if;
  end if;
  update naxa_iam_internal.challenges set revision=revision+1,state='applying',
    personal_alias=p_alias,grant_digest=null,grant_expires_at=null where id=p_id;
  return 'applying';
end;
$$;
revoke all on function naxa_iam_internal.exchange_code(uuid,bigint,text,text),
  naxa_iam_internal.claim_setup(uuid,bigint,text,text) from public, anon, authenticated;
grant execute on function naxa_iam_internal.exchange_code(uuid,bigint,text,text),
  naxa_iam_internal.claim_setup(uuid,bigint,text,text) to service_role;
commit;
