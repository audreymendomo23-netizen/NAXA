\set ON_ERROR_STOP on
create role anon nologin;
create role authenticated nologin;
create role service_role nologin;
create schema auth;
create schema storage;
grant usage on schema auth,storage to anon,authenticated,service_role;
create function auth.jwt() returns jsonb language sql stable as $$
 select coalesce(nullif(current_setting('request.jwt.claims',true),''),'{}')::jsonb;
$$;
create function auth.uid() returns uuid language sql stable as $$ select (auth.jwt()->>'sub')::uuid; $$;
create table auth.sessions(id uuid primary key,user_id uuid not null,not_after timestamptz);
create table public.exam_results(id int primary key);
create table public.exam_result_files(id int primary key);
create table storage.objects(id int primary key,bucket_id text not null);
alter table public.exam_results enable row level security;
alter table public.exam_result_files enable row level security;
alter table storage.objects enable row level security;
grant select,insert on public.exam_results,public.exam_result_files,storage.objects to authenticated;
create policy lab_exam_allow on public.exam_results for all to authenticated using(true) with check(true);
create policy lab_files_allow on public.exam_result_files for all to authenticated using(true) with check(true);
create policy lab_storage_allow on storage.objects for all to authenticated using(true) with check(true);
insert into auth.sessions values
 ('00000000-0000-4000-8000-000000000011','00000000-0000-4000-8000-000000000001',null),
 ('00000000-0000-4000-8000-000000000012','00000000-0000-4000-8000-000000000001',null);
insert into public.exam_results values(1);
insert into public.exam_result_files values(1);
insert into storage.objects values(1,'exam-results'),(2,'naxa-dsf-workbooks'),(3,'naxa-institutional-archives'),(4,'unrelated');
\ir ../../supabase/qualification/naxa_iam_revocation_guard_candidate.sql
\ir ../../supabase/qualification/naxa_iam_refresh_signal_and_private_policies_candidate.sql

do $$
begin
 if has_function_privilege('authenticated','public.naxa_iam_accept_refresh_reuse_signal(text,text)','EXECUTE')
 or has_function_privilege('anon','public.naxa_iam_accept_refresh_reuse_signal(text,text)','EXECUTE')
 or has_function_privilege('authenticated','public.naxa_iam_record_refresh_binding(text,uuid,uuid)','EXECUTE')
 or has_table_privilege('authenticated','naxa_iam_guard.refresh_binding','SELECT')
 then raise exception 'signal or data exposed'; end if;
end $$;
set role authenticated;
set request.jwt.claims = '{"sub":"00000000-0000-4000-8000-000000000001","session_id":"00000000-0000-4000-8000-000000000011"}';
do $$ begin
 if not public.naxa_iam_current_session_allowed() or (select count(*) from storage.objects) <> 4 or (select count(*) from public.exam_results) <> 1
 then raise exception 'existing legitimate access changed'; end if;
end $$;
reset role;
set role service_role;
do $$ begin
 if not public.naxa_iam_record_refresh_binding(repeat('a',64),'00000000-0000-4000-8000-000000000001','00000000-0000-4000-8000-000000000011')
 or not public.naxa_iam_record_refresh_binding(repeat('b',64),'00000000-0000-4000-8000-000000000001','00000000-0000-4000-8000-000000000012')
 or public.naxa_iam_record_refresh_binding(repeat('a',64),'00000000-0000-4000-8000-000000000001','00000000-0000-4000-8000-000000000012')
 or public.naxa_iam_record_refresh_binding(repeat('c',64),'00000000-0000-4000-8000-000000000002','00000000-0000-4000-8000-000000000011')
 or public.naxa_iam_accept_refresh_reuse_signal(repeat('c',64),'refresh_token_already_used')
 or public.naxa_iam_accept_refresh_reuse_signal(repeat('b',64),'upstream_error')
 then raise exception 'binding or verified signal contract failure'; end if;
 if not public.naxa_iam_accept_refresh_reuse_signal(repeat('a',64),'refresh_token_already_used')
 or not public.naxa_iam_accept_refresh_reuse_signal(repeat('a',64),'refresh_token_already_used')
 or public.naxa_iam_record_refresh_binding(repeat('d',64),'00000000-0000-4000-8000-000000000001','00000000-0000-4000-8000-000000000011')
 then raise exception 'revocation not durable'; end if;
end $$;
reset role;
set role authenticated;
do $$ begin
 if public.naxa_iam_current_session_allowed() or (select count(*) from public.exam_results) <> 0
 or (select count(*) from public.exam_result_files) <> 0
 or (select count(*) from storage.objects) <> 1
 then raise exception 'revoked session retained access'; end if;
 begin
  insert into storage.objects values(5,'exam-results');
  raise exception 'revoked session retained write access';
 exception when insufficient_privilege then null;
 end;
end $$;
set request.jwt.claims = '{"sub":"00000000-0000-4000-8000-000000000001","session_id":"00000000-0000-4000-8000-000000000012"}';
do $$ begin
 if not public.naxa_iam_current_session_allowed() or (select count(*) from public.exam_results) <> 1 or (select count(*) from storage.objects) <> 4
 then raise exception 'second device unnecessarily revoked'; end if;
end $$;
set request.jwt.claims = '{"sub":"00000000-0000-4000-8000-000000000001","session_id":"invalid"}';
do $$ begin
 if naxa_iam_guard.current_session_allowed() then raise exception 'malformed session accepted'; end if;
end $$;
reset role;
select 'NAXA_IAM_PRIVATE_GUARD_ISOLATED_PASS' as verdict;
