begin;
do $qa$
declare u uuid; outsider uuid; partner uuid; sid uuid; rid uuid; v jsonb;
begin
 select p.id into u from public.profiles p where p.actif and private.naxa_business_function(p.id)='client'
 and not exists(select 1 from private.naxa_attendance_scope(p.id))
 and not exists(select 1 from public.naxa_professional_assignments a where a.profile_id=p.id and a.statut='active')
 and not exists(select 1 from public.promoteur_pharmacies a where a.promoteur_id=p.id and a.actif)
 and not exists(select 1 from public.exam_staff_assignments a where a.user_id=p.id and a.is_active)
 and p.pharmacie_id is null limit 1;
 if u is null then raise exception 'No clean partner fixture'; end if;
 select p.id into outsider from public.profiles p where p.actif and p.id<>u and private.naxa_business_function(p.id)='client' limit 1;
 insert into public.partners(name,partner_type,status) values('QA synthetic home services','professionnel_domicile','active') returning id into partner;
 insert into public.partner_universes(partner_id,universe_slug,enabled) values(partner,'prestations',true);
 insert into public.admin_partner_dossiers(partner_id,promoteur_id,universe_slug,monthly_fee_fcfa,dossier_status) values(partner,u,'prestations',15000,'validated');
 update public.partner_subscriptions set legacy_access_until=(now() at time zone 'Africa/Douala')::date+1 where partner_id=partner;
 insert into public.partner_members(partner_id,user_id,member_role) values(partner,u,'owner');
 insert into public.naxa_profile_active_roles(profile_id,role_code,pharmacie_id,partner_id) values(u,'prestations',null,partner)
 on conflict(profile_id) do update set role_code='prestations',pharmacie_id=null,partner_id=excluded.partner_id;
 if private.naxa_partner_business_function(u) is distinct from 'prestations' then raise exception 'Canonical partner access failed'; end if;
 perform set_config('request.jwt.claim.sub',u::text,true);
 v:=public.naxa_personal_attendance_state();
 if v->>'scope_kind' is distinct from 'partner' then raise exception 'Partner scope failed'; end if;
 sid:=public.naxa_personal_attendance_start();
 select id into rid from private.naxa_service_reports where source_id=sid and phase='opening';
 if public.naxa_service_report_read(rid)->>'scope_kind' is distinct from 'partner' then raise exception 'Partner report failed'; end if;
 perform set_config('request.jwt.claim.sub',outsider::text,true);
 if public.naxa_service_report_read(rid) is not null then raise exception 'Outsider read'; end if;
 perform set_config('request.jwt.claim.sub',u::text,true);
 if not public.naxa_personal_attendance_end(sid) then raise exception 'Partner close failed'; end if;
 update public.partner_subscriptions set legacy_access_until=(now() at time zone 'Africa/Douala')::date-1 where partner_id=partner;
 if public.naxa_personal_attendance_state() is not null then raise exception 'Expired partner still eligible'; end if;
end $qa$;
select 'PASS' as partner_attendance_replay;
rollback;