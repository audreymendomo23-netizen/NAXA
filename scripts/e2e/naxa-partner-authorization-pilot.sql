\set ON_ERROR_STOP on
-- Self-contained fixtures; empty PostgreSQL only. Never point this script at a hosted service.
create role anon;
create role authenticated;
create role service_role;
create schema auth;
create schema private;
create schema extensions;
create function auth.uid() returns uuid language sql stable as $$
 select nullif(current_setting('request.jwt.claim.sub',true),'')::uuid $$;
create function auth.role() returns text language sql stable as $$
 select nullif(current_setting('request.jwt.claim.role',true),'') $$;
create table auth.users(id uuid primary key, email_confirmed_at timestamptz);
create table public.profiles(id uuid primary key, role text, actif boolean, age_verified boolean);
create table public.partners(id uuid primary key,name text,status text);
create table public.partner_members(partner_id uuid,user_id uuid,member_role text);
create table public.universe_reservations(id uuid primary key,client_id uuid,partner_id uuid,status text,
 total_fcfa integer,expires_at timestamptz,picked_up_at timestamptz,updated_at timestamptz);
create table public.universe_reservation_items(reservation_id uuid,product_id uuid,quantity integer);
create table public.partner_products(id uuid,stock_quantity integer,updated_at timestamptz);
create table public.stock_movements(partner_id uuid,product_id uuid,quantity_delta integer,movement_type text,reason text,reference text,created_by uuid);
create table public.naxa_merchant_payment_destinations(id uuid primary key,partner_id uuid,pharmacie_id uuid,canal text,
 is_active boolean,merchant_name text,merchant_phone text,merchant_code text);
create table public.naxa_payment_evidence_intake(id uuid primary key default gen_random_uuid(),workspace_type text,
 workspace_id uuid,canal text,source_type text,direction text,success boolean,match_status text,transaction_reference text,
 amount integer,source_payload_sha256 text,payer_number_tail text,merchant_number_tail text,provider_occurred_at timestamptz,received_at timestamptz);
create table public.notifications(user_id uuid,type text,titre text,corps text,reservation_id uuid,related_entity_id uuid);
-- Delivery pilot is loaded for the shared actor guard; these tables satisfy its own schema types, not exercised.
create table public.reservations(id uuid,mode text,client_id uuid,pharmacie_id uuid,commande_statut text,
 livraison_confirmee_stock_at timestamptz,expires_at timestamptz,paiement_statut text,total integer,frais_livraison integer);
create table public.pharmacies(id uuid,actif boolean,archivee_le timestamptz);
create table public.naxa_delivery_payment_records(reservation_id uuid);
create table public.naxa_delivery_payment_confirmations(reservation_id uuid);
create function public.naxa_business_function(who uuid) returns text language sql stable as $$
 select role from public.profiles where id=who $$;
create function public.naxa_scope_allows(who uuid,site uuid,scope text) returns boolean language sql stable as $$select false$$;
\ir ../../supabase/migrations/20261113193801_partner_universe_reservation_dual_sms_payment.sql
\ir ../../supabase/migrations/20261113194513_partner_reservation_cancel_active_intent_only.sql
\ir ../../supabase/qualification/naxa_delivery_authorization_pilot.sql
\ir ../../supabase/qualification/naxa_partner_authorization_pilot.sql

do $$
declare payer uuid:='10000000-0000-4000-8000-000000000001'; receiver uuid:='10000000-0000-4000-8000-000000000002';
 foreign_receiver uuid:='10000000-0000-4000-8000-000000000003'; operator_user uuid:='10000000-0000-4000-8000-000000000004';
 shop uuid:='20000000-0000-4000-8000-000000000001'; other_shop uuid:='20000000-0000-4000-8000-000000000002';
 ord uuid:='30000000-0000-4000-8000-000000000001'; ord2 uuid:='30000000-0000-4000-8000-000000000002';
 ord3 uuid:='30000000-0000-4000-8000-000000000003'; ord4 uuid:='30000000-0000-4000-8000-000000000004';
 method uuid:='40000000-0000-4000-8000-000000000001';
 id1 uuid; id2 uuid; id3 uuid; id4 uuid;
 view_ jsonb; ticket_ text; approval timestamptz; old_approval timestamptz; credit_id uuid;
begin
 if has_schema_privilege('authenticated','naxa_partner_authorization_pilot','USAGE') or
    has_schema_privilege('service_role','naxa_partner_authorization_pilot','USAGE') then raise exception 'Pilot exposed';end if;
 insert into auth.users select x,clock_timestamp() from unnest(array[payer,receiver,foreign_receiver,operator_user]) x;
 insert into public.profiles select x,'client',true,true from unnest(array[payer,receiver,foreign_receiver,operator_user]) x;
 insert into public.partners values(shop,'Officine fictive','active'),(other_shop,'Site hors périmètre','active');
 insert into public.partner_members values(shop,receiver,'manager'),(shop,operator_user,'operator'),(other_shop,foreign_receiver,'owner');
 insert into public.universe_reservations(id,client_id,partner_id,status,total_fcfa,expires_at) select x,payer,shop,'confirmed',4500,clock_timestamp()+interval '1 day' from unnest(array[ord,ord2,ord3,ord4]) x;
 insert into public.naxa_merchant_payment_destinations values(method,shop,null,'orange_money',true,'Destinataire fictif','237699001234','112233');
 -- In a real release only an authenticated same-site API gateway could supply this upstream role.
 perform set_config('request.jwt.claim.role','service_role',true);
 perform set_config('request.jwt.claim.sub',payer::text,true);
 view_:=naxa_partner_authorization_pilot.request_payment(ord);
 id1:=(view_->>'id')::uuid;
 if view_->>'ticket' is not null or view_?'instructions' then raise exception 'Instructions available before approval';end if;
 perform set_config('request.jwt.claim.sub',foreign_receiver::text,true);
 begin perform naxa_partner_authorization_pilot.approve(id1,1,method);raise exception 'Foreign site approved';exception when insufficient_privilege then null;end;
 perform set_config('request.jwt.claim.sub',operator_user::text,true);
 begin perform naxa_partner_authorization_pilot.approve(id1,1,method);raise exception 'Operator approved without authority';exception when insufficient_privilege then null;end;
 perform set_config('request.jwt.claim.sub',receiver::text,true);
 view_:=naxa_partner_authorization_pilot.approve(id1,1,method);
 ticket_:=view_->>'ticket';
 if ticket_ is null or view_?'instructions' then raise exception 'Merchant reads payer instructions';end if;
 if (naxa_partner_authorization_pilot.approve(id1,1,method)->>'ticket') is distinct from ticket_ then raise exception 'Approval double tap not idempotent';end if;
 perform set_config('request.jwt.claim.sub',payer::text,true);
 view_:=naxa_partner_authorization_pilot.lookup_ticket(ticket_);
 approval:=(view_#>>'{instructions,approved_at}')::timestamptz;
 if approval is null or (view_#>>'{instructions,pay_by}')::timestamptz<>approval+interval '10 minutes'
   or view_#>>'{instructions,merchant_code}'<>'112233' then raise exception 'Invalid first payment window';end if;

 -- Simulate elapsed time only inside fixtures. Old windows are immutable in the adapter.
 update naxa_partner_authorization_pilot.windows set approved_at=statement_timestamp()-interval '11 minutes',pay_by=statement_timestamp()-interval '1 minute'
 where request_id=id1;
 -- One stable time value keeps the check exact.
 select approved_at into old_approval from naxa_partner_authorization_pilot.windows where request_id=id1;
 update public.naxa_merchant_payment_destinations set merchant_code='445566' where id=method;
 begin perform naxa_partner_authorization_pilot.restart_or_cancel(id1,2,'reauthorize');
  raise exception 'Expired payment reauthorized without explicit no-debit attestation';exception when invalid_parameter_value then null;end;
 view_:=naxa_partner_authorization_pilot.restart_or_cancel(id1,2,'reauthorize',true);
 if view_->>'ticket'<>ticket_ or view_?'instructions' then raise exception 'Reapproval leaked or rotated the ticket';end if;
 perform set_config('request.jwt.claim.sub',receiver::text,true);
 perform naxa_partner_authorization_pilot.approve(id1,3,method);
 perform set_config('request.jwt.claim.sub',payer::text,true);
 view_:=naxa_partner_authorization_pilot.lookup_ticket(ticket_);
 approval:=(view_#>>'{instructions,approved_at}')::timestamptz;
 if view_#>>'{instructions,merchant_code}'<>'445566' then raise exception 'New approval did not snapshot new details';end if;
 update public.naxa_merchant_payment_destinations set merchant_code='778899' where id=method;
 if naxa_partner_authorization_pilot.lookup_ticket(ticket_)#>>'{instructions,merchant_code}'<>'445566' then raise exception 'Current window changed its destination';end if;

 view_:=naxa_partner_authorization_pilot.declare_payment(id1,'orange_money','REF 12345',4500,approval,'shared_sms',repeat('a',64),'699144444');
 if view_->>'status'<>'declared' or view_?'receipt_number' then raise exception 'Declaration incorrectly became a receipt';end if;
 perform naxa_partner_authorization_pilot.declare_payment(id1,'orange_money','ref-12345',4500,approval,'shared_sms',repeat('a',64),'699144444');
 if (select count(*) from naxa_partner_authorization_pilot.declarations)<>1 then raise exception 'Duplicate declaration added a second entry';end if;
 insert into public.naxa_payment_evidence_intake(workspace_type,workspace_id,canal,source_type,direction,success,match_status,transaction_reference,amount,
  source_payload_sha256,payer_number_tail,merchant_number_tail,provider_occurred_at,received_at)
 values('partner',shop,'orange_money','sms_receiver','merchant_credit',true,'manual_review','REF12345',4500,
  repeat('b',64),'699144444','699001234',approval,clock_timestamp()) returning id into credit_id;
 view_:=naxa_partner_authorization_pilot.lookup_ticket(ticket_);
 if view_->>'status'<>'financially_confirmed' or view_->>'receipt_number' is null
  or (select count(*) from public.naxa_universe_payment_confirmations where merchant_evidence_id=credit_id)<>1
  or exists(select 1 from public.universe_reservations where id=ord and status='picked_up')
  then raise exception 'Canonical confirmation or independent pickup status failed';end if;

 view_:=naxa_partner_authorization_pilot.request_payment(ord2); id2:=(view_->>'id')::uuid;
 perform set_config('request.jwt.claim.sub',receiver::text,true);
 perform naxa_partner_authorization_pilot.approve(id2,1,method);
 perform set_config('request.jwt.claim.sub',payer::text,true);
 begin perform naxa_partner_authorization_pilot.declare_payment(id2,'orange_money','REF12345',4500,clock_timestamp(),'manual_entry');
  raise exception 'Reference reused on another dossier';exception when unique_violation then null;end;
 view_:=naxa_partner_authorization_pilot.declare_payment(id2,'orange_money','LATE 12345',4300,old_approval,'manual_entry');
 if view_->>'status'<>'needs_review' or view_?'receipt_number' then raise exception 'Wrong amount/window ignored';end if;
 perform naxa_partner_authorization_pilot.open_claim(id2,'debit_not_confirmed','Débit signalé, aucun nouvel envoi');
 begin perform naxa_partner_authorization_pilot.restart_or_cancel(id2,3,'reauthorize',true);
  raise exception 'Can repay after reporting debit';exception when invalid_parameter_value then null;end;

 id3:=(naxa_partner_authorization_pilot.request_payment(ord3)->>'id')::uuid;
 update naxa_partner_authorization_pilot.requests set asked_at=statement_timestamp()-interval '6 minutes',
  approval_by=statement_timestamp()-interval '1 minute' where id=id3;
 perform set_config('request.jwt.claim.sub',receiver::text,true);
 begin perform naxa_partner_authorization_pilot.approve(id3,1,method);raise exception 'Expired authorization accepted';exception when invalid_parameter_value then null;end;
 perform set_config('request.jwt.claim.sub',payer::text,true);
 id4:=(naxa_partner_authorization_pilot.request_payment(ord4)->>'id')::uuid;
 perform set_config('request.jwt.claim.sub',receiver::text,true);
 perform naxa_partner_authorization_pilot.approve(id4,1,method);
 perform set_config('request.jwt.claim.sub',payer::text,true);
 ticket_:=(naxa_partner_authorization_pilot.restart_or_cancel(id4,2,'cancel',true)->>'ticket');
 view_:=naxa_partner_authorization_pilot.lookup_ticket(ticket_);
 if view_->>'status'<>'cancelled' or view_?'instructions' or ticket_ is null then raise exception 'Cancelled ticket did not stay lookup-only';end if;
 raise notice 'QUALIFICATION PASS partner approval 5/10, stable single-use ticket, scope, immutable destination, claim, and actual canonical fixture receipt';
end $$;
