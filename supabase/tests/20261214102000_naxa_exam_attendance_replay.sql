begin;
do $qa$
declare owner_id uuid; source_center uuid; partner uuid; center uuid; rec record; sid uuid; rid uuid; cases int:=0; manager uuid; invalid_user uuid; v jsonb;
begin
 select d.promoteur_id,c.id into owner_id,source_center from public.exam_centers c join public.admin_partner_dossiers d on d.partner_id=c.partner_id join public.profiles p on p.id=d.promoteur_id and p.actif where c.status='draft' limit 1;
 if owner_id is null then raise exception 'Missing exam fixture'; end if;
 insert into public.partners(name,partner_type,status) values('QA attendance synthetic exam','centre_examen','active') returning id into partner;
 insert into public.partner_universes(partner_id,universe_slug,enabled) values(partner,'examens',true);
 insert into public.admin_partner_dossiers(partner_id,promoteur_id,universe_slug,monthly_fee_fcfa,dossier_status) values(partner,owner_id,'examens',15000,'validated');
 update public.partner_subscriptions set legacy_access_until=(now() at time zone 'Africa/Douala')::date+1 where partner_id=partner;
 if not private.naxa_partner_has_confirmed_payment(partner) then raise exception 'Synthetic legacy entitlement unavailable'; end if;
 insert into public.exam_centers(partner_id,display_name,status) values(partner,'QA attendance synthetic center','active') returning id into center;
 insert into public.exam_staff_assignments(center_id,user_id,role_key,is_active,active_role)
 select center,a.user_id,a.role_key,true,true from public.exam_staff_assignments a join public.profiles p on p.id=a.user_id and p.actif where a.center_id=source_center and a.is_active and a.active_role and a.revoked_at is null and not exists(select 1 from private.naxa_attendance_scope(a.user_id));
 select user_id into manager from public.exam_staff_assignments where center_id=center and role_key='directeur' limit 1;
 select p.id into invalid_user from public.profiles p where p.actif and not exists(select 1 from private.naxa_attendance_scope(p.id)) limit 1;
 for rec in select user_id,role_key from public.exam_staff_assignments where center_id=center loop
  perform set_config('request.jwt.claim.sub',rec.user_id::text,true);
  v:=public.naxa_personal_attendance_state();
  if v->>'scope_kind' is distinct from 'exam' or v->>'role_code' is distinct from rec.role_key then raise exception 'Exam role mismatch'; end if;
  sid:=public.naxa_personal_attendance_start();
  select id into rid from private.naxa_service_reports where source_id=sid and phase='opening';
  if public.naxa_service_report_read(rid)->>'scope_kind' is distinct from 'exam' then raise exception 'Exam report missing'; end if;
  if invalid_user is not null then
   perform set_config('request.jwt.claim.sub',invalid_user::text,true);
   if public.naxa_service_report_read(rid) is not null then raise exception 'Cross scope read'; end if;
  end if;
  if manager is not null then
   perform set_config('request.jwt.claim.sub',manager::text,true);
   if public.naxa_service_report_read(rid) is null then raise exception 'Manager report missing'; end if;
  end if;
  perform set_config('request.jwt.claim.sub',rec.user_id::text,true);
  if not public.naxa_personal_attendance_end(sid) then raise exception 'Close exam failed'; end if;
  cases:=cases+1;
 end loop;
 if cases=0 then raise exception 'No eligible synthetic exam roles'; end if;
 update public.partner_subscriptions set legacy_access_until=(now() at time zone 'Africa/Douala')::date-1 where partner_id=partner;
 if exists(select 1 from public.exam_staff_assignments a cross join lateral private.naxa_attendance_scope(a.user_id) sc where a.center_id=center and sc.scope_kind='exam' and sc.scope_id=center) then raise exception 'Expired entitlement allowed'; end if;
 perform set_config('naxa.qa.exam_cases',cases::text,true);
end $qa$;
select 'PASS' as exam_attendance_replay,current_setting('naxa.qa.exam_cases')::int cases;
rollback;