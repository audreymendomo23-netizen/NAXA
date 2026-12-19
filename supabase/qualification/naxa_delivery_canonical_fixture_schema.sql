\set ON_ERROR_STOP on
create schema auth;
create role anon;
create role authenticated;
create role service_role;
create function auth.uid() returns uuid language sql stable as $$select nullif(current_setting('test.actor',true),'')::uuid$$;
create function auth.role() returns text language sql stable as $$select nullif(current_setting('test.role',true),'')$$;
create table auth.users(id uuid primary key,email_confirmed_at timestamptz);
create table public.profiles(id uuid primary key,actif boolean,age_verified boolean,business_role text,site uuid);
create table public.pharmacies(id uuid primary key,actif boolean,archivee_le timestamptz);
create table public.reservations(id uuid primary key,mode text,client_id uuid,pharmacie_id uuid,commande_statut text,
 livraison_confirmee_stock_at timestamptz,expires_at timestamptz,paiement_statut text,total integer,frais_livraison integer,
 paiement_mode text,paiement_ref text);
create table public.naxa_delivery_payment_records (
 id uuid primary key default gen_random_uuid(),reservation_id uuid not null unique,pharmacie_id uuid,client_id uuid,mode text,
 expected_amount integer,reference text,payer_number text,declared_amount integer,payment_occurred_at timestamptz,
 proof_source text,field_sources jsonb,sms_payload_sha256 text,status text,declared_by uuid,declared_at timestamptz,
 sms_match_status text,updated_at timestamptz default now(),merchant_sms_evidence_id uuid,sms_matched_at timestamptz,
 cash_received integer,cash_change integer,validated_by uuid,validated_at timestamptz,caisse_session_id uuid,vente_id uuid,rejection_reason text);
create table public.naxa_merchant_payment_destinations(id uuid primary key,pharmacie_id uuid,partner_id uuid,
 is_active boolean,canal text,merchant_name text,merchant_code text,merchant_phone text,updated_at timestamptz not null default now());
create table public.naxa_payment_evidence_intake(id uuid primary key default gen_random_uuid(),workspace_type text,workspace_id uuid,
 canal text,source_type text,direction text,success boolean,match_status text,transaction_reference text,amount integer,
 source_payload_sha256 text,payer_number_tail text,merchant_number_tail text,provider_occurred_at timestamptz,received_at timestamptz);
create table public.notifications(id uuid primary key default gen_random_uuid());
create function public.naxa_business_function(actor uuid) returns text language sql stable as $$
  select business_role from public.profiles where id=actor
$$;
create function public.naxa_scope_allows(actor uuid,target uuid,kind text) returns boolean language sql stable as $$
  select kind='PHARMACIE' and site=target from public.profiles where id=actor
$$;
