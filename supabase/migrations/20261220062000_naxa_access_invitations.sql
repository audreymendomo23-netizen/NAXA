begin;

create table public.naxa_access_invitations (
  id uuid primary key default gen_random_uuid(),
  kind text not null check(kind in ('holder','staff')),
  workspace text not null check(workspace in ('pharmacy','partner','medical_exams')),
  establishment_id uuid not null,
  role_code text not null,
  email text not null,
  target_user_id uuid references auth.users(id),
  invited_by uuid not null references auth.users(id),
  created_at timestamptz not null default now(),
  expires_at timestamptz not null default (now()+interval '48 hours'),
  accepted_at timestamptz,
  accepted_by uuid references auth.users(id),
  revoked_at timestamptz,
  sent_at timestamptz,
  email_generation uuid not null default gen_random_uuid(),
  email_digest bytea not null unique,
  whatsapp_digest bytea unique,
  check(not (accepted_at is not null and revoked_at is not null))
);
create unique index naxa_one_open_invite on public.naxa_access_invitations
  (kind,workspace,establishment_id,role_code,email) where accepted_at is null and revoked_at is null;
alter table public.naxa_access_invitations enable row level security;
revoke all on public.naxa_access_invitations from public,anon,authenticated;

create function private.naxa_invitation_roles() returns text[] language sql immutable set search_path='' as $$
 select array['accueil','caissier','comptable','technicien_laboratoire','biologiste','manipulateur_imagerie',
   'radiologue','responsable_qualite','responsable_securite']::text[]
$$;
revoke all on function private.naxa_invitation_roles() from public,anon,authenticated;

create function private.naxa_invitation_owner(p_space text,p_est uuid) returns uuid
language sql stable set search_path='' as $$
 select case when p_space='pharmacy' then (
   select case when count(*)=1 then (array_agg(p.id))[1] end
   from public.promoteur_pharmacies l join public.profiles p on p.id=l.promoteur_id
   join public.pharmacies ph on ph.id=l.pharmacie_id
   where l.pharmacie_id=p_est and l.actif and ph.actif and p.actif and p.role='promoteur'
     and private.naxa_promoteur_valide(p.id)
 ) when p_space='partner' then (
   select case when count(*)=1 then (array_agg(d.promoteur_id))[1] end
   from public.admin_partner_dossiers d
   join public.partners p on p.id=d.partner_id and p.status='active'
   join public.partner_members m on m.partner_id=p.id and m.user_id=d.promoteur_id and m.member_role='owner'
   join public.profiles pr on pr.id=d.promoteur_id and pr.actif
   join public.partner_universes u on u.partner_id=p.id and u.universe_slug=d.universe_slug and u.enabled
   where d.partner_id=p_est and d.dossier_status='validated'
 ) end
$$;
revoke all on function private.naxa_invitation_owner(text,uuid) from public,anon,authenticated;

-- Actor-parametrized equivalent of the established staff_manage capability (director only).
create function private.naxa_invitation_manager(p_actor uuid,p_kind text,p_space text,p_est uuid)
returns boolean language sql stable set search_path='' as $$
 select case when p_kind='holder' and p_space in ('pharmacy','partner') then
   exists(select 1 from public.profiles p where p.id=p_actor and p.actif and p.role='admin')
 when p_kind='staff' and p_space='medical_exams' then exists (
   select 1 from public.exam_staff_assignments a
   join public.profiles p on p.id=a.user_id and p.actif
   join public.exam_centers c on c.id=a.center_id and c.status<>'suspended'
   where a.user_id=p_actor and a.center_id=p_est and a.role_key='directeur'
     and a.is_active and a.active_role and a.revoked_at is null
 ) else false end
$$;
revoke all on function private.naxa_invitation_manager(uuid,text,text,uuid) from public,anon,authenticated;

create function private.naxa_invitation_view(i public.naxa_access_invitations) returns jsonb
language sql stable set search_path='' as $$
 select jsonb_build_object('id',i.id,'kind',i.kind,'workspace',i.workspace,'establishmentId',i.establishment_id,
    'role',i.role_code,'email',i.email,'expiresAt',i.expires_at,'status',case
      when i.accepted_at is not null then 'accepted' when i.revoked_at is not null then 'revoked'
      when i.expires_at<=now() then 'expired' when i.sent_at is not null then 'sent' else 'pending' end)
$$;
revoke all on function private.naxa_invitation_view(public.naxa_access_invitations) from public,anon,authenticated;

create function public.naxa_invitation_command(p_action text,p_payload jsonb default '{}'::jsonb)
returns jsonb language plpgsql security definer set search_path='' as $$
declare
 actor uuid:=auth.uid(); i public.naxa_access_invitations; est uuid; target uuid;
 space text; kind_ text; role_ text; mail text; phone text; tok text; generation uuid; digest_ bytea;
 recipient record; t timestamptz:=statement_timestamp(); staff_role boolean;
begin
 if actor is null then raise exception 'authentication_required' using errcode='28000'; end if;
 if not exists(select 1 from public.profiles p where p.id=actor and p.actif) then
   raise exception 'not_allowed' using errcode='42501'; end if;
 if p_action='accept' then
   tok:=p_payload->>'token';
   if tok is null or tok !~ '^[a-f0-9]{64}$' then raise exception 'not_allowed' using errcode='42501'; end if;
   digest_:=sha256(convert_to(tok,'UTF8'));
   select * into i from public.naxa_access_invitations
     where email_digest=digest_ or whatsapp_digest=digest_ for update;
   select lower(trim(u.email)) as email,u.email_confirmed_at,p.role,p.age_verified,p.consent_accepted_at,
      p.date_of_birth,p.username,p.first_name,p.last_name,p.phone into recipient
   from auth.users u join public.profiles p on p.id=u.id and p.actif where u.id=actor;
   if i.id is null or i.accepted_at is not null or i.revoked_at is not null or i.expires_at<=clock_timestamp()
      or recipient.email is distinct from i.email or recipient.email_confirmed_at is null
      or (i.target_user_id is not null and i.target_user_id<>actor)
      or not private.naxa_invitation_manager(i.invited_by,i.kind,i.workspace,i.establishment_id) then
     raise exception 'not_allowed' using errcode='42501';
   end if;
   if i.kind='holder' then
     if actor is distinct from private.naxa_invitation_owner(i.workspace,i.establishment_id) then
       raise exception 'not_allowed' using errcode='42501'; end if;
   elsif i.workspace='medical_exams' then
     if i.role_code<>all(private.naxa_invitation_roles()) or actor=i.invited_by
       or recipient.role<>'client' or recipient.age_verified is not true or recipient.consent_accepted_at is null
       or recipient.date_of_birth is null or recipient.username is null or recipient.first_name is null
       or recipient.last_name is null or recipient.phone is null then raise exception 'not_allowed' using errcode='42501'; end if;
     perform pg_advisory_xact_lock(hashtextextended(i.establishment_id::text||':'||actor::text,0));
     -- Keep the authority rows stable until this transaction commits.
     perform a.id from public.exam_staff_assignments a join public.profiles p on p.id=a.user_id and p.actif
       join public.exam_centers c on c.id=a.center_id and c.status<>'suspended'
       where a.user_id=i.invited_by and a.center_id=i.establishment_id and a.role_key='directeur'
         and a.is_active and a.active_role and a.revoked_at is null for share of a,p,c;
     if not found or not private.naxa_invitation_manager(i.invited_by,i.kind,i.workspace,i.establishment_id) then
       raise exception 'not_allowed' using errcode='42501'; end if;
     if not exists(select 1 from public.exam_staff_assignments a where a.center_id=i.establishment_id
       and a.user_id=actor and a.role_key=i.role_code and a.is_active and a.revoked_at is null) then
       select not exists(select 1 from public.exam_staff_assignments a where a.center_id=i.establishment_id
         and a.user_id=actor and a.is_active and a.active_role and a.revoked_at is null) into staff_role;
       insert into public.exam_staff_assignments(center_id,user_id,role_key,is_active,active_role,assigned_by,note)
         values(i.establishment_id,actor,i.role_code,true,staff_role,i.invited_by,'Invitation acceptée');
     end if;
   else raise exception 'not_allowed' using errcode='42501';
   end if;
   update public.naxa_access_invitations set accepted_at=clock_timestamp(),accepted_by=actor where id=i.id;
   insert into public.audit_log(actor_id,action,entity_type,entity_id,metadata)
   values(actor,'invitation.accepted','naxa_access_invitation',i.id::text,
     jsonb_build_object('workspace',i.workspace,'establishmentId',i.establishment_id));
   return jsonb_build_object('accepted',true,'workspace',i.workspace,'establishmentId',i.establishment_id);
 end if;

 if p_action in ('list','create') then
   space:=p_payload->>'workspace';est:=(p_payload->>'establishmentId')::uuid;
   kind_:=case when space='medical_exams' then 'staff' else 'holder' end;
   if not private.naxa_invitation_manager(actor,kind_,space,est) then
     if p_action='list' then return jsonb_build_object('invitations','[]'::jsonb,'canCreate',false,'roles','[]'::jsonb); end if;
     raise exception 'not_allowed' using errcode='42501';
   end if;
   if p_action='list' then
     return jsonb_build_object('canCreate',case when kind_='holder' then private.naxa_invitation_owner(space,est) is not null else true end,
       'roles',case when kind_='staff' then to_jsonb(private.naxa_invitation_roles()) else '[]'::jsonb end,
       'invitations',coalesce((select jsonb_agg(v.item order by v.created_at desc)
         from (select private.naxa_invitation_view(a) as item,a.created_at from public.naxa_access_invitations a
           where a.workspace=space and a.establishment_id=est order by a.created_at desc limit 100) v),'[]'::jsonb));
   end if;
   if p_payload->>'kind' is distinct from kind_ then raise exception 'not_allowed' using errcode='42501'; end if;
   if kind_='holder' then
     target:=private.naxa_invitation_owner(space,est);
     select lower(trim(u.email)) into mail from auth.users u where u.id=target;
     role_:=case when space='pharmacy' then 'promoteur' else 'owner' end;
     if target is null or (p_payload ? 'targetUserId' and (p_payload->>'targetUserId')::uuid is distinct from target)
       or (p_payload ? 'email' and lower(trim(p_payload->>'email')) is distinct from mail) then
       raise exception 'not_allowed' using errcode='42501';
     end if;
   else
     role_:=p_payload->>'role';mail:=lower(trim(p_payload->>'email'));
     if role_ is null or role_<>all(private.naxa_invitation_roles()) then raise exception 'not_allowed' using errcode='42501'; end if;
     select u.id into target from auth.users u where lower(trim(u.email))=mail;
     if target=actor or (p_payload ? 'targetUserId' and (p_payload->>'targetUserId')::uuid is distinct from target) then
       raise exception 'not_allowed' using errcode='42501'; end if;
   end if;
   if length(mail)>254 or mail is null or mail !~ '^[^[:space:]@]+@[^[:space:]@]+[.][^[:space:]@]+$' then
     raise exception 'invalid_request' using errcode='22023'; end if;
   perform pg_advisory_xact_lock(hashtextextended(kind_||':'||space||':'||est::text||':'||role_||':'||mail,0));
   update public.naxa_access_invitations set revoked_at=t where kind=kind_ and workspace=space and establishment_id=est
     and role_code=role_ and email=mail and accepted_at is null and revoked_at is null and expires_at<=t;
   if exists(select 1 from public.naxa_access_invitations where kind=kind_ and workspace=space and establishment_id=est
     and role_code=role_ and email=mail and accepted_at is null and revoked_at is null) then
     raise exception 'conflict' using errcode='23505'; end if;
   tok:=replace(gen_random_uuid()::text||gen_random_uuid()::text,'-','');
   insert into public.naxa_access_invitations(kind,workspace,establishment_id,role_code,email,target_user_id,invited_by,email_digest)
     values(kind_,space,est,role_,mail,target,actor,sha256(convert_to(tok,'UTF8'))) returning * into i;
   return jsonb_build_object('invitation',private.naxa_invitation_view(i),'delivery',
     jsonb_build_object('email',i.email,'token',tok,'generation',i.email_generation));
 end if;

 if p_action not in ('resend','revoke','whatsapp') then raise exception 'invalid_request' using errcode='22023'; end if;
 select * into i from public.naxa_access_invitations where id=(p_payload->>'id')::uuid for update;
 if i.id is null or not private.naxa_invitation_manager(actor,i.kind,i.workspace,i.establishment_id)
    or i.accepted_at is not null or i.revoked_at is not null then raise exception 'not_allowed' using errcode='42501'; end if;
 if p_action='revoke' then
   update public.naxa_access_invitations set revoked_at=t,whatsapp_digest=null where id=i.id returning * into i;
   return jsonb_build_object('invitation',private.naxa_invitation_view(i));
 end if;
 if not private.naxa_invitation_manager(i.invited_by,i.kind,i.workspace,i.establishment_id)
   or (i.kind='holder' and i.target_user_id is distinct from private.naxa_invitation_owner(i.workspace,i.establishment_id)) then
   raise exception 'not_allowed' using errcode='42501'; end if;
 if i.target_user_id is not null and not exists(select 1 from auth.users u where u.id=i.target_user_id
    and lower(trim(u.email))=i.email) then raise exception 'not_allowed' using errcode='42501'; end if;
 tok:=replace(gen_random_uuid()::text||gen_random_uuid()::text,'-','');
 if p_action='whatsapp' then
   if i.expires_at<=t then raise exception 'not_allowed' using errcode='42501'; end if;
   select regexp_replace(p.phone,'[^0-9]','','g') into phone
     from public.profiles p join auth.users u on u.id=p.id where p.actif and lower(trim(u.email))=i.email
     and (i.target_user_id is null or i.target_user_id=p.id);
   if phone ~ '^6[0-9]{8}$' then phone:='237'||phone; end if;
   if phone is null or phone !~ '^[1-9][0-9]{10,14}$' then raise exception 'unavailable' using errcode='55000'; end if;
   update public.naxa_access_invitations set whatsapp_digest=sha256(convert_to(tok,'UTF8')) where id=i.id;
   return jsonb_build_object('token',tok,'phone',phone);
 end if;
 -- Resend rotates only the e-mail digest; a still-valid WhatsApp link is left intact.
 if i.expires_at<=t then raise exception 'conflict' using errcode='23505'; end if;
 update public.naxa_access_invitations set email_digest=sha256(convert_to(tok,'UTF8')),
   email_generation=gen_random_uuid(),sent_at=null where id=i.id returning * into i;
 return jsonb_build_object('invitation',private.naxa_invitation_view(i),'delivery',
   jsonb_build_object('email',i.email,'token',tok,'generation',i.email_generation));
end
$$;
revoke all on function public.naxa_invitation_command(text,jsonb) from public,anon;
grant execute on function public.naxa_invitation_command(text,jsonb) to authenticated;

create function public.naxa_invitation_sent(p_id uuid,p_generation uuid)
returns boolean language plpgsql security definer set search_path='' as $$
begin
 update public.naxa_access_invitations set sent_at=coalesce(sent_at,clock_timestamp())
  where id=p_id and email_generation=p_generation and revoked_at is null and accepted_at is null and expires_at>clock_timestamp();
 return found;
end
$$;
revoke all on function public.naxa_invitation_sent(uuid,uuid) from public,anon,authenticated;
grant execute on function public.naxa_invitation_sent(uuid,uuid) to service_role;

commit;
