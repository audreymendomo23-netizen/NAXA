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
create table public.pharmacies(id uuid primary key,actif boolean);
create table public.promoteur_pharmacies(pharmacie_id uuid,promoteur_id uuid,actif boolean);
create function private.naxa_promoteur_valide(p_id uuid) returns boolean language sql as $$
  select exists(select 1 from public.profiles where id=p_id and actif and role='promoteur') $$;
create table public.partners(id uuid primary key,status text);
create table public.admin_partner_dossiers(partner_id uuid,promoteur_id uuid,universe_slug text,dossier_status text);
create table public.partner_members(partner_id uuid,user_id uuid,member_role text);
create table public.partner_universes(partner_id uuid,universe_slug text,enabled boolean);
create table public.exam_centers(id uuid primary key,status text);
create table public.exam_staff_assignments(id uuid primary key default gen_random_uuid(),center_id uuid,user_id uuid,role_key text,
is_active boolean,active_role boolean,revoked_at timestamptz,assigned_by uuid,note text);
create table public.audit_log(actor_id uuid,action text,entity_type text,entity_id text,metadata jsonb);
\ir ../../supabase/migrations/20261220062000_naxa_access_invitations.sql

insert into auth.users values
 ('00000000-0000-4000-8000-000000000001','admin@example.invalid',now()),
 ('00000000-0000-4000-8000-000000000002','holder@example.invalid',now()),
 ('00000000-0000-4000-8000-000000000003','staff@example.invalid',now()),
 ('00000000-0000-4000-8000-000000000004','director@example.invalid',now()),
 ('00000000-0000-4000-8000-000000000005','unsigned@example.invalid',null);
insert into public.profiles
select id,true,case right(id::text,1) when '1' then 'admin' else 'client' end,true,now(),
 '1990-01-01',email,'Test','Fixture','699000001' from auth.users;
insert into public.partners values ('00000000-0000-4000-8000-000000000011','active');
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
