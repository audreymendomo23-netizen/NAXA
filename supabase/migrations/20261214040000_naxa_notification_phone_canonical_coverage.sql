-- Canonical phone queue owns a notification only for the exact same recipient.
create or replace function public.naxa_notification_phone_covered(p_outbox_ids uuid[])
returns table(outbox_id uuid)
language plpgsql stable security definer set search_path = ''
as $function$
begin
  if p_outbox_ids is null or cardinality(p_outbox_ids)>500 then raise exception 'Invalid notification batch'; end if;
  return query
  select l.id from public.naxa_notification_push_outbox l
  where l.id=any(p_outbox_ids) and exists (
    select 1 from private.notification_push_outbox p
    where p.notification_id=case when l.source_notification_id ~* '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
      then l.source_notification_id::uuid else null end
      and p.recipient_user_id=l.recipient_id
  );
end;
$function$;
revoke all on function public.naxa_notification_phone_covered(uuid[]) from public,anon,authenticated;
grant execute on function public.naxa_notification_phone_covered(uuid[]) to service_role;
