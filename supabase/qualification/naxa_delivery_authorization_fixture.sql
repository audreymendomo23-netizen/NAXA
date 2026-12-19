\set ON_ERROR_STOP on
create schema auth;
create role anon;
create role authenticated;
create role service_role;
create function auth.uid() returns uuid language sql stable as $$
  select nullif(current_setting('test.actor',true),'')::uuid
$$;
create table auth.users(id uuid primary key,email_confirmed_at timestamptz);
create table public.profiles(id uuid primary key,actif boolean,age_verified boolean,business_role text,site uuid);
create table public.pharmacies(id uuid primary key,actif boolean,archivee_le timestamptz);
create table public.reservations(id uuid primary key,mode text,client_id uuid,pharmacie_id uuid,commande_statut text,
  livraison_confirmee_stock_at timestamptz,expires_at timestamptz,paiement_statut text,total integer,frais_livraison integer);
create table public.naxa_delivery_payment_records(reservation_id uuid);
create table public.naxa_delivery_payment_confirmations(reservation_id uuid);
create table public.naxa_merchant_payment_destinations(id uuid primary key,pharmacie_id uuid,partner_id uuid,
  is_active boolean,canal text,merchant_name text,merchant_code text);
create function public.naxa_business_function(actor uuid) returns text language sql stable as $$
  select business_role from public.profiles where id=actor
$$;
create function public.naxa_scope_allows(actor uuid,target uuid,kind text) returns boolean language sql stable as $$
  select kind='PHARMACIE' and site=target from public.profiles where id=actor
$$;
\ir naxa_delivery_authorization_pilot.sql
begin;
do $$
declare
  payer uuid:='11111111-1111-4111-8111-111111111111';
  receiver uuid:='22222222-2222-4222-8222-222222222222';
  outsider uuid:='33333333-3333-4333-8333-333333333333';
  site uuid:='44444444-4444-4444-8444-444444444444';
  order_id uuid:='55555555-5555-4555-8555-555555555555';
  later_order uuid:='99999999-9999-4999-8999-999999999999';
  method uuid:='66666666-6666-4666-8666-666666666666';
  request_key uuid;
  snapshot jsonb;
  ticket text;
  recorded_at timestamptz;
  approved timestamptz;
  expires timestamptz;
begin
  insert into auth.users values(payer,now()),(receiver,now()),(outsider,now());
  insert into public.profiles values(payer,true,true,'client',null),(receiver,true,true,'gestionnaire_stock',site),(outsider,true,true,'gestionnaire_stock',null);
  insert into public.pharmacies values(site,true,null);
  insert into public.reservations values
    (order_id,'commande',payer,site,'acceptee',now(),now()+interval '48 hours','a_verifier',5000,1000),
    (later_order,'commande',payer,site,'acceptee',now(),now()+interval '48 hours','a_verifier',5000,1000);
  insert into public.naxa_merchant_payment_destinations values(method,site,null,true,'orange_money','Destinataire fictif','123456');
  perform set_config('test.actor',payer::text,true);
  snapshot:=naxa_delivery_authorization_pilot.request_payment(order_id);
  request_key:=(snapshot->>'id')::uuid;
  assert snapshot->>'status'='pending_approval' and not(snapshot ? 'ticket_code') and not(snapshot ? 'instructions');
  assert (snapshot->>'amount')::integer=6000;
  assert (select approval_by-requested_at=interval '300 seconds' from naxa_delivery_authorization_pilot.requests where id=request_key);
  perform set_config('test.actor',outsider::text,true);
  begin
    perform naxa_delivery_authorization_pilot.approve(request_key,1,method);raise exception 'Unauthorized approval passed';
  exception when insufficient_privilege then null;end;
  perform set_config('test.actor',receiver::text,true);
  update naxa_delivery_authorization_pilot.requests
    set requested_at=now()-interval '6 minutes',approval_by=now()-interval '1 minute' where id=request_key;
  begin
    perform naxa_delivery_authorization_pilot.approve(request_key,1,method);raise exception 'Late approval passed';
  exception when invalid_parameter_value then null;end;
  perform set_config('test.actor',payer::text,true);
  snapshot:=naxa_delivery_authorization_pilot.reauthorize(request_key,1);
  assert snapshot->>'status'='pending_approval';
  perform set_config('test.actor',receiver::text,true);
  snapshot:=naxa_delivery_authorization_pilot.approve(request_key,2,method);
  ticket:=snapshot->>'ticket_code';
  assert ticket is not null and not(snapshot ? 'instructions');
  select w.approved_at,w.pay_by into approved,expires from naxa_delivery_authorization_pilot.windows w where w.request_id=request_key;
  assert expires-approved=interval '600 seconds';
  perform naxa_delivery_authorization_pilot.approve(request_key,2,method);
  assert (select pay_by=expires from naxa_delivery_authorization_pilot.windows where request_id=request_key);
  update public.naxa_merchant_payment_destinations set merchant_code='654321' where id=method;
  perform set_config('test.actor',payer::text,true);
  snapshot:=naxa_delivery_authorization_pilot.lookup_ticket(ticket);
  assert snapshot->'instructions'->>'destination'='123456';
  -- Set the first authorization window to historical times without a caller-provided clock.
  update naxa_delivery_authorization_pilot.windows set approved_at=now()-interval '12 minutes',pay_by=now()-interval '2 minutes' where request_id=request_key;
  snapshot:=naxa_delivery_authorization_pilot.lookup_ticket(ticket);
  assert snapshot->>'status'='expired' and not(snapshot ? 'instructions');
  snapshot:=naxa_delivery_authorization_pilot.reauthorize(request_key,3);
  assert snapshot->>'ticket_code'=ticket and snapshot->>'status'='pending_approval';
  perform set_config('test.actor',receiver::text,true);
  snapshot:=naxa_delivery_authorization_pilot.approve(request_key,4,method);
  assert snapshot->>'ticket_code'=ticket;
  perform set_config('test.actor',payer::text,true);
  recorded_at:=now()-interval '4 minutes';
  snapshot:=naxa_delivery_authorization_pilot.declare_payment(request_key,'orange_money',' FICTIF-001 ',recorded_at,'manual');
  assert snapshot->>'status'='declared' and not(snapshot ? 'instructions');
  assert snapshot=naxa_delivery_authorization_pilot.declare_payment(request_key,'orange_money','fictif-001',recorded_at,'manual');
  begin
    perform naxa_delivery_authorization_pilot.declare_payment(request_key,'orange_money','fictif-002',recorded_at,'manual');
    raise exception 'Duplicate declaration passed';
  exception when unique_violation then null;end;
  snapshot:=naxa_delivery_authorization_pilot.open_claim(request_key,'not_confirmed','Test interne');
  assert snapshot->>'status'='open';
  assert snapshot=naxa_delivery_authorization_pilot.open_claim(request_key,'not_confirmed','Test interne');
  assert naxa_delivery_authorization_pilot.lookup_ticket(ticket)->>'status'='declared';
  perform set_config('test.actor',outsider::text,true);
  begin
    perform naxa_delivery_authorization_pilot.lookup_ticket(ticket);raise exception 'Ticket exposure';
  exception when insufficient_privilege then null;end;
  perform set_config('test.actor',payer::text,true);
  snapshot:=naxa_delivery_authorization_pilot.request_payment(later_order);
  request_key:=(snapshot->>'id')::uuid;
  perform set_config('test.actor',receiver::text,true);
  snapshot:=naxa_delivery_authorization_pilot.approve(request_key,1,method);ticket:=snapshot->>'ticket_code';
  perform set_config('test.actor',payer::text,true);
  snapshot:=naxa_delivery_authorization_pilot.cancel(request_key,2,'Annulation fictive');
  assert snapshot->>'ticket_code_status'='lookup_only' and not(snapshot ? 'instructions');
  assert naxa_delivery_authorization_pilot.lookup_ticket(ticket)->>'status'='cancelled';
  begin
    perform naxa_delivery_authorization_pilot.declare_payment(request_key,'orange_money','FICTIF-003',null,'manual');
    raise exception 'Cancelled declaration passed';
  exception when invalid_parameter_value then null;end;
  assert not has_schema_privilege('authenticated','naxa_delivery_authorization_pilot','USAGE');
  assert not has_schema_privilege('service_role','naxa_delivery_authorization_pilot','USAGE');
  raise notice 'NAXA_PRIVATE_DELIVERY_PILOT_PASS';
end $$;
rollback;
