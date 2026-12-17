-- Standalone J'IA event context: no queue, no provider call or application deployment.
begin;
set local lock_timeout='1500ms';
set local statement_timeout='20s';
do $pre$
begin
 if to_regclass('private.naxa_security_ai_requests') is not null
 or to_regprocedure('public.naxa_security_ai_context(uuid,uuid,uuid)') is not null
 or md5(pg_get_functiondef(to_regprocedure('private.naxa_business_function(uuid)'))) is distinct from 'c6deddc7549d32b28d473ac759010616'
 or md5(pg_get_functiondef(to_regprocedure('private.naxa_promoteur_valide(uuid)'))) is distinct from '3d2f91e1b9e5a170ad16905f7702a695'
 or (select count(*) from pg_class where oid in ('public.naxa_security_events'::regclass,'public.naxa_security_installations'::regclass) and relrowsecurity) <> 2
 then raise exception 'NAXA_JIA_SECURITY_CONTEXT_PRECHECK_FAILED';end if;
end $pre$;
-- J'IA sécurité : lecture bornée, journal et quota atomique, sans images ni texte libre.
create table private.naxa_security_ai_requests (
 id bigint generated always as identity primary key,
 actor_id uuid not null, event_id uuid not null, pharmacie_id uuid not null,
 requested_at timestamptz not null default clock_timestamp()
);
create index naxa_security_ai_requests_actor_time_idx on private.naxa_security_ai_requests(actor_id,requested_at desc);
alter table private.naxa_security_ai_requests enable row level security;
revoke all on private.naxa_security_ai_requests from public,anon,authenticated;
create function public.naxa_security_ai_context(p_actor uuid,p_event uuid,p_pharmacie uuid)
returns jsonb language plpgsql security definer set search_path='' as $$
declare e public.naxa_security_events%rowtype; counts jsonb; n integer; cameras integer;
begin
 if p_actor is null or p_event is null or p_pharmacie is null
   or not exists(select 1 from public.profiles p where p.id=p_actor and p.actif and p.role::text='promoteur')
   or private.naxa_business_function(p_actor) is distinct from 'promoteur'
   or private.naxa_promoteur_valide(p_actor) is distinct from true
   or not exists(select 1 from public.promoteur_pharmacies pp join public.pharmacies ph on ph.id=pp.pharmacie_id
     where pp.promoteur_id=p_actor and pp.pharmacie_id=p_pharmacie and pp.actif and ph.actif and ph.visible_recherche and ph.archivee_le is null)
   or not exists(select 1 from public.naxa_security_installations i where i.pharmacie_id=p_pharmacie and i.status='pilot_active' and i.legal_review_status='approved' and i.privacy_notice_status='approved')
 then return jsonb_build_object('status','forbidden'); end if;
 select * into e from public.naxa_security_events where id=p_event and pharmacie_id=p_pharmacie;
 if not found then return jsonb_build_object('status','forbidden'); end if;
 perform pg_advisory_xact_lock(hashtextextended('naxa_security_ai:'||p_actor::text,0));
 if (select count(*) from private.naxa_security_ai_requests where actor_id=p_actor and requested_at>clock_timestamp()-interval '10 minutes')>=20
 then return jsonb_build_object('status','limited'); end if;
 insert into private.naxa_security_ai_requests(actor_id,event_id,pharmacie_id) values(p_actor,p_event,p_pharmacie);
 with recent as (
  select event_type,camera_id from public.naxa_security_events
  where pharmacie_id=p_pharmacie and detected_at>=e.detected_at-interval '30 minutes' and detected_at<=e.detected_at
    and id<>e.id and status<>'false_positive'
  order by detected_at desc,id limit 201
 ), kinds as (select event_type,count(*) as total from recent group by event_type)
 select (select count(*) from recent),(select count(distinct camera_id) from recent),
   coalesce((select jsonb_object_agg(event_type,total) from kinds),'{}'::jsonb)
 into n,cameras,counts;
 return jsonb_build_object('status','ok','event_type',e.event_type,'source_type',e.source_type,
   'severity',e.severity,'review_status',e.status,'recent_count',n,'recent_cameras',cameras,'recent_types',counts,
   'truncated',n>=201);
end $$;
revoke all on function public.naxa_security_ai_context(uuid,uuid,uuid) from public,anon,authenticated;
grant execute on function public.naxa_security_ai_context(uuid,uuid,uuid) to service_role;

do $post$
begin
 if has_function_privilege('anon','public.naxa_security_ai_context(uuid,uuid,uuid)','execute')
 or has_function_privilege('authenticated','public.naxa_security_ai_context(uuid,uuid,uuid)','execute')
 or not has_function_privilege('service_role','public.naxa_security_ai_context(uuid,uuid,uuid)','execute')
 or has_table_privilege('authenticated','private.naxa_security_ai_requests','select,insert,update,delete')
 or has_table_privilege('anon','private.naxa_security_ai_requests','select,insert,update,delete')
 or not (select relrowsecurity from pg_class where oid='private.naxa_security_ai_requests'::regclass)
 then raise exception 'NAXA_JIA_SECURITY_CONTEXT_ACL_FAILED';end if;
end $post$;
commit;
