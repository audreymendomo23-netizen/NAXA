begin;
do $qa$
declare actor uuid; ph uuid; ins uuid; gw uuid; cam uuid; target uuid; another uuid; v jsonb; n integer; client_id uuid;
begin
 select p.id,pp.pharmacie_id into actor,ph from public.promoteur_pharmacies pp join public.profiles p on p.id=pp.promoteur_id join public.pharmacies f on f.id=pp.pharmacie_id where pp.actif and p.actif and p.role::text='promoteur' and private.naxa_business_function(p.id)='promoteur' and private.naxa_promoteur_valide(p.id) and f.actif and f.visible_recherche and f.archivee_le is null and not exists(select 1 from public.naxa_security_installations i where i.pharmacie_id=f.id) and not exists(select 1 from private.naxa_security_ai_requests a where a.actor_id=p.id and requested_at>clock_timestamp()-interval '10 minutes') limit 1;
 if actor is null then raise exception 'Missing eligible clean Replay fixture'; end if;
 select id into client_id from public.profiles where actif and private.naxa_business_function(id)='client' limit 1;
 select id into another from public.pharmacies where id<>ph limit 1;
 if client_id is null or another is null then raise exception 'Missing negative fixture'; end if;
 insert into public.naxa_security_installations(pharmacie_id,status,legal_review_status,privacy_notice_status,approved_by,approved_at) values(ph,'pilot_active','approved','approved',actor,now()) returning id into ins;
 insert into public.naxa_security_gateways(pharmacie_id,installation_id,label) values(ph,ins,'QA synthetic') returning id into gw;
 insert into public.naxa_security_cameras(pharmacie_id,gateway_id,channel_key,zone_label) values(ph,gw,'qa','QA synthetic') returning id into cam;
 insert into public.naxa_security_events(pharmacie_id,gateway_id,camera_id,event_type,source_type,severity,summary,detected_at) values(ph,gw,cam,'signal_lost','gateway','warning','QA private summary',now()) returning id into target;
 insert into public.naxa_security_events(pharmacie_id,gateway_id,camera_id,event_type,source_type,severity,summary,detected_at) values(ph,gw,cam,'motion','onvif','info','QA private summary',now()-interval '10 minutes'),(ph,gw,cam,'motion','onvif','info','QA out of period',now()-interval '31 minutes');
 v:=public.naxa_security_ai_context(client_id,target,ph);
 if v->>'status'<>'forbidden' then raise exception 'Client allowed'; end if;
 v:=public.naxa_security_ai_context(actor,target,another);
 if v->>'status'<>'forbidden' then raise exception 'Cross site allowed'; end if;
 v:=public.naxa_security_ai_context(actor,target,ph);
 if v->>'status'<>'ok' or (v->>'recent_count')::int<>1 or (v->>'recent_cameras')::int<>1 or (v->'recent_types'->>'motion')::int<>1 then raise exception 'Wrong correlation: %',v; end if;
 if v::text like '%QA private%' or v::text like '%'||cam::text||'%' or v::text like '%'||ph::text||'%' then raise exception 'Private data leaked'; end if;
 for n in 2..20 loop if public.naxa_security_ai_context(actor,target,ph)->>'status'<>'ok' then raise exception 'Quota premature'; end if; end loop;
 if public.naxa_security_ai_context(actor,target,ph)->>'status'<>'limited' then raise exception 'Quota missing'; end if;
 if (select status from public.naxa_security_events where id=target)<>'new' then raise exception 'Event state changed'; end if;
 if has_function_privilege('authenticated','public.naxa_security_ai_context(uuid,uuid,uuid)','execute') or has_function_privilege('anon','public.naxa_security_ai_context(uuid,uuid,uuid)','execute') then raise exception 'Public grant'; end if;
end $qa$;
select 'PASS' as security_ai_replay;
rollback;