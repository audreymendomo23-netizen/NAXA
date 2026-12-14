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
