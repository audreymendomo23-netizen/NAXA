-- Replay only: qualification of existing recipient routing and queue lifecycle.
-- Synthetic notification rows and retries are rolled back; no dispatcher or external request.
begin;
do $qa$
declare fixture record; k text; n uuid; oid uuid; c integer; ph uuid; expected uuid[]; actual uuid[]; ph_count integer:=0; direct_count integer:=0;
begin
  for fixture in select id,role::text from public.profiles where actif loop
    foreach k in array array['message','reservation_status','delivery_update','abonnement_reglement','lot_expiry_reminder','support_naxa_reponse','suivi_rappel','favoris_rappel_renouvellement','home_service_appointment_reminder','product_availability'] loop
      insert into public.notifications(user_id,type,titre,corps) values(fixture.id,k,'QA','QA synthétique') returning id into n;
      select count(*) into c from private.notification_push_outbox where notification_id=n;
      if c<>1 or not exists(select 1 from private.notification_push_outbox where notification_id=n and recipient_user_id=fixture.id) then raise exception 'Direct scope failure % %',fixture.role,k; end if;
      select outbox_id into oid from public.claim_notification_push_outbox_for_notification(n) where user_id=fixture.id;
      if oid is null then raise exception 'Targeted claim failure % %',fixture.role,k; end if;
      if exists(select 1 from public.claim_notification_push_outbox_for_notification(n)) then raise exception 'Duplicate claim'; end if;
      if not public.finish_notification_push_outbox(oid,'retry','QA transient') then raise exception 'Retry failed'; end if;
      if not exists(select 1 from private.notification_push_outbox where id=oid and status='pending' and next_attempt_at>now() and attempt_count=1) then raise exception 'Retry state wrong'; end if;
      if exists(select 1 from public.claim_notification_push_outbox_for_notification(n)) then raise exception 'Premature retry'; end if;
      direct_count:=direct_count+1;
    end loop;
  end loop;
  for ph in select distinct pharmacie_id from public.naxa_professional_assignments where statut='active' and commence_at<=now() and (expire_at is null or expire_at>now()) loop
    select coalesce(array_agg(user_id order by user_id),array[]::uuid[]) into expected from (
      select a.profile_id user_id from public.naxa_professional_assignments a join public.profiles p on p.id=a.profile_id and p.actif where a.pharmacie_id=ph and a.statut='active' and a.commence_at<=now() and (a.expire_at is null or a.expire_at>now())
      union select pp.promoteur_id from public.promoteur_pharmacies pp join public.profiles p on p.id=pp.promoteur_id and p.actif where pp.pharmacie_id=ph and pp.actif
      union select p.id from public.profiles p where p.pharmacie_id=ph and p.actif and p.role::text in ('pharmacie','caisse')
    ) recipients;
    insert into public.notifications(pharmacie_id,type,titre,corps) values(ph,'reservation','QA','QA synthétique') returning id into n;
    select coalesce(array_agg(recipient_user_id order by recipient_user_id),array[]::uuid[]) into actual from private.notification_push_outbox where notification_id=n;
    if expected<>actual then raise exception 'Pharmacy scope failure'; end if;
    ph_count:=ph_count+1;
  end loop;
  if direct_count=0 or ph_count=0 then raise exception 'Missing test fixtures'; end if;
  perform set_config('naxa.qa.direct_count',direct_count::text,true);
  perform set_config('naxa.qa.pharmacy_count',ph_count::text,true);
end $qa$;
select current_setting('naxa.qa.direct_count')::int as direct_cases,current_setting('naxa.qa.pharmacy_count')::int as pharmacy_cases,'PASS' as result;
rollback;
