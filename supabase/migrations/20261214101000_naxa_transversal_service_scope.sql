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
   and private.naxa_partner_has_confirmed_payment(c.partner_id)
  union all
  select 'partner',null,ar.partner_id,private.naxa_partner_business_function(p_user)
  from public.naxa_profile_active_roles ar join public.partners pa on pa.id=ar.partner_id
  where ar.profile_id=p_user and private.naxa_partner_business_function(p_user) is not null
    and private.naxa_partner_business_function(p_user) not in ('client','patient','admin')
 )
 select sk,ph,sid,role from candidates where
 (select count(*) from candidates)=1 and exists(select 1 from public.profiles p where p.id=p_user and p.actif)
$$;
revoke all on function private.naxa_attendance_scope(uuid) from public,anon,authenticated;
create function private.naxa_service_scoped_targets(p_kind text,p_ph uuid,p_scope uuid,p_owner uuid)
returns setof uuid language sql stable security definer set search_path='' as $$
 select private.naxa_service_report_targets(p_ph,p_owner) where p_kind='pharmacy'
 union
 select p.id from public.profiles p where p.actif and p_kind in ('exam','partner') and (
  p.id=p_owner
  or (p_kind='exam' and exists(select 1 from public.exam_staff_assignments a
    join public.exam_centers c on c.id=a.center_id and c.status='active'
    where a.user_id=p.id and a.center_id=p_scope and a.role_key='directeur' and a.is_active and a.revoked_at is null
    and private.naxa_partner_has_confirmed_payment(c.partner_id)))
  or (p_kind='partner' and exists(select 1 from public.partner_members pm
    where pm.user_id=p.id and pm.partner_id=p_scope and pm.member_role in ('owner','manager')
    and private.naxa_partner_has_confirmed_payment(pm.partner_id)))
 )
$$;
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
