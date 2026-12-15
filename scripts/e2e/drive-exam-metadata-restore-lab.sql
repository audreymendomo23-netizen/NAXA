\set ON_ERROR_STOP on
create role anon nologin;
create role authenticated nologin;
create role service_role nologin bypassrls;
create schema auth;
create function auth.uid() returns uuid language sql stable as 'select nullif(current_setting(''request.jwt.claim.sub'',true),'''')::uuid';
grant usage on schema auth to authenticated;
create function public.naxa_business_function() returns text language sql stable as 'select ''client''::text';
create table public.exam_centers(id uuid primary key,status text,partner_id uuid not null);
create table public.partner_members(partner_id uuid,user_id uuid,member_role text);
create table public.profiles(id uuid primary key,actif boolean);
create table public.fixture_partner_payment(partner_id uuid primary key,confirmed boolean);
create table public.exam_staff_assignments(user_id uuid,center_id uuid,role_key text,is_active boolean,active_role boolean,revoked_at timestamptz);
create table public.exam_services(id uuid primary key,center_id uuid,name text not null check(length(btrim(name)) between 2 and 180),category text not null,price_fcfa integer,duration_minutes integer,status text);
insert into public.exam_centers values ('10000000-0000-4000-8000-000000000001','active','40000000-0000-4000-8000-000000000001'),('10000000-0000-4000-8000-000000000002','active','40000000-0000-4000-8000-000000000002');
insert into public.partner_members values ('40000000-0000-4000-8000-000000000001','20000000-0000-4000-8000-000000000001','owner');
insert into public.profiles values ('20000000-0000-4000-8000-000000000001',true),('20000000-0000-4000-8000-000000000002',true);
insert into public.fixture_partner_payment values ('40000000-0000-4000-8000-000000000001',true),('40000000-0000-4000-8000-000000000002',true);
insert into public.exam_staff_assignments values ('20000000-0000-4000-8000-000000000001','10000000-0000-4000-8000-000000000001','directeur',true,true,null),('20000000-0000-4000-8000-000000000002','10000000-0000-4000-8000-000000000001','directeur',true,true,null);
insert into public.exam_services values
 ('30000000-0000-4000-8000-000000000001','10000000-0000-4000-8000-000000000001','live A','live',500,10,'active'),
 ('30000000-0000-4000-8000-000000000002','10000000-0000-4000-8000-000000000001','live B','live',900,20,'active'),
 ('30000000-0000-4000-8000-000000000003','10000000-0000-4000-8000-000000000002','foreign','live',100,30,'active');
alter table public.exam_services enable row level security;
-- Mirror the relevant Replay partner owner/manager + active profile + paid membership predicate.
-- This fixture does not purport to recreate all production policies.
create policy exam_public_read on public.exam_services for select to authenticated using (status='active');
create policy exam_owner on public.exam_services to authenticated using (exists(select 1 from public.exam_centers c join public.partner_members m on m.partner_id=c.partner_id join public.profiles p on p.id=m.user_id join public.fixture_partner_payment f on f.partner_id=c.partner_id where c.id=exam_services.center_id and m.user_id=auth.uid() and m.member_role in ('owner','manager') and p.actif and f.confirmed)) with check (exists(select 1 from public.exam_centers c join public.partner_members m on m.partner_id=c.partner_id join public.profiles p on p.id=m.user_id join public.fixture_partner_payment f on f.partner_id=c.partner_id where c.id=exam_services.center_id and m.user_id=auth.uid() and m.member_role in ('owner','manager') and p.actif and f.confirmed));
grant select on public.exam_centers,public.exam_staff_assignments,public.exam_services,public.partner_members,public.profiles,public.fixture_partner_payment to authenticated;
grant update(name,category) on public.exam_services to authenticated;
\ir ../../supabase/qualification/naxa_drive_exam_metadata_restore.sql
do $lab$ begin
 if has_function_privilege('anon','public.naxa_drive_restore_exam_service_metadata(uuid,jsonb)','execute') or has_function_privilege('service_role','public.naxa_drive_restore_exam_service_metadata(uuid,jsonb)','execute') then raise exception 'ACL'; end if;
end $lab$;
set role authenticated;
select set_config('request.jwt.claim.sub','20000000-0000-4000-8000-000000000001',false);
do $lab$
declare
 center uuid:='10000000-0000-4000-8000-000000000001';
 a jsonb:='{"id":"30000000-0000-4000-8000-000000000001","expected":{"name":"live A","category":"live"},"target":{"name":"old A","category":"old"}}';
 b jsonb:='{"id":"30000000-0000-4000-8000-000000000002","expected":{"name":"stale","category":"live"},"target":{"name":"old B","category":"old"}}';
 rejected boolean;
 failure_message text;
begin
 rejected:=false;
 begin perform public.naxa_drive_restore_exam_service_metadata(center,jsonb_build_array(a,b)); exception when others then failure_message:=sqlstate||': '||sqlerrm; rejected:=sqlerrm='DRIVE_RESTORE_CONFLICT'; end;
 if not rejected then raise exception 'Expected conflict, received %',coalesce(failure_message,'no error'); end if;
 if (select name from public.exam_services where id=(a->>'id')::uuid) is distinct from 'live A' then raise exception 'Rollback did not preserve first row'; end if;
 if public.naxa_drive_restore_exam_service_metadata(center,jsonb_build_array(a))<>1 then raise exception 'restore'; end if;
 if public.naxa_drive_restore_exam_service_metadata(center,jsonb_build_array(a))<>0 then raise exception 'retry'; end if;
 if not exists(select 1 from public.exam_services where id=(a->>'id')::uuid and name='old A' and category='old' and price_fcfa=500 and duration_minutes=10 and status='active') then raise exception 'protected fields'; end if;
 rejected:=false;
 begin perform public.naxa_drive_restore_exam_service_metadata(center,jsonb_build_array(a,a)); exception when others then rejected:=sqlerrm='DRIVE_RESTORE_DUPLICATE'; end;
 if not rejected then raise exception 'duplicate'; end if;
 rejected:=false;
 begin perform public.naxa_drive_restore_exam_service_metadata(center,jsonb_build_array(a||jsonb_build_object('target',(a->'target')||'{"price_fcfa":0}'::jsonb))); exception when others then rejected:=sqlerrm='DRIVE_RESTORE_INVALID'; end;
 if not rejected then raise exception 'financial field'; end if;
 rejected:=false;
 begin perform public.naxa_drive_restore_exam_service_metadata(center,jsonb_build_array(a||'{"id":"30000000-0000-4000-8000-000000000003"}'::jsonb)); exception when others then rejected:=sqlerrm='DRIVE_RESTORE_MISSING_OR_DENIED'; end;
 if not rejected then raise exception 'cross center'; end if;
 rejected:=false;
 begin perform public.naxa_drive_restore_exam_service_metadata('10000000-0000-4000-8000-000000000002',jsonb_build_array(a)); exception when others then rejected:=sqlerrm='DRIVE_RESTORE_DENIED'; end;
 if not rejected then raise exception 'scope'; end if;
end $lab$;
select set_config('request.jwt.claim.sub','20000000-0000-4000-8000-000000000002',false);
do $lab$
declare denied boolean:=false;
begin
 begin
 perform public.naxa_drive_restore_exam_service_metadata('10000000-0000-4000-8000-000000000001','[{"id":"30000000-0000-4000-8000-000000000001","expected":{"name":"old A","category":"old"},"target":{"name":"Unauthorized","category":"old"}}]'::jsonb);
 exception when others then denied:=sqlerrm in ('DRIVE_RESTORE_MISSING_OR_DENIED','DRIVE_RESTORE_DENIED'); end;
 if not denied or (select name from public.exam_services where id='30000000-0000-4000-8000-000000000001') is distinct from 'old A' then raise exception 'director without partner membership could write'; end if;
end $lab$;
reset role;
select 'NAXA_DRIVE_EXAM_METADATA_RESTORE_LAB_PASS' as result;
