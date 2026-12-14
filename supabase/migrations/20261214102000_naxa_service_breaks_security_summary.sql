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



