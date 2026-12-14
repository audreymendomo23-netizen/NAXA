-- Qualification only. Apply after naxa_professional_activation_store.sql in an isolated database.
-- Pilot scope: newly provisioned Support agents. Existing client roots are never converted.
begin;
lock table public.profiles, public.support_agents in share row exclusive mode;

-- Reconcile the actual shared namespace before enabling any new issue path.
do $$
begin
  if exists (
    select lower(trim(username)) from (
      select id as account_id,username from public.profiles where username is not null
      union all select user_id,username from public.support_agents where username is not null
    ) as a group by lower(trim(username)) having count(distinct account_id)>1
  ) then raise exception 'Legacy alias collision; reconciliation required'; end if;
  if exists (
    select 1 from (
      select username from public.profiles where username is not null
      union all select username from public.support_agents where username is not null
    ) a where lower(trim(username)) !~ '^[a-z0-9][a-z0-9._-]{2,29}$'
  ) then raise exception 'Invalid legacy alias; reconciliation required'; end if;
end $$;

insert into naxa_iam_internal.aliases(alias,account_id,state)
select distinct lower(trim(username)),account_id,'active' from (
  select id as account_id,username from public.profiles where username is not null
  union all select user_id,username from public.support_agents where username is not null
) a
on conflict(alias) do nothing;

-- These triggers are internal, execute only as triggers and never return data.
-- They make the namespace atomic for both old and new writers, not just V2.
create function naxa_iam_internal.sync_alias()
returns trigger language plpgsql security definer set search_path='' as $$
declare
  old_alias text; new_alias text; old_id uuid; new_id uuid; owner_id uuid; alias_state text;
begin
  if tg_op<>'INSERT' then
    old_alias:=lower(trim(old.username));
    old_id:=case when tg_table_name='profiles' then (to_jsonb(old)->>'id')::uuid
      else (to_jsonb(old)->>'user_id')::uuid end;
  end if;
  if tg_op<>'DELETE' then
    new_alias:=lower(trim(new.username));
    new_id:=case when tg_table_name='profiles' then (to_jsonb(new)->>'id')::uuid
      else (to_jsonb(new)->>'user_id')::uuid end;
  end if;
  -- Legacy provisional client aliases derived from email can contain '+' or
  -- exceed the professional alias grammar. They cannot be used to log in by
  -- identifier; do not block client signup solely because of that placeholder.
  if new_alias is not null and new_alias !~ '^[a-z0-9][a-z0-9._-]{2,29}$' then
    if tg_table_name='profiles' then new_alias:=null;
    else raise exception 'Invalid alias'; end if;
  end if;
  if new_alias is not null then
    insert into naxa_iam_internal.aliases(alias,account_id,state)
      values(new_alias,new_id,'active') on conflict(alias) do nothing;
    select account_id,state into owner_id,alias_state from naxa_iam_internal.aliases
      where alias=new_alias for update;
    if owner_id is distinct from new_id or alias_state='retired' then raise exception 'Alias unavailable' using errcode='23505'; end if;
  end if;
  if old_alias is not null and (new_alias is distinct from old_alias or new_id is distinct from old_id) then
    update naxa_iam_internal.aliases set state='retired'
      where alias=old_alias and account_id=old_id;
  end if;
  if tg_op='DELETE' then return old; end if;
  return new;
end $$;
revoke all on function naxa_iam_internal.sync_alias() from public,anon,authenticated,service_role;
create trigger naxa_iam_profile_alias_sync after insert or update of username or delete on public.profiles
for each row execute function naxa_iam_internal.sync_alias();
create trigger naxa_iam_support_alias_sync after insert or update of username or delete on public.support_agents
for each row execute function naxa_iam_internal.sync_alias();

-- All public RPCs are SECURITY INVOKER, service-role only. They do not issue JWTs.
create function public.naxa_iam_alias_available(p_alias text)
returns boolean language sql stable security invoker set search_path='' as $$
  select coalesce(p_alias ~ '^[a-z0-9][a-z0-9._-]{2,29}$',false)
    and not exists(select 1 from naxa_iam_internal.aliases where alias=p_alias)
$$;
revoke all on function public.naxa_iam_alias_available(text) from public,anon,authenticated;
grant execute on function public.naxa_iam_alias_available(text) to service_role;

create function public.naxa_iam_support_issue(p_id uuid,p_account uuid,p_alias text,p_digest text)
returns boolean language plpgsql security invoker set search_path='' as $$
begin
  if p_digest is null or p_digest !~ '^[0-9a-f]{64}$' or p_alias is null then return false; end if;
  perform 1 from public.support_agents where user_id=p_account and lower(username)=p_alias
    and status='active' and must_change_password is true and consent_accepted_at is null for update;
  if not found then return false; end if;
  update naxa_iam_internal.aliases set state='reserved'
    where alias=p_alias and account_id=p_account and state='active';
  if not found then return false; end if;
  insert into naxa_iam_internal.challenges(id,account_id,initial_alias,code_digest,code_expires_at,invitation_expires_at)
    values(p_id,p_account,p_alias,p_digest,clock_timestamp()+interval '10 minutes',clock_timestamp()+interval '72 hours');
  return true;
end $$;
create function public.naxa_iam_support_find(p_alias text,p_challenge uuid)
returns jsonb language sql stable security invoker set search_path='' as $$
  select to_jsonb(c) from naxa_iam_internal.challenges c join public.support_agents a on a.user_id=c.account_id
  where a.status='active' and a.must_change_password is true and a.consent_accepted_at is null
    and ((p_alias is not null and p_challenge is null and c.initial_alias=p_alias)
      or (p_alias is null and p_challenge is not null and c.id=p_challenge))
$$;
create function public.naxa_iam_support_exchange(p_id uuid,p_revision bigint,p_digest text,p_grant text)
returns text language sql security invoker set search_path='' as $$
  select naxa_iam_internal.exchange_code(p_id,p_revision,p_digest,p_grant)
$$;
create function public.naxa_iam_support_claim(p_id uuid,p_revision bigint,p_grant text,p_alias text)
returns text language sql security invoker set search_path='' as $$
  select naxa_iam_internal.claim_setup(p_id,p_revision,p_grant,p_alias)
$$;
-- Called only after server-side provider proof and explicit consent.
create function public.naxa_iam_support_finish(p_id uuid,p_account uuid,p_revision bigint)
returns boolean language plpgsql security invoker set search_path='' as $$
declare c naxa_iam_internal.challenges%rowtype;
begin
  select * into c from naxa_iam_internal.challenges where id=p_id for update;
  if not found or c.account_id is distinct from p_account or p_revision is null
     or c.revision<>p_revision or c.state<>'applying' then return false; end if;
  if not exists(select 1 from naxa_iam_internal.aliases where alias=c.personal_alias
     and account_id=c.account_id and state='reserved') then return false; end if;
  update public.support_agents set username=c.personal_alias, must_change_password=false,
    consent_accepted_at=clock_timestamp(),updated_at=clock_timestamp()
    where user_id=c.account_id and status='active' and must_change_password is true
      and consent_accepted_at is null;
  if not found then return false; end if;
  update naxa_iam_internal.aliases set state='active' where alias=c.personal_alias and account_id=c.account_id;
  update naxa_iam_internal.aliases set state='retired' where alias=c.initial_alias and account_id=c.account_id
    and alias<>c.personal_alias;
  update naxa_iam_internal.challenges set state='completed',revision=revision+1 where id=c.id;
  return true;
end $$;
revoke all on function public.naxa_iam_support_issue(uuid,uuid,text,text),
 public.naxa_iam_support_find(text,uuid),public.naxa_iam_support_exchange(uuid,bigint,text,text),
 public.naxa_iam_support_claim(uuid,bigint,text,text),public.naxa_iam_support_finish(uuid,uuid,bigint)
 from public,anon,authenticated;
grant execute on function public.naxa_iam_support_issue(uuid,uuid,text,text),
 public.naxa_iam_support_find(text,uuid),public.naxa_iam_support_exchange(uuid,bigint,text,text),
 public.naxa_iam_support_claim(uuid,bigint,text,text),public.naxa_iam_support_finish(uuid,uuid,bigint)
 to service_role;
commit;
