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
insert into private.naxa_service_ai_jobs(report_id) select id from private.naxa_service_reports on conflict do nothing;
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
 where report_id=p_report and claim_token=p_claim and state='processing';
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
