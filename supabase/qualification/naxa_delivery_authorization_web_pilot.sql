-- Qualification only. Never install this file or the base pilot schema in production.
begin;
create table naxa_delivery_authorization_pilot.web_enrolment(
  reservation_id uuid primary key references public.reservations(id),
  enabled boolean not null default true
);
revoke all on naxa_delivery_authorization_pilot.web_enrolment from public,anon,authenticated,service_role;
create function naxa_delivery_authorization_pilot.guard_enrolment() returns trigger
language plpgsql security definer set search_path='' as $$
begin
  perform 1 from public.reservations where id=new.reservation_id and mode='commande' for update;
  if not found or exists(select 1 from public.naxa_delivery_payment_intents where reservation_id=new.reservation_id)
    or exists(select 1 from public.naxa_delivery_payment_records where reservation_id=new.reservation_id)
    or exists(select 1 from public.naxa_delivery_payment_confirmations where reservation_id=new.reservation_id)
  then raise exception using errcode='55000',message='Commande déjà engagée dans un autre parcours'; end if;
  return new;
end $$;
create trigger naxa_delivery_web_pilot_exclusive_enrolment before insert on naxa_delivery_authorization_pilot.web_enrolment
  for each row execute function naxa_delivery_authorization_pilot.guard_enrolment();

-- Serialisation with enrolment is on reservations.id, independent of API channel or bearer type.
-- Even disabling access to the pilot does not reopen legacy mutation for that dossier.
create function naxa_delivery_authorization_pilot.block_legacy() returns trigger
language plpgsql security definer set search_path='' as $$
begin
  perform 1 from public.reservations where id=new.reservation_id for update;
  if exists(select 1 from naxa_delivery_authorization_pilot.web_enrolment where reservation_id=new.reservation_id) then
    raise exception using errcode='55000',message='Commande réservée au parcours pilote';
  end if;
  return new;
end $$;
create trigger naxa_delivery_web_pilot_no_legacy_intent before insert or update on public.naxa_delivery_payment_intents
  for each row execute function naxa_delivery_authorization_pilot.block_legacy();
create trigger naxa_delivery_web_pilot_no_legacy_declaration before insert or update on public.naxa_delivery_payment_records
  for each row execute function naxa_delivery_authorization_pilot.block_legacy();

create function public.naxa_delivery_authorization_web_pilot(p_action text,p_reservation uuid default null,p_data jsonb default '{}')
returns jsonb language plpgsql security definer set search_path='' as $$
declare
  actor uuid:=naxa_delivery_authorization_pilot.assert_actor();
  order_row public.reservations%rowtype;
  rr naxa_delivery_authorization_pilot.requests%rowtype;
  result jsonb;
  receipt jsonb;
  enabled boolean;
  as_receiver boolean;
begin
  if p_action='queue' then
    return jsonb_build_object('queue',coalesce((
      select jsonb_agg(jsonb_build_object('reservation_id',q.reservation_id,'state',naxa_delivery_authorization_pilot.read_request(q.id)))
      from (select r.id,r.reservation_id from naxa_delivery_authorization_pilot.requests r
        join naxa_delivery_authorization_pilot.web_enrolment e on e.reservation_id=r.reservation_id and e.enabled
        where naxa_delivery_authorization_pilot.receiver(actor,r.site_id)
        order by r.requested_at desc,r.id limit 30) q),'[]'::jsonb));
  end if;
  if p_action='ticket' then
    if (p_data->>'ticket') !~ '^NXP-[0-9a-f]{32}$' then raise exception using errcode='22023',message='Ticket invalide'; end if;
    select r.reservation_id into p_reservation from naxa_delivery_authorization_pilot.requests r where r.ticket_code=p_data->>'ticket';
    if not found then raise exception using errcode='42501',message='Dossier indisponible'; end if;
  end if;
  select * into order_row from public.reservations where id=p_reservation and mode='commande';
  if not found then raise exception using errcode='42501',message='Dossier indisponible'; end if;
  as_receiver:=naxa_delivery_authorization_pilot.receiver(actor,order_row.pharmacie_id);
  if order_row.client_id is distinct from actor and as_receiver is distinct from true then
    raise exception using errcode='42501',message='Dossier indisponible';
  end if;
  select e.enabled into enabled from naxa_delivery_authorization_pilot.web_enrolment e where e.reservation_id=p_reservation for share;
  if not found then
    if p_action='read' then return jsonb_build_object('eligible',false); end if;
    raise exception using errcode='42501',message='Dossier indisponible';
  end if;
  if not enabled then return jsonb_build_object('eligible',true,'blocked',true); end if;
  select * into rr from naxa_delivery_authorization_pilot.requests r where r.reservation_id=p_reservation;
  if p_action='request' then
    result:=naxa_delivery_authorization_pilot.request_payment(p_reservation);
  elsif p_action in ('read','ticket') then
    if rr.id is not null then result:=naxa_delivery_authorization_pilot.read_request(rr.id); end if;
  elsif rr.id is null then raise exception using errcode='22023',message='Demandez d’abord une autorisation';
  elsif p_action='approve' then result:=naxa_delivery_authorization_pilot.approve(rr.id,(p_data->>'revision')::integer,(p_data->>'method')::uuid);
  elsif p_action='reauthorize' then
    -- Serialize with any claim/declaration before deciding whether a new window is safe.
    select * into rr from naxa_delivery_authorization_pilot.requests r where r.id=rr.id for update;
    if actor is distinct from rr.owner_id then raise exception using errcode='42501',message='Dossier indisponible'; end if;
    if exists(select 1 from naxa_delivery_authorization_pilot.claims c where c.request_id=rr.id) or
       (rr.ticket_code is not null and p_data->'no_debit' is distinct from 'true'::jsonb) then
      raise exception using errcode='22023',message='Débit non exclu : consulter la réclamation';
    end if;
    result:=naxa_delivery_authorization_pilot.reauthorize(rr.id,(p_data->>'revision')::integer);
  elsif p_action='declare' then
    result:=naxa_delivery_authorization_pilot.declare_payment(rr.id,p_data->>'operator',p_data->>'reference',(p_data->>'occurred_at')::timestamptz,'manual');
  elsif p_action='cancel' then result:=naxa_delivery_authorization_pilot.cancel(rr.id,(p_data->>'revision')::integer,p_data->>'reason');
  elsif p_action='claim' then
    perform naxa_delivery_authorization_pilot.open_claim(rr.id,p_data->>'reason',p_data->>'note');
    result:=naxa_delivery_authorization_pilot.read_request(rr.id);
  else raise exception using errcode='22023',message='Action indisponible';
  end if;
  select jsonb_build_object('number',c.receipt_number,'amount',c.amount_fcfa,'confirmed_at',c.confirmed_at) into receipt
    from public.naxa_delivery_payment_confirmations c where c.reservation_id=p_reservation
    and c.client_id=order_row.client_id and c.pharmacie_id=order_row.pharmacie_id and c.confirmation_status='confirmed';
  return jsonb_build_object('eligible',true,'reservation_id',p_reservation,'receiver',as_receiver,'state',result,'receipt',receipt,
    'claim_open',exists(select 1 from naxa_delivery_authorization_pilot.claims cl where cl.request_id=rr.id),
    'methods',case when as_receiver then coalesce((
      select jsonb_agg(jsonb_build_object('id',d.id,'operator',d.canal,'beneficiary',d.merchant_name))
      from public.naxa_merchant_payment_destinations d where d.pharmacie_id=order_row.pharmacie_id and d.partner_id is null and d.is_active),'[]'::jsonb)
      else '[]'::jsonb end);
end $$;
revoke execute on function public.naxa_delivery_authorization_web_pilot(text,uuid,jsonb) from public,anon,authenticated,service_role;
grant execute on function public.naxa_delivery_authorization_web_pilot(text,uuid,jsonb) to authenticated;
revoke execute on all functions in schema naxa_delivery_authorization_pilot from public,anon,authenticated,service_role;
commit;
