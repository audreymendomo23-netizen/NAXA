begin;
create or replace function public.exam_j1_reminders(p_center_id uuid,p_action text,p_audit_id uuid default null)
returns jsonb
language plpgsql security invoker
set search_path=''
as $function$
declare
  v_actor uuid := auth.uid();
  v_role text;
  v_audit uuid;
  v_total int;
  v_created int;
  v_now timestamptz := statement_timestamp();
begin
  if v_actor is null or p_center_id is null or p_action is null or p_action not in ('prepare','confirm')
    or (p_action='prepare' and p_audit_id is not null)
    or (p_action='confirm' and p_audit_id is null) then
    raise exception 'Commande de rappel invalide' using errcode='22023';
  end if;

  select a.role_key into v_role
    from public.exam_staff_assignments a
    join public.exam_centers c on c.id=a.center_id and c.status='active'
    where a.center_id=p_center_id and a.user_id=v_actor and a.is_active and a.active_role and a.revoked_at is null;
  if v_role is null or not private.exam_has_capability(p_center_id,'ai_use')
    or not private.exam_has_capability(p_center_id,'appointments_read')
    or not private.exam_has_capability(p_center_id,'communications_write') then
    raise exception 'Rappel non autorisé pour ce centre' using errcode='42501';
  end if;

  if p_action='prepare' then
    select count(*) into v_total from (
      select a.id from public.exam_appointments a join public.exam_slots s on s.id=a.slot_id
        where a.center_id=p_center_id and a.status in ('booked','confirmed')
          and s.starts_at>=v_now and s.starts_at<=v_now+interval '24 hours'
        order by s.starts_at,a.id limit 500
    ) upcoming;
    insert into public.exam_ai_action_audit(center_id,actor_id,actor_role,action_key,scope_summary,status)
    values(p_center_id,v_actor,v_role,'prepare_appointment_reminders',
      v_total||' rendez-vous identifiés sur les prochaines 24 heures. Aucune notification créée avant confirmation.','prepared')
    returning id into v_audit;
    return jsonb_build_object('audit_id',v_audit,'status','prepared','eligible',v_total);
  end if;

  select id into v_audit from public.exam_ai_action_audit
    where id=p_audit_id and center_id=p_center_id and actor_id=v_actor
      and action_key='prepare_appointment_reminders' and status='prepared'
    for update;
  if v_audit is null then
    raise exception 'Préparation introuvable ou déjà traitée' using errcode='42501';
  end if;
  if not private.exam_has_capability(p_center_id,'ai_use')
    or not private.exam_has_capability(p_center_id,'appointments_read')
    or not private.exam_has_capability(p_center_id,'communications_write')
    or not exists(select from public.exam_centers where id=p_center_id and status='active') then
    raise exception 'Rappel non autorisé pour ce centre' using errcode='42501';
  end if;

  insert into public.exam_notifications(center_id,user_id,appointment_id,notification_type,title,body)
    select p_center_id,a.client_id,a.id,'appointment_reminder_24h','Rappel de rendez-vous',
      'Votre rendez-vous « '||a.item_name||' » est prévu le '
      ||to_char(s.starts_at at time zone 'Africa/Douala','DD/MM/YYYY HH24:MI')
      ||'. Le règlement s’effectue directement auprès du centre.'
    from public.exam_appointments a join public.exam_slots s on s.id=a.slot_id
    where a.center_id=p_center_id and a.status in ('booked','confirmed')
      and s.starts_at>=v_now and s.starts_at<=v_now+interval '24 hours'
    order by s.starts_at,a.id limit 500
    on conflict (appointment_id,notification_type) where appointment_id is not null do nothing;
  get diagnostics v_created=row_count;
  update public.exam_ai_action_audit set status='executed',
    result_summary=v_created||' rappel(s) ajouté(s) dans les notifications de l’espace Client. Les doublons ont été ignorés.'
    where id=v_audit and status='prepared';
  if not found then
    raise exception 'Confirmation non enregistrée' using errcode='42501';
  end if;
  return jsonb_build_object('audit_id',v_audit,'status','executed','created',v_created);
end;
$function$;
revoke execute on function public.exam_j1_reminders(uuid,text,uuid) from public,anon;
grant execute on function public.exam_j1_reminders(uuid,text,uuid) to authenticated;
commit;
