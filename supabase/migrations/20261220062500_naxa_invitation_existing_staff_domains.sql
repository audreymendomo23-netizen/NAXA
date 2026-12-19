-- Internal actor-parametrized adapters for canonical grants (290, 293, 20261111140000,
-- 20261111150000, 20261116004000). Existing public RPCs and historical links unchanged.
begin;
create or replace function private.naxa_invitation_pharmacy_privilege(
  p_actor uuid,
  p_privilege text,
  p_pharmacie uuid default null,
  p_scope text default 'PHARMACIE'
)
returns boolean
language plpgsql
stable
security definer
set search_path=''
as $function$
declare
  uid uuid := p_actor;
  fn text;
  v_role_key text;
  arch text;
  target_pharmacy uuid := p_pharmacie;
begin
  if uid is null or p_privilege is null then return false; end if;
  if not exists(
    select 1 from public.naxa_privileges n
    where n.code=p_privilege and n.active
  ) then return false; end if;

  select private.naxa_business_function(uid) into fn;
  if fn is null then return false; end if;
  if fn='admin' then return true; end if;
  if fn='promoteur' and not private.naxa_promoteur_valide(uid) then return false; end if;
  if p_scope not in ('RESEAU','PHARMACIE','POSTE_CAISSE') then return false; end if;

  if target_pharmacy is null then
    select pharmacie_id into target_pharmacy
    from public.profiles where id=uid;
  end if;

  if p_scope='RESEAU' then
    if fn<>'promoteur' then return false; end if;
    if p_pharmacie is not null and not private.naxa_scope_allows(uid,p_pharmacie,'RESEAU') then return false; end if;
    return exists(
      select 1 from public.naxa_profile_privileges pp
      where pp.profile_id=uid and pp.privilege_code=p_privilege
        and pp.scope_type='RESEAU' and pp.pharmacie_id is null and pp.active
    );
  end if;

  if target_pharmacy is null then return false; end if;
  if not private.naxa_scope_allows(uid,target_pharmacy,p_scope) then return false; end if;

  select pa.architecture_code into arch
  from public.pharmacie_architectures pa
  where pa.pharmacie_id=target_pharmacy and pa.active;
  if arch is null then return false; end if;

  v_role_key:=case
    when fn in (
      'promoteur','responsable','caisse','pharmacien','preparateur',
      'agent_accueil','comptable','gestionnaire_stock','magasinier','livreur'
    ) then fn
    else null
  end;

  if v_role_key is not null then
    if not exists(
      select 1 from public.naxa_architecture_privileges ap
      where ap.architecture_code=arch
        and ap.role_key=v_role_key
        and ap.privilege_code=p_privilege
    ) then return false; end if;
  else
    -- Le fallback personnalisé ne s'applique qu'aux rôles non canoniques.
    if not exists(
      select 1
      from public.profiles p
      join public.naxa_custom_roles cr
        on cr.pharmacie_id=target_pharmacy
       and cr.code=p.custom_role_code
       and cr.actif
      join public.naxa_custom_role_privileges cp
        on cp.custom_role_id=cr.id
      where p.id=uid and cp.privilege_code=p_privilege
    ) then return false; end if;
  end if;

  return exists(
    select 1 from public.naxa_profile_privileges pp
    where pp.profile_id=uid
      and pp.privilege_code=p_privilege
      and pp.pharmacie_id=target_pharmacy
      and pp.scope_type=p_scope
      and pp.active
  );
end
$function$;
create or replace function private.naxa_invitation_partner_privilege(
  p_actor uuid,
  p_privilege text,
  p_partner uuid
) returns boolean
language plpgsql
stable
security definer
set search_path=''
as $function$
declare
  v_role text;
  v_architecture text;
begin
  if p_actor is null or p_privilege is null or p_partner is null then
    return false;
  end if;
  if exists(select 1 from public.profiles p where p.id=p_actor and p.actif and p.role='admin') then return true; end if;

  v_role:=private.naxa_partner_business_function(p_actor);
  if v_role is null
    or not private.naxa_partner_scope_allows(p_actor,p_partner,'PARTENAIRE') then
    return false;
  end if;

  select architecture_code into v_architecture
  from public.naxa_partner_architectures
  where partner_id=p_partner and active=true;
  if v_architecture is null then return false; end if;

  if p_privilege='IMPORT_PRODUCTS' then
    if v_role not in ('promoteur','responsable') then return false; end if;

    return
      exists (
        select 1
        from public.naxa_architecture_privileges ap
        join public.naxa_profile_active_roles ar
          on ar.profile_id=p_actor and ar.partner_id=p_partner and ar.role_code=v_role
        join public.naxa_profile_privileges pp
          on pp.profile_id=p_actor and pp.partner_id=p_partner
          and pp.scope_type='PARTENAIRE' and pp.privilege_code='CREATE_PRODUCT'
          and pp.active=true and pp.revoked_at is null
        where ap.architecture_code=v_architecture
          and ap.role_key=v_role and ap.privilege_code='CREATE_PRODUCT'
      )
      and exists (
        select 1
        from public.naxa_architecture_privileges ap
        join public.naxa_profile_active_roles ar
          on ar.profile_id=p_actor and ar.partner_id=p_partner and ar.role_code=v_role
        join public.naxa_profile_privileges pp
          on pp.profile_id=p_actor and pp.partner_id=p_partner
          and pp.scope_type='PARTENAIRE' and pp.privilege_code='IMPORT_STOCK'
          and pp.active=true and pp.revoked_at is null
        where ap.architecture_code=v_architecture
          and ap.role_key=v_role and ap.privilege_code='IMPORT_STOCK'
      );
  end if;

  -- Droits opérationnels historiques Stock : limités à ces postes et actions.
  if v_role in ('pharmacien','gestionnaire_stock','magasinier')
    and p_privilege in (
      'VIEW_PRODUCTS','VIEW_STOCK','EDIT_STOCK_QUANTITY',
      'VIEW_STOCK_MOVEMENTS','VIEW_STOCK_ANOMALIES','MANAGE_STOCK_ANOMALIES',
      'VIEW_LOTS','MANAGE_LOTS','VIEW_EXPIRATION','MANAGE_EXPIRATION',
      'VIEW_STOCK_KPI','VIEW_ALERT_KPI'
    ) then
    return true;
  end if;

  return exists (
    select 1
    from public.naxa_architecture_privileges ap
    join public.naxa_profile_active_roles ar
      on ar.profile_id=p_actor and ar.partner_id=p_partner
    join public.naxa_profile_privileges pp
      on pp.profile_id=p_actor
      and pp.partner_id=p_partner
      and pp.scope_type='PARTENAIRE'
      and pp.privilege_code=p_privilege
      and pp.active=true
      and pp.revoked_at is null
    where ap.architecture_code=v_architecture
      and ap.role_key=v_role
      and ap.privilege_code=p_privilege
      and ar.role_code=v_role
  );
end;
$function$;
create or replace function private.naxa_grant_invited_pharmacy_staff(
  v_actor uuid,
  p_target uuid,
  p_pharmacie uuid,
  p_fonction text,
  p_commence_at timestamptz,
  p_expire_at timestamptz,
  p_motif text
)
returns uuid
language plpgsql
security definer
set search_path=''
as $function$
declare
  v_actor_role text;
  v_id uuid;
  v_arch text;
  v_max_caisses integer;
  v_count integer;
  v_required_privilege text;
  v_nature text;
begin
  if v_actor is null then raise exception 'Connexion requise'; end if;
  if p_target is null or p_pharmacie is null or p_target=v_actor then
    raise exception 'Cible ou pharmacie invalide';
  end if;
  if not exists(select 1 from public.naxa_roles r
    where r.code=p_fonction and r.actif and r.assignable and r.portee='PHARMACIE') then
    raise exception 'Rôle professionnel non attribuable';
  end if;
  if p_commence_at is null or p_commence_at>now()+interval '1 minute'
     or (p_expire_at is not null and p_expire_at<=greatest(p_commence_at,now())) then
    raise exception 'Période d’affectation invalide';
  end if;
  if p_motif is null or length(trim(p_motif))<5 or length(trim(p_motif))>500 then
    raise exception 'Motif obligatoire (5 à 500 caractères)';
  end if;
  if not exists(select 1 from public.profiles p where p.id=p_target and p.actif=true) then
    raise exception 'Le compte cible doit être actif';
  end if;
  if not exists(select 1 from public.pharmacies ph where ph.id=p_pharmacie and ph.actif=true) then
    raise exception 'Pharmacie inactive ou introuvable';
  end if;

  v_actor_role:=private.naxa_business_function(v_actor);
  if true then
    if v_actor_role not in ('promoteur','responsable') then
      raise exception 'Affectation réservée au Promoteur ou Responsable autorisé';
    end if;
    if v_actor_role='promoteur' then
      if not private.naxa_promoteur_valide(v_actor)
         or not exists(select 1 from public.promoteur_pharmacies pp
           where pp.promoteur_id=v_actor and pp.pharmacie_id=p_pharmacie and pp.actif) then
        raise exception 'Pharmacie hors réseau Promoteur ou Promoteur invalide';
      end if;
    elsif v_actor_role='responsable' then
      if p_fonction<>'caisse'
         or not exists(select 1 from public.profiles p where p.id=v_actor and p.pharmacie_id=p_pharmacie) then
        raise exception 'Le Responsable ne peut affecter que la Caisse de sa pharmacie';
      end if;
    end if;
  end if;

  v_required_privilege:=case
    when p_fonction='caisse' then 'CREATE_CAISSE'
    when p_fonction='responsable' then 'CREATE_RESPONSABLE'
    else 'ASSIGN_USER_TO_PHARMACY'
  end;
  if true then
    if p_fonction='responsable' then
      if not private.naxa_invitation_pharmacy_privilege(v_actor,v_required_privilege,p_pharmacie,'PHARMACIE') then
        raise exception 'Privilège CREATE_RESPONSABLE absent';
      end if;
    elsif p_fonction='caisse' then
      if not private.naxa_invitation_pharmacy_privilege(v_actor,'CREATE_CAISSE',p_pharmacie,'PHARMACIE') then
        raise exception 'Privilège CREATE_CAISSE absent';
      end if;
    elsif not private.naxa_invitation_pharmacy_privilege(v_actor,v_required_privilege,p_pharmacie,'PHARMACIE') then
      raise exception 'Privilège ASSIGN_USER_TO_PHARMACY absent';
    end if;
  end if;

  select architecture_code,max_caisses into v_arch,v_max_caisses
  from public.pharmacie_architectures
  where pharmacie_id=p_pharmacie and active=true;
  if v_arch is null then raise exception 'Architecture non définie'; end if;
  if p_fonction='responsable' and v_arch not in ('PARENTS_AINES_CADETS','HYBRIDE') then
    raise exception 'Cette architecture ne permet pas de Responsable';
  end if;
  if p_fonction='caisse' and not exists(select 1 from public.naxa_architecture_niveaux
    where architecture_code=v_arch and niveau=3) then
    raise exception 'Cette architecture ne permet pas de Caisse';
  end if;

  perform pg_advisory_xact_lock(hashtextextended(p_target::text||':'||p_pharmacie::text||':'||p_fonction,0));

  if exists(select 1 from public.naxa_professional_assignments a
    where a.profile_id=p_target and a.pharmacie_id=p_pharmacie
      and a.role_code=p_fonction and a.statut='active'
      and (a.expire_at is null or a.expire_at>p_commence_at)
      and (p_expire_at is null or a.commence_at<p_expire_at)) then
    raise exception 'Une affectation active de ce rôle chevauche déjà la période';
  end if;


  v_nature:=case when p_expire_at is null then 'ordinaire' else 'urgence' end;
  insert into public.naxa_professional_assignments(
    profile_id,pharmacie_id,fonction,role_code,statut,nature_affectation,motif,
    commence_at,expire_at,accorde_par
  ) values(
    p_target,p_pharmacie,p_fonction,p_fonction,'active',v_nature,trim(p_motif),
    p_commence_at,p_expire_at,v_actor
  ) returning id into v_id;

  return v_id;
end
$function$;
create or replace function private.naxa_grant_invited_partner_staff(
  v_actor uuid,
  p_target uuid,
  p_partner_id uuid,
  p_fonction text,
  p_commence_at timestamptz,
  p_expire_at timestamptz,
  p_motif text
) returns uuid
language plpgsql
security definer
set search_path=''
as $function$
declare
  v_actor_role text;
  v_arch text;
  v_max_caisses integer;
  v_max_responsables integer;
  v_count integer;
  v_required_privilege text;
  v_nature text;
  v_id uuid;
begin
  if v_actor is null then raise exception 'Connexion requise'; end if;
  if p_target is null or p_partner_id is null or p_target=v_actor then
    raise exception 'Cible ou partenaire invalide';
  end if;
  if p_fonction='livreur' then
    raise exception 'Le poste Livreur exige un circuit dédié de recrutement, mission et suivi de livraison.';
  end if;
  if not exists (
    select 1 from public.naxa_roles r
    where r.code=p_fonction and r.actif and r.assignable
      and r.categorie='PROFESSIONNEL'
  ) then raise exception 'Rôle professionnel non attribuable'; end if;
  if p_commence_at is null or p_commence_at>now()+interval '1 minute'
    or (p_expire_at is not null and p_expire_at<=greatest(p_commence_at,now())) then
    raise exception 'Période d’affectation invalide';
  end if;
  if p_motif is null or length(trim(p_motif))<5 or length(trim(p_motif))>500 then
    raise exception 'Motif obligatoire (5 à 500 caractères)';
  end if;
  -- Le contrôle est serveur : une invocation RPC directe ne doit pas
  -- contourner l'éligibilité validée par l'interface.
  if not exists (
    select 1
    from public.profiles p
    join auth.users u on u.id=p.id
    where p.id=p_target
      and p.actif=true
      and p.age_verified=true
      and p.consent_accepted_at is not null
      and p.username is not null
      and p.first_name is not null
      and p.last_name is not null
      and p.phone is not null
      and p.date_of_birth is not null
      and p.date_of_birth <= (current_date-interval '18 years')::date
      and u.email_confirmed_at is not null
  ) then
    raise exception 'Le compte cible doit être actif, majeur, complet, consentant et avec e-mail confirmé';
  end if;

  select architecture_code,max_caisses,max_responsables into v_arch,v_max_caisses,v_max_responsables
  from public.naxa_partner_architectures
  where partner_id=p_partner_id and active=true;
  if v_arch is null or not exists (
    select 1 from public.partners pa
    where pa.id=p_partner_id and pa.partner_type='parapharmacie' and pa.status='active'
  ) then raise exception 'Architecture Parapharmacie absente ou inactive'; end if;

  if p_fonction='responsable' and v_arch not in ('PARENTS_AINES_CADETS','HYBRIDE') then
    raise exception 'Cette architecture ne permet pas de Responsable'; end if;
  if p_fonction='responsable' and v_max_responsables is not null then
    perform pg_advisory_xact_lock(hashtextextended('naxa-partner-responsable-quota:'||p_partner_id::text,0));
    select count(*) into v_count
    from public.naxa_partner_professional_assignments a
    join public.profiles p on p.id=a.profile_id and p.actif=true
    where a.partner_id=p_partner_id and a.role_code='responsable'
      and a.statut='active' and a.commence_at<=now()
      and (a.expire_at is null or a.expire_at>now())
      and a.profile_id<>p_target;
    if v_count>=v_max_responsables then raise exception 'Quota Responsables atteint'; end if;
  end if;

  if p_fonction='caisse' and not exists (
    select 1 from public.naxa_architecture_niveaux
    where architecture_code=v_arch and niveau=3
  ) then raise exception 'Cette architecture ne permet pas de Caisse'; end if;

  v_actor_role:=private.naxa_business_function(v_actor);
  if true then
    if v_actor_role not in ('promoteur','responsable')
      or not private.naxa_partner_scope_allows(v_actor,p_partner_id,'PARTENAIRE') then
      raise exception 'Affectation réservée au Promoteur ou Responsable autorisé de cette Parapharmacie';
    end if;
    if v_actor_role='promoteur' then
      if not exists(select 1 from public.partner_members pm
        where pm.partner_id=p_partner_id and pm.user_id=v_actor and pm.member_role='owner') then
        raise exception 'Seul le Promoteur titulaire peut gérer cette équipe';
      end if;
    elsif v_actor_role='responsable' then
      if p_fonction<>'caisse' then
        raise exception 'Le Responsable ne peut affecter que la Caisse';
      end if;
    end if;
  end if;

  v_required_privilege:=case
    when p_fonction='caisse' then 'CREATE_CAISSE'
    when p_fonction='responsable' then 'CREATE_RESPONSABLE'
    else 'ASSIGN_USER_TO_PHARMACY'
  end;
  if true and not private.naxa_invitation_partner_privilege(v_actor,v_required_privilege,p_partner_id) then
    raise exception 'Privilège % absent pour cette Parapharmacie',v_required_privilege;
  end if;

  perform private.naxa_ensure_professional_account_domain(p_target,'PARAPHARMACIE');
  if exists (
    select 1 from public.partner_members pm
    where pm.partner_id=p_partner_id and pm.user_id=p_target and pm.member_role='owner'
  ) then raise exception 'Le Promoteur titulaire ne peut pas être affecté comme membre'; end if;

  perform pg_advisory_xact_lock(hashtextextended(
    p_target::text||':'||p_partner_id::text||':'||p_fonction,0
  ));
  if exists (
    select 1 from public.naxa_partner_professional_assignments a
    where a.profile_id=p_target and a.partner_id=p_partner_id
      and a.role_code=p_fonction and a.statut='active'
      and (a.expire_at is null or a.expire_at>p_commence_at)
      and (p_expire_at is null or a.commence_at<p_expire_at)
  ) then raise exception 'Une affectation active de ce rôle chevauche déjà la période'; end if;

  if p_fonction='caisse' and v_max_caisses is not null then
    perform pg_advisory_xact_lock(hashtextextended('naxa-partner-caisse-quota:'||p_partner_id::text,0));
    select count(*) into v_count
    from public.naxa_partner_professional_assignments a
    join public.profiles p on p.id=a.profile_id and p.actif=true
    where a.partner_id=p_partner_id and a.role_code='caisse'
      and a.statut='active' and a.commence_at<=now()
      and (a.expire_at is null or a.expire_at>now())
      and a.profile_id<>p_target;
    if v_count>=v_max_caisses then raise exception 'Quota Caisses atteint'; end if;
  end if;

  insert into public.partner_members(partner_id,user_id,member_role)
  values(p_partner_id,p_target,'viewer')
  on conflict(partner_id,user_id) do nothing;

  v_nature:=case when p_expire_at is null then 'ordinaire' else 'urgence' end;
  insert into public.naxa_partner_professional_assignments(
    profile_id,partner_id,fonction,role_code,statut,nature_affectation,motif,
    commence_at,expire_at,accorde_par
  ) values(
    p_target,p_partner_id,p_fonction,p_fonction,'active',v_nature,trim(p_motif),
    p_commence_at,p_expire_at,v_actor
  ) returning id into v_id;
  return v_id;
end;
$function$;
revoke all on function private.naxa_invitation_pharmacy_privilege(uuid,text,uuid,text) from public,anon,authenticated;
revoke all on function private.naxa_invitation_partner_privilege(uuid,text,uuid) from public,anon,authenticated;
revoke all on function private.naxa_grant_invited_pharmacy_staff(uuid,uuid,uuid,text,timestamptz,timestamptz,text) from public,anon,authenticated;
revoke all on function private.naxa_grant_invited_partner_staff(uuid,uuid,uuid,text,timestamptz,timestamptz,text) from public,anon,authenticated;
create function private.naxa_invitation_staff_allowed(p_actor uuid,p_space text,p_est uuid,p_role text)
returns boolean language plpgsql stable set search_path='' as $$
declare fn text; privilege_ text;
begin
 if p_actor is null or p_role is null or p_est is null or p_role not in
 ('caisse','gestionnaire_stock','magasinier','pharmacien','responsable','comptable','preparateur','agent_accueil') then return false; end if;
 if not exists(select 1 from public.profiles p where p.id=p_actor and p.actif) then return false; end if;
 fn:=private.naxa_business_function(p_actor);
 if coalesce(fn,'') not in ('promoteur','responsable') or (fn='responsable' and p_role<>'caisse') then return false; end if;
 privilege_:=case p_role when 'caisse' then 'CREATE_CAISSE' when 'responsable' then 'CREATE_RESPONSABLE' else 'ASSIGN_USER_TO_PHARMACY' end;
 if p_space='pharmacy' then
   if not exists(select 1 from public.naxa_roles q where q.code=p_role and q.actif and q.assignable and q.portee='PHARMACIE')
      or not exists(select 1 from public.pharmacies ph where ph.id=p_est and ph.actif and ph.archivee_le is null)
      or not exists(select 1 from public.pharmacie_architectures a where a.pharmacie_id=p_est and a.active
       and (p_role<>'responsable' or a.architecture_code in ('PARENTS_AINES_CADETS','HYBRIDE'))
       and (p_role<>'caisse' or exists(select 1 from public.naxa_architecture_niveaux n where n.architecture_code=a.architecture_code and n.niveau=3))) then return false; end if;
   if fn='promoteur' then
     if not private.naxa_promoteur_valide(p_actor) or not exists(select 1 from public.promoteur_pharmacies l
       where l.promoteur_id=p_actor and l.pharmacie_id=p_est and l.actif) then return false; end if;
   elsif not exists(select 1 from public.profiles r where r.id=p_actor and r.pharmacie_id=p_est) then return false;
   end if;
   return private.naxa_scope_allows(p_actor,p_est,'PHARMACIE') and
     private.naxa_invitation_pharmacy_privilege(p_actor,privilege_,p_est,'PHARMACIE');
 elsif p_space='partner' then
   if not exists(select 1 from public.naxa_roles q where q.code=p_role and q.actif and q.assignable and q.categorie='PROFESSIONNEL')
      or not exists(select 1 from public.partners p where p.id=p_est and p.partner_type='parapharmacie' and p.status='active')
      or not exists(select 1 from public.naxa_partner_architectures a where a.partner_id=p_est and a.active
       and (p_role<>'responsable' or a.architecture_code in ('PARENTS_AINES_CADETS','HYBRIDE'))
       and (p_role<>'caisse' or exists(select 1 from public.naxa_architecture_niveaux n where n.architecture_code=a.architecture_code and n.niveau=3)))
      or not private.naxa_partner_scope_allows(p_actor,p_est,'PARTENAIRE') then return false; end if;
   if fn='promoteur' and not exists(select 1 from public.partner_members m where m.partner_id=p_est and m.user_id=p_actor
       and m.member_role='owner') then return false; end if;
   return private.naxa_invitation_partner_privilege(p_actor,privilege_,p_est);
 end if;
 return false;
end
$$;
revoke all on function private.naxa_invitation_staff_allowed(uuid,text,uuid,text) from public,anon,authenticated;
create or replace function public.naxa_invitation_command(p_action text,p_payload jsonb default '{}'::jsonb)
returns jsonb language plpgsql security definer set search_path='' as $$
declare
 actor uuid:=auth.uid(); i public.naxa_access_invitations; est uuid; target uuid;
 space text; kind_ text; role_ text; mail text; phone text; tok text; generation uuid; digest_ bytea;
 recipient record; t timestamptz:=statement_timestamp(); staff_role boolean; roles_ text[]; assignment_id uuid;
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
      or not (private.naxa_invitation_manager(i.invited_by,i.kind,i.workspace,i.establishment_id)
        or (i.kind='staff' and private.naxa_invitation_staff_allowed(i.invited_by,i.workspace,i.establishment_id,i.role_code))) then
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
   elsif i.workspace in ('pharmacy','partner') then
     if actor=i.invited_by or recipient.role<>'client' or recipient.age_verified is not true
      or recipient.consent_accepted_at is null or recipient.date_of_birth is null
      or recipient.date_of_birth>(current_date-interval '18 years')::date or recipient.username is null
      or recipient.first_name is null or recipient.last_name is null or recipient.phone is null then
      raise exception 'not_allowed' using errcode='42501'; end if;
     -- Hold the live delegation, active role, and actor profile during the grant.
     perform x.id from public.profiles x where x.id=i.invited_by and x.actif for share;
     perform 1 from public.naxa_profile_active_roles x where x.profile_id=i.invited_by for share;
     perform 1 from public.naxa_profile_privileges x where x.profile_id=i.invited_by and x.active for share;
     if not private.naxa_invitation_staff_allowed(i.invited_by,i.workspace,i.establishment_id,i.role_code) then
       raise exception 'not_allowed' using errcode='42501'; end if;
     if i.workspace='pharmacy' then
       assignment_id:=private.naxa_grant_invited_pharmacy_staff(i.invited_by,actor,i.establishment_id,i.role_code,clock_timestamp(),null,'Invitation acceptée');
     else
       assignment_id:=private.naxa_grant_invited_partner_staff(i.invited_by,actor,i.establishment_id,i.role_code,clock_timestamp(),null,'Invitation acceptée');
     end if;
     if assignment_id is null then raise exception 'not_allowed' using errcode='42501'; end if;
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
   kind_:=case when space='medical_exams' then 'staff'
     when private.naxa_invitation_manager(actor,'holder',space,est) then 'holder' else 'staff' end;
   select coalesce(array_agg(v order by v),array[]::text[]) into roles_
   from unnest(array['caisse','gestionnaire_stock','magasinier','pharmacien','responsable','comptable','preparateur','agent_accueil']) v
   where private.naxa_invitation_staff_allowed(actor,space,est,v);
   if space='medical_exams' and private.naxa_invitation_manager(actor,'staff',space,est) then roles_:=private.naxa_invitation_roles(); end if;
   if not private.naxa_invitation_manager(actor,kind_,space,est) and cardinality(roles_)=0 then
     if p_action='list' then return jsonb_build_object('invitations','[]'::jsonb,'canCreate',false,'roles','[]'::jsonb); end if;
     raise exception 'not_allowed' using errcode='42501';
   end if;
   if p_action='list' then
     return jsonb_build_object('canCreate',case when kind_='holder' then private.naxa_invitation_owner(space,est) is not null else true end,
       'roles',case when kind_='staff' then to_jsonb(roles_) else '[]'::jsonb end,
       'invitations',coalesce((select jsonb_agg(v.item order by v.created_at desc)
         from (select private.naxa_invitation_view(a) as item,a.created_at from public.naxa_access_invitations a
           where a.workspace=space and a.establishment_id=est and a.kind=kind_
             and (kind_<>'staff' or a.role_code=any(roles_)) order by a.created_at desc limit 100) v),'[]'::jsonb));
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
     if role_ is null or role_<>all(roles_) then raise exception 'not_allowed' using errcode='42501'; end if;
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
 if i.id is null or not (private.naxa_invitation_manager(actor,i.kind,i.workspace,i.establishment_id)
    or (i.kind='staff' and private.naxa_invitation_staff_allowed(actor,i.workspace,i.establishment_id,i.role_code)))
    or i.accepted_at is not null or i.revoked_at is not null then raise exception 'not_allowed' using errcode='42501'; end if;
 if p_action='revoke' then
   update public.naxa_access_invitations set revoked_at=t,whatsapp_digest=null where id=i.id returning * into i;
   return jsonb_build_object('invitation',private.naxa_invitation_view(i));
 end if;
 if not (private.naxa_invitation_manager(i.invited_by,i.kind,i.workspace,i.establishment_id)
     or (i.kind='staff' and private.naxa_invitation_staff_allowed(i.invited_by,i.workspace,i.establishment_id,i.role_code)))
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


commit;
