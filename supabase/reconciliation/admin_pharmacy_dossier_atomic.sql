-- Atomic first pharmacy dossier for a newly created or explicitly reused identity.
-- Existing Promoteur dossiers are reopened in the UI, never restarted.
create or replace function public.admin_create_pharmacy_dossier_once(
  p_owner uuid, p_identity jsonb, p_dossier jsonb
) returns uuid
language plpgsql security definer set search_path = ''
as $fn$
declare
  v_admin uuid := auth.uid();
  v_profile public.profiles%rowtype;
  v_arch public.naxa_architectures%rowtype;
  v_id uuid;
  v_convention uuid;
  v_amount integer;
  v_lat double precision;
  v_lng double precision;
  v_source text;
  v_docs jsonb;
  v_end date := current_date + 14;
begin
  if v_admin is null or not public.is_admin()
     or not exists(select 1 from public.profiles where id=v_admin and role::text='admin' and actif=true) then
    raise exception 'Accès réservé à NAXA' using errcode='42501';
  end if;
  if p_owner is null or p_owner=v_admin or jsonb_typeof(p_identity) is distinct from 'object'
     or jsonb_typeof(p_dossier) is distinct from 'object' then
    raise exception 'Identité invalide' using errcode='22023';
  end if;
  select * into v_profile from public.profiles where id=p_owner for update;
  if not found or v_profile.age_verified is distinct from true
     or v_profile.consent_accepted_at is null
     or lower(trim(v_profile.username)) is distinct from lower(trim(p_identity->>'username'))
     or lower(trim(v_profile.first_name)) is distinct from lower(trim(p_identity->>'first_name'))
     or lower(trim(v_profile.last_name)) is distinct from lower(trim(p_identity->>'last_name'))
     or v_profile.phone is distinct from p_identity->>'phone'
     or v_profile.date_of_birth::text is distinct from p_identity->>'date_of_birth'
     or not exists(select 1 from auth.users u where u.id=p_owner and lower(u.email)=lower(p_identity->>'email')) then
    raise exception 'Identité non concordante' using errcode='42501';
  end if;
  -- An existing pending dossier is not recreated, reactivated or reset.
  if v_profile.role::text='promoteur' then
    select pp.pharmacie_id into v_id
    from public.promoteur_pharmacies pp join public.pharmacies ph on ph.id=pp.pharmacie_id
    where pp.promoteur_id=p_owner and pp.pharmacie_id=v_profile.pharmacie_id
      and ph.archivee_le is null;
    if v_id is not null then
      raise exception 'Dossier Promoteur existant' using errcode='23505';
    end if;
  end if;
  -- This is the first dossier only. No automatic conversion of another professional,
  -- no reassignment of a Patient with existing transactions, no reset of contracts.
  if v_profile.role::text<>'client' or v_profile.actif is distinct from true
     or v_profile.pharmacie_id is not null
     or exists(select 1 from public.naxa_profile_active_roles where profile_id=p_owner and (role_code<>'client' or pharmacie_id is not null))
     or exists(select 1 from public.naxa_professional_assignments where profile_id=p_owner)
     or exists(select 1 from public.partner_members where user_id=p_owner)
     or exists(select 1 from public.promoteur_pharmacies where promoteur_id=p_owner)
     or exists(select 1 from public.conventions_promoteurs where promoteur_id=p_owner)
     or exists(select 1 from public.abonnements_promoteurs where promoteur_id=p_owner)
     or exists(select 1 from public.reservations where client_id=p_owner)
     or exists(select 1 from public.client_credit_requests where client_id=p_owner) then
    raise exception 'Identité déjà affectée ou activité existante' using errcode='23514';
  end if;
  v_amount := (p_dossier->>'montant_mensuel')::integer;
  v_lat := (p_dossier->>'lat')::double precision;
  v_lng := (p_dossier->>'lng')::double precision;
  v_source := case when p_dossier->>'geo_source_type'='gps' then 'gps' else 'saisie_manuelle' end;
  v_docs := p_dossier->'documents';
  if coalesce(length(trim(p_dossier->>'nom')),0) not between 2 and 160
     or coalesce(length(trim(p_dossier->>'ville')),0)<2
     or coalesce(length(trim(p_dossier->>'adresse')),0)<2
     or coalesce(p_dossier->>'whatsapp','') !~ '^[0-9]{8,15}$'
     or v_amount is null or v_amount<=0
     or v_lat is null or v_lng is null
     or not (v_lat between 1.5 and 13.5 and v_lng between 8 and 16.5)
     or jsonb_typeof(v_docs) is distinct from 'object' then
    raise exception 'Dossier invalide' using errcode='22023';
  end if;
  select * into v_arch from public.naxa_architectures where code=p_dossier->>'architecture_code' and active=true;
  if not found then raise exception 'Architecture invalide' using errcode='22023'; end if;
  insert into public.pharmacies(nom,ville,quartier,adresse,lat,lng,actif,visible_recherche,de_garde,geo_statut,geo_source_type,geo_mise_a_jour)
  values(trim(p_dossier->>'nom'),trim(p_dossier->>'ville'),nullif(trim(p_dossier->>'quartier'),''),trim(p_dossier->>'adresse'),v_lat,v_lng,false,false,false,'a_verifier',v_source,now())
  returning id into v_id;
  insert into public.naxa_pharmacie_geo_audit(pharmacie_id,acteur_id,role_acteur,event_type,source_type,latitude_nouvelle,longitude_nouvelle,statut_nouveau)
  values(v_id,v_admin,'admin','creation',v_source,v_lat,v_lng,'a_verifier');
  insert into public.pharmacie_privee(pharmacie_id,whatsapp,code_marchand)
  values(v_id,p_dossier->>'whatsapp',null);
  insert into public.pharmacie_documents_recus(pharmacie_id,kyc,piece_existence_legale,registre_commerce,niu,attestation_non_redevance,plan_localisation,cni_promoteur,mis_a_jour_par,mis_a_jour_le)
  values(v_id,coalesce((v_docs->>'kyc')::boolean,false),coalesce((v_docs->>'piece_existence_legale')::boolean,false),coalesce((v_docs->>'registre_commerce')::boolean,false),coalesce((v_docs->>'niu')::boolean,false),coalesce((v_docs->>'attestation_non_redevance')::boolean,false),coalesce((v_docs->>'plan_localisation')::boolean,false),coalesce((v_docs->>'cni_promoteur')::boolean,false),v_admin,now());
  update public.profiles set role='promoteur',fonction_interne='promoteur',niveau_interne=1,niveau_hierarchique=1,pharmacie_id=v_id,architecture_code=v_arch.code,actif=false,parent_profile_id=null
  where id=p_owner;
  insert into public.conventions_promoteurs(promoteur_id,montant_mensuel,date_paiement,date_expiration,statut,architecture_code)
  values(p_owner,v_amount,null,v_end,'active',v_arch.code) returning id into v_convention;
  insert into public.abonnements_promoteurs(promoteur_id,convention_id,montant_mensuel,debut,echeance,statut)
  values(p_owner,v_convention,v_amount,current_date,v_end,'actif');
  insert into public.pharmacie_architectures(pharmacie_id,architecture_code,assigned_by,active,max_responsables,max_caisses)
  values(v_id,v_arch.code,v_admin,false,coalesce(v_arch.max_responsables,0),v_arch.max_caisses);
  insert into public.promoteur_pharmacies(promoteur_id,pharmacie_id,actif) values(p_owner,v_id,false);
  return v_id;
end
$fn$;
revoke all on function public.admin_create_pharmacy_dossier_once(uuid,jsonb,jsonb) from public,anon,authenticated;
grant execute on function public.admin_create_pharmacy_dossier_once(uuid,jsonb,jsonb) to authenticated;
