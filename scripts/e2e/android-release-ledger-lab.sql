\set ON_ERROR_STOP on
create role anon nologin;
create role authenticated nologin;
create role service_role nologin bypassrls;
\ir ../../supabase/qualification/naxa_android_release_notification.sql
do $$
begin
 if has_function_privilege('anon','public.naxa_android_release_claim(bigint,text,uuid)','execute') or
    has_function_privilege('authenticated','public.naxa_android_release_finish(bigint,uuid,boolean)','execute') then raise exception 'ACL'; end if;
end $$;
set role service_role;
do $$
declare a uuid:='10000000-0000-4000-8000-000000000001'; b uuid:='10000000-0000-4000-8000-000000000002';
begin
 if not public.naxa_android_release_claim(8,repeat('a',64),a) then raise exception 'claim'; end if;
 if public.naxa_android_release_claim(8,repeat('a',64),b) then raise exception 'duplicate'; end if;
 if public.naxa_android_release_finish(8,b,true) then raise exception 'wrong owner'; end if;
 if not public.naxa_android_release_finish(8,a,false) then raise exception 'retry'; end if;
 update public.naxa_android_release_delivery set lease_until=clock_timestamp()-interval '1 second' where version_code=8;
 if public.naxa_android_release_claim(8,repeat('b',64),b) then raise exception 'changed hash'; end if;
 if not public.naxa_android_release_claim(8,repeat('a',64),b) then raise exception 'reclaim'; end if;
 if not public.naxa_android_release_finish(8,b,true) then raise exception 'sent'; end if;
 if public.naxa_android_release_claim(8,repeat('a',64),a) or public.naxa_android_release_claim(7,repeat('a',64),a) then raise exception 'duplicate or downgrade'; end if;
end $$;
reset role;
select 'NAXA_ANDROID_RELEASE_LEDGER_LAB_PASS' as result;
