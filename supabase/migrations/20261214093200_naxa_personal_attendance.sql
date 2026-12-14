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
