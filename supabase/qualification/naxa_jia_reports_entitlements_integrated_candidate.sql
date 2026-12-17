-- Candidate only. No historical report jobs backfill. Applies to a disposable lab until all production gates pass.
begin;
set local lock_timeout='1500ms';
set local statement_timeout='30s';
-- Qualifications only. These helpers are private to the reports candidate, not replacements for global production permissions.

create function private.naxa_reports_owner_clear_for_access(p_owner_id uuid)
returns boolean language plpgsql stable security definer set search_path='' as $gate$
declare active_suspension boolean;
begin
 if p_owner_id is null or to_regclass('public.promoteur_suspensions_disciplinaires') is null then return false; end if;
 execute 'select not exists(select 1 from public.promoteur_suspensions_disciplinaires) or exists(select 1 from public.promoteur_suspensions_disciplinaires where promoteur_id=$1 and statut=''active'')'
 into active_suspension using p_owner_id;
 return active_suspension is false;
end $gate$;

CREATE FUNCTION private.naxa_reports_partner_has_current_entitlement(p_partner_id uuid,p_universe text)
 RETURNS boolean
 LANGUAGE sql
 STABLE SECURITY DEFINER
 SET search_path TO ''
AS $function$
  select exists (
    select 1
    from public.admin_partner_dossiers d
    join public.partners pa on pa.id=d.partner_id and pa.status='active'
    join public.partner_universes pu on pu.partner_id=pa.id
      and pu.universe_slug=d.universe_slug and pu.enabled=true
    join public.profiles owner_profile on owner_profile.id=d.promoteur_id and owner_profile.actif=true
    join public.partner_subscriptions s on s.partner_id=d.partner_id and s.universe_slug=d.universe_slug
    where d.partner_id=p_partner_id and d.universe_slug=p_universe
      and d.dossier_status='validated'
      and private.naxa_reports_owner_clear_for_access(d.promoteur_id)
      and (
        (s.status='active' and s.first_confirmed_payment_at is not null and s.first_confirmed_payment_at<=now()
          and s.period_start<=(now() at time zone 'Africa/Douala')::date
          and s.due_date>=(now() at time zone 'Africa/Douala')::date)
        or (s.status in ('pending_payment','active') and s.first_confirmed_payment_at is null
          and s.legacy_access_until is not null
          and s.legacy_access_until>=(now() at time zone 'Africa/Douala')::date)
      )
  );
$function$;
CREATE FUNCTION private.naxa_reports_partner_business_function(p_profile uuid)
 RETURNS text
 LANGUAGE sql
 STABLE SECURITY DEFINER
 SET search_path TO ''
AS $function$
 select case when pa.partner_type='professionnel_domicile' then 'prestations' else ar.role_code end
 from public.naxa_profile_active_roles ar
 join public.profiles p on p.id=ar.profile_id and p.actif=true
 join public.partners pa on pa.id=ar.partner_id and pa.status='active'
 where ar.profile_id=p_profile and ar.partner_id is not null and ar.pharmacie_id is null
   and private.naxa_reports_partner_has_current_entitlement(pa.id,case when pa.partner_type='professionnel_domicile' then 'prestations' else 'parapharmacie' end)
   and (
     (pa.partner_type='parapharmacie'
      and ar.role_code<>'prestations'
      and exists(select 1 from public.naxa_professional_account_domains d
        where d.profile_id=p.id and d.domain_code='PARAPHARMACIE')
      and exists(select 1 from public.naxa_partner_architectures aa
        where aa.partner_id=pa.id and aa.active=true)
      and (
        (ar.role_code='promoteur' and exists(select 1 from public.partner_members pm
          where pm.partner_id=pa.id and pm.user_id=p.id and pm.member_role='owner'))
        or exists(select 1 from public.naxa_partner_professional_assignments a
          where a.profile_id=p.id and a.partner_id=pa.id and a.role_code=ar.role_code
            and a.statut='active' and a.commence_at<=now()
            and (a.expire_at is null or a.expire_at>now()))
      ))
     or
     (pa.partner_type='professionnel_domicile' and ar.role_code='prestations'
      and exists(select 1 from public.partner_universes pu
        where pu.partner_id=pa.id and pu.universe_slug='prestations' and pu.enabled=true)
      and exists(select 1 from public.partner_members pm
        where pm.partner_id=pa.id and pm.user_id=p.id
          and pm.member_role in ('owner','manager','operator')))
   )
 limit 1
$function$;
revoke all on function private.naxa_reports_owner_clear_for_access(uuid),
private.naxa_reports_partner_has_current_entitlement(uuid,text),
private.naxa_reports_partner_business_function(uuid) from public,anon,authenticated,service_role;

-- Replay: naxa_service_event_reports
-- Rapport événementiel de service : réutilise les sessions métier, sans IA ni réseau dans la transaction.
create table private.naxa_service_reports (
 id uuid primary key default gen_random_uuid(),
 source_kind text not null check(source_kind in ('pharmacien','comptable','stock','caisse')),
 source_id uuid not null, phase text not null check(phase in ('opening','closing')),
 pharmacie_id uuid not null, owner_id uuid not null,
 started_at timestamptz not null, occurred_at timestamptz not null,
 metrics jsonb not null check(jsonb_typeof(metrics)='object'),
 created_at timestamptz not null default now(),
 constraint naxa_service_report_event_unique unique(source_kind,source_id,phase)
);
alter table private.naxa_service_reports enable row level security;
revoke all on private.naxa_service_reports from public,anon,authenticated;
create table private.naxa_service_report_recipients (
 report_id uuid not null references private.naxa_service_reports(id),
 recipient_id uuid not null, notification_id uuid not null,
 primary key(report_id,recipient_id)
);
alter table private.naxa_service_report_recipients enable row level security;
revoke all on private.naxa_service_report_recipients from public,anon,authenticated;

-- Destinataires nominatifs uniquement : pas de diffusion générique pharmacie.
create function private.naxa_service_report_targets(p_pharmacie uuid,p_owner uuid)
returns setof uuid language sql stable security definer set search_path=''
as $$
 select p.id from public.profiles p where p.actif is true and (
   p.id=p_owner
   or (p.role::text='promoteur' and exists(select 1 from public.promoteur_pharmacies pp
      where pp.promoteur_id=p.id and pp.pharmacie_id=p_pharmacie and pp.actif is true))
   or (p.role::text='pharmacie' and (
       (p.fonction_interne='responsable' and p.pharmacie_id=p_pharmacie)
       or exists(select 1 from public.naxa_professional_assignments a where a.profile_id=p.id
        and a.pharmacie_id=p_pharmacie and a.fonction='responsable' and a.statut='active'
        and a.commence_at<=now() and (a.expire_at is null or a.expire_at>now()))
   ))
 )
$$;
revoke all on function private.naxa_service_report_targets(uuid,uuid) from public,anon,authenticated;

create function private.naxa_capture_service_report()
returns trigger language plpgsql security definer set search_path=''
as $$
declare r jsonb:=to_jsonb(new); prev jsonb; k text; phase text; sid uuid; ph uuid; owner_id uuid;
 started timestamptz; finished timestamptz; old_finished timestamptz; event_at timestamptz;
 metrics jsonb:='{}'; rid uuid; recipient uuid; nid uuid; label text; count_phase text;
begin
 if tg_op='UPDATE' then prev:=to_jsonb(old); end if;
 sid:=(r->>'id')::uuid;
 case tg_table_name
 when 'pharmacien_service_sessions' then k:='pharmacien'; owner_id:=(r->>'pharmacien_id')::uuid;
 when 'comptable_service_sessions' then k:='comptable'; owner_id:=(r->>'comptable_id')::uuid;
 when 'stock_service_sessions' then k:='stock'; owner_id:=(r->>'gestionnaire_id')::uuid;
 when 'caisses_sessions' then k:='caisse'; owner_id:=(r->>'ouvert_par')::uuid;
 else raise exception 'Unsupported service source';
 end case;
 if k='caisse' then
   select c.pharmacie_id into ph from public.caisses c where c.id=(r->>'caisse_id')::uuid;
   started:=(r->>'ouvert_at')::timestamptz; finished:=(r->>'cloture_at')::timestamptz;
   old_finished:=(prev->>'cloture_at')::timestamptz;
 elsif k='stock' then
   ph:=(r->>'pharmacie_id')::uuid; started:=(r->>'opened_at')::timestamptz;
   finished:=(r->>'closed_at')::timestamptz; old_finished:=(prev->>'closed_at')::timestamptz;
 else
   ph:=(r->>'pharmacie_id')::uuid; started:=(r->>'started_at')::timestamptz;
   finished:=(r->>'ended_at')::timestamptz; old_finished:=(prev->>'ended_at')::timestamptz;
 end if;
 if tg_op='INSERT' and finished is null then phase:='opening'; event_at:=started;
 elsif tg_op='UPDATE' and old_finished is null and finished is not null then phase:='closing'; event_at:=finished;
 else return new; end if;
 if ph is null or owner_id is null or started is null then raise exception 'Incomplete service source'; end if;
 if phase='closing' then metrics:=jsonb_build_object('duree_minutes',greatest(0,floor(extract(epoch from (finished-started))/60))); end if;
 if k='caisse' then
   metrics:=metrics||jsonb_build_object('fond_initial_fcfa',r->'fond_initial');
   if phase='closing' then metrics:=metrics||jsonb_build_object('total_theorique_fcfa',r->'total_theorique','total_compte_fcfa',r->'total_compte','ecart_fcfa',r->'ecart'); end if;
 elsif k='stock' then
   if phase='opening' then metrics:=metrics||jsonb_build_object('inventaire_ouverture','a_realiser');
   else
     count_phase:='closing';
     metrics:=metrics||(select jsonb_build_object('references_comptees',count(*) filter(where counted_quantity is not null),
       'references_en_ecart',count(*) filter(where variance<>0),'references_non_comptees',count(*) filter(where counted_quantity is null))
       from public.stock_service_inventory_counts where session_id=sid and stock_service_inventory_counts.phase=count_phase);
   end if;
 end if;
 insert into private.naxa_service_reports(source_kind,source_id,phase,pharmacie_id,owner_id,started_at,occurred_at,metrics)
 values(k,sid,phase,ph,owner_id,started,event_at,metrics)
 on conflict on constraint naxa_service_report_event_unique do nothing returning id into rid;
 if rid is null then return new; end if;
 label:=case when k='caisse' then case when phase='opening' then 'Ouverture de caisse' else 'Clôture de caisse' end
             else case when phase='opening' then 'Prise de service' else 'Fin de service' end end;
 for recipient in select private.naxa_service_report_targets(ph,owner_id) loop
   insert into public.notifications(user_id,type,titre,corps,related_entity_id)
   values(recipient,'naxa_service_'||phase,label,'Un rapport de service est disponible dans NAXA+.',rid) returning id into nid;
   insert into private.naxa_service_report_recipients values(rid,recipient,nid);
 end loop;
 return new;
end;
$$;
revoke all on function private.naxa_capture_service_report() from public,anon,authenticated;
create trigger naxa_service_report_pharmacien after insert or update of ended_at on public.pharmacien_service_sessions for each row execute function private.naxa_capture_service_report();
create trigger naxa_service_report_comptable after insert or update of ended_at on public.comptable_service_sessions for each row execute function private.naxa_capture_service_report();
create trigger naxa_service_report_stock after insert or update of closed_at on public.stock_service_sessions for each row execute function private.naxa_capture_service_report();
create trigger naxa_service_report_caisse after insert or update of cloture_at on public.caisses_sessions for each row execute function private.naxa_capture_service_report();

-- Un destinataire historique doit encore être actif et autorisé lors de la lecture.
create function public.naxa_service_report_read(p_report uuid)
returns jsonb language sql stable security definer set search_path=''
as $$
 select jsonb_build_object('id',r.id,'source_kind',r.source_kind,'phase',r.phase,
 'pharmacie_id',r.pharmacie_id,'pharmacie',ph.nom,'personnel',coalesce(nullif(concat_ws(' ',p.first_name,p.last_name),''),p.username),
 'started_at',r.started_at,'occurred_at',r.occurred_at,'metrics',r.metrics)
 from private.naxa_service_reports r
 join private.naxa_service_report_recipients rr on rr.report_id=r.id
 join public.pharmacies ph on ph.id=r.pharmacie_id
 left join public.profiles p on p.id=r.owner_id
 where r.id=p_report and rr.recipient_id=(select auth.uid())
 and (select auth.uid()) in (select private.naxa_service_report_targets(r.pharmacie_id,r.owner_id))
$$;
revoke all on function public.naxa_service_report_read(uuid) from public,anon,authenticated;
grant execute on function public.naxa_service_report_read(uuid) to authenticated;


-- Replay: service_report_assignment_recipients
-- Les comptes professionnels modernes ont souvent role=client : l'affectation active est la source d'autorité.
create or replace function private.naxa_service_report_targets(p_pharmacie uuid,p_owner uuid)
returns setof uuid language sql stable security definer set search_path=''
as $$
 select p.id from public.profiles p where p.actif is true and (
   p.id=p_owner
   or (exists(select 1 from public.pharmacies ph where ph.id=p_pharmacie and ph.actif) and (
     (p.role::text='promoteur' and private.naxa_promoteur_valide(p.id)
       and exists(select 1 from public.promoteur_pharmacies pp
       where pp.promoteur_id=p.id and pp.pharmacie_id=p_pharmacie and pp.actif is true))
     or exists(select 1 from public.naxa_professional_assignments a
       where a.profile_id=p.id and a.pharmacie_id=p_pharmacie and a.role_code='responsable'
       and a.statut='active' and a.commence_at<=now() and (a.expire_at is null or a.expire_at>now()))
     or (p.role::text='pharmacie' and p.fonction_interne='responsable' and p.pharmacie_id=p_pharmacie
       and private.naxa_scope_allows(p.id,p_pharmacie,'PHARMACIE'))
   ))
 )
$$;
revoke all on function private.naxa_service_report_targets(uuid,uuid) from public,anon,authenticated;


-- Replay: naxa_personal_attendance
-- Pointage individuel complémentaire : ne remplace ni les sessions de tiroir ni les sessions métier existantes.
create table private.naxa_personal_attendance(
 id uuid primary key default gen_random_uuid(), owner_id uuid not null, pharmacie_id uuid not null,
 role_code text not null check(role_code in ('responsable','pharmacien_assistant','caisse','livreur')),
 started_at timestamptz not null default now(), ended_at timestamptz,
 check(ended_at is null or ended_at>=started_at)
);
create unique index naxa_personal_attendance_open_uq on private.naxa_personal_attendance(owner_id) where ended_at is null;
alter table private.naxa_personal_attendance enable row level security;
revoke all on private.naxa_personal_attendance from public,anon,authenticated;
alter table private.naxa_service_reports drop constraint naxa_service_reports_source_kind_check;
alter table private.naxa_service_reports add constraint naxa_service_reports_source_kind_check check(source_kind in ('pharmacien','comptable','stock','caisse','attendance'));
create or replace function private.naxa_capture_service_report()
returns trigger language plpgsql security definer set search_path=''
as $$
declare r jsonb:=to_jsonb(new); prev jsonb; k text; phase text; sid uuid; ph uuid; owner_id uuid;
 started timestamptz; finished timestamptz; old_finished timestamptz; event_at timestamptz;
 metrics jsonb:='{}'; rid uuid; recipient uuid; nid uuid; label text; count_phase text;
begin
 if tg_op='UPDATE' then prev:=to_jsonb(old); end if;
 sid:=(r->>'id')::uuid;
 case tg_table_name
 when 'pharmacien_service_sessions' then k:='pharmacien'; owner_id:=(r->>'pharmacien_id')::uuid;
 when 'comptable_service_sessions' then k:='comptable'; owner_id:=(r->>'comptable_id')::uuid;
 when 'stock_service_sessions' then k:='stock'; owner_id:=(r->>'gestionnaire_id')::uuid;
 when 'caisses_sessions' then k:='caisse'; owner_id:=(r->>'ouvert_par')::uuid;
 when 'naxa_personal_attendance' then k:='attendance'; owner_id:=(r->>'owner_id')::uuid;
 else raise exception 'Unsupported service source';
 end case;
 if k='caisse' then
   select c.pharmacie_id into ph from public.caisses c where c.id=(r->>'caisse_id')::uuid;
   started:=(r->>'ouvert_at')::timestamptz; finished:=(r->>'cloture_at')::timestamptz;
   old_finished:=(prev->>'cloture_at')::timestamptz;
 elsif k='stock' then
   ph:=(r->>'pharmacie_id')::uuid; started:=(r->>'opened_at')::timestamptz;
   finished:=(r->>'closed_at')::timestamptz; old_finished:=(prev->>'closed_at')::timestamptz;
 else
   ph:=(r->>'pharmacie_id')::uuid; started:=(r->>'started_at')::timestamptz;
   finished:=(r->>'ended_at')::timestamptz; old_finished:=(prev->>'ended_at')::timestamptz;
 end if;
 if tg_op='INSERT' and finished is null then phase:='opening'; event_at:=started;
 elsif tg_op='UPDATE' and old_finished is null and finished is not null then phase:='closing'; event_at:=finished;
 else return new; end if;
 if ph is null or owner_id is null or started is null then raise exception 'Incomplete service source'; end if;
 if phase='closing' then metrics:=jsonb_build_object('duree_minutes',greatest(0,floor(extract(epoch from (finished-started))/60))); end if;
 if k='attendance' then metrics:=metrics||jsonb_build_object('poste',r->>'role_code'); end if;
 if k='caisse' then
   metrics:=metrics||jsonb_build_object('fond_initial_fcfa',r->'fond_initial');
   if phase='closing' then metrics:=metrics||jsonb_build_object('total_theorique_fcfa',r->'total_theorique','total_compte_fcfa',r->'total_compte','ecart_fcfa',r->'ecart'); end if;
 elsif k='stock' then
   if phase='opening' then metrics:=metrics||jsonb_build_object('inventaire_ouverture','a_realiser');
   else
     count_phase:='closing';
     metrics:=metrics||(select jsonb_build_object('references_comptees',count(*) filter(where counted_quantity is not null),
       'references_en_ecart',count(*) filter(where variance<>0),'references_non_comptees',count(*) filter(where counted_quantity is null))
       from public.stock_service_inventory_counts where session_id=sid and stock_service_inventory_counts.phase=count_phase);
   end if;
 end if;
 insert into private.naxa_service_reports(source_kind,source_id,phase,pharmacie_id,owner_id,started_at,occurred_at,metrics)
 values(k,sid,phase,ph,owner_id,started,event_at,metrics)
 on conflict on constraint naxa_service_report_event_unique do nothing returning id into rid;
 if rid is null then return new; end if;
 label:=case when k='caisse' then case when phase='opening' then 'Ouverture de caisse' else 'Clôture de caisse' end
             else case when phase='opening' then 'Prise de service' else 'Fin de service' end end;
 for recipient in select private.naxa_service_report_targets(ph,owner_id) loop
   insert into public.notifications(user_id,type,titre,corps,related_entity_id)
   values(recipient,'naxa_service_'||phase,label,'Un rapport de service est disponible dans NAXA+.',rid) returning id into nid;
   insert into private.naxa_service_report_recipients values(rid,recipient,nid);
 end loop;
 return new;
end;
$$;

create trigger naxa_service_report_attendance after insert or update of ended_at on private.naxa_personal_attendance for each row execute function private.naxa_capture_service_report();

create function public.naxa_personal_attendance_state()
returns jsonb language plpgsql stable security definer set search_path='' as $$
declare u uuid:=auth.uid(); role_code text; ph uuid; current_shift private.naxa_personal_attendance%rowtype;
begin
 if u is null or not exists(select 1 from public.profiles p where p.id=u and p.actif) then return null; end if;
 select * into current_shift from private.naxa_personal_attendance s where s.owner_id=u and s.ended_at is null;
 role_code:=private.naxa_business_function(u); ph:=private.naxa_active_role_pharmacy(u);
 if role_code in ('responsable','pharmacien_assistant','caisse','livreur') and ph is not null
   and private.naxa_scope_allows(u,ph,'PHARMACIE') then
   return jsonb_build_object('eligible',true,'role_code',role_code,'open_id',current_shift.id,'started_at',current_shift.started_at);
 end if;
 if current_shift.id is not null then
   return jsonb_build_object('eligible',false,'role_code',current_shift.role_code,'open_id',current_shift.id,'started_at',current_shift.started_at);
 end if;
 return null;
end $$;
create function public.naxa_personal_attendance_start()
returns uuid language plpgsql security definer set search_path='' as $$
declare u uuid:=auth.uid(); s jsonb; ph uuid; sid uuid;
begin
 s:=public.naxa_personal_attendance_state();
 if s is null or s->>'eligible' is distinct from 'true' then raise exception 'Poste actif autorisé requis'; end if;
 if s->>'open_id' is not null then raise exception 'Service déjà ouvert'; end if;
 ph:=private.naxa_active_role_pharmacy(u);
 insert into private.naxa_personal_attendance(owner_id,pharmacie_id,role_code) values(u,ph,s->>'role_code') returning id into sid;
 return sid;
exception when unique_violation then raise exception 'Service déjà ouvert';
end $$;
create function public.naxa_personal_attendance_end(p_session uuid)
returns boolean language plpgsql security definer set search_path='' as $$
begin
 if auth.uid() is null or not exists(select 1 from public.profiles p where p.id=auth.uid() and p.actif) then raise exception 'Compte actif requis'; end if;
 update private.naxa_personal_attendance set ended_at=now() where id=p_session and owner_id=auth.uid() and ended_at is null;
 if not found then raise exception 'Service introuvable ou déjà clôturé'; end if;
 return true;
end $$;
revoke all on function public.naxa_personal_attendance_state() from public,anon,authenticated;
revoke all on function public.naxa_personal_attendance_start() from public,anon,authenticated;
revoke all on function public.naxa_personal_attendance_end(uuid) from public,anon,authenticated;
grant execute on function public.naxa_personal_attendance_state() to authenticated;
grant execute on function public.naxa_personal_attendance_start() to authenticated;
grant execute on function public.naxa_personal_attendance_end(uuid) to authenticated;


-- Replay: naxa_transversal_service_scope
-- Multi-universe attendance, using existing verified entitlements.
alter table private.naxa_personal_attendance alter column pharmacie_id drop not null;
alter table private.naxa_personal_attendance add column scope_kind text not null default 'pharmacy', add column scope_id uuid;
alter table private.naxa_personal_attendance add constraint naxa_attendance_scope_check check((scope_kind='pharmacy' and pharmacie_id is not null and scope_id is null) or (scope_kind in ('exam','partner') and pharmacie_id is null and scope_id is not null));
alter table private.naxa_personal_attendance drop constraint naxa_personal_attendance_role_code_check;
alter table private.naxa_personal_attendance add constraint naxa_attendance_role_scope_check check(
 (scope_kind='pharmacy' and role_code in ('responsable','pharmacien_assistant','caisse','livreur')) or
 (scope_kind='exam' and role_code in ('directeur','accueil','caissier','comptable','technicien_laboratoire','biologiste','manipulateur_imagerie','radiologue','responsable_qualite','responsable_securite')) or
 (scope_kind='partner' and role_code ~ '^[a-z_]{2,60}$'));
alter table private.naxa_service_reports alter column pharmacie_id drop not null;
alter table private.naxa_service_reports add column scope_kind text not null default 'pharmacy', add column scope_id uuid;
alter table private.naxa_service_reports add constraint naxa_service_report_scope_check check((scope_kind='pharmacy' and pharmacie_id is not null and scope_id is null) or (scope_kind in ('exam','partner') and pharmacie_id is null and scope_id is not null));
create function private.naxa_attendance_scope(p_user uuid)
returns table(scope_kind text,pharmacie_id uuid,scope_id uuid,role_code text)
language sql stable security definer set search_path='' as $$
 with candidates as (
  select 'pharmacy'::text sk,private.naxa_active_role_pharmacy(p_user) ph,null::uuid sid,private.naxa_business_function(p_user) role
  where private.naxa_business_function(p_user) in ('responsable','pharmacien_assistant','caisse','livreur')
    and private.naxa_scope_allows(p_user,private.naxa_active_role_pharmacy(p_user),'PHARMACIE')
  union all
  select 'exam',null,c.id,a.role_key from public.exam_staff_assignments a
   join public.exam_centers c on c.id=a.center_id and c.status='active'
   where a.user_id=p_user and a.is_active and a.active_role and a.revoked_at is null
   and a.role_key in ('directeur','accueil','caissier','comptable','technicien_laboratoire','biologiste','manipulateur_imagerie','radiologue','responsable_qualite','responsable_securite')
   and private.naxa_reports_partner_has_current_entitlement(c.partner_id,'examens')
  union all
  select 'partner',null,ar.partner_id,private.naxa_reports_partner_business_function(p_user)
  from public.naxa_profile_active_roles ar join public.partners pa on pa.id=ar.partner_id
  where ar.profile_id=p_user and private.naxa_reports_partner_business_function(p_user) is not null
    and private.naxa_reports_partner_business_function(p_user) not in ('client','patient','admin')
 )
 select sk,ph,sid,role from candidates where
 (select count(*) from candidates)=1 and exists(select 1 from public.profiles p where p.id=p_user and p.actif)
$$;
revoke all on function private.naxa_attendance_scope(uuid) from public,anon,authenticated;
create function private.naxa_service_scoped_targets(p_kind text,p_ph uuid,p_scope uuid,p_owner uuid)
returns setof uuid language sql stable security definer set search_path='' as $scope$
 select private.naxa_service_report_targets(p_ph,p_owner) where p_kind='pharmacy'
 union
 select p.id from public.profiles p where p.actif and p_kind='exam'
  and exists(select 1 from public.exam_staff_assignments a
    join public.exam_centers c on c.id=a.center_id and c.status='active'
    where a.user_id=p.id and a.center_id=p_scope and a.is_active and a.revoked_at is null
      and (a.role_key='directeur' or (p.id=p_owner and a.active_role))
      and private.naxa_reports_partner_has_current_entitlement(c.partner_id,'examens'))
 union
 select p.id from public.profiles p join public.partners pa on pa.id=p_scope and pa.status='active'
  where p.actif and p_kind='partner'
    and pa.partner_type in ('parapharmacie','professionnel_domicile')
    and private.naxa_reports_partner_has_current_entitlement(pa.id,case when pa.partner_type='professionnel_domicile' then 'prestations' else 'parapharmacie' end)
    and (
      exists(select 1 from public.partner_members pm where pm.user_id=p.id and pm.partner_id=pa.id and pm.member_role in ('owner','manager'))
      or (p.id=p_owner and private.naxa_reports_partner_business_function(p.id) is not null
          and exists(select 1 from public.naxa_profile_active_roles a where a.profile_id=p.id and a.partner_id=pa.id and a.pharmacie_id is null))
    )
$scope$;
revoke all on function private.naxa_service_scoped_targets(text,uuid,uuid,uuid) from public,anon,authenticated;
create or replace function private.naxa_capture_service_report()
returns trigger language plpgsql security definer set search_path=''
as $$
declare r jsonb:=to_jsonb(new); prev jsonb; k text; phase text; sid uuid; ph uuid; owner_id uuid;
 started timestamptz; finished timestamptz; old_finished timestamptz; event_at timestamptz;
 metrics jsonb:='{}'; rid uuid; recipient uuid; nid uuid; label text; count_phase text; sk text:='pharmacy'; scope uuid;
begin
 if tg_op='UPDATE' then prev:=to_jsonb(old); end if;
 sid:=(r->>'id')::uuid;
 case tg_table_name
 when 'pharmacien_service_sessions' then k:='pharmacien'; owner_id:=(r->>'pharmacien_id')::uuid;
 when 'comptable_service_sessions' then k:='comptable'; owner_id:=(r->>'comptable_id')::uuid;
 when 'stock_service_sessions' then k:='stock'; owner_id:=(r->>'gestionnaire_id')::uuid;
 when 'caisses_sessions' then k:='caisse'; owner_id:=(r->>'ouvert_par')::uuid;
 when 'naxa_personal_attendance' then k:='attendance'; owner_id:=(r->>'owner_id')::uuid;
 else raise exception 'Unsupported service source';
 end case;
 if k='caisse' then
   select c.pharmacie_id into ph from public.caisses c where c.id=(r->>'caisse_id')::uuid;
   started:=(r->>'ouvert_at')::timestamptz; finished:=(r->>'cloture_at')::timestamptz;
   old_finished:=(prev->>'cloture_at')::timestamptz;
 elsif k='stock' then
   ph:=(r->>'pharmacie_id')::uuid; started:=(r->>'opened_at')::timestamptz;
   finished:=(r->>'closed_at')::timestamptz; old_finished:=(prev->>'closed_at')::timestamptz;
 else
   ph:=(r->>'pharmacie_id')::uuid; started:=(r->>'started_at')::timestamptz;
   finished:=(r->>'ended_at')::timestamptz; old_finished:=(prev->>'ended_at')::timestamptz;
 end if;
 if tg_op='INSERT' and finished is null then phase:='opening'; event_at:=started;
 elsif tg_op='UPDATE' and old_finished is null and finished is not null then phase:='closing'; event_at:=finished;
 else return new; end if;
 if k='attendance' then sk:=coalesce(r->>'scope_kind','pharmacy'); scope:=(r->>'scope_id')::uuid; end if;
 if (sk='pharmacy' and ph is null) or (sk<>'pharmacy' and scope is null) or owner_id is null or started is null then raise exception 'Incomplete service source'; end if;
 if phase='closing' then metrics:=jsonb_build_object('duree_minutes',greatest(0,floor(extract(epoch from (finished-started))/60))); end if;
 if k='attendance' then metrics:=metrics||jsonb_build_object('poste',r->>'role_code'); end if;
 if k='caisse' then
   metrics:=metrics||jsonb_build_object('fond_initial_fcfa',r->'fond_initial');
   if phase='closing' then metrics:=metrics||jsonb_build_object('total_theorique_fcfa',r->'total_theorique','total_compte_fcfa',r->'total_compte','ecart_fcfa',r->'ecart'); end if;
 elsif k='stock' then
   if phase='opening' then metrics:=metrics||jsonb_build_object('inventaire_ouverture','a_realiser');
   else
     count_phase:='closing';
     metrics:=metrics||(select jsonb_build_object('references_comptees',count(*) filter(where counted_quantity is not null),
       'references_en_ecart',count(*) filter(where variance<>0),'references_non_comptees',count(*) filter(where counted_quantity is null))
       from public.stock_service_inventory_counts where session_id=sid and stock_service_inventory_counts.phase=count_phase);
   end if;
 end if;
 insert into private.naxa_service_reports(source_kind,source_id,phase,pharmacie_id,owner_id,started_at,occurred_at,metrics,scope_kind,scope_id)
 values(k,sid,phase,ph,owner_id,started,event_at,metrics,sk,scope)
 on conflict on constraint naxa_service_report_event_unique do nothing returning id into rid;
 if rid is null then return new; end if;
 label:=case when k='caisse' then case when phase='opening' then 'Ouverture de caisse' else 'Clôture de caisse' end
             else case when phase='opening' then 'Prise de service' else 'Fin de service' end end;
 for recipient in select private.naxa_service_scoped_targets(sk,ph,scope,owner_id) loop
   insert into public.notifications(user_id,type,titre,corps,related_entity_id)
   values(recipient,'naxa_service_'||phase,label,'Un rapport de service est disponible dans NAXA+.',rid) returning id into nid;
   insert into private.naxa_service_report_recipients(report_id,recipient_id,notification_id) values(rid,recipient,nid);
 end loop;
 return new;
end;
$$;


create or replace function public.naxa_personal_attendance_state()
returns jsonb language plpgsql stable security definer set search_path='' as $$
declare u uuid:=auth.uid(); s record; cur private.naxa_personal_attendance%rowtype;
begin
 if u is null or not exists(select 1 from public.profiles p where p.id=u and p.actif) then return null; end if;
 select * into cur from private.naxa_personal_attendance a where a.owner_id=u and a.ended_at is null;
 select * into s from private.naxa_attendance_scope(u);
 if cur.id is not null then return jsonb_build_object('eligible',s.scope_kind is not null,'role_code',cur.role_code,'scope_kind',cur.scope_kind,'open_id',cur.id,'started_at',cur.started_at); end if;
 if s.scope_kind is null then return null; end if;
 return jsonb_build_object('eligible',true,'role_code',s.role_code,'scope_kind',s.scope_kind,'open_id',null,'started_at',null);
end $$;
create or replace function public.naxa_personal_attendance_start()
returns uuid language plpgsql security definer set search_path='' as $$
declare u uuid:=auth.uid(); s record; sid uuid;
begin
 select * into s from private.naxa_attendance_scope(u);
 if s.scope_kind is null then raise exception 'Poste actif autorisé et non ambigu requis'; end if;
 insert into private.naxa_personal_attendance(owner_id,pharmacie_id,role_code,scope_kind,scope_id)
 values(u,s.pharmacie_id,s.role_code,s.scope_kind,s.scope_id) returning id into sid;
 return sid;
exception when unique_violation then raise exception 'Service déjà ouvert';
end $$;
create or replace function public.naxa_service_report_read(p_report uuid)
returns jsonb language sql stable security definer set search_path='' as $$
 select jsonb_build_object('id',r.id,'source_kind',r.source_kind,'phase',r.phase,'scope_kind',r.scope_kind,
 'pharmacie_id',r.pharmacie_id,'pharmacie',coalesce(ph.nom,c.display_name,pa.name),'personnel',coalesce(nullif(concat_ws(' ',p.first_name,p.last_name),''),p.username),
 'started_at',r.started_at,'occurred_at',r.occurred_at,'metrics',r.metrics)
 from private.naxa_service_reports r join private.naxa_service_report_recipients rr on rr.report_id=r.id
 left join public.pharmacies ph on ph.id=r.pharmacie_id
 left join public.exam_centers c on r.scope_kind='exam' and c.id=r.scope_id
 left join public.partners pa on r.scope_kind='partner' and pa.id=r.scope_id
 left join public.profiles p on p.id=r.owner_id
 where r.id=p_report and rr.recipient_id=(select auth.uid())
 and (select auth.uid()) in (select private.naxa_service_scoped_targets(r.scope_kind,r.pharmacie_id,r.scope_id,r.owner_id))
$$;


-- Replay: naxa_service_ai_queue_receipts
-- Persistent report analysis and explicit recipient acknowledgement. No network in SQL.
alter table private.naxa_service_report_recipients add column acknowledged_at timestamptz;
create table private.naxa_service_ai_jobs(
 report_id uuid primary key references private.naxa_service_reports(id),
 state text not null default 'pending' check(state in ('pending','processing','done','exhausted')),
 claim_token uuid, claimed_at timestamptz, attempt_count integer not null default 0,
 result jsonb, finished_at timestamptz, created_at timestamptz not null default now()
);
alter table private.naxa_service_ai_jobs enable row level security;
revoke all on private.naxa_service_ai_jobs from public,anon,authenticated;
create index naxa_service_ai_jobs_claim_idx on private.naxa_service_ai_jobs(state,created_at);
create function private.naxa_enqueue_service_ai() returns trigger language plpgsql security definer set search_path='' as $$
begin insert into private.naxa_service_ai_jobs(report_id) values(new.id) on conflict do nothing; return new; end $$;
revoke all on function private.naxa_enqueue_service_ai() from public,anon,authenticated;
create trigger naxa_enqueue_service_ai after insert on private.naxa_service_reports for each row execute function private.naxa_enqueue_service_ai();
-- Historical reports deliberately not queued during migration.
create function public.naxa_service_ai_claim(p_report uuid default null)
returns jsonb language plpgsql security definer set search_path='' as $$
declare rid uuid; token uuid:=gen_random_uuid(); v jsonb;
begin
 update private.naxa_service_ai_jobs set state='exhausted',claim_token=null where state='processing' and attempt_count>=3 and claimed_at<clock_timestamp()-interval '2 minutes';
 select j.report_id into rid from private.naxa_service_ai_jobs j join private.naxa_service_reports r on r.id=j.report_id
 where (p_report is null or j.report_id=p_report) and (j.state='pending' or (j.state='processing' and j.claimed_at<clock_timestamp()-interval '2 minutes'))
 and j.attempt_count<3
 and exists(select 1 from private.naxa_service_report_recipients rr where rr.report_id=r.id and rr.recipient_id in
 (select private.naxa_service_scoped_targets(r.scope_kind,r.pharmacie_id,r.scope_id,r.owner_id)))
 order by j.created_at,j.report_id limit 1 for update of j skip locked;
 if rid is null then return null; end if;
 update private.naxa_service_ai_jobs set state='processing',claim_token=token,claimed_at=clock_timestamp(),attempt_count=attempt_count+1 where report_id=rid;
 select jsonb_build_object('report_id',r.id,'claim_token',token,'report',jsonb_build_object('source_kind',r.source_kind,'phase',r.phase,'metrics',r.metrics)) into v from private.naxa_service_reports r where r.id=rid;
 return v;
end $$;
create function public.naxa_service_ai_finish(p_report uuid,p_claim uuid,p_result jsonb)
returns boolean language plpgsql security definer set search_path='' as $$
begin
 if jsonb_typeof(p_result) is distinct from 'object' or coalesce(p_result->>'status','') not in ('local','disponible')
 or jsonb_typeof(p_result->'actions') is distinct from 'array' or jsonb_typeof(p_result->'points') is distinct from 'array'
 then raise exception 'Invalid analysis result'; end if;
 if jsonb_array_length(p_result->'actions')>10 or jsonb_array_length(p_result->'points')>3
 or length(p_result::text)>6500 or exists(select 1 from jsonb_object_keys(p_result) k where k not in ('status','actions','points','provider'))
 or exists(select 1 from jsonb_array_elements((p_result->'actions')||(p_result->'points')) x where jsonb_typeof(x)<>'string' or length(x#>>'{}')>500)
 or (p_result ? 'provider' and coalesce(p_result->>'provider','') not in ('gemini','groq'))
 then raise exception 'Invalid analysis result'; end if;
 update private.naxa_service_ai_jobs set state='done',result=p_result,finished_at=clock_timestamp(),claim_token=null
 where report_id=p_report and claim_token=p_claim and state='processing'
 and exists(select 1 from private.naxa_service_reports r
  join private.naxa_service_report_recipients rr on rr.report_id=r.id
  where r.id=p_report and rr.recipient_id in
    (select private.naxa_service_scoped_targets(r.scope_kind,r.pharmacie_id,r.scope_id,r.owner_id)));
 return found;
end $$;
revoke all on function public.naxa_service_ai_claim(uuid),public.naxa_service_ai_finish(uuid,uuid,jsonb) from public,anon,authenticated;
grant execute on function public.naxa_service_ai_claim(uuid),public.naxa_service_ai_finish(uuid,uuid,jsonb) to service_role;
create or replace function public.naxa_service_report_read(p_report uuid)
returns jsonb language sql stable security definer set search_path='' as $$
 select jsonb_build_object('id',r.id,'source_kind',r.source_kind,'phase',r.phase,'scope_kind',r.scope_kind,
 'pharmacie_id',r.pharmacie_id,'pharmacie',coalesce(ph.nom,c.display_name,pa.name),'personnel',coalesce(nullif(concat_ws(' ',p.first_name,p.last_name),''),p.username),
 'started_at',r.started_at,'occurred_at',r.occurred_at,'metrics',r.metrics,'acknowledged_at',rr.acknowledged_at,
 'analysis',j.result,'analysis_state',coalesce(j.state,'pending'),
 'push_status',(select q.status from private.notification_push_outbox q where q.notification_id=rr.notification_id and q.recipient_user_id=rr.recipient_id limit 1))
 from private.naxa_service_reports r join private.naxa_service_report_recipients rr on rr.report_id=r.id
 left join public.pharmacies ph on ph.id=r.pharmacie_id
 left join public.exam_centers c on r.scope_kind='exam' and c.id=r.scope_id
 left join public.partners pa on r.scope_kind='partner' and pa.id=r.scope_id
 left join public.profiles p on p.id=r.owner_id
 left join private.naxa_service_ai_jobs j on j.report_id=r.id
 where r.id=p_report and rr.recipient_id=(select auth.uid())
 and (select auth.uid()) in (select private.naxa_service_scoped_targets(r.scope_kind,r.pharmacie_id,r.scope_id,r.owner_id))
$$;
create function public.naxa_service_report_ack(p_report uuid)
returns boolean language plpgsql security definer set search_path='' as $$
begin
 if public.naxa_service_report_read(p_report) is null then return false; end if;
 update private.naxa_service_report_recipients set acknowledged_at=coalesce(acknowledged_at,clock_timestamp()) where report_id=p_report and recipient_id=auth.uid();
 return found;
end $$;
revoke all on function public.naxa_service_report_ack(uuid) from public,anon,authenticated;
grant execute on function public.naxa_service_report_ack(uuid) to authenticated;


-- Replay: naxa_service_breaks_security_summary
-- Breaks: actual server timestamps; no retroactive creation, no change to scheduling or payroll.
create table private.naxa_attendance_breaks(
 id uuid primary key default gen_random_uuid(),
 session_id uuid not null references private.naxa_personal_attendance(id),
 started_at timestamptz not null default clock_timestamp(), ended_at timestamptz,
 check(ended_at is null or ended_at>=started_at)
);
create unique index naxa_attendance_one_break on private.naxa_attendance_breaks(session_id) where ended_at is null;
alter table private.naxa_attendance_breaks enable row level security;
revoke all on private.naxa_attendance_breaks from public,anon,authenticated;
create function public.naxa_personal_attendance_pause(p_session uuid,p_resume boolean)
returns boolean language plpgsql security definer set search_path='' as $$
declare s private.naxa_personal_attendance%rowtype; u uuid:=auth.uid();
begin
 if u is null or p_resume is null or not exists(select 1 from public.profiles p where p.id=u and p.actif) then raise exception 'Compte actif requis'; end if;
 select * into s from private.naxa_personal_attendance a where a.id=p_session and a.owner_id=u and a.ended_at is null for update;
 if not found then raise exception 'Service introuvable'; end if;
 if p_resume then
  update private.naxa_attendance_breaks set ended_at=clock_timestamp() where session_id=p_session and ended_at is null;
  return found;
 end if;
 if not exists(select 1 from private.naxa_attendance_scope(u) a where a.scope_kind=s.scope_kind and a.pharmacie_id is not distinct from s.pharmacie_id and a.scope_id is not distinct from s.scope_id and a.role_code=s.role_code) then raise exception 'Affectation active requise'; end if;
 insert into private.naxa_attendance_breaks(session_id) values(p_session) on conflict(session_id) where ended_at is null do nothing;
 return found;
end $$;
revoke all on function public.naxa_personal_attendance_pause(uuid,boolean) from public,anon,authenticated;
grant execute on function public.naxa_personal_attendance_pause(uuid,boolean) to authenticated;
create or replace function public.naxa_personal_attendance_end(p_session uuid)
returns boolean language plpgsql security definer set search_path='' as $$
declare s private.naxa_personal_attendance%rowtype; t timestamptz;
begin
 if auth.uid() is null or not exists(select 1 from public.profiles p where p.id=auth.uid() and p.actif) then raise exception 'Compte actif requis'; end if;
 select * into s from private.naxa_personal_attendance a where a.id=p_session and a.owner_id=auth.uid() and a.ended_at is null for update;
 if not found then raise exception 'Service introuvable ou déjà clôturé'; end if;
 t:=clock_timestamp();
 update private.naxa_attendance_breaks set ended_at=t where session_id=p_session and ended_at is null;
 update private.naxa_personal_attendance set ended_at=t where id=p_session;
 return true;
end $$;
create or replace function public.naxa_personal_attendance_state()
returns jsonb language plpgsql stable security definer set search_path='' as $$
declare u uuid:=auth.uid(); s record; cur private.naxa_personal_attendance%rowtype;
begin
 if u is null or not exists(select 1 from public.profiles p where p.id=u and p.actif) then return null; end if;
 select * into cur from private.naxa_personal_attendance a where a.owner_id=u and a.ended_at is null;
 select * into s from private.naxa_attendance_scope(u);
 if cur.id is not null then return jsonb_build_object('eligible',s.scope_kind is not null,'role_code',cur.role_code,'scope_kind',cur.scope_kind,'open_id',cur.id,'started_at',cur.started_at,'pause_active',exists(select 1 from private.naxa_attendance_breaks b where b.session_id=cur.id and b.ended_at is null)); end if;
 if s.scope_kind is null then return null; end if;
 return jsonb_build_object('eligible',true,'role_code',s.role_code,'scope_kind',s.scope_kind,'open_id',null,'started_at',null);
end $$;

create or replace function private.naxa_capture_service_report()
returns trigger language plpgsql security definer set search_path=''
as $$
declare r jsonb:=to_jsonb(new); prev jsonb; k text; phase text; sid uuid; ph uuid; owner_id uuid;
 started timestamptz; finished timestamptz; old_finished timestamptz; event_at timestamptz;
 metrics jsonb:='{}'; rid uuid; recipient uuid; nid uuid; label text; count_phase text; sk text:='pharmacy'; scope uuid;
begin
 if tg_op='UPDATE' then prev:=to_jsonb(old); end if;
 sid:=(r->>'id')::uuid;
 case tg_table_name
 when 'pharmacien_service_sessions' then k:='pharmacien'; owner_id:=(r->>'pharmacien_id')::uuid;
 when 'comptable_service_sessions' then k:='comptable'; owner_id:=(r->>'comptable_id')::uuid;
 when 'stock_service_sessions' then k:='stock'; owner_id:=(r->>'gestionnaire_id')::uuid;
 when 'caisses_sessions' then k:='caisse'; owner_id:=(r->>'ouvert_par')::uuid;
 when 'naxa_personal_attendance' then k:='attendance'; owner_id:=(r->>'owner_id')::uuid;
 else raise exception 'Unsupported service source';
 end case;
 if k='caisse' then
   select c.pharmacie_id into ph from public.caisses c where c.id=(r->>'caisse_id')::uuid;
   started:=(r->>'ouvert_at')::timestamptz; finished:=(r->>'cloture_at')::timestamptz;
   old_finished:=(prev->>'cloture_at')::timestamptz;
 elsif k='stock' then
   ph:=(r->>'pharmacie_id')::uuid; started:=(r->>'opened_at')::timestamptz;
   finished:=(r->>'closed_at')::timestamptz; old_finished:=(prev->>'closed_at')::timestamptz;
 else
   ph:=(r->>'pharmacie_id')::uuid; started:=(r->>'started_at')::timestamptz;
   finished:=(r->>'ended_at')::timestamptz; old_finished:=(prev->>'ended_at')::timestamptz;
 end if;
 if tg_op='INSERT' and finished is null then phase:='opening'; event_at:=started;
 elsif tg_op='UPDATE' and old_finished is null and finished is not null then phase:='closing'; event_at:=finished;
 else return new; end if;
 if k='attendance' then sk:=coalesce(r->>'scope_kind','pharmacy'); scope:=(r->>'scope_id')::uuid; end if;
 if (sk='pharmacy' and ph is null) or (sk<>'pharmacy' and scope is null) or owner_id is null or started is null then raise exception 'Incomplete service source'; end if;
 if phase='closing' then metrics:=jsonb_build_object('duree_minutes',greatest(0,floor(extract(epoch from (finished-started))/60))); end if;
 if k='attendance' then
   metrics:=metrics||jsonb_build_object('poste',r->>'role_code');
   if phase='closing' then
     metrics:=metrics||(select jsonb_build_object('pauses_count',count(*),'pauses_minutes',coalesce(floor(sum(extract(epoch from (least(coalesce(b.ended_at,finished),finished)-b.started_at)))/60),0)) from private.naxa_attendance_breaks b where b.session_id=sid);
   end if;
 end if;
 -- Site-wide technical signals, never evidence about individual behaviour.
 if phase='closing' and sk='pharmacy' then
   metrics:=metrics||(select jsonb_build_object('security_signals_site',count(*),'security_pending_site',count(*) filter(where ev.status in ('new','acknowledged','in_review')))
     from public.naxa_security_events ev where ev.pharmacie_id=ph and ev.detected_at>=started and ev.detected_at<=finished and ev.status<>'false_positive');
 end if;
 if k='caisse' then
   metrics:=metrics||jsonb_build_object('fond_initial_fcfa',r->'fond_initial');
   if phase='closing' then metrics:=metrics||jsonb_build_object('total_theorique_fcfa',r->'total_theorique','total_compte_fcfa',r->'total_compte','ecart_fcfa',r->'ecart'); end if;
 elsif k='stock' then
   if phase='opening' then metrics:=metrics||jsonb_build_object('inventaire_ouverture','a_realiser');
   else
     count_phase:='closing';
     metrics:=metrics||(select jsonb_build_object('references_comptees',count(*) filter(where counted_quantity is not null),
       'references_en_ecart',count(*) filter(where variance<>0),'references_non_comptees',count(*) filter(where counted_quantity is null))
       from public.stock_service_inventory_counts where session_id=sid and stock_service_inventory_counts.phase=count_phase);
   end if;
 end if;
 insert into private.naxa_service_reports(source_kind,source_id,phase,pharmacie_id,owner_id,started_at,occurred_at,metrics,scope_kind,scope_id)
 values(k,sid,phase,ph,owner_id,started,event_at,metrics,sk,scope)
 on conflict on constraint naxa_service_report_event_unique do nothing returning id into rid;
 if rid is null then return new; end if;
 label:=case when k='caisse' then case when phase='opening' then 'Ouverture de caisse' else 'Clôture de caisse' end
             else case when phase='opening' then 'Prise de service' else 'Fin de service' end end;
 for recipient in select private.naxa_service_scoped_targets(sk,ph,scope,owner_id) loop
   insert into public.notifications(user_id,type,titre,corps,related_entity_id)
   values(recipient,'naxa_service_'||phase,label,'Un rapport de service est disponible dans NAXA+.',rid) returning id into nid;
   insert into private.naxa_service_report_recipients(report_id,recipient_id,notification_id) values(rid,recipient,nid);
 end loop;
 return new;
end;
$$;





-- Replay: naxa_stock_opening_report_security_scope
-- Immutable inventory-completion snapshot distinct from opening service, never inferred from zero rows.
alter table private.naxa_service_reports drop constraint naxa_service_reports_source_kind_check;
alter table private.naxa_service_reports add constraint naxa_service_reports_source_kind_check check(source_kind in ('pharmacien','comptable','stock','caisse','attendance','stock_inventory'));
create function private.naxa_stock_opening_report(p_session uuid)
returns void language plpgsql security definer set search_path='' as $$
declare s public.stock_service_sessions%rowtype; m jsonb; n int; missing int; rid uuid; recipient uuid; nid uuid;
begin
 select * into s from public.stock_service_sessions where id=p_session for update;
 if not found or s.status<>'open' then return; end if;
 select count(*),count(*) filter(where counted_quantity is null),jsonb_build_object('references_comptees',count(*) filter(where counted_quantity is not null),'references_en_ecart',count(*) filter(where variance<>0),'references_non_comptees',count(*) filter(where counted_quantity is null),'inventaire_ouverture','termine')
 into n,missing,m from public.stock_service_inventory_counts where session_id=p_session and phase='opening';
 if n=0 or missing<>0 then return; end if;
 insert into private.naxa_service_reports(source_kind,source_id,phase,pharmacie_id,owner_id,started_at,occurred_at,metrics)
 values('stock_inventory',s.id,'opening',s.pharmacie_id,s.gestionnaire_id,s.opened_at,clock_timestamp(),m)
 on conflict on constraint naxa_service_report_event_unique do nothing returning id into rid;
 if rid is null then return; end if;
 for recipient in select private.naxa_service_report_targets(s.pharmacie_id,s.gestionnaire_id) loop
   insert into public.notifications(user_id,type,titre,corps,related_entity_id)
   values(recipient,'naxa_service_opening','Inventaire de prise de service terminé','Un rapport de service est disponible dans NAXA+.',rid) returning id into nid;
   insert into private.naxa_service_report_recipients(report_id,recipient_id,notification_id) values(rid,recipient,nid);
 end loop;
end $$;
revoke all on function private.naxa_stock_opening_report(uuid) from public,anon,authenticated;
CREATE OR REPLACE FUNCTION public.stock_service_record_count(p_session uuid, p_phase text, p_counts jsonb)
 RETURNS integer
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare v_session public.stock_service_sessions%rowtype; it jsonb; v_product uuid; v_count integer; v_expected integer; v_written integer:=0;
begin
  if auth.uid() is null then raise exception 'Connexion requise'; end if;
  if p_phase not in ('opening','closing') then raise exception 'Phase d’inventaire invalide'; end if;
  if jsonb_typeof(p_counts)<>'array' or jsonb_array_length(p_counts)>5000 then
    raise exception 'Liste de comptage invalide';
  end if;

  select * into v_session from public.stock_service_sessions where id=p_session for update;
  if not found then raise exception 'Session introuvable'; end if;
  if not (private.is_admin() or private.naxa_scope_allows(auth.uid(),v_session.pharmacie_id,'PHARMACIE')
    or public.naxa_has_active_professional_assignment(auth.uid(),v_session.pharmacie_id,'gestionnaire_stock')
    or public.naxa_has_active_professional_assignment(auth.uid(),v_session.pharmacie_id,'magasinier')) then
    raise exception 'Affectation Stock absente ou expirée pour cette pharmacie';
  end if;
  if v_session.gestionnaire_id<>auth.uid() and not private.is_admin() then
    raise exception 'Seul le gestionnaire responsable peut saisir cet inventaire';
  end if;
  if v_session.status<>'open' then raise exception 'Session de service déjà clôturée'; end if;
  if p_phase='closing' and exists(select 1 from public.stock_service_inventory_counts
    where session_id=p_session and phase='opening' and counted_quantity is null) then
    raise exception 'Terminez d’abord le comptage de prise de service';
  end if;

  for it in select value from jsonb_array_elements(p_counts) loop
    v_product := (it->>'produit_id')::uuid;
    v_count := (it->>'quantite_comptee')::integer;
    if v_count is null or v_count<0 then raise exception 'Quantité comptée invalide'; end if;

    select c.expected_quantity into v_expected
    from public.stock_service_inventory_counts c
    where c.session_id=p_session and c.phase=p_phase and c.produit_id=v_product
    for update;

    if not found then
      if not exists(select 1 from public.stocks s
        where s.pharmacie_id=v_session.pharmacie_id and s.produit_id=v_product) then
        raise exception 'Produit hors stock de cette pharmacie';
      end if;
      select greatest(s.quantite,0) into v_expected from public.stocks s
        where s.pharmacie_id=v_session.pharmacie_id and s.produit_id=v_product;
      insert into public.stock_service_inventory_counts(session_id,phase,produit_id,expected_quantity,counted_quantity,counted_by,counted_at)
      values(p_session,p_phase,v_product,v_expected,v_count,auth.uid(),now());
    else
      update public.stock_service_inventory_counts
        set counted_quantity=v_count,counted_by=auth.uid(),counted_at=now()
        where session_id=p_session and phase=p_phase and produit_id=v_product;
    end if;
    v_written:=v_written+1;
  end loop;
  if p_phase='opening' and v_written>0 then perform private.naxa_stock_opening_report(p_session); end if;
  return v_written;
end;
$function$
;
create or replace function private.naxa_capture_service_report()
returns trigger language plpgsql security definer set search_path=''
as $$
declare r jsonb:=to_jsonb(new); prev jsonb; k text; phase text; sid uuid; ph uuid; owner_id uuid;
 started timestamptz; finished timestamptz; old_finished timestamptz; event_at timestamptz;
 metrics jsonb:='{}'; rid uuid; recipient uuid; nid uuid; label text; count_phase text; sk text:='pharmacy'; scope uuid;
begin
 if tg_op='UPDATE' then prev:=to_jsonb(old); end if;
 sid:=(r->>'id')::uuid;
 case tg_table_name
 when 'pharmacien_service_sessions' then k:='pharmacien'; owner_id:=(r->>'pharmacien_id')::uuid;
 when 'comptable_service_sessions' then k:='comptable'; owner_id:=(r->>'comptable_id')::uuid;
 when 'stock_service_sessions' then k:='stock'; owner_id:=(r->>'gestionnaire_id')::uuid;
 when 'caisses_sessions' then k:='caisse'; owner_id:=(r->>'ouvert_par')::uuid;
 when 'naxa_personal_attendance' then k:='attendance'; owner_id:=(r->>'owner_id')::uuid;
 else raise exception 'Unsupported service source';
 end case;
 if k='caisse' then
   select c.pharmacie_id into ph from public.caisses c where c.id=(r->>'caisse_id')::uuid;
   started:=(r->>'ouvert_at')::timestamptz; finished:=(r->>'cloture_at')::timestamptz;
   old_finished:=(prev->>'cloture_at')::timestamptz;
 elsif k='stock' then
   ph:=(r->>'pharmacie_id')::uuid; started:=(r->>'opened_at')::timestamptz;
   finished:=(r->>'closed_at')::timestamptz; old_finished:=(prev->>'closed_at')::timestamptz;
 else
   ph:=(r->>'pharmacie_id')::uuid; started:=(r->>'started_at')::timestamptz;
   finished:=(r->>'ended_at')::timestamptz; old_finished:=(prev->>'ended_at')::timestamptz;
 end if;
 if tg_op='INSERT' and finished is null then phase:='opening'; event_at:=started;
 elsif tg_op='UPDATE' and old_finished is null and finished is not null then phase:='closing'; event_at:=finished;
 else return new; end if;
 if k='attendance' then sk:=coalesce(r->>'scope_kind','pharmacy'); scope:=(r->>'scope_id')::uuid; end if;
 if (sk='pharmacy' and ph is null) or (sk<>'pharmacy' and scope is null) or owner_id is null or started is null then raise exception 'Incomplete service source'; end if;
 if phase='closing' then metrics:=jsonb_build_object('duree_minutes',greatest(0,floor(extract(epoch from (finished-started))/60))); end if;
 if k='attendance' then
   metrics:=metrics||jsonb_build_object('poste',r->>'role_code');
   if phase='closing' then
     metrics:=metrics||(select jsonb_build_object('pauses_count',count(*),'pauses_minutes',coalesce(floor(sum(extract(epoch from (least(coalesce(b.ended_at,finished),finished)-b.started_at)))/60),0)) from private.naxa_attendance_breaks b where b.session_id=sid);
   end if;
 end if;
 -- Site-wide technical signals, never evidence about individual behaviour.
 if phase='closing' and sk='pharmacy' and k='attendance' and r->>'role_code'='responsable' and exists(select 1 from public.naxa_security_installations i where i.pharmacie_id=ph and i.status='pilot_active' and i.legal_review_status='approved' and i.privacy_notice_status='approved') then
   metrics:=metrics||(select jsonb_build_object('security_signals_site',count(*),'security_pending_site',count(*) filter(where ev.status in ('new','acknowledged','in_review')))
     from public.naxa_security_events ev where ev.pharmacie_id=ph and ev.detected_at>=started and ev.detected_at<=finished and ev.status<>'false_positive');
 end if;
 if k='caisse' then
   metrics:=metrics||jsonb_build_object('fond_initial_fcfa',r->'fond_initial');
   if phase='closing' then metrics:=metrics||jsonb_build_object('total_theorique_fcfa',r->'total_theorique','total_compte_fcfa',r->'total_compte','ecart_fcfa',r->'ecart'); end if;
 elsif k='stock' then
   if phase='opening' then metrics:=metrics||jsonb_build_object('inventaire_ouverture','a_realiser');
   else
     count_phase:='closing';
     metrics:=metrics||(select jsonb_build_object('references_comptees',count(*) filter(where counted_quantity is not null),
       'references_en_ecart',count(*) filter(where variance<>0),'references_non_comptees',count(*) filter(where counted_quantity is null))
       from public.stock_service_inventory_counts where session_id=sid and stock_service_inventory_counts.phase=count_phase);
   end if;
 end if;
 insert into private.naxa_service_reports(source_kind,source_id,phase,pharmacie_id,owner_id,started_at,occurred_at,metrics,scope_kind,scope_id)
 values(k,sid,phase,ph,owner_id,started,event_at,metrics,sk,scope)
 on conflict on constraint naxa_service_report_event_unique do nothing returning id into rid;
 if rid is null then return new; end if;
 label:=case when k='caisse' then case when phase='opening' then 'Ouverture de caisse' else 'Clôture de caisse' end
             else case when phase='opening' then 'Prise de service' else 'Fin de service' end end;
 for recipient in select private.naxa_service_scoped_targets(sk,ph,scope,owner_id) loop
   insert into public.notifications(user_id,type,titre,corps,related_entity_id)
   values(recipient,'naxa_service_'||phase,label,'Un rapport de service est disponible dans NAXA+.',rid) returning id into nid;
   insert into private.naxa_service_report_recipients(report_id,recipient_id,notification_id) values(rid,recipient,nid);
 end loop;
 return new;
end;
$$;





-- Final ACL assertions run before commit.
do $gate$
begin
 if has_function_privilege('anon','public.naxa_service_report_read(uuid)','execute')
 or has_function_privilege('authenticated','public.naxa_service_ai_claim(uuid)','execute')
 or has_function_privilege('authenticated','public.naxa_service_ai_finish(uuid,uuid,jsonb)','execute')
 or not has_function_privilege('service_role','public.naxa_service_ai_claim(uuid)','execute')
 or (select count(*) from pg_class where oid in ('private.naxa_service_reports'::regclass,'private.naxa_service_report_recipients'::regclass,'private.naxa_service_ai_jobs'::regclass,'private.naxa_personal_attendance'::regclass,'private.naxa_attendance_breaks'::regclass) and relrowsecurity)<>5
 then raise exception 'JIA_REPORTS_MIGRATION_ACL';end if;
end $gate$;
commit;
