-- Replay uniquement : fixture synthétique, aucune livraison de push, transaction annulée.
begin;
do $qa$
declare u uuid; ph uuid; sid uuid:=gen_random_uuid(); opening_id uuid; closing_id uuid; n integer;
begin
 select p.id,p.pharmacie_id into u,ph from public.profiles p join public.pharmacies f on f.id=p.pharmacie_id where p.actif and f.actif and p.fonction_interne='comptable' and not exists(select 1 from public.comptable_service_sessions s where s.comptable_id=p.id and s.ended_at is null) limit 1;
 if u is null then raise exception 'Missing eligible Replay accountant fixture'; end if;
 insert into public.comptable_service_sessions(id,pharmacie_id,comptable_id,started_at) values(sid,ph,u,now()-interval '1 hour');
 select id into opening_id from private.naxa_service_reports where source_id=sid and phase='opening';
 if opening_id is null then raise exception 'Missing opening report'; end if;
 update public.comptable_service_sessions set ended_at=now() where id=sid;
 select id into closing_id from private.naxa_service_reports where source_id=sid and phase='closing' and (metrics->>'duree_minutes')::int>=60;
 if closing_id is null then raise exception 'Missing closing report'; end if;
 update public.comptable_service_sessions set ended_at=ended_at where id=sid;
 select count(*) into n from private.naxa_service_reports where source_id=sid;
 if n<>2 then raise exception 'Duplicate report'; end if;
 if exists(select 1 from private.naxa_service_report_recipients rr join public.notifications a on a.id=rr.notification_id where rr.report_id in(opening_id,closing_id) and (a.user_id is distinct from rr.recipient_id or a.pharmacie_id is not null or a.related_entity_id is distinct from rr.report_id)) then raise exception 'Wrong recipient routing'; end if;
 if not exists(select 1 from private.naxa_service_report_recipients rr join private.notification_push_outbox q on q.notification_id=rr.notification_id and q.recipient_user_id=rr.recipient_id where rr.report_id=closing_id and rr.recipient_id=u) then raise exception 'Missing canonical push queue'; end if;
 perform set_config('request.jwt.claim.sub',u::text,true);
 if public.naxa_service_report_read(closing_id) is null then raise exception 'Owner cannot read'; end if;
 perform set_config('request.jwt.claim.sub',gen_random_uuid()::text,true);
 if public.naxa_service_report_read(closing_id) is not null then raise exception 'Unauthorized read'; end if;
 if has_function_privilege('anon','public.naxa_service_report_read(uuid)','execute') then raise exception 'Anonymous grant'; end if;
end $qa$;
select 'PASS' as service_report_replay;
rollback;
