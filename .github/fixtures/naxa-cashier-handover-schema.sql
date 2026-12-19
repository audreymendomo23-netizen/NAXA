create schema auth;
create schema private;
create role anon;
create role authenticated;
create function auth.uid() returns uuid language sql stable as $$select current_setting('fixture.actor',true)::uuid$$;
create type public.resa_statut as enum('confirmee','payee','retiree');
create table public.profiles(id uuid primary key);
create table public.pharmacies(id uuid primary key);
create table public.caisses(id uuid primary key,pharmacie_id uuid not null,actif boolean not null);
create table public.caisses_sessions(id uuid primary key,caisse_id uuid not null,ouvert_par uuid not null,statut text not null,cloture_at timestamptz);
create table public.reservations(id uuid primary key,pharmacie_id uuid not null,mode text,code_paiement text,statut public.resa_statut,preparation_statut text,
 expires_at timestamptz,consumed_by_vente_id uuid,total integer,credit_request_id uuid,paiement_statut text,client_id uuid);
create table public.ventes(id uuid primary key,pharmacie_id uuid,caisse_session_id uuid,reservation_id uuid,statut text,total_net integer);
create table public.vente_paiements(vente_id uuid,montant integer);
create table public.client_credit_requests(id uuid primary key,reservation_id uuid,pharmacie_id uuid,client_id uuid,origine text,statut text,vente_id uuid,consumed_at timestamptz);
create function public.naxa_business_function() returns text language sql stable as $$select current_setting('fixture.business',true)$$;
create function public.naxa_active_role_pharmacy() returns uuid language sql stable as $$select current_setting('fixture.site',true)::uuid$$;
create function public.naxa_caisse_actor_for_pharmacy(uuid) returns boolean language sql stable as $$select $1=public.naxa_active_role_pharmacy()$$;
create function private.naxa_scope_allows(uuid,uuid,text) returns boolean language sql stable as $$select $2=public.naxa_active_role_pharmacy()$$;
-- Historical transition stub mirrors the payee -> retiree guard, not the rest of production schema.
create function private.set_reservation_status(uuid,public.resa_statut) returns void language plpgsql as $$
begin
  update public.reservations set statut=$2 where id=$1 and statut='payee' and $2='retiree';
  if not found then raise exception 'Transition non autorisée'; end if;
end $$;
