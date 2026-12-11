set local lock_timeout='5s';
set local statement_timeout='60s';
do $guard$ begin
 if exists(select 1 from public.tickets_support) or exists(select 1 from public.messages_support) or to_regprocedure('public.open_naxa_support_ticket(text,text,text)') is not null or to_regclass('public.tickets_support_reference_seq') is not null or exists(select 1 from storage.buckets where id='naxa-support-attachments') then raise exception 'Support prerequisites changed; re-audit'; end if;
end $guard$;
-- NAXA — espace Assistance Client -> équipe NAXA.
-- Réutilise tickets_support/messages_support sans mélanger le chat pharmacie.

create sequence if not exists public.tickets_support_reference_seq
  as bigint start with 1 increment by 1 minvalue 1 no cycle;

alter table public.tickets_support
  add column if not exists reference_code text,
  add column if not exists categorie text not null default 'autre',
  add column if not exists last_activity_at timestamptz not null default now();

update public.tickets_support
set reference_code =
  'NX-' || to_char(created_at at time zone 'Africa/Douala', 'YYMM') || '-' ||
  lpad(nextval('public.tickets_support_reference_seq')::text, 7, '0')
where reference_code is null;

alter table public.tickets_support
  alter column reference_code set default (
    'NX-' || to_char(now() at time zone 'Africa/Douala', 'YYMM') || '-' ||
    lpad(nextval('public.tickets_support_reference_seq')::text, 7, '0')
  ),
  alter column reference_code set not null;

create unique index if not exists tickets_support_reference_code_uq
  on public.tickets_support(reference_code);

alter table public.tickets_support
  drop constraint if exists tickets_support_categorie_check;
alter table public.tickets_support
  add constraint tickets_support_categorie_check
  check (categorie in (
    'compte','technique','commande','signalement',
    'confidentialite','suggestion','autre'
  ));

alter table public.messages_support
  add column if not exists piece_jointe_path text,
  add column if not exists piece_jointe_nom text,
  add column if not exists piece_jointe_mime text,
  add column if not exists piece_jointe_taille bigint;

alter table public.messages_support
  drop constraint if exists messages_support_piece_jointe_coherence_check;
alter table public.messages_support
  add constraint messages_support_piece_jointe_coherence_check
  check (
    (
      piece_jointe_path is null
      and piece_jointe_nom is null
      and piece_jointe_mime is null
      and piece_jointe_taille is null
    )
    or (
      piece_jointe_path is not null
      and piece_jointe_path ~* '^[0-9a-f-]{36}/[0-9a-f-]{36}/[0-9a-f-]{36}\.(pdf|jpg|jpeg|png|webp)$'
      and piece_jointe_nom is not null
      and length(piece_jointe_nom) between 1 and 180
      and piece_jointe_mime is not null
      and piece_jointe_mime in ('application/pdf','image/jpeg','image/png','image/webp')
      and piece_jointe_taille is not null
      and piece_jointe_taille between 1 and 4194304
    )
  );

create index if not exists tickets_support_naxa_client_activity_idx
  on public.tickets_support(auteur_profile_id, last_activity_at desc)
  where type = 'support_naxa';

drop policy if exists tickets_support_client_create_naxa_support on public.tickets_support;
create policy tickets_support_client_create_naxa_support
on public.tickets_support
for insert
to authenticated
with check (
  auteur_profile_id = (select auth.uid())
  and pharmacie_id is null
  and type = 'support_naxa'
  and statut = 'ouvert'
  and categorie in (
    'compte','technique','commande','signalement',
    'confidentialite','suggestion','autre'
  )
  and exists (
    select 1 from public.profiles me
    where me.id = (select auth.uid())
      and me.role = 'client'::public.role_type
      and me.actif is true
  )
);

drop policy if exists messages_support_chat_participant_insert on public.messages_support;
create policy messages_support_chat_participant_insert
on public.messages_support
for insert
to authenticated
with check (
  auteur_profile_id = (select auth.uid())
  and interne = false
  and length(btrim(contenu)) between 1 and 2000
  and exists (
    select 1
    from public.tickets_support t
    join public.profiles me on me.id = (select auth.uid())
    where t.id = messages_support.ticket_id
      and (
        (
          t.type = 'conseil_pharmacien'
          and t.statut = 'ouvert'
          and (
            (t.auteur_profile_id = (select auth.uid()) and me.role = 'client'::public.role_type)
            or
            (t.pharmacie_id = (select public.my_pharmacie())
              and me.role = 'pharmacie'::public.role_type)
          )
        )
        or
        (
          t.type = 'support_naxa'
          and t.pharmacie_id is null
          and t.auteur_profile_id = (select auth.uid())
          and t.statut <> 'ferme'
          and me.role = 'client'::public.role_type
          and me.actif is true
        )
      )
  )
  and (
    piece_jointe_path is null
    or (
      piece_jointe_path like (select auth.uid()::text) || '/' || ticket_id::text || '/%'
      and piece_jointe_mime in ('application/pdf','image/jpeg','image/png','image/webp')
      and piece_jointe_taille between 1 and 4194304
    )
  )
);

insert into storage.buckets(id, name, public, file_size_limit, allowed_mime_types)
values (
  'naxa-support-attachments',
  'naxa-support-attachments',
  false,
  4194304,
  array['application/pdf','image/jpeg','image/png','image/webp']
)
on conflict (id) do update
set public = false,
    file_size_limit = 4194304,
    allowed_mime_types = excluded.allowed_mime_types;

drop policy if exists naxa_support_attachment_insert_own on storage.objects;
create policy naxa_support_attachment_insert_own
on storage.objects for insert to authenticated
with check (
  bucket_id = 'naxa-support-attachments'
  and (storage.foldername(name))[1] = (select auth.uid())::text
  and array_length(storage.foldername(name), 1) = 2
  and (storage.foldername(name))[2] ~* '^[0-9a-f-]{36}$'
  and storage.filename(name) ~* '^[0-9a-f-]{36}\.(pdf|jpg|jpeg|png|webp)$'
  and coalesce(metadata->>'mimetype','') in ('application/pdf','image/jpeg','image/png','image/webp')
  and exists (
    select 1
    from public.tickets_support t
    join public.profiles me on me.id = (select auth.uid())
    where t.id::text = (storage.foldername(name))[2]
      and t.auteur_profile_id = (select auth.uid())
      and t.type = 'support_naxa'
      and t.pharmacie_id is null
      and t.statut <> 'ferme'
      and me.role = 'client'::public.role_type
      and me.actif is true
  )
);

drop policy if exists naxa_support_attachment_read_own on storage.objects;
create policy naxa_support_attachment_read_own
on storage.objects for select to authenticated
using (
  bucket_id = 'naxa-support-attachments'
  and exists (
    select 1
    from public.messages_support m
    join public.tickets_support t on t.id = m.ticket_id
    where m.piece_jointe_path = objects.name
      and m.interne = false
      and t.auteur_profile_id = (select auth.uid())
      and t.type = 'support_naxa'
  )
);

drop policy if exists naxa_support_attachment_delete_own on storage.objects;
create policy naxa_support_attachment_delete_own
on storage.objects for delete to authenticated
using (
  bucket_id = 'naxa-support-attachments'
  and (storage.foldername(name))[1] = (select auth.uid())::text
  and exists (
    select 1 from public.tickets_support t
    where t.id::text = (storage.foldername(name))[2]
      and t.auteur_profile_id = (select auth.uid())
      and t.type = 'support_naxa'
  )
);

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
  select * into v_ticket
  from public.tickets_support t
  where t.id = new.ticket_id;

  if not found then return new; end if;

  select * into v_profile
  from public.profiles p
  where p.id = new.auteur_profile_id;

  if v_ticket.type = 'support_naxa' then
    if new.interne then return new; end if;

    select count(*)::integer into v_prior_messages
    from public.messages_support m
    where m.ticket_id = new.ticket_id
      and m.id <> new.id
      and m.interne = false;

    update public.tickets_support t
    set last_activity_at = new.created_at,
        first_response_at = case
          when v_profile.role = 'admin' and v_profile.actif is true
            then coalesce(t.first_response_at, new.created_at)
          else t.first_response_at
        end,
        statut = case
          when v_profile.role = 'admin' and v_profile.actif is true
            then 'en_attente_client'
          when v_profile.role = 'client'
            and v_profile.id = v_ticket.auteur_profile_id
            and v_prior_messages > 0
            and t.statut <> 'ferme'
            then 'en_cours'
          else t.statut
        end
    where t.id = new.ticket_id;
    return new;
  end if;

  update public.tickets_support t
  set first_response_at = coalesce(t.first_response_at, new.created_at),
      last_activity_at = new.created_at
  where t.id = new.ticket_id
    and t.first_response_at is null
    and t.auteur_profile_id <> new.auteur_profile_id
    and t.pharmacie_id = (
      select p.pharmacie_id
      from public.profiles p
      where p.id = new.auteur_profile_id
    );

  update public.tickets_support t
  set last_activity_at = new.created_at
  where t.id = new.ticket_id
    and t.last_activity_at < new.created_at;

  return new;
end;
$function$;

revoke all on function public.support_chat_mark_first_response() from public, anon, authenticated;

-- NAXA — Assistance directe à tous les comptes actifs (Clients et professionnels).
-- Étend le canal support_naxa sans toucher au chat Client–pharmacie.

alter table public.tickets_support
  drop constraint if exists tickets_support_categorie_check;
alter table public.tickets_support
  add constraint tickets_support_categorie_check
  check (categorie in (
    'compte','technique','gestion_espace','personnel','stock','caisse',
    'commandes','livraison','abonnement_paiement','publication',
    'confidentialite','signalement','suggestion','autre'
  ));

drop policy if exists tickets_support_client_create_naxa_support on public.tickets_support;
drop policy if exists tickets_support_account_create_naxa_support on public.tickets_support;
create policy tickets_support_account_create_naxa_support
on public.tickets_support
for insert
to authenticated
with check (
  auteur_profile_id = (select auth.uid())
  and pharmacie_id is null
  and type = 'support_naxa'
  and statut = 'ouvert'
  and categorie in (
    'compte','technique','gestion_espace','personnel','stock','caisse',
    'commandes','livraison','abonnement_paiement','publication',
    'confidentialite','signalement','suggestion','autre'
  )
  and exists (
    select 1 from public.profiles me
    where me.id = (select auth.uid())
      and me.actif is true
      and me.role <> 'admin'::public.role_type
  )
  and public.naxa_business_function() is not null
  and public.naxa_business_function() <> 'admin'
);

drop policy if exists tickets_support_acces on public.tickets_support;
create policy tickets_support_acces
on public.tickets_support
for select
to authenticated
using (
  (
    public.is_admin()
    and exists (
      select 1 from public.profiles p
      where p.id = (select auth.uid())
        and p.role = 'admin'::public.role_type
        and p.actif is true
    )
    and public.naxa_business_function() = 'admin'
  )
  or (
    auteur_profile_id = (select auth.uid())
    and (
      type <> 'support_naxa'
      or (
        exists (
          select 1 from public.profiles p
          where p.id = (select auth.uid())
            and p.actif is true
            and p.role <> 'admin'::public.role_type
        )
        and public.naxa_business_function() is not null
        and public.naxa_business_function() <> 'admin'
      )
    )
  )
  or pharmacie_id = (select public.my_pharmacie())
);

drop policy if exists messages_support_acces on public.messages_support;
create policy messages_support_acces
on public.messages_support
for select
to authenticated
using (
  (
    public.is_admin()
    and exists (
      select 1 from public.profiles p
      where p.id = (select auth.uid())
        and p.role = 'admin'::public.role_type
        and p.actif is true
    )
    and public.naxa_business_function() = 'admin'
  )
  or (
    interne = false
    and exists (
      select 1
      from public.tickets_support t
      join public.profiles me on me.id = (select auth.uid())
      where t.id = messages_support.ticket_id
        and (
          (
            t.type = 'support_naxa'
            and t.auteur_profile_id = (select auth.uid())
            and me.actif is true
            and me.role <> 'admin'::public.role_type
            and public.naxa_business_function() is not null
            and public.naxa_business_function() <> 'admin'
          )
          or (
            t.type <> 'support_naxa'
            and (
              t.auteur_profile_id = (select auth.uid())
              or t.pharmacie_id = (select public.my_pharmacie())
            )
          )
        )
    )
  )
);

drop policy if exists messages_support_chat_participant_insert on public.messages_support;
create policy messages_support_chat_participant_insert
on public.messages_support
for insert
to authenticated
with check (
  auteur_profile_id = (select auth.uid())
  and interne = false
  and length(btrim(contenu)) between 1 and 2000
  and exists (
    select 1
    from public.tickets_support t
    join public.profiles me on me.id = (select auth.uid())
    where t.id = messages_support.ticket_id
      and (
        (
          t.type = 'conseil_pharmacien'
          and t.statut = 'ouvert'
          and (
            (t.auteur_profile_id = (select auth.uid()) and me.role = 'client'::public.role_type)
            or
            (t.pharmacie_id = (select public.my_pharmacie())
              and me.role = 'pharmacie'::public.role_type)
          )
        )
        or
        (
          t.type = 'support_naxa'
          and t.pharmacie_id is null
          and t.auteur_profile_id = (select auth.uid())
          and t.statut <> 'ferme'
          and me.actif is true
          and me.role <> 'admin'::public.role_type
          and public.naxa_business_function() is not null
          and public.naxa_business_function() <> 'admin'
        )
      )
  )
  and (
    piece_jointe_path is null
    or (
      piece_jointe_path like (select auth.uid()::text) || '/' || ticket_id::text || '/%'
      and piece_jointe_mime in ('application/pdf','image/jpeg','image/png','image/webp')
      and piece_jointe_taille between 1 and 4194304
    )
  )
);

drop policy if exists naxa_support_attachment_insert_own on storage.objects;
create policy naxa_support_attachment_insert_own
on storage.objects
for insert
to authenticated
with check (
  bucket_id = 'naxa-support-attachments'
  and (storage.foldername(name))[1] = (select auth.uid())::text
  and array_length(storage.foldername(name), 1) = 2
  and (storage.foldername(name))[2] ~* '^[0-9a-f-]{36}$'
  and storage.filename(name) ~* '^[0-9a-f-]{36}\.(pdf|jpg|jpeg|png|webp)$'
  and coalesce(metadata->>'mimetype','') in ('application/pdf','image/jpeg','image/png','image/webp')
  and public.naxa_business_function() is not null
  and public.naxa_business_function() <> 'admin'
  and exists (
    select 1
    from public.tickets_support t
    join public.profiles me on me.id = (select auth.uid())
    where t.id::text = (storage.foldername(objects.name))[2]
      and t.auteur_profile_id = (select auth.uid())
      and t.type = 'support_naxa'
      and t.pharmacie_id is null
      and t.statut <> 'ferme'
      and me.actif is true
      and me.role <> 'admin'::public.role_type
  )
);

drop policy if exists naxa_support_attachment_read_own on storage.objects;
create policy naxa_support_attachment_read_own
on storage.objects
for select
to authenticated
using (
  bucket_id = 'naxa-support-attachments'
  and public.naxa_business_function() is not null
  and public.naxa_business_function() <> 'admin'
  and exists (
    select 1
    from public.messages_support m
    join public.tickets_support t on t.id = m.ticket_id
    join public.profiles me on me.id = (select auth.uid())
    where m.piece_jointe_path = objects.name
      and m.interne = false
      and t.auteur_profile_id = (select auth.uid())
      and t.type = 'support_naxa'
      and me.actif is true
      and me.role <> 'admin'::public.role_type
  )
);

drop policy if exists naxa_support_attachment_delete_own on storage.objects;
create policy naxa_support_attachment_delete_own
on storage.objects
for delete
to authenticated
using (
  bucket_id = 'naxa-support-attachments'
  and public.naxa_business_function() is not null
  and public.naxa_business_function() <> 'admin'
  and (storage.foldername(name))[1] = (select auth.uid())::text
  and exists (
    select 1
    from public.tickets_support t
    join public.profiles me on me.id = (select auth.uid())
    where t.id::text = (storage.foldername(objects.name))[2]
      and t.auteur_profile_id = (select auth.uid())
      and t.type = 'support_naxa'
      and me.actif is true
      and me.role <> 'admin'::public.role_type
  )
);

create or replace function public.open_naxa_support_ticket(
  p_categorie text,
  p_sujet text,
  p_message text
)
returns table(ticket_id uuid, reference_code text)
language plpgsql
security invoker
set search_path = public, pg_temp
as $function$
declare
  v_user_id uuid := auth.uid();
  v_ticket_id uuid;
  v_reference_code text;
  v_subject text := btrim(coalesce(p_sujet, ''));
  v_message text := btrim(coalesce(p_message, ''));
  v_business_role text := public.naxa_business_function();
begin
  if v_user_id is null then
    raise exception 'Connexion requise' using errcode = '42501';
  end if;

  if p_categorie not in (
    'compte','technique','gestion_espace','personnel','stock','caisse',
    'commandes','livraison','abonnement_paiement','publication',
    'confidentialite','signalement','suggestion','autre'
  ) or length(v_subject) not between 5 and 100
    or length(v_message) not between 1 and 2000 then
    raise exception 'Catégorie, sujet ou message invalide' using errcode = '22023';
  end if;

  if not exists (
    select 1 from public.profiles p
    where p.id = v_user_id
      and p.actif is true
      and p.role <> 'admin'::public.role_type
  ) or v_business_role is null or v_business_role = 'admin' then
    raise exception 'Assistance réservée aux comptes actifs dans leur espace autorisé' using errcode = '42501';
  end if;

  insert into public.tickets_support as inserted_ticket(
    auteur_profile_id, pharmacie_id, sujet, type, statut, categorie
  )
  values (v_user_id, null, v_subject, 'support_naxa', 'ouvert', p_categorie)
  returning inserted_ticket.id, inserted_ticket.reference_code
    into v_ticket_id, v_reference_code;

  insert into public.messages_support(
    ticket_id, auteur_profile_id, contenu, interne
  )
  values (v_ticket_id, v_user_id, v_message, false);

  ticket_id := v_ticket_id;
  reference_code := v_reference_code;
  return next;
end;
$function$;


create or replace function public.support_chat_mark_first_response()
returns trigger language plpgsql security definer set search_path=''
as $function$
declare v_ticket public.tickets_support%rowtype; v_profile public.profiles%rowtype; v_prior_messages integer:=0;
begin
 select * into v_ticket from public.tickets_support t where t.id=new.ticket_id;
 if not found then return new; end if;
 select * into v_profile from public.profiles p where p.id=new.auteur_profile_id;
 if v_ticket.type='support_naxa' then
  if new.interne then return new; end if;
  select count(*)::integer into v_prior_messages from public.messages_support m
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
 update public.tickets_support t set first_response_at=coalesce(t.first_response_at,new.created_at),last_activity_at=new.created_at
  where t.id=new.ticket_id and t.first_response_at is null and t.auteur_profile_id<>new.auteur_profile_id
    and t.pharmacie_id=(select p.pharmacie_id from public.profiles p where p.id=new.auteur_profile_id);
 update public.tickets_support t set last_activity_at=new.created_at where t.id=new.ticket_id and t.last_activity_at<new.created_at;
 return new;
end;
$function$;
revoke all on function public.support_chat_mark_first_response() from public,anon,authenticated;

CREATE OR REPLACE FUNCTION public.open_naxa_support_ticket(p_categorie text, p_sujet text, p_message text)
 RETURNS TABLE(ticket_id uuid, reference_code text)
 LANGUAGE plpgsql
 SET search_path TO 'public', 'pg_temp'
AS $function$
declare
  v_user_id uuid := auth.uid();
  v_ticket_id uuid;
  v_reference_code text;
  v_subject text := btrim(coalesce(p_sujet, ''));
  v_message text := btrim(coalesce(p_message, ''));
  v_business_role text := public.naxa_business_function();
begin
  if v_user_id is null then
    raise exception 'Connexion requise' using errcode = '42501';
  end if;

  if p_categorie is null or p_categorie not in (
    'compte','technique','gestion_espace','personnel','stock','caisse',
    'commandes','livraison','abonnement_paiement','publication',
    'confidentialite','signalement','suggestion','autre'
  ) or length(v_subject) not between 5 and 100
    or length(v_message) not between 1 and 2000 then
    raise exception 'Catégorie, sujet ou message invalide' using errcode = '22023';
  end if;

  if not exists (
    select 1 from public.profiles p
    where p.id = v_user_id
      and p.actif is true
      and p.role <> 'admin'::public.role_type
  ) or v_business_role is null or v_business_role = 'admin' then
    raise exception 'Assistance réservée aux comptes actifs dans leur espace autorisé' using errcode = '42501';
  end if;

  insert into public.tickets_support as inserted_ticket(
    auteur_profile_id, pharmacie_id, sujet, type, statut, categorie
  )
  values (v_user_id, null, v_subject, 'support_naxa', 'ouvert', p_categorie)
  returning inserted_ticket.id, inserted_ticket.reference_code
    into v_ticket_id, v_reference_code;

  insert into public.messages_support(
    ticket_id, auteur_profile_id, contenu, interne
  )
  values (v_ticket_id, v_user_id, v_message, false);

  ticket_id := v_ticket_id;
  reference_code := v_reference_code;
  return next;
end;
$function$;

revoke all on function public.open_naxa_support_ticket(text,text,text) from public,anon,authenticated,service_role;
grant execute on function public.open_naxa_support_ticket(text,text,text) to authenticated,service_role;
revoke all on sequence public.tickets_support_reference_seq from public,anon,authenticated;
grant usage on sequence public.tickets_support_reference_seq to authenticated,service_role;
do $verify$ begin
 if has_function_privilege('anon','public.open_naxa_support_ticket(text,text,text)','EXECUTE') or not has_function_privilege('authenticated','public.open_naxa_support_ticket(text,text,text)','EXECUTE') or not exists(select 1 from storage.buckets where id='naxa-support-attachments' and not public and file_size_limit=4194304) then raise exception 'Support contract security mismatch'; end if;
end $verify$;

