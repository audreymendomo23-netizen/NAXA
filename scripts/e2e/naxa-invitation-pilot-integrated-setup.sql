\set ON_ERROR_STOP on
create schema private;
create table public.profiles(id uuid primary key,actif boolean,role text,age_verified boolean,consent_accepted_at timestamptz,
date_of_birth date,username text,first_name text,last_name text,phone text);
create table public.pharmacies(id uuid primary key,actif boolean,archivee_le timestamptz);
create table public.promoteur_pharmacies(pharmacie_id uuid,promoteur_id uuid,actif boolean);
create function private.naxa_promoteur_valide(p_id uuid) returns boolean language sql as $$
  select exists(select 1 from public.profiles where id=p_id and actif and role='promoteur') $$;
create table public.partners(id uuid primary key,status text,partner_type text);
create table public.admin_partner_dossiers(partner_id uuid,promoteur_id uuid,universe_slug text,dossier_status text);
create table public.partner_members(partner_id uuid,user_id uuid,member_role text);
create table public.partner_universes(partner_id uuid,universe_slug text,enabled boolean);
create table public.exam_centers(id uuid primary key,status text);
create table public.exam_staff_assignments(id uuid primary key default gen_random_uuid(),center_id uuid,user_id uuid,role_key text,
is_active boolean,active_role boolean,revoked_at timestamptz,assigned_by uuid,note text);
create table public.audit_log(actor_id uuid,action text,entity_type text,entity_id text,metadata jsonb);
alter table public.profiles add column pharmacie_id uuid;
alter table public.profiles add column custom_role_code text;
create table public.naxa_roles(code text,actif boolean,assignable boolean,portee text,categorie text);
create table public.naxa_privileges(code text,active boolean);
create table public.pharmacie_architectures(pharmacie_id uuid,architecture_code text,max_caisses int,active bool);
create table public.naxa_partner_architectures(partner_id uuid,architecture_code text,max_caisses int,max_responsables int,active bool);
create table public.naxa_architecture_niveaux(architecture_code text,niveau int);
create table public.naxa_architecture_privileges(architecture_code text,role_key text,privilege_code text);
create table public.naxa_custom_roles(id uuid,pharmacie_id uuid,code text,actif boolean);
create table public.naxa_custom_role_privileges(custom_role_id uuid,privilege_code text);
create table public.naxa_profile_active_roles(profile_id uuid,partner_id uuid,role_code text);
create table public.naxa_profile_privileges(profile_id uuid,pharmacie_id uuid,partner_id uuid,privilege_code text,scope_type text,active bool,revoked_at timestamptz);
create table public.naxa_professional_assignments(id uuid default gen_random_uuid(),profile_id uuid,pharmacie_id uuid,
fonction text,role_code text,statut text,nature_affectation text,motif text,commence_at timestamptz,expire_at timestamptz,accorde_par uuid);
create table public.naxa_partner_professional_assignments(id uuid default gen_random_uuid(),profile_id uuid,partner_id uuid,
fonction text,role_code text,statut text,nature_affectation text,motif text,commence_at timestamptz,expire_at timestamptz,accorde_par uuid);
alter table public.partner_members add constraint fixture_member_scope unique(partner_id,user_id);
create function private.naxa_business_function(who uuid) returns text language sql stable as $$select role from public.profiles where id=who and actif$$;
create function private.naxa_partner_business_function(who uuid) returns text language sql stable as $$select role_code from public.naxa_profile_active_roles where profile_id=who and partner_id is not null$$;
create function private.naxa_scope_allows(who uuid,site uuid,scope text) returns boolean language sql stable as $$
 select exists(select 1 from public.promoteur_pharmacies where promoteur_id=who and pharmacie_id=site and actif)
 or exists(select 1 from public.profiles where id=who and pharmacie_id=site and actif) $$;
create function private.naxa_partner_scope_allows(who uuid,site uuid,scope text) returns boolean language sql stable as $$
 select exists(select 1 from public.partner_members where user_id=who and partner_id=site) $$;
create function private.naxa_ensure_professional_account_domain(who uuid,p_domain text) returns void language plpgsql as $$
 begin if p_domain<>'PARAPHARMACIE' then raise exception 'Invalid domain';end if;end $$;
\ir ../../supabase/migrations/20261220062000_naxa_access_invitations.sql
\ir ../../supabase/migrations/20261220062500_naxa_invitation_existing_staff_domains.sql

\ir naxa-access-invitation-pilot-guard.sql
insert into public.profiles(id,actif,role,age_verified,consent_accepted_at,date_of_birth,username,first_name,last_name,phone) values
 (:'issuer',true,'promoteur',true,now(),'1990-01-01','pilot_issuer','Test','Issuer','699000011'),
 (:'recipient',true,'client',true,now(),'1990-01-01','pilot_recipient','Test','Recipient','699000012');
insert into public.pharmacies(id,actif) values('33333333-3333-4333-8333-333333333333',true);
insert into public.promoteur_pharmacies values('33333333-3333-4333-8333-333333333333',:'issuer',true);
insert into public.pharmacie_architectures values('33333333-3333-4333-8333-333333333333','HYBRIDE',1,true);
insert into public.naxa_architecture_niveaux values('HYBRIDE',3);
insert into public.naxa_roles values('agent_accueil',true,true,'PHARMACIE','PROFESSIONNEL');
insert into public.naxa_privileges values('ASSIGN_USER_TO_PHARMACY',true);
insert into public.naxa_architecture_privileges values('HYBRIDE','promoteur','ASSIGN_USER_TO_PHARMACY');
insert into public.naxa_profile_privileges values(:'issuer','33333333-3333-4333-8333-333333333333',null,'ASSIGN_USER_TO_PHARMACY','PHARMACIE',true,null);
insert into private.naxa_invitation_pilot_config(issuer,recipient,site,email,enabled,expires_at,key_digest) values
 (:'issuer',:'recipient','33333333-3333-4333-8333-333333333333','recipient@example.test',true,now()+interval '1 hour',sha256(convert_to(repeat('a',48),'UTF8')));
notify pgrst,'reload schema';
