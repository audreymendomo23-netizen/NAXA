begin;
do $qa$
declare a uuid; b uuid; n uuid; l uuid; w uuid; synthetic uuid; count_covered integer;
begin
  select id into a from public.profiles where actif=true order by id limit 1;
  select id into b from public.profiles where actif=true and id<>a order by id limit 1;
  if a is null or b is null then raise exception 'Replay fixtures missing'; end if;
  insert into public.notifications(user_id,type,titre,corps) values(a,'qa_notification','QA','QA only') returning id into n;
  select id into l from public.naxa_notification_push_outbox where source_notification_id=n::text and recipient_id=a;
  if l is null then raise exception 'Legacy queue not created'; end if;
  insert into public.naxa_notification_push_outbox(source_notification_id,recipient_id,notification_type,title,body)
    values(n::text,b,'qa_notification','QA','QA') returning id into w;
  insert into public.naxa_notification_push_outbox(source_notification_id,recipient_id,notification_type,title,body)
    values('qa-'||gen_random_uuid()::text,a,'qa_notification','QA','QA') returning id into synthetic;
  select count(*) into count_covered from public.naxa_notification_phone_covered(array[l,w,synthetic]);
  if count_covered<>1 or not exists(select 1 from public.naxa_notification_phone_covered(array[l]) where outbox_id=l) then raise exception 'Wrong coverage'; end if;
  if has_function_privilege('anon','public.naxa_notification_phone_covered(uuid[])','execute') or has_function_privilege('authenticated','public.naxa_notification_phone_covered(uuid[])','execute') or not has_function_privilege('service_role','public.naxa_notification_phone_covered(uuid[])','execute') then raise exception 'Wrong RPC grants'; end if;
end $qa$;
rollback;
select 'PASS' as notification_dedup_contract;
