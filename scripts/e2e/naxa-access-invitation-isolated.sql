\set ON_ERROR_STOP on
create role authenticated;
create role anon;
create role service_role;
create schema auth;
create schema private;
create function auth.uid() returns uuid language sql stable as $$
select nullif(current_setting('request.jwt.claim.sub',true),'')::uuid $$;
create table auth.users(id uuid primary key,email text,email_confirmed_at timestamptz);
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

insert into auth.users values
 ('00000000-0000-4000-8000-000000000001','admin@example.invalid',now()),
 ('00000000-0000-4000-8000-000000000002','holder@example.invalid',now()),
 ('00000000-0000-4000-8000-000000000003','staff@example.invalid',now()),
 ('00000000-0000-4000-8000-000000000004','director@example.invalid',now()),
 ('00000000-0000-4000-8000-000000000005','unsigned@example.invalid',null);
insert into public.profiles
select id,true,case right(id::text,1) when '1' then 'admin' else 'client' end,true,now(),
 '1990-01-01',email,'Test','Fixture','699000001' from auth.users;
insert into public.partners values ('00000000-0000-4000-8000-000000000011','active','professionnel_domicile');
insert into public.admin_partner_dossiers values ('00000000-0000-4000-8000-000000000011','00000000-0000-4000-8000-000000000002','prestations','validated');
insert into public.partner_members values ('00000000-0000-4000-8000-000000000011','00000000-0000-4000-8000-000000000002','owner');
insert into public.partner_universes values ('00000000-0000-4000-8000-000000000011','prestations',true);
insert into public.exam_centers values ('00000000-0000-4000-8000-000000000012','active');
insert into public.exam_staff_assignments(center_id,user_id,role_key,is_active,active_role)
values('00000000-0000-4000-8000-000000000012','00000000-0000-4000-8000-000000000004','directeur',true,true);

do $$
declare admin uuid:='00000000-0000-4000-8000-000000000001'; holder uuid:='00000000-0000-4000-8000-000000000002';
 staff uuid:='00000000-0000-4000-8000-000000000003'; director uuid:='00000000-0000-4000-8000-000000000004';
 unsigned uuid:='00000000-0000-4000-8000-000000000005'; partner uuid:='00000000-0000-4000-8000-000000000011';
 center uuid:='00000000-0000-4000-8000-000000000012'; issue jsonb; a jsonb; w jsonb; renewed jsonb; initial jsonb;
 id_ uuid; holder_payload jsonb; staff_payload jsonb; tok text;
begin
 holder_payload:=jsonb_build_object('kind','holder','workspace','partner','establishmentId',partner);
 staff_payload:=jsonb_build_object('kind','staff','workspace','medical_exams','establishmentId',center,'role','accueil','email','staff@example.invalid');
 if has_table_privilege('authenticated','public.naxa_access_invitations','select') or
    has_function_privilege('authenticated','public.naxa_invitation_sent(uuid,uuid)','execute') or
    has_function_privilege('anon','public.naxa_invitation_command(text,jsonb)','execute') then
   raise exception 'Invitation state or email attestation exposed';
 end if;
 perform set_config('request.jwt.claim.sub',admin::text,true);
 begin
   perform public.naxa_invitation_command('create',holder_payload||jsonb_build_object('email','staff@example.invalid'));
   raise exception 'Could invite an unrelated holder';
 exception when insufficient_privilege then null; end;
 issue:=public.naxa_invitation_command('create',holder_payload);
 id_:=(issue#>>'{invitation,id}')::uuid;
 initial:=issue->'delivery';
 if initial->>'email'<>'holder@example.invalid' or issue#>>'{invitation,status}'<>'pending' then
    raise exception 'Bad holder resolution or premature sent'; end if;
 begin
   perform public.naxa_invitation_command('create',holder_payload);
   raise exception 'Duplicate create was permitted';
 exception when unique_violation then null; end;
 w:=public.naxa_invitation_command('whatsapp',jsonb_build_object('id',id_));
 renewed:=public.naxa_invitation_command('resend',jsonb_build_object('id',id_));
 if public.naxa_invitation_sent(id_,(initial->>'generation')::uuid) then raise exception 'Stale delivery applied'; end if;
 if not public.naxa_invitation_sent(id_,(renewed#>>'{delivery,generation}')::uuid) then raise exception 'Delivery not acknowledged'; end if;
 a:=public.naxa_invitation_command('list',holder_payload);
 if a::text like '%token%' or a#>>'{invitations,0,status}'<>'sent' then raise exception 'Invalid list'; end if;
 perform set_config('request.jwt.claim.sub',staff::text,true);
 begin
   perform public.naxa_invitation_command('accept',jsonb_build_object('token',w->>'token'));
   raise exception 'Wrong recipient accepted';
 exception when insufficient_privilege then null; end;
 perform set_config('request.jwt.claim.sub',holder::text,true);
 begin
   perform public.naxa_invitation_command('accept',jsonb_build_object('token',initial->>'token'));
   raise exception 'Old email was not retired';
 exception when insufficient_privilege then null; end;
 a:=public.naxa_invitation_command('accept',jsonb_build_object('token',w->>'token'));
 if a->>'accepted'<>'true' then raise exception 'WhatsApp token was lost after mail resend';end if;
 begin
   perform public.naxa_invitation_command('accept',jsonb_build_object('token',renewed#>>'{delivery,token}'));
   raise exception 'Sister token was still valid after acceptance';
 exception when insufficient_privilege then null; end;

 perform set_config('request.jwt.claim.sub',director::text,true);
 issue:=public.naxa_invitation_command('create',staff_payload);
 id_:=(issue#>>'{invitation,id}')::uuid;
 update public.naxa_access_invitations set expires_at=now()-interval '1 hour' where id=id_;
 perform set_config('request.jwt.claim.sub',staff::text,true);
 begin
   perform public.naxa_invitation_command('accept',jsonb_build_object('token',issue#>>'{delivery,token}'));
   raise exception 'Expired invitation accepted';
 exception when insufficient_privilege then null; end;
 perform set_config('request.jwt.claim.sub',director::text,true);
 issue:=public.naxa_invitation_command('create',staff_payload);
 update public.exam_staff_assignments set revoked_at=now(),is_active=false where user_id=director;
 perform set_config('request.jwt.claim.sub',staff::text,true);
 begin
   perform public.naxa_invitation_command('accept',jsonb_build_object('token',issue#>>'{delivery,token}'));
   raise exception 'Revoked director still granted access';
 exception when insufficient_privilege then null; end;
 update public.exam_staff_assignments set revoked_at=null,is_active=true where user_id=director;
 perform set_config('request.jwt.claim.sub',director::text,true);
 a:=public.naxa_invitation_command('create',staff_payload||jsonb_build_object('email','unsigned@example.invalid'));
 perform set_config('request.jwt.claim.sub',unsigned::text,true);
 begin
   perform public.naxa_invitation_command('accept',jsonb_build_object('token',a#>>'{delivery,token}'));
   raise exception 'Unconfirmed address accepted';
 exception when insufficient_privilege then null; end;
 perform set_config('request.jwt.claim.sub',staff::text,true);
 a:=public.naxa_invitation_command('accept',jsonb_build_object('token',issue#>>'{delivery,token}'));
 if a->>'accepted'<>'true' or not exists(select 1 from public.exam_staff_assignments
   where center_id=center and user_id=staff and role_key='accueil' and assigned_by=director and is_active) then
   raise exception 'Missing scoped staff assignment';
 end if;
 raise notice 'Invitation fixture: holder, dual channel, delivery generation, replay/recipient/expiry and revoked manager passed';
end $$;

insert into public.naxa_roles values('caisse',true,true,'PHARMACIE','PROFESSIONNEL'),('responsable',true,true,'PHARMACIE','PROFESSIONNEL');
insert into public.naxa_privileges values('CREATE_CAISSE',true),('CREATE_RESPONSABLE',true);
insert into public.naxa_architecture_niveaux values('HYBRIDE',3);
insert into public.naxa_architecture_privileges values('HYBRIDE','promoteur','CREATE_CAISSE'),('HYBRIDE','responsable','CREATE_CAISSE');
do $$
declare inviter uuid:='00000000-0000-4000-8000-000000000002'; staff uuid:='00000000-0000-4000-8000-000000000003';
 owner2 uuid:='00000000-0000-4000-8000-000000000005'; home uuid:='00000000-0000-4000-8000-000000000011';
 site uuid:='00000000-0000-4000-8000-000000000013'; para uuid:='00000000-0000-4000-8000-000000000014';
 issue jsonb; payload jsonb; token_ text; stub_result jsonb;
begin
 update public.profiles set role='promoteur' where id=inviter;
 insert into public.pharmacies(id,actif) values(site,true);
 insert into public.promoteur_pharmacies values(site,inviter,true);
 insert into public.pharmacie_architectures values(site,'HYBRIDE',1,true);
 insert into public.naxa_profile_privileges values(inviter,site,null,'CREATE_CAISSE','PHARMACIE',true,null);
 perform set_config('request.jwt.claim.sub',inviter::text,true);
 payload:=jsonb_build_object('kind','staff','workspace','pharmacy','establishmentId',site,'role','caisse','email','staff@example.invalid');
 stub_result:=public.naxa_invitation_command('list',payload);
 if not (stub_result->'roles') ? 'caisse' or (stub_result->'roles') ? 'responsable' then raise exception 'Wrong delegated roles';end if;
 issue:=public.naxa_invitation_command('create',payload);
 token_:=issue#>>'{delivery,token}';
 update public.naxa_profile_privileges set active=false where profile_id=inviter;
 perform set_config('request.jwt.claim.sub',staff::text,true);
 begin perform public.naxa_invitation_command('accept',jsonb_build_object('token',token_));
   raise exception 'Revoked cashier delegation still grants';
 exception when insufficient_privilege then null; end;
 if exists(select 1 from public.naxa_professional_assignments) then raise exception 'Revoked grant wrote state';end if;
 update public.naxa_profile_privileges set active=true where profile_id=inviter;
 perform public.naxa_invitation_command('accept',jsonb_build_object('token',token_));
 if not exists(select 1 from public.naxa_professional_assignments where profile_id=staff and pharmacie_id=site and accorde_par=inviter) then
   raise exception 'Missing pharmacy assignment';end if;
 insert into public.partners values(para,'active','parapharmacie');
 insert into public.partner_members values(para,inviter,'owner');
 insert into public.naxa_profile_active_roles values(inviter,para,'promoteur');
 insert into public.naxa_partner_architectures values(para,'HYBRIDE',2,1,true);
 insert into public.naxa_profile_privileges values(inviter,null,para,'CREATE_CAISSE','PARTENAIRE',true,null);
 perform set_config('request.jwt.claim.sub',inviter::text,true);
 payload:=payload||jsonb_build_object('workspace','partner','establishmentId',home);
 stub_result:=public.naxa_invitation_command('list',payload);
 if (stub_result->>'canCreate')::boolean then raise exception 'Home care incorrectly authorizes staff';end if;
 begin perform public.naxa_invitation_command('create',payload);raise exception 'Home care incorrectly invites staff';
 exception when insufficient_privilege then null;end;
 issue:=public.naxa_invitation_command('create',payload||jsonb_build_object('establishmentId',para));
 perform set_config('request.jwt.claim.sub',staff::text,true);
 perform public.naxa_invitation_command('accept',jsonb_build_object('token',issue#>>'{delivery,token}'));
 if not exists(select 1 from public.naxa_partner_professional_assignments where profile_id=staff and partner_id=para and accorde_par=inviter) then
   raise exception 'Missing Parapharmacie assignment';end if;
 if (select member_role from public.partner_members m where partner_id=para and m.user_id=staff)<>'viewer' then
   raise exception 'Unexpected partner membership level';end if;
 raise notice 'Staff delegation routes passed: create, revocation before acceptance, scoped pharmacies/Parapharmacie, domicile denied';
end $$;
