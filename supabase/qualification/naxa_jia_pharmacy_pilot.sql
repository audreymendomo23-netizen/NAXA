-- Apply only after the inactive pharmacy-only migration. No site selected on install.
begin;
set local lock_timeout='1500ms';
set local statement_timeout='30s';
alter table private.naxa_jia_pharmacy_report_gate
 add column pilot_pharmacy_id uuid references public.pharmacies(id),
 add constraint naxa_single_site_required check(not enabled or pilot_pharmacy_id is not null);

create function private.naxa_jia_pilot_allows(site uuid) returns boolean
language sql stable security definer set search_path='' as $pilot$
 select exists(select 1 from private.naxa_jia_pharmacy_report_gate g
 join public.pharmacies p on p.id=g.pilot_pharmacy_id
 where g.singleton and g.enabled and p.actif and p.id=site)
$pilot$;
revoke all on function private.naxa_jia_pilot_allows(uuid) from public,anon,authenticated,service_role;

create or replace function private.naxa_attendance_scope(p_user uuid)
returns table(scope_kind text,pharmacie_id uuid,scope_id uuid,role_code text)
language sql stable security definer set search_path='' as $attendance$
 select 'pharmacy'::text, ph.id, null::uuid, private.naxa_business_function(p_user)
 from public.pharmacies ph join public.profiles p on p.id=p_user and p.actif
 where private.naxa_jia_pilot_allows(ph.id)
   and p_user=(select auth.uid())
   and ph.id=public.naxa_active_role_pharmacy(p_user) and ph.actif
   and private.naxa_business_function(p_user) in ('responsable','pharmacien_assistant','caisse','livreur')
   and private.naxa_scope_allows(p_user,ph.id,'PHARMACIE')
$attendance$;

create or replace function private.naxa_service_scoped_targets(p_kind text,p_ph uuid,p_scope uuid,p_owner uuid)
returns setof uuid language sql stable security definer set search_path='' as $scope$
 select private.naxa_service_report_targets(p_ph,p_owner)
 where private.naxa_jia_pilot_allows(p_ph)
   and p_kind='pharmacy' and p_scope is null
   and exists(select 1 from public.pharmacies ph where ph.id=p_ph and ph.actif)
$scope$;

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
 if not private.naxa_jia_pilot_allows(ph) then return new; end if;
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
commit;
