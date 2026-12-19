-- QUALIFICATION ONLY. No Cron, secrets, hosting or external delivery.
begin;
alter table naxa_delivery_authorization_pilot.canonical_ingestion_work
 add column attempts integer not null default 0 check (attempts between 0 and 4),
 add column not_before timestamptz not null default clock_timestamp(),
 add column last_sqlstate text check (last_sqlstate is null or length(last_sqlstate)=5);
create index canonical_ingestion_pending_dispatch
 on naxa_delivery_authorization_pilot.canonical_ingestion_work(not_before,queued_at,id)
 where processed_at is null and attempts < 4;
create function public.naxa_delivery_pilot_dispatch_ingestion() returns jsonb
language plpgsql security definer set search_path='' as $dispatch$
declare
 item record;
 result jsonb;
 visited integer:=0;
 completed integer:=0;
 retried integer:=0;
 exhausted integer:=0;
 failure text;
begin
 if auth.role() is distinct from 'service_role' or not exists(
   select 1 from naxa_delivery_authorization_pilot.canonical_qualification_toggle where singleton and enabled
 ) then raise exception using errcode='42501',message='Dispatch de qualification désactivé';end if;
 -- Transaction-local dispatcher lock, distinct two-int advisory namespace from payment reference locks.
 -- Never take a work-row lock before the canonical payment matcher.
 if not pg_try_advisory_xact_lock(71149,2801) then return jsonb_build_object('status','busy');end if;
 for item in
   select w.id,w.attempts from naxa_delivery_authorization_pilot.canonical_ingestion_work w
   where w.processed_at is null and w.not_before<=clock_timestamp() and w.attempts<4
     and w.queued_xid<>pg_current_xact_id()
   order by w.not_before,w.queued_at,w.id limit 1
 loop
   visited:=visited+1;
   begin
     result:=public.naxa_delivery_pilot_process_ingestion(item.id);
     update naxa_delivery_authorization_pilot.canonical_ingestion_work
       set attempts=item.attempts+1,last_sqlstate=null where id=item.id;
     completed:=completed+1;
   exception when lock_not_available or serialization_failure or deadlock_detected then
     get stacked diagnostics failure=returned_sqlstate;
     update naxa_delivery_authorization_pilot.canonical_ingestion_work
       set attempts=item.attempts+1,last_sqlstate=failure,
           not_before=clock_timestamp()+make_interval(secs=>power(2,item.attempts)::integer*5),
           outcome=case when item.attempts=3 then 'retry_exhausted' else 'retry_scheduled' end
       where id=item.id and processed_at is null;
     if item.attempts=3 then exhausted:=exhausted+1;else retried:=retried+1;end if;
   end;
   -- Keep batches and canonical reference locks short: process one row per transaction.
 end loop;
 return jsonb_build_object('status','ok','visited',visited,'completed',completed,'retried',retried,'exhausted',exhausted);
end
$dispatch$;
revoke execute on function public.naxa_delivery_pilot_dispatch_ingestion() from public,anon,authenticated,service_role;
grant execute on function public.naxa_delivery_pilot_dispatch_ingestion() to service_role;
commit;