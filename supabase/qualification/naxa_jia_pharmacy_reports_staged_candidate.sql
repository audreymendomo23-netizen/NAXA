-- Pharmacy only. Narrow staging migration; no historical jobs, no activation on install.
begin;
set local lock_timeout='1500ms';
set local statement_timeout='30s';
do $pre$ begin
 if to_regprocedure('public.naxa_active_role_pharmacy(uuid)') is null or to_regprocedure('private.naxa_scope_allows(uuid,uuid,text)') is null then raise exception 'PHARMACY_ROLE_CONTRACT_MISSING'; end if;
end $pre$;
create table private.naxa_jia_pharmacy_report_gate (
 singleton boolean primary key default true check(singleton is true),
 enabled boolean not null default false
);
alter table private.naxa_jia_pharmacy_report_gate enable row level security;
revoke all on private.naxa_jia_pharmacy_report_gate from public,anon,authenticated,service_role;
insert into private.naxa_jia_pharmacy_report_gate(singleton,enabled) values(true,false);
create function private.naxa_jia_pharmacy_reports_enabled() returns boolean
language sql stable security definer set search_path='' as $gate$
 select exists(select 1 from private.naxa_jia_pharmacy_report_gate where singleton and enabled)
$gate$;
revoke all on function private.naxa_jia_pharmacy_reports_enabled() from public,anon,authenticated,service_role;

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
 if not private.naxa_jia_pharmacy_reports_enabled() then return new; end if;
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
 if not private.naxa_jia_pharmacy_reports_enabled() then return new; end if;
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
language sql stable security definer set search_path='' as $attendance$
 select 'pharmacy'::text, ph.id, null::uuid, private.naxa_business_function(p_user)
 from public.pharmacies ph join public.profiles p on p.id=p_user and p.actif
 where private.naxa_jia_pharmacy_reports_enabled()
   and p_user=(select auth.uid())
   and ph.id=public.naxa_active_role_pharmacy(p_user) and ph.actif
   and private.naxa_business_function(p_user) in ('responsable','pharmacien_assistant','caisse','livreur')
   and private.naxa_scope_allows(p_user,ph.id,'PHARMACIE')
$attendance$;
revoke all on function private.naxa_attendance_scope(uuid) from public,anon,authenticated;
create function private.naxa_service_scoped_targets(p_kind text,p_ph uuid,p_scope uuid,p_owner uuid)
returns setof uuid language sql stable security definer set search_path='' as $scope$
 select private.naxa_service_report_targets(p_ph,p_owner)
 where private.naxa_jia_pharmacy_reports_enabled()
   and p_kind='pharmacy' and p_scope is null
   and exists(select 1 from public.pharmacies ph where ph.id=p_ph and ph.actif)
$scope$;
revoke all on function private.naxa_service_scoped_targets(text,uuid,uuid,uuid) from public,anon,authenticated;
create or replace function private.naxa_capture_service_report()
returns trigger language plpgsql security definer set search_path=''
as $$
declare r jsonb:=to_jsonb(new); prev jsonb; k text; phase text; sid uuid; ph uuid; owner_id uuid;
 started timestamptz; finished timestamptz; old_finished timestamptz; event_at timestamptz;
 metrics jsonb:='{}'; rid uuid; recipient uuid; nid uuid; label text; count_phase text; sk text:='pharmacy'; scope uuid;
begin
 if not private.naxa_jia_pharmacy_reports_enabled() then return new; end if;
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
 if not private.naxa_jia_pharmacy_reports_enabled() then return new; end if;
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





-- Only pharmacy mode is legal in this installment, even from an internal SQL writer.
alter table private.naxa_personal_attendance add constraint naxa_pharmacy_only_attendance check(scope_kind='pharmacy');
alter table private.naxa_service_reports add constraint naxa_pharmacy_only_reports check(scope_kind='pharmacy');
-- Final ACL assertions run before commit.
do $gate$
begin
 if private.naxa_jia_pharmacy_reports_enabled()
 or has_table_privilege('authenticated','private.naxa_jia_pharmacy_report_gate','select,insert,update,delete')
 or has_table_privilege('service_role','private.naxa_jia_pharmacy_report_gate','select,insert,update,delete')
 or has_function_privilege('anon','public.naxa_service_report_read(uuid)','execute')
 or has_function_privilege('authenticated','public.naxa_service_ai_claim(uuid)','execute')
 or has_function_privilege('authenticated','public.naxa_service_ai_finish(uuid,uuid,jsonb)','execute')
 or not has_function_privilege('service_role','public.naxa_service_ai_claim(uuid)','execute')
 or (select count(*) from pg_class where oid in ('private.naxa_service_reports'::regclass,'private.naxa_service_report_recipients'::regclass,'private.naxa_service_ai_jobs'::regclass,'private.naxa_personal_attendance'::regclass,'private.naxa_attendance_breaks'::regclass) and relrowsecurity)<>5
 then raise exception 'JIA_REPORTS_MIGRATION_ACL';end if;
end $gate$;
commit;
