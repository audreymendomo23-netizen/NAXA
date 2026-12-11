set local lock_timeout='5s';
set local statement_timeout='90s';
do $guard$ begin
 if to_regclass('public.support_agents') is not null or to_regclass('public.support_ticket_assignments') is not null or exists(select 1 from public.tickets_support) or exists(select 1 from public.messages_support) or to_regprocedure('public.open_naxa_support_ticket(text,text,text)') is null then raise exception 'Support reconciliation prerequisites changed'; end if;
end $guard$;
-- Replay 20261118192236 naxa_professional_support_notifications

create or replace function private.naxa_support_notify_new_ticket()
returns trigger language plpgsql security definer set search_path=''
as $function$
begin
  if new.type<>'support_naxa' or new.pharmacie_id is not null then return new; end if;
  insert into public.notifications(user_id,type,titre,corps,related_entity_id)
  select p.id,'support_naxa_nouvelle_demande','Nouvelle demande d’assistance NAXA',
    'Une nouvelle demande NAXA attend son traitement : '||new.reference_code||'.',new.id
  from public.profiles p where p.role='admin'::public.role_type and p.actif is true;
  return new;
end;
$function$;
create or replace function private.naxa_support_notify_client_reply()
returns trigger language plpgsql security definer set search_path=''
as $function$
declare v_ticket public.tickets_support%rowtype; v_prior_messages integer:=0;
begin
  if new.interne or new.auteur_profile_id is null then return new; end if;
  select * into v_ticket from public.tickets_support t
    where t.id=new.ticket_id and t.type='support_naxa' and t.pharmacie_id is null;
  if not found or new.auteur_profile_id<>v_ticket.auteur_profile_id then return new; end if;
  select count(*)::integer into v_prior_messages from public.messages_support m
    where m.ticket_id=new.ticket_id and m.id<>new.id and m.interne=false;
  if v_prior_messages=0 then return new; end if;
  insert into public.notifications(user_id,type,titre,corps,related_entity_id)
  select p.id,'support_naxa_nouveau_message','Nouveau message sur une demande d’assistance NAXA',
    'Le demandeur a répondu dans la demande '||v_ticket.reference_code||'.',v_ticket.id
  from public.profiles p where p.role='admin'::public.role_type and p.actif is true;
  return new;
end;
$function$;
revoke all on function private.naxa_support_notify_new_ticket() from public,anon,authenticated;
revoke all on function private.naxa_support_notify_client_reply() from public,anon,authenticated;

-- Replay 20261118211446 naxa_support_agent_identity_foundation

create table if not exists public.support_agents (
  user_id uuid primary key references auth.users(id) on delete cascade,
  username text not null,
  first_name text not null,
  last_name text not null,
  display_name text generated always as (btrim(first_name || ' ' || last_name)) stored,
  status text not null default 'invited'
    check (status in ('invited','active','suspended','revoked')),
  presence text not null default 'unavailable'
    check (presence in ('available','unavailable')),
  last_seen_at timestamptz,
  created_by uuid references auth.users(id) on delete set null,
  updated_by uuid references auth.users(id) on delete set null,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  constraint support_agents_username_format_ck
    check (username = lower(btrim(username)) and username ~ '^[a-z0-9][a-z0-9._-]{2,29}$'),
  constraint support_agents_first_name_ck check (length(btrim(first_name)) between 2 and 80),
  constraint support_agents_last_name_ck check (length(btrim(last_name)) between 2 and 80)
);

create unique index if not exists support_agents_username_uq
  on public.support_agents (username);

create table if not exists public.support_agent_permissions (
  id uuid primary key default gen_random_uuid(),
  agent_user_id uuid not null references public.support_agents(user_id) on delete cascade,
  permission_code text not null check (permission_code in (
    'queue_view','ticket_view_assigned','ticket_reply','ticket_internal_note',
    'ticket_assign','ticket_escalate','claims_handle','attachments_read',
    'audio_call','gmail_read','gmail_reply','reports_view'
  )),
  granted_by uuid references auth.users(id) on delete set null,
  granted_at timestamptz not null default now(),
  revoked_by uuid references auth.users(id) on delete set null,
  revoked_at timestamptz,
  constraint support_agent_permissions_revocation_ck
    check ((revoked_at is null and revoked_by is null) or revoked_at is not null)
);

create unique index if not exists support_agent_permissions_active_uq
  on public.support_agent_permissions(agent_user_id, permission_code)
  where revoked_at is null;

create table if not exists public.support_ticket_assignments (
  id uuid primary key default gen_random_uuid(),
  ticket_id uuid not null references public.tickets_support(id) on delete cascade,
  agent_user_id uuid not null references public.support_agents(user_id) on delete restrict,
  assigned_by uuid references auth.users(id) on delete set null,
  assignment_source text not null default 'admin'
    check (assignment_source in ('admin','queue','escalation')),
  assigned_at timestamptz not null default now(),
  released_by uuid references auth.users(id) on delete set null,
  released_at timestamptz,
  release_reason text,
  constraint support_ticket_assignments_release_ck
    check ((released_at is null and released_by is null) or released_at is not null)
);

create unique index if not exists support_ticket_assignments_one_active_ticket_uq
  on public.support_ticket_assignments(ticket_id)
  where released_at is null;
create index if not exists support_ticket_assignments_agent_active_idx
  on public.support_ticket_assignments(agent_user_id, assigned_at desc)
  where released_at is null;

create table if not exists public.support_agent_events (
  id uuid primary key default gen_random_uuid(),
  actor_user_id uuid references auth.users(id) on delete set null,
  agent_user_id uuid references public.support_agents(user_id) on delete set null,
  ticket_id uuid references public.tickets_support(id) on delete set null,
  event_code text not null,
  details jsonb not null default '{}'::jsonb,
  created_at timestamptz not null default now(),
  constraint support_agent_events_event_code_ck
    check (event_code ~ '^[a-z][a-z0-9_]{2,79}$')
);

create index if not exists support_agent_events_agent_created_idx
  on public.support_agent_events(agent_user_id, created_at desc);
create index if not exists support_agent_events_ticket_created_idx
  on public.support_agent_events(ticket_id, created_at desc);

alter table public.support_agents enable row level security;
alter table public.support_agent_permissions enable row level security;
alter table public.support_ticket_assignments enable row level security;
alter table public.support_agent_events enable row level security;

revoke all on public.support_agents from public, anon, authenticated;
revoke all on public.support_agent_permissions from public, anon, authenticated;
revoke all on public.support_ticket_assignments from public, anon, authenticated;
revoke all on public.support_agent_events from public, anon, authenticated;
grant select, insert, update, delete on public.support_agents to service_role;
grant select, insert, update, delete on public.support_agent_permissions to service_role;
grant select, insert, update, delete on public.support_ticket_assignments to service_role;
grant select, insert, update, delete on public.support_agent_events to service_role;

create or replace function private.naxa_guard_support_agent_profile()
returns trigger
language plpgsql
security definer
set search_path = ''
as $function$
begin
  if exists (
    select 1 from public.profiles p
    where p.id = new.user_id
  ) then
    raise exception 'Un Agent NAXA ne peut pas posséder de profil Client/Partenaire/Admin';
  end if;
  return new;
end;
$function$;

revoke all on function private.naxa_guard_support_agent_profile() from public, anon, authenticated;

drop trigger if exists trg_naxa_guard_support_agent_profile on public.support_agents;
create trigger trg_naxa_guard_support_agent_profile
before insert or update of user_id on public.support_agents
for each row execute function private.naxa_guard_support_agent_profile();

create or replace function private.naxa_guard_profile_not_support_agent()
returns trigger
language plpgsql
security definer
set search_path = ''
as $function$
begin
  if exists (
    select 1 from public.support_agents a
    where a.user_id = new.id
  ) then
    raise exception 'Un Agent NAXA ne peut pas recevoir de profil Client/Partenaire/Admin';
  end if;
  return new;
end;
$function$;

revoke all on function private.naxa_guard_profile_not_support_agent() from public, anon, authenticated;

drop trigger if exists trg_naxa_guard_profile_not_support_agent on public.profiles;
create trigger trg_naxa_guard_profile_not_support_agent
before insert or update of id on public.profiles
for each row execute function private.naxa_guard_profile_not_support_agent();

create or replace function private.naxa_support_agent_event_immutable()
returns trigger
language plpgsql
set search_path = ''
as $function$
begin
  raise exception 'Le journal des Agents NAXA est immuable';
end;
$function$;

revoke all on function private.naxa_support_agent_event_immutable() from public, anon, authenticated;

drop trigger if exists trg_naxa_support_agent_event_immutable on public.support_agent_events;
create trigger trg_naxa_support_agent_event_immutable
before update or delete on public.support_agent_events
for each row execute function private.naxa_support_agent_event_immutable();

comment on table public.support_agents is
  'Identité interne NAXA du service client. Liée à Auth mais volontairement absente de public.profiles et des rôles métier.';
comment on table public.support_agent_permissions is
  'Permissions atomiques des Agents NAXA, gérées exclusivement côté serveur par Admin.';
comment on table public.support_ticket_assignments is
  'Historique d’affectation des dossiers support aux Agents NAXA ; un seul agent actif par ticket.';
comment on table public.support_agent_events is
  'Journal append-only des actions d’administration et des Agents NAXA.';

-- Replay 20261118211601 naxa_support_agent_atomic_queue_claim

create or replace function public.support_agent_claim_ticket(
  p_agent_user_id uuid,
  p_ticket_id uuid
)
returns table(assignment_id uuid, ticket_id uuid)
language plpgsql
security definer
set search_path = ''
as $function$
declare
  v_ticket public.tickets_support%rowtype;
  v_assignment_id uuid;
begin
  if p_agent_user_id is null or p_ticket_id is null then
    raise exception 'Agent et ticket obligatoires' using errcode='22023';
  end if;

  if not exists (
    select 1 from public.support_agents a
    where a.user_id=p_agent_user_id
      and a.status='active'
      and a.presence='available'
  ) then
    raise exception 'Agent inactif ou indisponible' using errcode='42501';
  end if;

  if not exists (
    select 1 from public.support_agent_permissions p
    where p.agent_user_id=p_agent_user_id
      and p.permission_code='queue_view'
      and p.revoked_at is null
  ) or not exists (
    select 1 from public.support_agent_permissions p
    where p.agent_user_id=p_agent_user_id
      and p.permission_code='ticket_view_assigned'
      and p.revoked_at is null
  ) then
    raise exception 'Permissions de file ou de prise en charge absentes' using errcode='42501';
  end if;

  select t.* into v_ticket
  from public.tickets_support t
  where t.id=p_ticket_id
  for update;

  if not found then
    raise exception 'Ticket introuvable' using errcode='P0002';
  end if;

  if v_ticket.type<>'support_naxa'
     or v_ticket.pharmacie_id is not null
     or v_ticket.statut<>'ouvert' then
    raise exception 'Ticket non éligible à la prise en charge depuis la file' using errcode='42501';
  end if;

  if exists (
    select 1 from public.support_ticket_assignments a
    where a.ticket_id=p_ticket_id and a.released_at is null
  ) then
    raise exception 'Ticket déjà attribué' using errcode='23505';
  end if;

  insert into public.support_ticket_assignments(
    ticket_id,agent_user_id,assigned_by,assignment_source
  ) values (
    p_ticket_id,p_agent_user_id,p_agent_user_id,'queue'
  ) returning id into v_assignment_id;

  update public.tickets_support
  set statut='en_cours',last_activity_at=now()
  where id=p_ticket_id;

  insert into public.support_agent_events(
    actor_user_id,agent_user_id,ticket_id,event_code,details
  ) values (
    p_agent_user_id,p_agent_user_id,p_ticket_id,'ticket_claimed',
    jsonb_build_object('assignment_id',v_assignment_id,'source','queue')
  );

  assignment_id:=v_assignment_id;
  ticket_id:=p_ticket_id;
  return next;
end;
$function$;

revoke all on function public.support_agent_claim_ticket(uuid,uuid)
  from public,anon,authenticated;
grant execute on function public.support_agent_claim_ticket(uuid,uuid)
  to service_role;

-- Replay 20261118211707 naxa_support_agent_self_profile_read

grant select on public.support_agents to authenticated;
drop policy if exists support_agents_self_read on public.support_agents;
create policy support_agents_self_read
on public.support_agents
for select
to authenticated
using (user_id=(select auth.uid()));

-- Replay 20261118211804 naxa_support_agent_message_author_and_reply_flow

alter table public.messages_support
  add column if not exists auteur_support_agent_id uuid
  references public.support_agents(user_id) on delete set null;

alter table public.messages_support
  drop constraint if exists messages_support_single_author_identity_ck;
alter table public.messages_support
  add constraint messages_support_single_author_identity_ck
  check (not (auteur_profile_id is not null and auteur_support_agent_id is not null));

create index if not exists messages_support_agent_author_idx
  on public.messages_support(auteur_support_agent_id,created_at desc)
  where auteur_support_agent_id is not null;

create or replace function public.support_chat_mark_first_response()
returns trigger
language plpgsql
security definer
set search_path = ''
as $function$
declare
  v_ticket public.tickets_support%rowtype;
  v_profile public.profiles%rowtype;
  v_prior_messages integer := 0;
begin
  select * into v_ticket from public.tickets_support t where t.id=new.ticket_id;
  if not found then return new; end if;

  if v_ticket.type='support_naxa' then
    if new.interne then return new; end if;

    if new.auteur_support_agent_id is not null then
      if v_ticket.statut in ('resolu','ferme')
        or not exists (
          select 1 from public.support_agents a
          join public.support_ticket_assignments ta
            on ta.agent_user_id=a.user_id and ta.ticket_id=new.ticket_id
            and ta.released_at is null
          join public.support_agent_permissions p
            on p.agent_user_id=a.user_id and p.permission_code='ticket_reply'
            and p.revoked_at is null
          where a.user_id=new.auteur_support_agent_id and a.status='active'
        ) then
        raise exception 'Agent non autorisé à répondre à ce dossier' using errcode='42501';
      end if;

      update public.tickets_support t
      set first_response_at=coalesce(t.first_response_at,new.created_at),
          last_activity_at=new.created_at,
          statut='en_attente_client',
          resolved_at=null
      where t.id=new.ticket_id;
      return new;
    end if;

    select * into v_profile from public.profiles p where p.id=new.auteur_profile_id;
    select count(*)::integer into v_prior_messages
    from public.messages_support m
    where m.ticket_id=new.ticket_id and m.id<>new.id and m.interne=false;

    update public.tickets_support t
    set last_activity_at=new.created_at,
        first_response_at=case when v_profile.role='admin'::public.role_type and v_profile.actif is true
          then coalesce(t.first_response_at,new.created_at) else t.first_response_at end,
        statut=case
          when v_profile.role='admin'::public.role_type and v_profile.actif is true then 'en_attente_client'
          when v_profile.id=v_ticket.auteur_profile_id and v_profile.actif is true
            and v_profile.role<>'admin'::public.role_type and v_prior_messages>0 and t.statut<>'ferme'
            then 'en_cours' else t.statut end,
        resolved_at=case
          when v_profile.id=v_ticket.auteur_profile_id and v_profile.actif is true
            and v_profile.role<>'admin'::public.role_type and v_prior_messages>0 and t.statut<>'ferme'
            then null else t.resolved_at end
    where t.id=new.ticket_id;
    return new;
  end if;

  select * into v_profile from public.profiles p where p.id=new.auteur_profile_id;
  update public.tickets_support t
  set first_response_at=coalesce(t.first_response_at,new.created_at),last_activity_at=new.created_at
  where t.id=new.ticket_id and t.first_response_at is null
    and t.auteur_profile_id<>new.auteur_profile_id
    and t.pharmacie_id=v_profile.pharmacie_id;
  update public.tickets_support t
  set last_activity_at=new.created_at
  where t.id=new.ticket_id and t.last_activity_at<new.created_at;
  return new;
end;
$function$;

revoke all on function public.support_chat_mark_first_response() from public,anon,authenticated;

create or replace function private.naxa_support_notify_agent_reply()
returns trigger
language plpgsql
security definer
set search_path = ''
as $function$
declare
  v_ticket public.tickets_support%rowtype;
begin
  if new.interne or new.auteur_support_agent_id is null then return new; end if;

  select * into v_ticket
  from public.tickets_support t
  where t.id=new.ticket_id
    and t.type='support_naxa'
    and t.pharmacie_id is null;

  if not found or v_ticket.auteur_profile_id is null then return new; end if;

  if not exists (
    select 1 from public.support_agents a
    join public.support_ticket_assignments ta
      on ta.agent_user_id=a.user_id and ta.ticket_id=v_ticket.id and ta.released_at is null
    join public.support_agent_permissions p
      on p.agent_user_id=a.user_id and p.permission_code='ticket_reply' and p.revoked_at is null
    where a.user_id=new.auteur_support_agent_id and a.status='active'
  ) then
    raise exception 'Notification refusée : Agent non affecté ou sans permission' using errcode='42501';
  end if;

  insert into public.notifications(user_id,type,titre,corps,related_entity_id)
  values(
    v_ticket.auteur_profile_id,
    'support_naxa_reponse',
    'L’équipe NAXA vous a répondu',
    'Une réponse est disponible pour votre demande '||v_ticket.reference_code||'.',
    v_ticket.id
  );

  return new;
end;
$function$;

revoke all on function private.naxa_support_notify_agent_reply() from public,anon,authenticated;
drop trigger if exists trg_naxa_support_notify_agent_reply on public.messages_support;
create trigger trg_naxa_support_notify_agent_reply
after insert on public.messages_support
for each row execute function private.naxa_support_notify_agent_reply();

-- Replay 20261118212004 naxa_support_agent_internal_note_guard

create or replace function public.support_chat_mark_first_response()
returns trigger
language plpgsql
security definer
set search_path = ''
as $function$
declare
  v_ticket public.tickets_support%rowtype;
  v_profile public.profiles%rowtype;
  v_prior_messages integer := 0;
begin
  select * into v_ticket from public.tickets_support t where t.id=new.ticket_id;
  if not found then return new; end if;

  if new.auteur_support_agent_id is not null and v_ticket.type<>'support_naxa' then
    raise exception 'Un Agent NAXA ne peut répondre qu’aux dossiers support NAXA' using errcode='42501';
  end if;

  if v_ticket.type='support_naxa' then
    if new.auteur_support_agent_id is not null then
      if v_ticket.statut in ('resolu','ferme')
        or not exists (
          select 1 from public.support_agents a
          join public.support_ticket_assignments ta
            on ta.agent_user_id=a.user_id and ta.ticket_id=new.ticket_id
            and ta.released_at is null
          join public.support_agent_permissions p
            on p.agent_user_id=a.user_id
            and p.permission_code=case when new.interne then 'ticket_internal_note' else 'ticket_reply' end
            and p.revoked_at is null
          where a.user_id=new.auteur_support_agent_id and a.status='active'
        ) then
        raise exception 'Agent non autorisé à intervenir sur ce dossier' using errcode='42501';
      end if;

      if new.interne then return new; end if;

      update public.tickets_support t
      set first_response_at=coalesce(t.first_response_at,new.created_at),
          last_activity_at=new.created_at,
          statut='en_attente_client',
          resolved_at=null
      where t.id=new.ticket_id;
      return new;
    end if;

    if new.interne then return new; end if;

    select * into v_profile from public.profiles p where p.id=new.auteur_profile_id;
    select count(*)::integer into v_prior_messages
    from public.messages_support m
    where m.ticket_id=new.ticket_id and m.id<>new.id and m.interne=false;

    update public.tickets_support t
    set last_activity_at=new.created_at,
        first_response_at=case when v_profile.role='admin'::public.role_type and v_profile.actif is true
          then coalesce(t.first_response_at,new.created_at) else t.first_response_at end,
        statut=case
          when v_profile.role='admin'::public.role_type and v_profile.actif is true then 'en_attente_client'
          when v_profile.id=v_ticket.auteur_profile_id and v_profile.actif is true
            and v_profile.role<>'admin'::public.role_type and v_prior_messages>0 and t.statut<>'ferme'
            then 'en_cours' else t.statut end,
        resolved_at=case
          when v_profile.id=v_ticket.auteur_profile_id and v_profile.actif is true
            and v_profile.role<>'admin'::public.role_type and v_prior_messages>0 and t.statut<>'ferme'
            then null else t.resolved_at end
    where t.id=new.ticket_id;
    return new;
  end if;

  select * into v_profile from public.profiles p where p.id=new.auteur_profile_id;
  update public.tickets_support t
  set first_response_at=coalesce(t.first_response_at,new.created_at),last_activity_at=new.created_at
  where t.id=new.ticket_id and t.first_response_at is null
    and t.auteur_profile_id<>new.auteur_profile_id
    and t.pharmacie_id=v_profile.pharmacie_id;
  update public.tickets_support t
  set last_activity_at=new.created_at
  where t.id=new.ticket_id and t.last_activity_at<new.created_at;
  return new;
end;
$function$;
revoke all on function public.support_chat_mark_first_response() from public,anon,authenticated;

-- Replay 20261118212144 naxa_support_agent_initial_password_rotation

alter table public.support_agents
  add column if not exists must_change_password boolean not null default true;
comment on column public.support_agents.must_change_password is
  'Force le remplacement du mot de passe provisoire avant l’accès au poste Agent.';

-- Replay 20261118212318 naxa_support_agent_admin_lifecycle_rpc

create or replace function public.support_agent_admin_update(
  p_agent_user_id uuid,
  p_actor_user_id uuid,
  p_status text,
  p_presence text,
  p_permissions text[] default null
)
returns void
language plpgsql
security definer
set search_path = ''
as $function$
declare
  v_agent public.support_agents%rowtype;
  v_now timestamptz := now();
  v_ticket_ids uuid[] := array[]::uuid[];
  v_permission text;
begin
  if p_agent_user_id is null or p_actor_user_id is null
     or p_status not in ('active','suspended','revoked')
     or p_presence not in ('available','unavailable') then
    raise exception 'Paramètres de gestion Agent invalides' using errcode='22023';
  end if;

  if not exists (
    select 1 from public.profiles p
    where p.id=p_actor_user_id and p.role='admin'::public.role_type and p.actif is true
  ) then
    raise exception 'Administrateur actif requis' using errcode='42501';
  end if;

  select * into v_agent
  from public.support_agents a
  where a.user_id=p_agent_user_id
  for update;

  if not found then raise exception 'Agent introuvable' using errcode='P0002'; end if;
  if v_agent.status='revoked' and p_status<>'revoked' then
    raise exception 'Un compte Agent révoqué ne peut pas être réactivé' using errcode='42501';
  end if;

  if p_permissions is not null then
    foreach v_permission in array p_permissions loop
      if v_permission not in (
        'queue_view','ticket_view_assigned','ticket_reply','ticket_internal_note',
        'ticket_assign','ticket_escalate','claims_handle','attachments_read',
        'audio_call','gmail_read','gmail_reply','reports_view'
      ) then
        raise exception 'Permission Agent inconnue' using errcode='22023';
      end if;
    end loop;
  end if;

  update public.support_agents
  set status=p_status,
      presence=case when p_status='active' then p_presence else 'unavailable' end,
      updated_by=p_actor_user_id,
      updated_at=v_now
  where user_id=p_agent_user_id;

  if p_status<>'active' then
    select coalesce(array_agg(a.ticket_id),array[]::uuid[]) into v_ticket_ids
    from public.support_ticket_assignments a
    where a.agent_user_id=p_agent_user_id and a.released_at is null;

    update public.support_ticket_assignments
    set released_by=p_actor_user_id,
        released_at=v_now,
        release_reason=case when p_status='revoked' then 'agent_revoked' else 'agent_suspended' end
    where agent_user_id=p_agent_user_id and released_at is null;

    update public.tickets_support t
    set statut='ouvert',resolved_at=null,last_activity_at=v_now
    where t.id=any(v_ticket_ids)
      and t.type='support_naxa'
      and t.statut not in ('resolu','ferme');

    update public.support_agent_permissions
    set revoked_by=p_actor_user_id,revoked_at=v_now
    where agent_user_id=p_agent_user_id and revoked_at is null;

    insert into public.support_agent_events(actor_user_id,agent_user_id,ticket_id,event_code,details)
    select p_actor_user_id,p_agent_user_id,ticket_id,'ticket_released_after_agent_status_change',
      jsonb_build_object('new_status',p_status)
    from unnest(v_ticket_ids) as ticket_id;
  elsif p_permissions is not null then
    update public.support_agent_permissions
    set revoked_by=p_actor_user_id,revoked_at=v_now
    where agent_user_id=p_agent_user_id
      and revoked_at is null
      and not (permission_code=any(p_permissions));

    insert into public.support_agent_permissions(agent_user_id,permission_code,granted_by)
    select p_agent_user_id,permission_code,p_actor_user_id
    from unnest(p_permissions) as permission_code
    where not exists (
      select 1 from public.support_agent_permissions p
      where p.agent_user_id=p_agent_user_id
        and p.permission_code=permission_code
        and p.revoked_at is null
    );
  end if;

  insert into public.support_agent_events(actor_user_id,agent_user_id,event_code,details)
  values(
    p_actor_user_id,p_agent_user_id,
    case when p_status='suspended' then 'agent_suspended'
         when p_status='revoked' then 'agent_revoked'
         else 'agent_updated' end,
    jsonb_build_object('status',p_status,'presence',case when p_status='active' then p_presence else 'unavailable' end)
  );
end;
$function$;

revoke all on function public.support_agent_admin_update(uuid,uuid,text,text,text[])
  from public,anon,authenticated;
grant execute on function public.support_agent_admin_update(uuid,uuid,text,text,text[])
  to service_role;

-- Replay 20261118212332 naxa_support_agent_admin_lifecycle_fix

create or replace function public.support_agent_admin_update(
  p_agent_user_id uuid,
  p_actor_user_id uuid,
  p_status text,
  p_presence text,
  p_permissions text[] default null
)
returns void
language plpgsql
security definer
set search_path = ''
as $function$
declare
  v_agent public.support_agents%rowtype;
  v_now timestamptz := now();
  v_ticket_ids uuid[] := array[]::uuid[];
  v_permission text;
begin
  if p_agent_user_id is null or p_actor_user_id is null
     or p_status is null or p_status not in ('active','suspended','revoked')
     or p_presence is null or p_presence not in ('available','unavailable') then
    raise exception 'Paramètres de gestion Agent invalides' using errcode='22023';
  end if;

  if not exists (
    select 1 from public.profiles p
    where p.id=p_actor_user_id and p.role='admin'::public.role_type and p.actif is true
  ) then
    raise exception 'Administrateur actif requis' using errcode='42501';
  end if;

  select * into v_agent
  from public.support_agents a
  where a.user_id=p_agent_user_id
  for update;

  if not found then raise exception 'Agent introuvable' using errcode='P0002'; end if;
  if v_agent.status='revoked' and p_status<>'revoked' then
    raise exception 'Un compte Agent révoqué ne peut pas être réactivé' using errcode='42501';
  end if;

  if p_permissions is not null then
    foreach v_permission in array p_permissions loop
      if v_permission is null or v_permission not in (
        'queue_view','ticket_view_assigned','ticket_reply','ticket_internal_note',
        'ticket_assign','ticket_escalate','claims_handle','attachments_read',
        'audio_call','gmail_read','gmail_reply','reports_view'
      ) then
        raise exception 'Permission Agent inconnue' using errcode='22023';
      end if;
    end loop;
  end if;

  update public.support_agents
  set status=p_status,
      presence=case when p_status='active' then p_presence else 'unavailable' end,
      updated_by=p_actor_user_id,
      updated_at=v_now
  where user_id=p_agent_user_id;

  if p_status<>'active' then
    select coalesce(array_agg(a.ticket_id),array[]::uuid[]) into v_ticket_ids
    from public.support_ticket_assignments a
    where a.agent_user_id=p_agent_user_id and a.released_at is null;

    update public.support_ticket_assignments
    set released_by=p_actor_user_id,
        released_at=v_now,
        release_reason=case when p_status='revoked' then 'agent_revoked' else 'agent_suspended' end
    where agent_user_id=p_agent_user_id and released_at is null;

    update public.tickets_support t
    set statut='ouvert',resolved_at=null,last_activity_at=v_now
    where t.id=any(v_ticket_ids)
      and t.type='support_naxa'
      and t.statut not in ('resolu','ferme');

    update public.support_agent_permissions
    set revoked_by=p_actor_user_id,revoked_at=v_now
    where agent_user_id=p_agent_user_id and revoked_at is null;

    insert into public.support_agent_events(actor_user_id,agent_user_id,ticket_id,event_code,details)
    select p_actor_user_id,p_agent_user_id,released.ticket_id,'ticket_released_after_agent_status_change',
      jsonb_build_object('new_status',p_status)
    from unnest(v_ticket_ids) as released(ticket_id);
  elsif p_permissions is not null then
    update public.support_agent_permissions
    set revoked_by=p_actor_user_id,revoked_at=v_now
    where agent_user_id=p_agent_user_id
      and revoked_at is null
      and not (permission_code=any(p_permissions));

    insert into public.support_agent_permissions(agent_user_id,permission_code,granted_by)
    select p_agent_user_id,requested.permission_code,p_actor_user_id
    from unnest(p_permissions) as requested(permission_code)
    where not exists (
      select 1 from public.support_agent_permissions p
      where p.agent_user_id=p_agent_user_id
        and p.permission_code=requested.permission_code
        and p.revoked_at is null
    );
  end if;

  insert into public.support_agent_events(actor_user_id,agent_user_id,event_code,details)
  values(
    p_actor_user_id,p_agent_user_id,
    case when p_status='suspended' then 'agent_suspended'
         when p_status='revoked' then 'agent_revoked'
         else 'agent_updated' end,
    jsonb_build_object('status',p_status,'presence',case when p_status='active' then p_presence else 'unavailable' end)
  );
end;
$function$;
revoke all on function public.support_agent_admin_update(uuid,uuid,text,text,text[])
  from public,anon,authenticated;
grant execute on function public.support_agent_admin_update(uuid,uuid,text,text,text[])
  to service_role;

-- Replay 20261118212650 naxa_support_agent_assigned_realtime_access

create or replace function private.naxa_support_agent_has_ticket_permission(
  p_ticket_id uuid,
  p_permission text
)
returns boolean
language sql
stable
security definer
set search_path = ''
as $function$
  select auth.uid() is not null and exists (
    select 1
    from public.support_agents a
    join public.support_ticket_assignments ta
      on ta.agent_user_id=a.user_id
     and ta.ticket_id=p_ticket_id
     and ta.released_at is null
    join public.support_agent_permissions p
      on p.agent_user_id=a.user_id
     and p.permission_code=p_permission
     and p.revoked_at is null
    join public.tickets_support t on t.id=ta.ticket_id
    where a.user_id=auth.uid()
      and a.status='active'
      and t.type='support_naxa'
      and t.pharmacie_id is null
      and t.statut not in ('resolu','ferme')
  );
$function$;

create or replace function private.naxa_support_agent_can_read_attachment(p_path text)
returns boolean
language sql
stable
security definer
set search_path = ''
as $function$
  select auth.uid() is not null and exists (
    select 1
    from public.messages_support m
    join public.support_ticket_assignments ta
      on ta.ticket_id=m.ticket_id and ta.agent_user_id=auth.uid() and ta.released_at is null
    join public.support_agents a on a.user_id=ta.agent_user_id and a.status='active'
    join public.support_agent_permissions pa
      on pa.agent_user_id=a.user_id and pa.permission_code='attachments_read' and pa.revoked_at is null
    join public.tickets_support t on t.id=m.ticket_id
      and t.type='support_naxa' and t.pharmacie_id is null
      and t.statut not in ('resolu','ferme')
    where m.piece_jointe_path=p_path
      and (m.interne=false or exists (
        select 1 from public.support_agent_permissions pi
        where pi.agent_user_id=a.user_id
          and pi.permission_code='ticket_internal_note'
          and pi.revoked_at is null
      ))
  );
$function$;

revoke all on function private.naxa_support_agent_has_ticket_permission(uuid,text) from public,anon;
revoke all on function private.naxa_support_agent_can_read_attachment(text) from public,anon;
grant usage on schema private to authenticated;
grant execute on function private.naxa_support_agent_has_ticket_permission(uuid,text) to authenticated;
grant execute on function private.naxa_support_agent_can_read_attachment(text) to authenticated;

drop policy if exists support_agent_assigned_ticket_read on public.tickets_support;
create policy support_agent_assigned_ticket_read
on public.tickets_support for select to authenticated
using (private.naxa_support_agent_has_ticket_permission(id,'ticket_view_assigned'));

drop policy if exists support_agent_assigned_message_read on public.messages_support;
create policy support_agent_assigned_message_read
on public.messages_support for select to authenticated
using (
  private.naxa_support_agent_has_ticket_permission(ticket_id,'ticket_view_assigned')
  and (interne=false or private.naxa_support_agent_has_ticket_permission(ticket_id,'ticket_internal_note'))
);

drop policy if exists naxa_support_attachment_read_assigned_agent on storage.objects;
create policy naxa_support_attachment_read_assigned_agent
on storage.objects for select to authenticated
using (
  bucket_id='naxa-support-attachments'
  and private.naxa_support_agent_can_read_attachment(name)
);

-- Replay 20261118212705 naxa_support_agent_realtime_history_access

create or replace function private.naxa_support_agent_has_ticket_permission(p_ticket_id uuid,p_permission text)
returns boolean language sql stable security definer set search_path = ''
as $function$
  select auth.uid() is not null and exists (
    select 1 from public.support_agents a
    join public.support_ticket_assignments ta
      on ta.agent_user_id=a.user_id and ta.ticket_id=p_ticket_id and ta.released_at is null
    join public.support_agent_permissions p
      on p.agent_user_id=a.user_id and p.permission_code=p_permission and p.revoked_at is null
    join public.tickets_support t on t.id=ta.ticket_id
    where a.user_id=auth.uid() and a.status='active'
      and t.type='support_naxa' and t.pharmacie_id is null
  );
$function$;

create or replace function private.naxa_support_agent_can_read_attachment(p_path text)
returns boolean language sql stable security definer set search_path = ''
as $function$
  select auth.uid() is not null and exists (
    select 1
    from public.messages_support m
    join public.support_ticket_assignments ta
      on ta.ticket_id=m.ticket_id and ta.agent_user_id=auth.uid() and ta.released_at is null
    join public.support_agents a on a.user_id=ta.agent_user_id and a.status='active'
    join public.support_agent_permissions pa
      on pa.agent_user_id=a.user_id and pa.permission_code='attachments_read' and pa.revoked_at is null
    join public.tickets_support t on t.id=m.ticket_id and t.type='support_naxa' and t.pharmacie_id is null
    where m.piece_jointe_path=p_path
      and (m.interne=false or exists (
        select 1 from public.support_agent_permissions pi
        where pi.agent_user_id=a.user_id and pi.permission_code='ticket_internal_note' and pi.revoked_at is null
      ))
  );
$function$;
revoke all on function private.naxa_support_agent_has_ticket_permission(uuid,text) from public,anon;
revoke all on function private.naxa_support_agent_can_read_attachment(text) from public,anon;
grant execute on function private.naxa_support_agent_has_ticket_permission(uuid,text) to authenticated;
grant execute on function private.naxa_support_agent_can_read_attachment(text) to authenticated;

-- Replay 20261118212833 naxa_support_agent_claim_suspend_race_guard

create or replace function public.support_agent_claim_ticket(p_agent_user_id uuid,p_ticket_id uuid)
returns table(assignment_id uuid,ticket_id uuid)
language plpgsql
security definer
set search_path = ''
as $function$
declare
  v_ticket public.tickets_support%rowtype;
  v_agent public.support_agents%rowtype;
  v_assignment_id uuid;
begin
  if p_agent_user_id is null or p_ticket_id is null then
    raise exception 'Agent et ticket obligatoires' using errcode='22023';
  end if;

  select * into v_agent
  from public.support_agents a
  where a.user_id=p_agent_user_id
    and a.status='active'
    and a.presence='available'
  for update;
  if not found then
    raise exception 'Agent inactif ou indisponible' using errcode='42501';
  end if;

  if not exists (
    select 1 from public.support_agent_permissions p
    where p.agent_user_id=p_agent_user_id
      and p.permission_code='queue_view' and p.revoked_at is null
  ) or not exists (
    select 1 from public.support_agent_permissions p
    where p.agent_user_id=p_agent_user_id
      and p.permission_code='ticket_view_assigned' and p.revoked_at is null
  ) then
    raise exception 'Permissions de file ou de prise en charge absentes' using errcode='42501';
  end if;

  select t.* into v_ticket
  from public.tickets_support t
  where t.id=p_ticket_id
  for update;
  if not found then raise exception 'Ticket introuvable' using errcode='P0002'; end if;

  if v_ticket.type<>'support_naxa'
     or v_ticket.pharmacie_id is not null
     or v_ticket.statut<>'ouvert' then
    raise exception 'Ticket non éligible à la prise en charge depuis la file' using errcode='42501';
  end if;

  if exists (
    select 1 from public.support_ticket_assignments a
    where a.ticket_id=p_ticket_id and a.released_at is null
  ) then
    raise exception 'Ticket déjà attribué' using errcode='23505';
  end if;

  insert into public.support_ticket_assignments(ticket_id,agent_user_id,assigned_by,assignment_source)
  values(p_ticket_id,p_agent_user_id,p_agent_user_id,'queue')
  returning id into v_assignment_id;

  update public.tickets_support
  set statut='en_cours',last_activity_at=now()
  where id=p_ticket_id;

  insert into public.support_agent_events(actor_user_id,agent_user_id,ticket_id,event_code,details)
  values(p_agent_user_id,p_agent_user_id,p_ticket_id,'ticket_claimed',
    jsonb_build_object('assignment_id',v_assignment_id,'source','queue'));

  assignment_id:=v_assignment_id;
  ticket_id:=p_ticket_id;
  return next;
end;
$function$;
revoke all on function public.support_agent_claim_ticket(uuid,uuid) from public,anon,authenticated;
grant execute on function public.support_agent_claim_ticket(uuid,uuid) to service_role;

-- Replay 20261118212851 naxa_support_agent_message_suspend_race_guard

create or replace function public.support_chat_mark_first_response()
returns trigger
language plpgsql
security definer
set search_path = ''
as $function$
declare
  v_ticket public.tickets_support%rowtype;
  v_profile public.profiles%rowtype;
  v_prior_messages integer := 0;
begin
  select * into v_ticket from public.tickets_support t where t.id=new.ticket_id;
  if not found then return new; end if;

  if new.auteur_support_agent_id is not null and v_ticket.type<>'support_naxa' then
    raise exception 'Un Agent NAXA ne peut répondre qu’aux dossiers support NAXA' using errcode='42501';
  end if;

  if v_ticket.type='support_naxa' then
    if new.auteur_support_agent_id is not null then
      perform 1 from public.support_agents a
      where a.user_id=new.auteur_support_agent_id and a.status='active'
      for share;
      if not found then
        raise exception 'Agent inactif ou suspendu' using errcode='42501';
      end if;

      if v_ticket.statut in ('resolu','ferme')
        or not exists (
          select 1 from public.support_ticket_assignments ta
          join public.support_agent_permissions p
            on p.agent_user_id=ta.agent_user_id
            and p.permission_code=case when new.interne then 'ticket_internal_note' else 'ticket_reply' end
            and p.revoked_at is null
          where ta.agent_user_id=new.auteur_support_agent_id
            and ta.ticket_id=new.ticket_id and ta.released_at is null
        ) then
        raise exception 'Agent non autorisé à intervenir sur ce dossier' using errcode='42501';
      end if;

      if new.interne then return new; end if;

      update public.tickets_support t
      set first_response_at=coalesce(t.first_response_at,new.created_at),
          last_activity_at=new.created_at,
          statut='en_attente_client',
          resolved_at=null
      where t.id=new.ticket_id;
      return new;
    end if;

    if new.interne then return new; end if;

    select * into v_profile from public.profiles p where p.id=new.auteur_profile_id;
    select count(*)::integer into v_prior_messages
    from public.messages_support m
    where m.ticket_id=new.ticket_id and m.id<>new.id and m.interne=false;

    update public.tickets_support t
    set last_activity_at=new.created_at,
        first_response_at=case when v_profile.role='admin'::public.role_type and v_profile.actif is true
          then coalesce(t.first_response_at,new.created_at) else t.first_response_at end,
        statut=case
          when v_profile.role='admin'::public.role_type and v_profile.actif is true then 'en_attente_client'
          when v_profile.id=v_ticket.auteur_profile_id and v_profile.actif is true
            and v_profile.role<>'admin'::public.role_type and v_prior_messages>0 and t.statut<>'ferme'
            then 'en_cours' else t.statut end,
        resolved_at=case
          when v_profile.id=v_ticket.auteur_profile_id and v_profile.actif is true
            and v_profile.role<>'admin'::public.role_type and v_prior_messages>0 and t.statut<>'ferme'
            then null else t.resolved_at end
    where t.id=new.ticket_id;
    return new;
  end if;

  select * into v_profile from public.profiles p where p.id=new.auteur_profile_id;
  update public.tickets_support t
  set first_response_at=coalesce(t.first_response_at,new.created_at),last_activity_at=new.created_at
  where t.id=new.ticket_id and t.first_response_at is null
    and t.auteur_profile_id<>new.auteur_profile_id
    and t.pharmacie_id=v_profile.pharmacie_id;
  update public.tickets_support t
  set last_activity_at=new.created_at
  where t.id=new.ticket_id and t.last_activity_at<new.created_at;
  return new;
end;
$function$;
revoke all on function public.support_chat_mark_first_response() from public,anon,authenticated;

-- Replay 20261118213046 naxa_support_agent_audit_fk_cleanup

create or replace function private.naxa_support_agent_event_immutable()
returns trigger
language plpgsql
set search_path = ''
as $function$
begin
  if tg_op='UPDATE'
    and new.id is not distinct from old.id
    and new.event_code is not distinct from old.event_code
    and new.details is not distinct from old.details
    and new.created_at is not distinct from old.created_at
    and (
      new.actor_user_id is not distinct from old.actor_user_id
      or (old.actor_user_id is not null and new.actor_user_id is null)
    )
    and (
      new.agent_user_id is not distinct from old.agent_user_id
      or (old.agent_user_id is not null and new.agent_user_id is null)
    )
    and (
      new.ticket_id is not distinct from old.ticket_id
      or (old.ticket_id is not null and new.ticket_id is null)
    ) then
    return new;
  end if;
  raise exception 'Le journal des Agents NAXA est immuable';
end;
$function$;
revoke all on function private.naxa_support_agent_event_immutable() from public,anon,authenticated;

-- Replay 20261118213505 naxa_support_agent_age_and_consent

alter table public.support_agents
  add column if not exists date_of_birth date not null,
  add column if not exists age_verified_at timestamptz not null default now(),
  add column if not exists consent_accepted_at timestamptz;

create or replace function private.naxa_support_agent_age_guard()
returns trigger
language plpgsql
set search_path = ''
as $function$
begin
  if new.date_of_birth is null
     or new.date_of_birth > (current_date - interval '18 years')::date then
    raise exception 'Un Agent du service client doit être majeur (18 ans minimum)' using errcode='23514';
  end if;
  if new.age_verified_at is null then new.age_verified_at:=now(); end if;
  return new;
end;
$function$;

revoke all on function private.naxa_support_agent_age_guard() from public,anon,authenticated;
drop trigger if exists trg_naxa_support_agent_age_guard on public.support_agents;
create trigger trg_naxa_support_agent_age_guard
before insert or update of date_of_birth on public.support_agents
for each row execute function private.naxa_support_agent_age_guard();

-- Replay 20261118213701 naxa_support_agent_age_attestation_naming

alter table public.support_agents rename column age_verified_at to age_attested_at;
comment on column public.support_agents.age_attested_at is
  'Horodatage de la déclaration de majorité recueillie par l’Administrateur ; ne constitue pas une vérification documentaire d’identité.';

-- Replay 20261118213923 naxa_support_agent_rls_policy_consolidation

alter policy tickets_support_acces on public.tickets_support
using (
  (
    (is_admin() and exists (
      select 1 from public.profiles p
      where p.id=(select auth.uid()) and p.role='admin'::public.role_type and p.actif is true
    )) and naxa_business_function()='admin'
  )
  or (
    auteur_profile_id=(select auth.uid())
    and (
      type<>'support_naxa'
      or (
        exists(select 1 from public.profiles p
          where p.id=(select auth.uid()) and p.actif is true and p.role<>'admin'::public.role_type)
        and naxa_business_function() is not null
        and naxa_business_function()<>'admin'
      )
    )
  )
  or pharmacie_id=(select my_pharmacie())
  or private.naxa_support_agent_has_ticket_permission(id,'ticket_view_assigned')
);

alter policy messages_support_acces on public.messages_support
using (
  (
    (is_admin() and exists (
      select 1 from public.profiles p
      where p.id=(select auth.uid()) and p.role='admin'::public.role_type and p.actif is true
    )) and naxa_business_function()='admin'
  )
  or (
    interne=false and exists (
      select 1
      from public.tickets_support t
      join public.profiles me on me.id=(select auth.uid())
      where t.id=messages_support.ticket_id
        and (
          (
            t.type='support_naxa'
            and t.auteur_profile_id=(select auth.uid())
            and me.actif is true
            and me.role<>'admin'::public.role_type
            and naxa_business_function() is not null
            and naxa_business_function()<>'admin'
          )
          or (
            t.type<>'support_naxa'
            and (t.auteur_profile_id=(select auth.uid()) or t.pharmacie_id=(select my_pharmacie()))
          )
        )
    )
  )
  or (
    private.naxa_support_agent_has_ticket_permission(ticket_id,'ticket_view_assigned')
    and (interne=false or private.naxa_support_agent_has_ticket_permission(ticket_id,'ticket_internal_note'))
  )
);

drop policy if exists support_agent_assigned_ticket_read on public.tickets_support;
drop policy if exists support_agent_assigned_message_read on public.messages_support;

drop policy if exists support_agent_permissions_server_only on public.support_agent_permissions;
create policy support_agent_permissions_server_only
on public.support_agent_permissions for all to authenticated
using (false) with check (false);

drop policy if exists support_ticket_assignments_server_only on public.support_ticket_assignments;
create policy support_ticket_assignments_server_only
on public.support_ticket_assignments for all to authenticated
using (false) with check (false);

drop policy if exists support_agent_events_server_only on public.support_agent_events;
create policy support_agent_events_server_only
on public.support_agent_events for all to authenticated
using (false) with check (false);

-- Replay 20261118214030 naxa_support_agent_fk_indexes

create index if not exists support_agent_events_actor_user_idx
  on public.support_agent_events(actor_user_id);
create index if not exists support_agent_permissions_granted_by_idx
  on public.support_agent_permissions(granted_by);
create index if not exists support_agent_permissions_revoked_by_idx
  on public.support_agent_permissions(revoked_by);
create index if not exists support_agents_created_by_idx
  on public.support_agents(created_by);
create index if not exists support_agents_updated_by_idx
  on public.support_agents(updated_by);
create index if not exists support_ticket_assignments_assigned_by_idx
  on public.support_ticket_assignments(assigned_by);
create index if not exists support_ticket_assignments_released_by_idx
  on public.support_ticket_assignments(released_by);

-- Replay 20261118215902 naxa_support_agent_age_cameroon_local_date

create or replace function private.naxa_support_agent_age_guard()
returns trigger language plpgsql set search_path = ''
as $function$
declare
  v_local_today date;
begin
  v_local_today := timezone('Africa/Douala', now())::date;
  if new.date_of_birth is null
     or new.date_of_birth > (v_local_today - interval '18 years')::date then
    raise exception 'Un Agent du service client doit être majeur (18 ans minimum)' using errcode='23514';
  end if;
  if new.age_attested_at is null then new.age_attested_at:=now(); end if;
  return new;
end;
$function$;
revoke all on function private.naxa_support_agent_age_guard() from public,anon,authenticated;

create trigger trg_naxa_support_notify_new_ticket after insert on public.tickets_support for each row execute function private.naxa_support_notify_new_ticket();
create trigger trg_naxa_support_notify_client_reply after insert on public.messages_support for each row execute function private.naxa_support_notify_client_reply();
do $verify$ begin
 if (select count(*) from pg_class c join pg_namespace n on n.oid=c.relnamespace where n.nspname='public' and c.relname in ('support_agents','support_agent_permissions','support_ticket_assignments','support_agent_events') and c.relrowsecurity)<>4 then raise exception 'Support RLS missing'; end if;
 if has_function_privilege('authenticated','public.support_agent_claim_ticket(uuid,uuid)','EXECUTE') or has_function_privilege('anon','public.support_agent_claim_ticket(uuid,uuid)','EXECUTE') or has_function_privilege('authenticated','public.support_agent_admin_update(uuid,uuid,text,text,text[])','EXECUTE') or has_table_privilege('authenticated','public.support_agent_permissions','SELECT,INSERT,UPDATE,DELETE') or has_table_privilege('authenticated','public.support_ticket_assignments','SELECT,INSERT,UPDATE,DELETE') or has_table_privilege('authenticated','public.support_agent_events','SELECT,INSERT,UPDATE,DELETE') then raise exception 'Support permission escalation'; end if;
end $verify$;
