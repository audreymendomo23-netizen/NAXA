-- Disposable SM-01 dependency fixture ONLY. Never apply to a remote project.
-- The disciplinary functions, trigger and stock restoration are loaded from
-- unchanged repository SQL in CI. This is not a full application schema.
begin;
create schema if not exists private;
grant usage on schema private to authenticated;
create type public.resa_statut as enum ('en_attente','confirmee','payee','retiree','expiree','annulee');
create table public.pharmacies(id uuid primary key default gen_random_uuid(),nom text not null,actif boolean not null default true,visible_recherche boolean not null default true,archivee_le timestamptz);
create table public.profiles(id uuid primary key references auth.users(id),role text not null default 'client',actif boolean not null default true,username text,first_name text,last_name text,pharmacie_id uuid references public.pharmacies(id),fonction_interne text);
create table public.promoteur_pharmacies(promoteur_id uuid references public.profiles(id),pharmacie_id uuid references public.pharmacies(id),actif boolean not null default true,primary key(promoteur_id,pharmacie_id));
create table public.produits(id uuid primary key default gen_random_uuid(),nom text not null,dosage text,conditionnement text,code_barre text,reference_catalogue text);
create table public.stocks(pharmacie_id uuid references public.pharmacies(id),produit_id uuid references public.produits(id),prix integer not null,quantite integer not null check(quantite>=0),date_peremption date,emplacement text,updated_at timestamptz default now(),primary key(pharmacie_id,produit_id));
create table public.stocks_lots(id uuid primary key default gen_random_uuid(),pharmacie_id uuid references public.pharmacies(id),produit_id uuid references public.produits(id),quantite integer not null,bloque boolean default false,date_peremption date);
create table public.reservations(id uuid primary key default gen_random_uuid(),client_id uuid not null references auth.users(id),pharmacie_id uuid not null references public.pharmacies(id),statut public.resa_statut not null default 'en_attente',mode text not null default 'reservation',total integer not null default 0,expires_at timestamptz not null,stock_decremented boolean not null default false,stock_restored boolean not null default false,consumed_at timestamptz,consumed_by_vente_id uuid);
create table public.reservation_items(reservation_id uuid references public.reservations(id),produit_id uuid references public.produits(id),quantite integer not null,prix_unitaire integer not null,primary key(reservation_id,produit_id));
create table public.notifications(id uuid primary key default gen_random_uuid(),user_id uuid references auth.users(id),type text,titre text,corps text,reservation_id uuid references public.reservations(id));
create table public.journal_admin(id bigint generated always as identity primary key,admin_profile_id uuid references public.profiles(id),action text,cible_type text,cible_id text,motif text,detail jsonb);
-- Minimal dependency authorization fixtures for POS/preparation, not proof of
-- the full NAXA pharmacy role registry. Actual SM-01 checks auth.uid and profiles.
create function public.is_admin() returns boolean language sql stable security definer set search_path='' as $$select exists(select 1 from public.profiles where id=auth.uid() and role='admin' and actif)$$;
create function public.can_operate_pharmacy(p_pharmacie uuid) returns boolean language sql stable security definer set search_path='' as $$select exists(select 1 from public.profiles where id=auth.uid() and actif and pharmacie_id=p_pharmacie and role='pharmacie') or exists(select 1 from public.promoteur_pharmacies pp join public.profiles p on p.id=pp.promoteur_id where pp.promoteur_id=auth.uid() and p.actif and pp.actif and pp.pharmacie_id=p_pharmacie)$$;
create function public.naxa_scope_allows(p_user uuid,p_pharmacie uuid,p_domain text) returns boolean language sql stable security definer set search_path='' as $$select p_user=auth.uid() and p_domain='PHARMACIE' and (public.is_admin() or public.can_operate_pharmacy(p_pharmacie))$$;
create function public.naxa_has_privilege(p_privilege text,p_pharmacie uuid,p_domain text) returns boolean language sql stable set search_path='' as $$select false$$;
-- All fixture tables are inaccessible to browser users directly.
do $$declare t text;begin foreach t in array array['pharmacies','profiles','promoteur_pharmacies','produits','stocks','stocks_lots','reservations','reservation_items','notifications','journal_admin'] loop execute format('alter table public.%I enable row level security',t);execute format('revoke all on public.%I from public,anon,authenticated',t);end loop;end$$;
commit;
