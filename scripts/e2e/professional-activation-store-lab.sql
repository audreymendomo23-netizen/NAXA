-- Isolated PostgreSQL lab; no real users, no provider, no production configuration.
\set ON_ERROR_STOP on
create role anon nologin;
create role authenticated nologin;
create role service_role nologin bypassrls;
\ir ../../supabase/qualification/naxa_professional_activation_store.sql
do $$
begin
  if has_schema_privilege('anon','naxa_iam_internal','usage') or has_schema_privilege('authenticated','naxa_iam_internal','usage') then
    raise exception 'IAM schema exposed';
  end if;
  if has_function_privilege('anon','naxa_iam_internal.exchange_code(uuid,bigint,text,text)','execute')
    or has_function_privilege('authenticated','naxa_iam_internal.claim_setup(uuid,bigint,text,text)','execute') then
    raise exception 'IAM function exposed';
  end if;
end $$;
set role service_role;
insert into naxa_iam_internal.aliases(alias,account_id,state) values
('nxjean','00000000-0000-4000-8000-000000000001','reserved'),
('nxjean2','00000000-0000-4000-8000-000000000002','reserved'),
('historique','00000000-0000-4000-8000-000000000003','retired'),
('nxexpire','00000000-0000-4000-8000-000000000004','reserved'),
('nxlocked','00000000-0000-4000-8000-000000000005','reserved');
insert into naxa_iam_internal.challenges(id,account_id,initial_alias,code_digest,code_expires_at,invitation_expires_at)
values
('10000000-0000-4000-8000-000000000001','00000000-0000-4000-8000-000000000001','nxjean',repeat('a',64),now()+interval '10 minutes',now()+interval '72 hours'),
('10000000-0000-4000-8000-000000000002','00000000-0000-4000-8000-000000000002','nxjean2',repeat('a',64),now()+interval '10 minutes',now()+interval '72 hours'),
('10000000-0000-4000-8000-000000000004','00000000-0000-4000-8000-000000000004','nxexpire',repeat('a',64),now()-interval '1 second',now()+interval '72 hours'),
('10000000-0000-4000-8000-000000000005','00000000-0000-4000-8000-000000000005','nxlocked',repeat('a',64),now()+interval '10 minutes',now()+interval '72 hours');
do $$
declare a uuid := '10000000-0000-4000-8000-000000000001';
 b uuid := '10000000-0000-4000-8000-000000000002';
 expired uuid := '10000000-0000-4000-8000-000000000004';
 locked uuid := '10000000-0000-4000-8000-000000000005';
 i integer;
begin
 if naxa_iam_internal.exchange_code(expired,0,repeat('a',64),repeat('b',64))<>'denied' then raise exception 'expiry'; end if;
 for i in 0..4 loop
  if naxa_iam_internal.exchange_code(locked,i,repeat('c',64),repeat('b',64))<>'denied' then raise exception 'incorrect code'; end if;
 end loop;
 if (select state from naxa_iam_internal.challenges where id=locked)<>'locked' then raise exception 'lock'; end if;
 if naxa_iam_internal.exchange_code(locked,5,repeat('a',64),repeat('b',64))<>'denied' then raise exception 'locked replay'; end if;
 if naxa_iam_internal.exchange_code(a,0,repeat('a',64),repeat('b',64))<>'setup' then raise exception 'exchange'; end if;
 if naxa_iam_internal.exchange_code(a,0,repeat('a',64),repeat('b',64))<>'denied' then raise exception 'stale revision'; end if;
 if naxa_iam_internal.claim_setup(a,1,repeat('b',64),'historique')<>'alias_unavailable' then raise exception 'retired alias'; end if;
 if naxa_iam_internal.claim_setup(a,1,repeat('c',64),'jean237')<>'denied' then raise exception 'grant mismatch'; end if;
 if naxa_iam_internal.claim_setup(a,1,repeat('b',64),'jean237')<>'applying' then raise exception 'claim'; end if;
 if naxa_iam_internal.claim_setup(a,1,repeat('b',64),'jean238')<>'denied' then raise exception 'grant replay'; end if;
 if naxa_iam_internal.exchange_code(b,0,repeat('a',64),repeat('d',64))<>'setup' then raise exception 'second exchange'; end if;
 if naxa_iam_internal.claim_setup(b,1,repeat('d',64),'jean237')<>'alias_unavailable' then raise exception 'alias collision'; end if;
 if naxa_iam_internal.claim_setup(b,1,repeat('d',64),'nxjean2')<>'applying' then raise exception 'unchanged alias'; end if;
 if exists(select 1 from naxa_iam_internal.challenges where state='completed') then raise exception 'fake completed'; end if;
end $$;
reset role;
select 'NAXA_PROFESSIONAL_ACTIVATION_STORE_LAB_PASS' as result;
