-- Synthetic, isolated Postgres. No Auth provider or production account is used.
\set ON_ERROR_STOP on
create role anon nologin;
create role authenticated nologin;
create role service_role nologin bypassrls;
create table public.profiles(id uuid primary key,username text);
create table public.support_agents(user_id uuid primary key,username text,status text not null default 'active',
  must_change_password boolean not null default true,consent_accepted_at timestamptz,updated_at timestamptz not null default now());
grant select,insert,update,delete on public.profiles,public.support_agents to service_role;
insert into public.profiles values('00000000-0000-4000-8000-000000000001','existing_client');
insert into public.support_agents(user_id,username) values
('00000000-0000-4000-8000-000000000002','nxjean'),
('00000000-0000-4000-8000-000000000003','nxpaul');
\ir ../../supabase/qualification/naxa_professional_activation_store.sql
\ir ../../supabase/qualification/naxa_professional_activation_support_adapter.sql
do $$
begin
  if has_function_privilege('anon','public.naxa_iam_support_find(text,uuid)','execute') or
     has_function_privilege('authenticated','public.naxa_iam_support_finish(uuid,uuid,bigint)','execute') or
     has_function_privilege('authenticated','public.naxa_iam_alias_available(text)','execute') then
    raise exception 'Public activation RPC exposure';
  end if;
end $$;
set role service_role;
do $$
declare
  a uuid:='00000000-0000-4000-8000-000000000002';
  b uuid:='00000000-0000-4000-8000-000000000003';
  id_a uuid:='10000000-0000-4000-8000-000000000002';
  id_b uuid:='10000000-0000-4000-8000-000000000003';
  denied boolean:=false;
begin
  if public.naxa_iam_alias_available('existing_client') then raise exception 'Legacy alias missing'; end if;
  if public.naxa_iam_support_issue(id_a,'00000000-0000-4000-8000-000000000001','existing_client',repeat('a',64)) then raise exception 'Client identity enrolled'; end if;
  if not public.naxa_iam_support_issue(id_a,a,'nxjean',repeat('a',64)) then raise exception 'Issue failed'; end if;
  if public.naxa_iam_support_finish(id_a,a,0) then raise exception 'Premature finish'; end if;
  if public.naxa_iam_support_find('nxjean',null)->>'state'<>'issued' then raise exception 'Lookup'; end if;
  if public.naxa_iam_support_exchange(id_a,0,repeat('a',64),repeat('b',64))<>'setup' then raise exception 'Exchange'; end if;
  if public.naxa_iam_support_claim(id_a,1,repeat('b',64),'existing_client')<>'alias_unavailable' then raise exception 'Existing client collision'; end if;
  if public.naxa_iam_support_claim(id_a,1,repeat('b',64),'jean237')<>'applying' then raise exception 'Claim'; end if;
  begin
    insert into public.profiles values('00000000-0000-4000-8000-000000000006','jean237');
  exception when unique_violation then denied:=true; end;
  if not denied then raise exception 'Legacy writer took reserved alias'; end if;
  if public.naxa_iam_support_finish(id_a,b,2) then raise exception 'Cross-account finish'; end if;
  if not public.naxa_iam_support_finish(id_a,a,2) then raise exception 'Finish'; end if;
  if public.naxa_iam_support_finish(id_a,a,2) then raise exception 'Repeat finish'; end if;
  if public.naxa_iam_alias_available('nxjean') then raise exception 'Retired alias reusable'; end if;
  if not exists(select 1 from public.support_agents where user_id=a and username='jean237' and not must_change_password and consent_accepted_at is not null) then
    raise exception 'Support identity not finalized'; end if;
  if public.naxa_iam_support_find(null,id_a) is not null then raise exception 'Completed challenge accessible'; end if;
  if not public.naxa_iam_support_issue(id_b,b,'nxpaul',repeat('c',64)) then raise exception 'Second issue'; end if;
  update public.support_agents set status='suspended' where user_id=b;
  if public.naxa_iam_support_find('nxpaul',null) is not null then raise exception 'Suspended identity exposed'; end if;
  if not exists(select 1 from public.profiles where id='00000000-0000-4000-8000-000000000001' and username='existing_client') then raise exception 'Client alias changed'; end if;
end $$;
reset role;
select 'NAXA_PROFESSIONAL_SUPPORT_ADAPTER_LAB_PASS' as result;
