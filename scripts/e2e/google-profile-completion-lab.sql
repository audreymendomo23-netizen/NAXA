-- Disposable PostgreSQL only. auth.uid()/jwt() below are test stubs, NOT provider tokens.
\set ON_ERROR_STOP on
create role anon nologin;
create role authenticated nologin;
create schema auth;
create schema private;
create function auth.uid() returns uuid language sql stable as $$
  select nullif(current_setting('naxa_lab.user_id',true),'')::uuid
$$;
create function auth.jwt() returns jsonb language sql stable as $$
  select jsonb_build_object('app_metadata',jsonb_build_object('provider',current_setting('naxa_lab.provider',true)))
$$;
create function private.naxa_phone_valid_for_country(country text,phone text) returns boolean language sql immutable as $$
  select country='CM' and phone ~ '^\+237[0-9]{9}$'
$$;
create table public.profiles (
 id uuid primary key, role text not null default 'client', username text, first_name text, last_name text,
 phone text, phone_country text, date_of_birth date, age_verified boolean not null default false,
 consent_accepted_at timestamptz, actif boolean not null default true
);
create unique index profile_alias_lower on public.profiles(lower(username)) where username is not null;
alter table public.profiles enable row level security;
insert into public.profiles(id,role,username) values
('00000000-0000-4000-8000-000000000001','client','legacy_client'),
('00000000-0000-4000-8000-000000000002','admin','admin_lab'),
('00000000-0000-4000-8000-000000000003','client','taken_alias');
insert into public.profiles(id,role,username,actif) values ('00000000-0000-4000-8000-000000000005','client','suspended_client',false);
\ir ../../supabase/migration_078_oauth_profile_legacy_completion.sql
do $$
begin
 if has_function_privilege('anon','public.naxa_complete_google_profile(text,text,text,text,text,date,boolean)','execute') then
  raise exception 'Anonymous invocation enabled';
 end if;
 if not has_function_privilege('authenticated','public.naxa_complete_google_profile(text,text,text,text,text,date,boolean)','execute') then
  raise exception 'Authenticated invocation missing';
 end if;
end $$;
set role authenticated;
select set_config('naxa_lab.provider','google',false);
select set_config('naxa_lab.user_id','00000000-0000-4000-8000-000000000001',false);
do $$
declare blocked boolean;
begin
 blocked:=false;
 begin perform public.naxa_complete_google_profile('taken_alias','Jean','Test','+237600000001','CM','1990-01-01',true);
 exception when others then blocked:=true; end;
 if not blocked then raise exception 'Alias collision accepted'; end if;
 blocked:=false;
 begin perform public.naxa_complete_google_profile('legacy_client','Jean','Test','+237600000001','CM','1990-01-01',false);
 exception when others then blocked:=true; end;
 if not blocked then raise exception 'Absent consent accepted'; end if;
 blocked:=false;
 begin perform public.naxa_complete_google_profile('legacy_client','Jean','Test','+237600000001','CM',current_date,true);
 exception when others then blocked:=true; end;
 if not blocked then raise exception 'Ineligible date accepted'; end if;
 blocked:=false;
 begin perform public.naxa_complete_google_profile('legacy_client','Jean','Test','invalid','CM','1990-01-01',true);
 exception when others then blocked:=true; end;
 if not blocked then raise exception 'Invalid telephone accepted'; end if;
 if not public.naxa_complete_google_profile('legacy_client','Jean','Test','+237600000001','CM','1990-01-01',true) then
 raise exception 'Valid legacy completion failed'; end if;
 blocked:=false;
 begin perform public.naxa_complete_google_profile('other_alias','Jean','Test','+237600000001','CM','1990-01-01',true);
 exception when others then blocked:=true; end;
 if not blocked then raise exception 'Completed identity could be rewritten'; end if;
end $$;
select set_config('naxa_lab.user_id','00000000-0000-4000-8000-000000000002',false);
do $$
declare blocked boolean:=false;
begin
 begin perform public.naxa_complete_google_profile('admin_lab','Jean','Test','+237600000002','CM','1990-01-01',true);
 exception when others then blocked:=true; end;
 if not blocked then raise exception 'Professional identity changed'; end if;
end $$;
select set_config('naxa_lab.user_id','00000000-0000-4000-8000-000000000005',false);
do $$
declare blocked boolean:=false;
begin
 begin perform public.naxa_complete_google_profile('suspended_client','Jean','Test','+237600000005','CM','1990-01-01',true);
 exception when others then blocked:=true; end;
 if not blocked then raise exception 'Suspended client accepted'; end if;
end $$;
select set_config('naxa_lab.user_id','00000000-0000-4000-8000-000000000004',false);
select set_config('naxa_lab.provider','email',false);
do $$
declare blocked boolean:=false;
begin
 begin perform public.naxa_complete_google_profile('c00000000000040008000000000000','Jean','Test','+237600000004','CM','1990-01-01',true);
 exception when others then blocked:=true; end;
 if not blocked then raise exception 'Non-Google identity accepted'; end if;
end $$;
select set_config('naxa_lab.provider','google',false);
select public.naxa_complete_google_profile('c00000000000040008000000000000','Jean','Test','+237600000004','CM','1990-01-01',true);
reset role;
do $$
begin
 if not exists(select 1 from public.profiles where id='00000000-0000-4000-8000-000000000001' and role='client' and username='legacy_client' and age_verified and consent_accepted_at is not null) then raise exception 'Legacy profile invalid'; end if;
 if not exists(select 1 from public.profiles where id='00000000-0000-4000-8000-000000000004' and role='client' and age_verified and consent_accepted_at is not null) then raise exception 'New profile invalid'; end if;
 if not exists(select 1 from public.profiles where id='00000000-0000-4000-8000-000000000002' and role='admin' and username='admin_lab' and not age_verified) then raise exception 'Admin mutated'; end if;
end $$;
select 'NAXA_GOOGLE_PROFILE_COMPLETION_LAB_PASS' as result;
