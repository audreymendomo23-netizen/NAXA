begin;
do $qa$
declare u uuid; ph uuid; ins uuid; gw uuid; sid uuid; v jsonb; other_role uuid; other_sid uuid;
begin
 select p.id,s.pharmacie_id into u,ph from public.profiles p cross join lateral private.naxa_attendance_scope(p.id) s where s.scope_kind='pharmacy' and s.role_code='responsable' and not exists(select 1 from public.naxa_security_installations i where i.pharmacie_id=s.pharmacie_id) limit 1;
 if u is null then raise exception 'No clean responsible fixture'; end if;
 perform set_config('request.jwt.claim.sub',u::text,true);
 sid:=public.naxa_personal_attendance_start();
 perform public.naxa_personal_attendance_end(sid);
 select metrics into v from private.naxa_service_reports where source_id=sid and phase='closing';
 if v ? 'security_signals_site' then raise exception 'Unequipped site falsely represented'; end if;
 insert into public.naxa_security_installations(pharmacie_id,status,legal_review_status,privacy_notice_status,approved_by,approved_at) values(ph,'pilot_active','approved','approved',u,now()) returning id into ins;
 insert into public.naxa_security_gateways(pharmacie_id,installation_id,label) values(ph,ins,'QA synthetic') returning id into gw;
 sid:=public.naxa_personal_attendance_start();
 insert into public.naxa_security_events(pharmacie_id,gateway_id,event_type,source_type,severity,summary,detected_at) values(ph,gw,'system_offline','gateway','warning','QA technical signal',now());
 perform public.naxa_personal_attendance_end(sid);
 select metrics into v from private.naxa_service_reports where source_id=sid and phase='closing';
 if (v->>'security_signals_site')::int is distinct from 1 or (v->>'security_pending_site')::int is distinct from 1 then raise exception 'Site signal count incorrect %',v; end if;
 if v::text like '%QA technical signal%' then raise exception 'Raw event content disclosed'; end if;
 select p.id into other_role from public.profiles p cross join lateral private.naxa_attendance_scope(p.id) s where s.scope_kind='pharmacy' and s.pharmacie_id=ph and s.role_code<>'responsable' limit 1;
 if other_role is not null then
  perform set_config('request.jwt.claim.sub',other_role::text,true);
  other_sid:=public.naxa_personal_attendance_start();
  perform public.naxa_personal_attendance_end(other_sid);
  if exists(select 1 from private.naxa_service_reports where source_id=other_sid and phase='closing' and metrics ? 'security_signals_site') then raise exception 'Security summary exposed to unrelated role'; end if;
 end if;
end $qa$;
select 'PASS' as service_security_summary_replay;
rollback;