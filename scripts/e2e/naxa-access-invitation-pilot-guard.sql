-- Staged for a disposable database only. Not in automatic Supabase migrations.
begin;
lock table public.naxa_access_invitations in access exclusive mode;
alter function public.naxa_invitation_command(text,jsonb) set schema private;
alter function public.naxa_invitation_sent(uuid,uuid) set schema private;
revoke all on function private.naxa_invitation_command(text,jsonb) from public,anon,authenticated,service_role;
revoke all on function private.naxa_invitation_sent(uuid,uuid) from public,anon,authenticated,service_role;
create table private.naxa_invitation_pilot_config (
 singleton boolean primary key default true check(singleton),
 issuer uuid not null references auth.users(id), recipient uuid not null references auth.users(id),
 site uuid not null references public.pharmacies(id),
 email text not null check(email=lower(btrim(email))),
 enabled boolean not null default false, expires_at timestamptz not null,
 key_digest bytea not null check(octet_length(key_digest)=32), check(issuer<>recipient)
);
revoke all on private.naxa_invitation_pilot_config from public,anon,authenticated,service_role;

create function private.naxa_invitation_pilot_identity()
returns private.naxa_invitation_pilot_config language plpgsql stable set search_path='' as $$
declare c private.naxa_invitation_pilot_config;
begin
 select * into c from private.naxa_invitation_pilot_config
 where singleton and enabled and expires_at>statement_timestamp() and auth.uid() in(issuer,recipient);
 if not found or not exists (select 1 from auth.users u where u.id=auth.uid()
 and u.email_confirmed_at is not null and (u.id=c.issuer or lower(btrim(u.email))=c.email))
 then raise exception 'not_allowed' using errcode='42501'; end if;
 return c;
end $$;
revoke all on function private.naxa_invitation_pilot_identity() from public,anon,authenticated,service_role;

create function public.naxa_invitation_command(p_action text,p_payload jsonb default '{}'::jsonb)
returns jsonb language plpgsql security definer set search_path='' as $$
declare c private.naxa_invitation_pilot_config:=private.naxa_invitation_pilot_identity(); token_ text;
 scoped jsonb:=jsonb_build_object('kind','staff','workspace','pharmacy','establishmentId',c.site,'role','agent_accueil','email',c.email);
begin
 if p_action='create' and auth.uid()=c.issuer and p_payload=scoped then
  perform pg_advisory_xact_lock(hashtextextended('naxa-inv-pilot:'||c.site::text,0));
  if exists(select 1 from public.naxa_access_invitations i where i.establishment_id=c.site
    and i.workspace='pharmacy' and i.kind='staff' and i.role_code='agent_accueil' and i.email=c.email)
  then raise exception 'conflict' using errcode='23505'; end if;
  perform u.id from auth.users u join public.profiles p on p.id=u.id
   where u.id=c.recipient and u.email_confirmed_at is not null and lower(btrim(u.email))=c.email
   and p.actif and p.role='client' and p.age_verified is true and p.consent_accepted_at is not null
   and p.date_of_birth<=(current_date-interval '18 years')::date
   and p.username is not null and p.first_name is not null and p.last_name is not null and p.phone is not null
   for share of u,p;
  if not found or not private.naxa_invitation_staff_allowed(c.issuer,'pharmacy',c.site,'agent_accueil')
  then raise exception 'not_allowed' using errcode='42501'; end if;
  return private.naxa_invitation_command('create',scoped);
 elsif p_action='accept' and auth.uid()=c.recipient then
  token_:=p_payload->>'token';
  if token_ ~ '^[0-9a-f]{64}$' and p_payload=jsonb_build_object('token',token_) then
   perform i.id from public.naxa_access_invitations i where i.email_digest=sha256(convert_to(token_,'UTF8'))
    and i.establishment_id=c.site and i.workspace='pharmacy' and i.kind='staff' and i.role_code='agent_accueil'
    and i.email=c.email and i.invited_by=c.issuer and i.sent_at is not null and i.expires_at>statement_timestamp()
    and i.revoked_at is null and i.accepted_at is null for update;
   if found then return private.naxa_invitation_command('accept',p_payload); end if;
  end if;
 end if;
 raise exception 'not_allowed' using errcode='42501';
end $$;

create function public.naxa_invitation_pilot_status()
returns jsonb language plpgsql security definer set search_path='' as $$
declare c private.naxa_invitation_pilot_config:=private.naxa_invitation_pilot_identity();
 i public.naxa_access_invitations; v text;
begin
 select * into i from public.naxa_access_invitations a where a.establishment_id=c.site and a.workspace='pharmacy'
 and a.kind='staff' and a.role_code='agent_accueil' and a.email=c.email and a.invited_by=c.issuer order by a.created_at desc limit 1;
 if not found then return jsonb_build_object('status','not_created'); end if;
 if i.accepted_at is not null then
  if i.accepted_by=c.recipient and exists(select 1 from public.naxa_professional_assignments a where
    a.profile_id=c.recipient and a.pharmacie_id=c.site and a.role_code='agent_accueil' and a.statut='active'
    and a.accorde_par=c.issuer and a.commence_at<=clock_timestamp() and (a.expire_at is null or a.expire_at>statement_timestamp()))
  then return jsonb_build_object('status','accepted','role','Agent d’accueil'); end if;
  v:='assignment_unconfirmed';
 elsif i.revoked_at is not null then v:='revoked';
 elsif i.expires_at<=statement_timestamp() then v:='expired';
 elsif i.sent_at is null then v:='pending';
 else v:='provider_accepted';
 end if;
 if auth.uid()=c.issuer and v='pending' then
  return jsonb_build_object('status',v,'invitationId',i.id,'generation',i.email_generation);
 end if;
 return jsonb_build_object('status',v);
end $$;

create function public.naxa_invitation_pilot_attest(p_id uuid,p_generation uuid,p_secret text)
returns boolean language plpgsql security definer set search_path='' as $$
declare c private.naxa_invitation_pilot_config:=private.naxa_invitation_pilot_identity();
begin
 if auth.uid()<>c.issuer or p_secret is null or length(p_secret) not between 32 and 160
 or sha256(convert_to(p_secret,'UTF8'))<>c.key_digest then
  raise exception 'not_allowed' using errcode='42501';
 end if;
 perform i.id from public.naxa_access_invitations i where i.id=p_id and i.email_generation=p_generation
 and i.establishment_id=c.site and i.workspace='pharmacy' and i.kind='staff' and i.role_code='agent_accueil'
 and i.email=c.email and i.invited_by=c.issuer for update;
 if not found then return false; end if;
 return private.naxa_invitation_sent(p_id,p_generation);
end $$;
revoke all on function public.naxa_invitation_command(text,jsonb), public.naxa_invitation_pilot_status(),
 public.naxa_invitation_pilot_attest(uuid,uuid,text) from public,anon,authenticated,service_role;
grant execute on function public.naxa_invitation_command(text,jsonb), public.naxa_invitation_pilot_status(),
 public.naxa_invitation_pilot_attest(uuid,uuid,text) to authenticated;
commit;
