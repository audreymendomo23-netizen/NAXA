set local lock_timeout='5s';
set local statement_timeout='60s';
do $guard$ begin
 if exists(select 1 from public.client_credit_operations) or exists(select 1 from public.client_credit_requests) or exists(select 1 from public.client_credits) or exists(select 1 from public.tresorerie_comptes) or exists(select 1 from public.tresorerie_mouvements) or exists(select 1 from public.ventes) then raise exception 'Credit reconciliation prerequisites changed'; end if;
 if to_regclass('public.naxa_responsable_credit_limits') is not null or to_regprocedure('public.naxa_patient_credit_submit_once(uuid,text,jsonb,text,date)') is not null then raise exception 'Reconciliation already installed'; end if;
 if not exists(select 1 from pg_class where oid='private.native_patient_credit_requests'::regclass and relrowsecurity) or has_table_privilege('authenticated','private.native_patient_credit_requests','SELECT,INSERT,UPDATE,DELETE') then raise exception 'Private credit security mismatch'; end if;
end $guard$;
alter table public.client_credit_operations
 add column caisse_session_id uuid references public.caisses_sessions(id) on delete restrict,
 add column mode_paiement public.mode_paiement_caisse,
 add column idempotency_key uuid,
 add column verification_beneficiaire boolean not null default false,
 add column verification_montant boolean not null default false,
 add column confirmation_client_vue boolean not null default false,
 add column verification_effectuee_par uuid references auth.users(id) on delete restrict,
 add column verification_effectuee_at timestamptz;
create index client_credit_operations_cash_session_idx on public.client_credit_operations(caisse_session_id,created_at desc) where caisse_session_id is not null;
create index client_credit_repayment_mode_session_idx on public.client_credit_operations(caisse_session_id,mode_paiement,created_at desc) where nature='remboursement' and caisse_session_id is not null;
create unique index client_credit_operations_idempotency_uidx on public.client_credit_operations(pharmacie_id,idempotency_key) where idempotency_key is not null;
create table public.naxa_responsable_credit_limits(
 id uuid primary key default gen_random_uuid(),
 profile_id uuid not null references public.profiles(id) on delete cascade,
 pharmacie_id uuid not null references public.pharmacies(id) on delete cascade,
 plafond_fcfa bigint not null check(plafond_fcfa>=0),
 actif boolean not null default true,
 created_by uuid not null references public.profiles(id),
 updated_by uuid not null references public.profiles(id),
 created_at timestamptz not null default now(),updated_at timestamptz not null default now(),
 unique(profile_id,pharmacie_id));
alter table public.naxa_responsable_credit_limits enable row level security;
revoke all on public.naxa_responsable_credit_limits from public,anon,authenticated;
grant select on public.naxa_responsable_credit_limits to authenticated;
create policy naxa_responsable_credit_limits_read on public.naxa_responsable_credit_limits for select to authenticated using (profile_id=(select auth.uid()) or public.is_admin() or public.can_access_pharmacy(pharmacie_id));
alter table public.tresorerie_comptes add column canal_paiement text check(canal_paiement is null or canal_paiement in ('especes','orange_money','mtn_momo'));
alter table public.tresorerie_mouvements add column canal_paiement text check(canal_paiement is null or canal_paiement in ('especes','orange_money','mtn_momo')), add column origine text check(origine is null or origine in ('comptoir','marketplace','livraison','admin'));
alter table public.tresorerie_mouvements drop constraint tresorerie_mouvements_source_type_check, add constraint tresorerie_mouvements_source_type_check check(source_type in ('depense','vente','ajustement','transfert','credit_remboursement'));
create unique index tresorerie_comptes_pharmacie_canal_actif_uidx on public.tresorerie_comptes(pharmacie_id,canal_paiement) where actif and canal_paiement is not null;
create unique index tresorerie_mouvements_credit_refund_source_uidx on public.tresorerie_mouvements(source_type,source_id) where source_type='credit_remboursement' and source_id is not null;
create index tresorerie_mouvements_pharmacie_canal_date_idx on public.tresorerie_mouvements(pharmacie_id,canal_paiement,date_operation desc);
create or replace function private.is_admin() returns boolean language sql stable security definer set search_path='' as $function$
select exists(select 1 from public.profiles p where p.id=auth.uid() and p.actif is true and private.naxa_business_function_legacy_internal(p.id)='admin')
$function$;
CREATE OR REPLACE FUNCTION private.naxa_date_cameroun()
 RETURNS date
 LANGUAGE sql
 STABLE
 SET search_path TO ''
AS $function$
  select (now() at time zone 'Africa/Douala')::date;
$function$;
revoke all on function private.naxa_date_cameroun() from public,anon,authenticated,service_role;

CREATE OR REPLACE FUNCTION private.marketplace_stock_last_quantity_update(p_pharmacie uuid, p_produit uuid)
 RETURNS timestamp with time zone
 LANGUAGE sql
 STABLE SECURITY DEFINER
 SET search_path TO ''
AS $function$
  select case
    -- Dès qu'un historique existe, seules les dates des événements physiques
    -- sont recevables. updated_at peut être rafraîchi par stocks_touch lors
    -- d'une modification de prix ou d'autres métadonnées.
    when exists (
      select 1
      from public.stock_manager_movement_journal j
      where j.pharmacie_id = p_pharmacie
        and j.produit_id = p_produit
        and j.source_table in ('stocks', 'stocks_lots')
    ) then (
      select max(j.occurred_at)
      from public.stock_manager_movement_journal j
      where j.pharmacie_id = p_pharmacie
        and j.produit_id = p_produit
        and j.source_table in ('stocks', 'stocks_lots')
        and j.event_type in ('creation', 'quantite', 'suppression')
    )
    -- Compatibilité uniquement pour les anciennes références non journalisées.
    else (
      select s.updated_at
      from public.stocks s
      where s.pharmacie_id = p_pharmacie
        and s.produit_id = p_produit
    )
  end
$function$;
revoke all on function private.marketplace_stock_last_quantity_update(uuid,uuid) from public,anon,authenticated,service_role;

CREATE OR REPLACE FUNCTION private.marketplace_offre_stock_disponible_guarded(p_pharmacie uuid, p_produit uuid)
 RETURNS TABLE(prix integer, quantite integer)
 LANGUAGE plpgsql
 STABLE SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare
  v_stock public.stocks%rowtype;
  v_has_lots boolean;
  v_disponible integer;
  v_reserve integer;
  v_last_stock_update timestamptz;
  v_today date:=private.naxa_date_cameroun();
begin
  if p_pharmacie is null or p_produit is null then return; end if;

  select s.* into v_stock
  from public.stocks s
  join public.pharmacies ph on ph.id=s.pharmacie_id
  where s.pharmacie_id=p_pharmacie and s.produit_id=p_produit
    and ph.actif is true and ph.visible_recherche is true
    and ph.est_demo is false and ph.archivee_le is null;

  if not found then return; end if;

  v_last_stock_update:=private.marketplace_stock_last_quantity_update(p_pharmacie,p_produit);
  if v_last_stock_update is null or v_last_stock_update<now()-interval '48 hours' then return; end if;

  select exists(select 1 from public.stocks_lots l
    where l.pharmacie_id=p_pharmacie and l.produit_id=p_produit)
    into v_has_lots;

  if v_has_lots then
    select coalesce(sum(l.quantite),0)::integer into v_disponible
    from public.stocks_lots l
    where l.pharmacie_id=p_pharmacie and l.produit_id=p_produit
      and coalesce(l.bloque,false)=false
      and l.date_peremption>=v_today;
  else
    v_disponible:=case
      when v_stock.date_peremption is null or v_stock.date_peremption>=v_today
        then greatest(coalesce(v_stock.quantite,0),0)
      else 0
    end;
  end if;

  select coalesce(sum(ri.quantite),0)::integer into v_reserve
  from public.reservation_items ri
  join public.reservations r on r.id=ri.reservation_id
  where r.pharmacie_id=p_pharmacie and ri.produit_id=p_produit
    and r.mode in ('reservation','commande')
    and r.statut in ('en_attente','confirmee')
    and r.expires_at>now() and r.consumed_at is null
    and coalesce(r.stock_restored,false)=false
    and coalesce(r.stock_decremented,false)=false;

  return query select v_stock.prix,greatest(coalesce(v_disponible,0)-coalesce(v_reserve,0),0);
end;
$function$;
revoke all on function private.marketplace_offre_stock_disponible_guarded(uuid,uuid) from public,anon,authenticated,service_role;

CREATE OR REPLACE FUNCTION public.client_credit_marketplace_soumettre(p_pharmacie uuid, p_items jsonb, p_telephone text, p_date_remboursement date, p_justificatif_path text)
 RETURNS uuid
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare
  v_user uuid:=auth.uid();
  v_credit public.client_credits%rowtype;
  v_item jsonb;
  v_produit uuid;
  v_q integer;
  v_prix integer;
  v_disponible integer;
  v_total bigint:=0;
  v_id uuid;
  v_phone text;
  v_mime text;
begin
  if v_user is null then raise exception 'Connexion requise'; end if;
  if not exists(select 1 from public.profiles p where p.id=v_user and p.actif and p.role::text='client') then
    raise exception 'Cette opération est réservée à un compte client actif'; end if;
  if p_pharmacie is null or not exists(select 1 from public.pharmacies p where p.id=p_pharmacie and p.actif) then
    raise exception 'Pharmacie indisponible'; end if;
  if p_telephone is null or length(trim(p_telephone)) not between 8 and 24
     or trim(p_telephone) !~ '^[+0-9][0-9 ()-]{7,23}$' then raise exception 'Numéro de téléphone invalide'; end if;
  if p_date_remboursement is null or p_date_remboursement<=current_date then
    raise exception 'La date prévue de remboursement doit être future'; end if;
  if p_justificatif_path is null
     or (storage.foldername(p_justificatif_path))[1] is distinct from v_user::text
     or length(p_justificatif_path)>500 then raise exception 'Justificatif invalide'; end if;
  select o.metadata->>'mimetype' into v_mime from storage.objects o
  where o.bucket_id='credit-marketplace-justificatifs' and o.name=p_justificatif_path;
  if not found or v_mime is null or v_mime not in ('application/pdf','image/jpeg','image/png','image/webp') then
    raise exception 'Justificatif absent ou format non autorisé'; end if;
  if p_items is null or jsonb_typeof(p_items) is distinct from 'array'
     or jsonb_array_length(p_items)<1 or jsonb_array_length(p_items)>10 then raise exception 'Panier invalide'; end if;
  if exists(select 1 from (select value->>'produit_id' pid,count(*) n
    from jsonb_array_elements(p_items) group by value->>'produit_id') d where d.n>1) then
    raise exception 'Produit dupliqué dans le panier'; end if;

  perform 1 from public.profiles where id=v_user for update;
  if not found then raise exception 'Profil client introuvable'; end if;
  select * into v_credit from public.client_credits
  where client_id=v_user and pharmacie_id=p_pharmacie and actif for update;
  if not found then raise exception 'Crédit client non activé pour cette pharmacie'; end if;
  if exists(select 1 from public.client_credits c where c.client_id=v_user and c.actif and c.solde>0) then
    raise exception 'Un crédit est déjà actif : remboursement requis avant une nouvelle demande'; end if;
  if exists(select 1 from public.client_credit_requests q where q.client_id=v_user
    and q.statut in ('en_attente','approuvee') and q.consumed_at is null) then
    raise exception 'Une demande de crédit est déjà en cours'; end if;

  for v_item in select value from jsonb_array_elements(p_items) order by value->>'produit_id'
  loop
    if coalesce(v_item->>'produit_id','') !~* '^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$' then
      raise exception 'Référence produit invalide'; end if;
    v_produit:=(v_item->>'produit_id')::uuid;
    v_q:=coalesce((v_item->>'quantite')::integer,1);
    if v_q<1 or v_q>10 then raise exception 'Quantité invalide'; end if;
    select o.prix,o.quantite into v_prix,v_disponible
    from private.marketplace_offre_stock_disponible_guarded(p_pharmacie,v_produit) o;
    if not found or v_disponible<v_q then raise exception 'Stock Marketplace insuffisant pour le produit %',v_produit; end if;
    v_total:=v_total+v_prix::bigint*v_q;
  end loop;
  if v_total<=0 or v_total>2147483647 then raise exception 'Montant de demande invalide'; end if;
  v_phone:=regexp_replace(trim(p_telephone),'[[:space:]()-]','','g');
  insert into public.client_credit_requests(
    credit_id,pharmacie_id,client_id,montant,statut,requested_by,origine,
    telephone_demande,date_remboursement,justificatif_path,panier_items
  ) values(
    v_credit.id,p_pharmacie,v_user,v_total::integer,'en_attente',v_user,'marketplace',
    v_phone,p_date_remboursement,p_justificatif_path,
    (select jsonb_agg(jsonb_build_object('produit_id',(value->>'produit_id')::uuid,
      'quantite',coalesce((value->>'quantite')::integer,1)) order by value->>'produit_id')
     from jsonb_array_elements(p_items))
  ) returning id into v_id;
  return v_id;
end;
$function$;
revoke all on function public.client_credit_marketplace_soumettre(uuid,jsonb,text,date,text) from public,anon,authenticated,service_role;
grant execute on function public.client_credit_marketplace_soumettre(uuid,jsonb,text,date,text) to authenticated,service_role;

CREATE OR REPLACE FUNCTION public.naxa_can_approve_client_credit(p_pharmacie uuid, p_montant integer)
 RETURNS boolean
 LANGUAGE plpgsql
 STABLE SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare v_function text;
begin
  if auth.uid() is null or p_pharmacie is null or p_montant is null or p_montant<=0 then return false; end if;
  if public.is_admin() then return true; end if;
  v_function:=private.naxa_business_function_legacy_internal(auth.uid());
  if v_function='promoteur' then
    return private.naxa_actor_can_approve_marketplace_credit(p_pharmacie);
  end if;
  if v_function<>'responsable'
     or not private.naxa_actor_can_approve_marketplace_credit(p_pharmacie) then
    return false;
  end if;
  return exists (
    select 1 from public.naxa_responsable_credit_limits l
    where l.profile_id=auth.uid() and l.pharmacie_id=p_pharmacie
      and l.actif and l.plafond_fcfa>=p_montant::bigint
  );
end
$function$;
revoke all on function public.naxa_can_approve_client_credit(uuid,integer) from public,anon,authenticated,service_role;
grant execute on function public.naxa_can_approve_client_credit(uuid,integer) to authenticated,service_role;

CREATE OR REPLACE FUNCTION public.naxa_responsable_credit_limit_configurer(p_responsable uuid, p_pharmacie uuid, p_plafond_fcfa bigint)
 RETURNS uuid
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare v_id uuid;
begin
  if auth.uid() is null then raise exception 'Connexion requise'; end if;
  if p_responsable is null or p_pharmacie is null or p_plafond_fcfa is null or p_plafond_fcfa<0 then
    raise exception 'Responsable, pharmacie et plafond valide requis';
  end if;
  if public.is_admin() is not true and not exists (
    select 1 from public.profiles promoter
    where promoter.id=auth.uid()
      and promoter.actif and promoter.role::text='promoteur' and promoter.niveau_interne=1
      and private.naxa_promoteur_valide(promoter.id)
      and exists (
        select 1 from public.promoteur_pharmacies pp
        where pp.promoteur_id=promoter.id and pp.pharmacie_id=p_pharmacie and pp.actif
      )
  ) then
    raise exception 'Seul le Promoteur propriétaire du réseau ou NAXA peut fixer ce plafond';
  end if;
  if not exists (
    select 1 from public.profiles r
    where r.id=p_responsable and r.actif
      and r.role::text='pharmacie' and r.fonction_interne='responsable' and r.niveau_interne=2
  ) then raise exception 'Le compte cible n’est pas un Responsable actif'; end if;
  if not exists (
    select 1 from public.naxa_professional_assignments a
    where a.profile_id=p_responsable and a.pharmacie_id=p_pharmacie
      and a.fonction='responsable' and a.statut='active'
      and a.commence_at<=now()
      and (a.expire_at is null or a.expire_at>now())
  ) then
    raise exception 'Le Responsable ne possède pas d’affectation active pour cette pharmacie';
  end if;
  insert into public.naxa_responsable_credit_limits(
    profile_id,pharmacie_id,plafond_fcfa,actif,created_by,updated_by
  ) values(p_responsable,p_pharmacie,p_plafond_fcfa,true,auth.uid(),auth.uid())
  on conflict(profile_id,pharmacie_id) do update
    set plafond_fcfa=excluded.plafond_fcfa,actif=true,updated_by=auth.uid(),updated_at=now()
  returning id into v_id;
  return v_id;
end
$function$;
revoke all on function public.naxa_responsable_credit_limit_configurer(uuid,uuid,bigint) from public,anon,authenticated,service_role;
grant execute on function public.naxa_responsable_credit_limit_configurer(uuid,uuid,bigint) to authenticated,service_role;

CREATE OR REPLACE FUNCTION public.caisse_credit_tresorerie_comptes_lister(p_pharmacie uuid)
 RETURNS TABLE(account_id uuid, nom text, compte_type tresorerie_compte_type, canal_paiement text)
 LANGUAGE plpgsql
 STABLE SECURITY DEFINER
 SET search_path TO ''
AS $function$
begin
  if auth.uid() is null then raise exception 'Connexion requise'; end if;
  if p_pharmacie is null or not (public.is_admin() or public.naxa_caisse_actor_for_pharmacy(p_pharmacie)) then
    raise exception 'Lecture des comptes de trésorerie refusée pour cette pharmacie';
  end if;
  return query
  select c.id,c.nom,c.type,c.canal_paiement
  from public.tresorerie_comptes c
  where c.pharmacie_id=p_pharmacie and c.actif
  order by c.type,c.nom;
end;
$function$;
revoke all on function public.caisse_credit_tresorerie_comptes_lister(uuid) from public,anon,authenticated,service_role;
grant execute on function public.caisse_credit_tresorerie_comptes_lister(uuid) to authenticated,service_role;

CREATE OR REPLACE FUNCTION public.caisse_credit_tresorerie_canal_configurer(p_pharmacie uuid, p_canal text, p_compte uuid)
 RETURNS void
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare
  v_type public.tresorerie_compte_type;
begin
  if auth.uid() is null then raise exception 'Connexion requise'; end if;
  if p_pharmacie is null
     or not (public.is_admin() or public.naxa_caisse_actor_for_pharmacy(p_pharmacie)) then
    raise exception 'Configuration des comptes de trésorerie refusée pour cette pharmacie';
  end if;
  if p_canal not in ('especes','orange_money','mtn_momo') then
    raise exception 'Canal de paiement invalide';
  end if;

  if p_compte is null then
    update public.tresorerie_comptes
       set canal_paiement=null
     where pharmacie_id=p_pharmacie and canal_paiement=p_canal;
    return;
  end if;

  select c.type into v_type
    from public.tresorerie_comptes c
   where c.id=p_compte and c.pharmacie_id=p_pharmacie and c.actif
   for update;
  if not found then raise exception 'Compte actif introuvable dans cette pharmacie'; end if;

  if (p_canal='especes' and v_type <> 'especes'::public.tresorerie_compte_type)
     or (p_canal in ('orange_money','mtn_momo') and v_type <> 'mobile_money'::public.tresorerie_compte_type) then
    raise exception 'Type de compte incompatible avec le canal choisi';
  end if;

  update public.tresorerie_comptes
     set canal_paiement=null
   where pharmacie_id=p_pharmacie and canal_paiement=p_canal and id<>p_compte;

  update public.tresorerie_comptes
     set canal_paiement=p_canal
   where id=p_compte and pharmacie_id=p_pharmacie and actif;
end;
$function$;
revoke all on function public.caisse_credit_tresorerie_canal_configurer(uuid,text,uuid) from public,anon,authenticated,service_role;
grant execute on function public.caisse_credit_tresorerie_canal_configurer(uuid,text,uuid) to authenticated,service_role;

CREATE OR REPLACE FUNCTION public.caisse_credit_tresorerie_compte_creer(p_pharmacie uuid, p_canal text)
 RETURNS uuid
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare
  v_id uuid;
  v_type public.tresorerie_compte_type;
  v_nom text;
begin
  if auth.uid() is null then raise exception 'Connexion requise'; end if;
  if p_pharmacie is null or not (public.is_admin() or public.naxa_caisse_actor_for_pharmacy(p_pharmacie)) then
    raise exception 'Création du compte de trésorerie refusée pour cette pharmacie';
  end if;
  if p_canal not in ('especes','orange_money','mtn_momo') then
    raise exception 'Canal de paiement invalide';
  end if;

  perform pg_advisory_xact_lock(hashtextextended(p_pharmacie::text || ':caisse-treasury:' || p_canal,0));
  select c.id into v_id
  from public.tresorerie_comptes c
  where c.pharmacie_id=p_pharmacie and c.canal_paiement=p_canal and c.actif
  limit 1
  for update;
  if found then return v_id; end if;

  v_type := case when p_canal='especes'
    then 'especes'::public.tresorerie_compte_type
    else 'mobile_money'::public.tresorerie_compte_type end;
  v_nom := case p_canal
    when 'especes' then 'Caisse — Espèces'
    when 'orange_money' then 'Compte — Orange Money'
    else 'Compte — MTN MoMo' end;

  insert into public.tresorerie_comptes(
    pharmacie_id,nom,type,solde_initial,actif,created_by,canal_paiement
  ) values (
    p_pharmacie,v_nom,v_type,0,true,auth.uid(),p_canal
  ) returning id into v_id;
  return v_id;
end;
$function$;
revoke all on function public.caisse_credit_tresorerie_compte_creer(uuid,text) from public,anon,authenticated,service_role;
grant execute on function public.caisse_credit_tresorerie_compte_creer(uuid,text) to authenticated,service_role;

CREATE OR REPLACE FUNCTION public.vente_ajouter_paiement(p_vente uuid, p_mode mode_paiement_caisse, p_montant integer, p_reference text DEFAULT NULL::text)
 RETURNS uuid
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare
  v_vente public.ventes%rowtype;
  v_id uuid;
  v_deja integer;
begin
  if auth.uid() is null then raise exception 'Connexion requise'; end if;
  if p_montant is null or p_montant<=0 then raise exception 'Montant de paiement invalide'; end if;
  if p_mode in ('orange_money','mtn_momo','mobile_money') then
    raise exception 'Paiement électronique indisponible : aucune confirmation opérateur officielle n’est intégrée';
  end if;
  if p_mode='especes' then
    raise exception 'Le paiement espèces ne peut pas être fractionné ; utilisez vente_encaisser_finaliser';
  end if;

  select * into v_vente from public.ventes where id=p_vente for update;
  if not found or v_vente.statut<>'brouillon' then raise exception 'Vente introuvable ou déjà clôturée'; end if;
  if not (public.is_admin() or public.can_operate_pharmacy(v_vente.pharmacie_id)) then raise exception 'Vente hors périmètre'; end if;
  select coalesce(sum(montant),0) into v_deja from public.vente_paiements where vente_id=p_vente;
  if v_deja+p_montant>v_vente.total_net then raise exception 'Le paiement dépasse le total de la vente'; end if;

  insert into public.vente_paiements(
    vente_id,mode,montant,reference,created_by,montant_percu,monnaie_rendue
  )
  values(
    p_vente,p_mode,p_montant,nullif(trim(p_reference),''),auth.uid(),
    case when p_mode='credit' then p_montant else null end,
    0
  )
  returning id into v_id;
  return v_id;
end
$function$;
revoke all on function public.vente_ajouter_paiement(uuid,public.mode_paiement_caisse,integer,text) from public,anon,authenticated,service_role;
grant execute on function public.vente_ajouter_paiement(uuid,public.mode_paiement_caisse,integer,text) to authenticated,service_role;

CREATE OR REPLACE FUNCTION public.vente_credit_finaliser(p_vente uuid, p_reference text DEFAULT NULL::text)
 RETURNS TABLE(resultat text, demande_id uuid, operation_id uuid, numero_vente text, total integer)
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare
  v_vente public.ventes%rowtype;
  v_credit public.client_credits%rowtype;
  v_request public.client_credit_requests%rowtype;
  v_request_id uuid;
  v_operation_id uuid;
  v_balance bigint;
  v_session public.caisses_sessions%rowtype;
begin
  if auth.uid() is null then raise exception 'Connexion requise'; end if;
  if p_vente is null then raise exception 'Vente requise'; end if;
  select * into v_vente from public.ventes where id=p_vente for update;
  if not found or v_vente.statut<>'brouillon' then
    raise exception 'Vente introuvable ou déjà finalisée';
  end if;
  if v_vente.client_id is null then raise exception 'Associez un Client à cette vente avant de choisir le crédit'; end if;
  if v_vente.total_net<=0 or not exists(select 1 from public.vente_lignes vl where vl.vente_id=p_vente) then
    raise exception 'Vente vide ou montant invalide';
  end if;
  if not (public.is_admin() or public.naxa_caisse_actor_for_pharmacy(v_vente.pharmacie_id)) then
    raise exception 'Finalisation à crédit réservée à une Caisse autorisée de cette pharmacie';
  end if;
  if not exists (
    select 1 from public.pharmacies ph
    where ph.id=v_vente.pharmacie_id and ph.actif and ph.archivee_le is null
  ) then raise exception 'La pharmacie est inactive ou archivée'; end if;

  select cs.* into v_session
  from public.caisses_sessions cs
  join public.caisses c on c.id=cs.caisse_id
  where cs.id=v_vente.caisse_session_id and cs.statut='ouverte' and cs.cloture_at is null
    and c.actif and c.pharmacie_id=v_vente.pharmacie_id
    and (public.is_admin() or cs.ouvert_par=auth.uid())
  for update of cs;
  if not found then raise exception 'Session personnelle de caisse ouverte requise'; end if;
  if not exists(select 1 from public.vente_lignes vl where vl.vente_id=p_vente) then
    raise exception 'Vente vide';
  end if;
  if exists(select 1 from public.vente_paiements vp where vp.vente_id=p_vente) then
    raise exception 'Un paiement existe déjà pour cette vente';
  end if;

  select * into v_credit from public.client_credits c
  where c.client_id=v_vente.client_id and c.pharmacie_id=v_vente.pharmacie_id and c.actif
  for update;
  if not found then raise exception 'Aucun compte de crédit actif pour ce Client dans cette pharmacie'; end if;

  select * into v_request from public.client_credit_requests q
  where q.vente_id=p_vente
  order by q.created_at desc,q.id desc limit 1
  for update;

  if found then
    if v_request.statut='en_attente' then
      return query select 'decision_requise',v_request.id,null::uuid,v_vente.numero_vente,v_vente.total_net;
      return;
    end if;
    if v_request.statut='rejetee' then
      raise exception 'La demande de crédit de cette vente a été refusée ; le Client doit régler comptant ou une nouvelle vente doit être créée';
    end if;
    if v_request.statut<>'approuvee' or v_request.consumed_at is not null then
      raise exception 'La demande de crédit est déjà consommée ou dans un état non autorisé';
    end if;
    if v_request.montant<>v_vente.total_net then
      raise exception 'Le panier a changé depuis l’approbation ; le montant doit être réexaminé';
    end if;
  else
    if exists (
      select 1 from public.client_credit_requests q
      where q.client_id=v_vente.client_id and q.statut in ('en_attente','approuvee')
        and q.consumed_at is null
    ) then
      raise exception 'Une autre demande de crédit de ce Client est déjà en cours';
    end if;
    v_balance:=v_credit.solde::bigint+v_vente.total_net::bigint;
    if v_balance>v_credit.plafond then
      v_request_id:=public.client_credit_demander(p_vente,v_vente.total_net,'Achat à crédit au comptoir');
      return query select 'decision_requise',v_request_id,null::uuid,v_vente.numero_vente,v_vente.total_net;
      return;
    end if;
  end if;

  v_operation_id:=public.client_credit_enregistrer_vente(
    p_vente,v_vente.total_net,nullif(trim(p_reference),'')
  );
  if v_operation_id is null then raise exception 'Opération de crédit non créée'; end if;

  update public.client_credit_operations op
  set caisse_session_id=v_vente.caisse_session_id
  where op.id=v_operation_id and op.vente_id=p_vente and op.nature='credit';
  if not found then raise exception 'Opération de crédit non rattachée à la session de caisse'; end if;

  -- vente_ajouter_paiement inserts the exact credit amount/receipt fields.
  -- The POS payment guard intentionally rejects UPDATE; do not bypass it.
  if not exists (
    select 1 from public.vente_paiements vp
    where vp.vente_id=p_vente and vp.mode='credit'
      and vp.montant=v_vente.total_net
      and vp.montant_percu=v_vente.total_net
      and vp.monnaie_rendue=0
  ) then
    raise exception 'Paiement POS crédit absent ou incomplet';
  end if;

  update public.ventes v
  set statut='payee',mode_paiement='credit',paiement_ref=nullif(trim(p_reference),''),paid_at=now()
  where v.id=p_vente and v.statut='brouillon';
  if not found then raise exception 'La vente à crédit n’a pas pu être finalisée'; end if;

  return query select 'finalisee',v_request.id,v_operation_id,v_vente.numero_vente,v_vente.total_net;
end
$function$;
revoke all on function public.vente_credit_finaliser(uuid,text) from public,anon,authenticated,service_role;
grant execute on function public.vente_credit_finaliser(uuid,text) to authenticated,service_role;

CREATE OR REPLACE FUNCTION public.naxa_patient_credit_submit_once(p_pharmacie uuid, p_justificatif_path text, p_items jsonb DEFAULT NULL::jsonb, p_telephone text DEFAULT NULL::text, p_date_remboursement date DEFAULT NULL::date)
 RETURNS uuid
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare
  v_client uuid := auth.uid();
  v_row private.native_patient_credit_requests%rowtype;
  v_payload_digest text;
  v_result uuid;
begin
  if v_client is null or not exists (
    select 1 from public.profiles where id=v_client and role::text='client'
      and actif is true and age_verified is true
  ) or public.naxa_business_function() is distinct from 'client' then
    raise exception 'Compte client majeur vérifié requis' using errcode='42501';
  end if;
  if p_pharmacie is null or p_justificatif_path is null
    or split_part(p_justificatif_path,'/',1) <> v_client::text
    or split_part(p_justificatif_path,'/',2) !~ '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}[.](pdf|jpg|png|webp)$'
    or array_length(string_to_array(p_justificatif_path,'/'),1) <> 2 then
    raise exception 'Justificatif invalide' using errcode='22023';
  end if;

  insert into private.native_patient_credit_requests(client_id,proof_path,pharmacie_id)
  values(v_client,p_justificatif_path,p_pharmacie)
  on conflict(client_id,proof_path) do nothing;

  select * into strict v_row from private.native_patient_credit_requests
  where client_id=v_client and proof_path=p_justificatif_path for update;

  if v_row.pharmacie_id is distinct from p_pharmacie then
    raise exception 'Pharmacie différente' using errcode='22023';
  end if;

  -- Recovery serializes with submission. A null result retires this key;
  -- a late request cannot subsequently create a second credit.
  if p_items is null and p_telephone is null and p_date_remboursement is null then
    if v_row.result_id is not null then return v_row.result_id; end if;
    update private.native_patient_credit_requests set abandoned=true
      where client_id=v_client and proof_path=p_justificatif_path;
    return null;
  end if;

  if v_row.abandoned then raise exception 'Demande abandonnée' using errcode='22023'; end if;
  if jsonb_typeof(p_items) is distinct from 'array' or p_telephone is null or p_date_remboursement is null then
    raise exception 'Demande incomplète' using errcode='22023';
  end if;
  v_payload_digest := encode(sha256(convert_to(jsonb_build_object('items',p_items,'telephone',trim(p_telephone),'date',p_date_remboursement)::text,'UTF8')),'hex');
  if v_row.result_id is not null then
    if v_row.payload_digest is distinct from v_payload_digest then
      raise exception 'Contenu différent pour la même demande' using errcode='22023';
    end if;
    return v_row.result_id;
  end if;

  v_result := public.client_credit_marketplace_soumettre(
    p_pharmacie,p_items,p_telephone,p_date_remboursement,p_justificatif_path
  );
  if v_result is null then raise exception 'Demande sans référence'; end if;
  update private.native_patient_credit_requests set payload_digest=v_payload_digest,result_id=v_result
    where client_id=v_client and proof_path=p_justificatif_path;
  return v_result;
end;
$function$;
revoke all on function public.naxa_patient_credit_submit_once(uuid,text,jsonb,text,date) from public,anon,authenticated,service_role;
grant execute on function public.naxa_patient_credit_submit_once(uuid,text,jsonb,text,date) to authenticated,service_role;

CREATE OR REPLACE FUNCTION public.client_credit_rembourser(p_credit uuid, p_montant integer, p_reference text DEFAULT NULL::text, p_motif text DEFAULT NULL::text)
 RETURNS uuid
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
begin
  raise exception 'Contrat de remboursement obsolète : utilisez le moyen de paiement structuré; aucun mode ne peut être déduit du motif libre';
end;
$function$;
revoke all on function public.client_credit_rembourser(uuid,integer,text,text) from public,anon,authenticated,service_role;
grant execute on function public.client_credit_rembourser(uuid,integer,text,text) to service_role;

CREATE OR REPLACE FUNCTION public.client_credit_rembourser(p_credit uuid, p_montant integer, p_mode mode_paiement_caisse, p_reference text DEFAULT NULL::text, p_motif text DEFAULT NULL::text)
 RETURNS uuid
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare
  v_credit public.client_credits%rowtype;
  v_session uuid;
  v_op uuid;
begin
  if auth.uid() is null then raise exception 'Connexion requise'; end if;
  if p_montant is null or p_montant<=0 then raise exception 'Montant invalide'; end if;
  if p_mode is distinct from 'especes'::public.mode_paiement_caisse then
    raise exception 'Seuls les remboursements en espèces sont disponibles; les paiements électroniques ne sont pas confirmés par un opérateur';
  end if;

  select * into v_credit
  from public.client_credits
  where id=p_credit
  for update;
  if not found then raise exception 'Crédit introuvable'; end if;
  if not v_credit.actif then raise exception 'Crédit inactif'; end if;
  if p_montant>v_credit.solde then raise exception 'Remboursement supérieur au solde'; end if;
  if not public.can_operate_pharmacy(v_credit.pharmacie_id) and not public.is_admin() then
    raise exception 'Pharmacie hors périmètre';
  end if;

  select s.id into v_session
  from public.caisses_sessions s
  join public.caisses c on c.id=s.caisse_id
  where c.pharmacie_id=v_credit.pharmacie_id
    and c.actif
    and s.statut='ouverte'
    and s.cloture_at is null
    and s.ouvert_par=auth.uid()
  order by s.ouvert_at desc
  limit 1
  for update of s;
  if v_session is null then
    raise exception 'Ouvrez votre session de caisse dans cette pharmacie avant d’enregistrer un remboursement';
  end if;

  update public.client_credits
  set solde=solde-p_montant,updated_at=now()
  where id=v_credit.id;

  insert into public.client_credit_operations(
    credit_id,pharmacie_id,client_id,nature,montant,reference,motif,created_by,caisse_session_id,mode_paiement
  ) values(
    v_credit.id,v_credit.pharmacie_id,v_credit.client_id,'remboursement',p_montant,
    nullif(trim(p_reference),''),nullif(trim(p_motif),''),auth.uid(),v_session,p_mode
  ) returning id into v_op;

  return v_op;
end;
$function$;
revoke all on function public.client_credit_rembourser(uuid,integer,public.mode_paiement_caisse,text,text) from public,anon,authenticated,service_role;
grant execute on function public.client_credit_rembourser(uuid,integer,public.mode_paiement_caisse,text,text) to service_role;

CREATE OR REPLACE FUNCTION public.client_credit_rembourser(p_credit uuid, p_montant integer, p_mode mode_paiement_caisse, p_reference text, p_motif text, p_idempotency_key uuid, p_verification_beneficiaire boolean, p_verification_montant boolean, p_confirmation_client_vue boolean)
 RETURNS uuid
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare
  v_credit public.client_credits%rowtype;
  v_session uuid;
  v_compte uuid;
  v_type_compte public.tresorerie_compte_type;
  v_op uuid;
  v_existing public.client_credit_operations%rowtype;
  v_reference text;
  v_motif text;
begin
  if auth.uid() is null then raise exception 'Connexion requise'; end if;
  if p_credit is null or p_montant is null or p_montant<=0 then raise exception 'Montant ou compte crédit invalide'; end if;
  if p_idempotency_key is null then raise exception 'Clé idempotence obligatoire'; end if;
  if p_mode is null or p_mode not in ('especes'::public.mode_paiement_caisse,'orange_money'::public.mode_paiement_caisse,'mtn_momo'::public.mode_paiement_caisse) then
    raise exception 'Canal non pris en charge pour un remboursement de crédit';
  end if;

  select * into v_credit from public.client_credits where id=p_credit for update;
  if not found then raise exception 'Crédit introuvable'; end if;
  if not v_credit.actif then raise exception 'Crédit inactif'; end if;
  if not (public.is_admin() or public.naxa_caisse_actor_for_pharmacy(v_credit.pharmacie_id)) then raise exception 'Pharmacie hors périmètre Caisse'; end if;

  perform pg_advisory_xact_lock(hashtextextended(v_credit.pharmacie_id::text || ':' || p_idempotency_key::text,0));
  v_reference := nullif(trim(p_reference),'');
  v_motif := coalesce(nullif(trim(p_motif),''),'Remboursement de crédit reçu au comptoir');

  select * into v_existing from public.client_credit_operations o
  where o.pharmacie_id=v_credit.pharmacie_id and o.idempotency_key=p_idempotency_key for update;

  if found then
    if v_existing.nature <> 'remboursement' or v_existing.credit_id <> v_credit.id
       or v_existing.montant <> p_montant or v_existing.mode_paiement is distinct from p_mode
       or v_existing.reference is distinct from v_reference or v_existing.motif is distinct from v_motif
       or v_existing.created_by <> auth.uid()
       or coalesce(v_existing.verification_beneficiaire,false) <> coalesce(p_verification_beneficiaire,false)
       or coalesce(v_existing.verification_montant,false) <> coalesce(p_verification_montant,false)
       or coalesce(v_existing.confirmation_client_vue,false) <> coalesce(p_confirmation_client_vue,false) then
      raise exception 'Clé idempotence déjà utilisée avec des paramètres différents';
    end if;
    if not exists (select 1 from public.tresorerie_mouvements m
      where m.source_type='credit_remboursement' and m.source_id=v_existing.id
        and m.pharmacie_id=v_credit.pharmacie_id and m.canal_paiement=p_mode::text) then
      raise exception 'Intégrité incomplète : mouvement de trésorerie absent pour ce remboursement';
    end if;
    return v_existing.id;
  end if;

  if p_montant>v_credit.solde then raise exception 'Remboursement supérieur au solde disponible'; end if;
  if p_mode in ('orange_money'::public.mode_paiement_caisse,'mtn_momo'::public.mode_paiement_caisse) then
    if v_reference is null then raise exception 'Référence opérateur obligatoire pour un paiement mobile'; end if;
    if p_verification_beneficiaire is distinct from true or p_verification_montant is distinct from true
       or p_confirmation_client_vue is distinct from true then
      raise exception 'Confirmez visuellement le bénéficiaire, le montant et la confirmation du client avant validation';
    end if;
  end if;

  select c.id,c.type into v_compte,v_type_compte from public.tresorerie_comptes c
  where c.pharmacie_id=v_credit.pharmacie_id and c.canal_paiement=p_mode::text and c.actif for update;
  if v_compte is null then raise exception 'Aucun compte de trésorerie actif n’est configuré pour le canal %',p_mode::text; end if;
  if (p_mode='especes' and v_type_compte <> 'especes'::public.tresorerie_compte_type)
     or (p_mode in ('orange_money','mtn_momo') and v_type_compte <> 'mobile_money'::public.tresorerie_compte_type) then
    raise exception 'Le compte de trésorerie configuré ne correspond pas au canal';
  end if;

  select s.id into v_session from public.caisses_sessions s
  join public.caisses c on c.id=s.caisse_id
  where c.pharmacie_id=v_credit.pharmacie_id and c.actif and s.statut='ouverte'
    and s.cloture_at is null and s.ouvert_par=auth.uid()
  order by s.ouvert_at desc limit 1 for update of s;
  if v_session is null then raise exception 'Ouvrez votre session de caisse dans cette pharmacie avant d’enregistrer un remboursement'; end if;

  update public.client_credits set solde=solde-p_montant,updated_at=now() where id=v_credit.id;

  insert into public.client_credit_operations(
    credit_id,pharmacie_id,client_id,nature,montant,reference,motif,created_by,
    caisse_session_id,mode_paiement,idempotency_key,verification_beneficiaire,verification_montant,
    confirmation_client_vue,verification_effectuee_par,verification_effectuee_at
  ) values (
    v_credit.id,v_credit.pharmacie_id,v_credit.client_id,'remboursement',p_montant,
    v_reference,v_motif,auth.uid(),v_session,p_mode,p_idempotency_key,
    coalesce(p_verification_beneficiaire,false),coalesce(p_verification_montant,false),coalesce(p_confirmation_client_vue,false),
    case when p_mode in ('orange_money'::public.mode_paiement_caisse,'mtn_momo'::public.mode_paiement_caisse) then auth.uid() else null end,
    case when p_mode in ('orange_money'::public.mode_paiement_caisse,'mtn_momo'::public.mode_paiement_caisse) then clock_timestamp() else null end
  ) returning id into v_op;

  insert into public.tresorerie_mouvements(
    pharmacie_id,compte_id,nature,montant,libelle,reference,source_type,source_id,created_by,canal_paiement,origine
  ) values (
    v_credit.pharmacie_id,v_compte,'encaissement',p_montant,'Remboursement crédit client · ' || p_mode::text,
    v_reference,'credit_remboursement',v_op,auth.uid(),p_mode::text,'comptoir'
  );
  return v_op;
end;
$function$;
revoke all on function public.client_credit_rembourser(uuid,integer,public.mode_paiement_caisse,text,text,uuid,boolean,boolean,boolean) from public,anon,authenticated,service_role;
grant execute on function public.client_credit_rembourser(uuid,integer,public.mode_paiement_caisse,text,text,uuid,boolean,boolean,boolean) to authenticated,service_role;

CREATE OR REPLACE FUNCTION public.client_credit_demande_decider(p_demande uuid, p_approuver boolean)
 RETURNS void
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare
  r public.client_credit_requests%rowtype;
  c public.client_credits%rowtype;
  v_reservation uuid;
  v_total integer;
  v_item record;
  v_lot record;
  v_need integer;
  v_take integer;
  v_unallocated integer;
begin
  if auth.uid() is null then raise exception 'Connexion requise'; end if;

  select * into r
  from public.client_credit_requests
  where id = p_demande
  for update;

  if not found or r.statut <> 'en_attente' then
    raise exception 'Demande introuvable ou déjà traitée';
  end if;

  if r.origine in ('marketplace','caisse') then
    if public.naxa_can_approve_client_credit(r.pharmacie_id,r.montant) is not true then
      raise exception 'Décision réservée au Promoteur valide, au Responsable autorisé dans son plafond, ou à NAXA';
    end if;
  elsif public.is_admin() is not true then
    raise exception 'Origine de demande non autorisée';
  end if;

  if not p_approuver then
    update public.client_credit_requests
    set statut = 'rejetee', decided_by = auth.uid(), decided_at = now()
    where id = r.id;
    return;
  end if;

  if r.origine = 'marketplace' then
    if r.panier_items is null or r.reservation_id is not null then
      raise exception 'Panier de crédit absent ou demande déjà réservée';
    end if;

    select * into c
    from public.client_credits
    where id = r.credit_id
    for update;

    if not found or not c.actif or c.solde > 0 then
      raise exception 'Le crédit client a changé depuis la soumission';
    end if;

    if exists (
      select 1
      from public.client_credit_requests q
      where q.client_id = r.client_id
        and q.id <> r.id
        and q.statut in ('en_attente','approuvee')
        and q.consumed_at is null
    ) then
      raise exception 'Une autre demande de crédit est déjà active';
    end if;

    for v_item in select value from jsonb_array_elements(r.panier_items) loop
      if not exists(select 1 from private.marketplace_offre_stock_disponible_guarded(r.pharmacie_id,(v_item.value->>'produit_id')::uuid) o where o.quantite>=coalesce((v_item.value->>'quantite')::integer,1)) then
        raise exception 'Stock indisponible, périmé ou non actualisé';
      end if;
    end loop;
    v_reservation := private.reserve_stock(r.pharmacie_id, r.panier_items);

    select total into v_total
    from public.reservations
    where id = v_reservation
    for update;

    if v_total is distinct from r.montant then
      raise exception 'Le prix ou le total du panier a changé : la demande doit être réexaminée';
    end if;

    perform pg_catalog.set_config(
      'naxa.stock_motif',
      'Approbation crédit Marketplace ' || r.id::text,
      true
    );

    for v_item in
      select ri.produit_id, ri.quantite
      from public.reservation_items ri
      where ri.reservation_id = v_reservation
      order by ri.produit_id
    loop
      if exists (
        select 1
        from public.stocks_lots sl
        where sl.pharmacie_id = r.pharmacie_id
          and sl.produit_id = v_item.produit_id
      ) then
        -- Réserver d'abord les anciens holds non affectés avant d'attribuer
        -- aux lots physiques de cette nouvelle demande.
        select greatest(
          coalesce(sum(ri.quantite), 0) - coalesce((
            select sum(a.quantite)
            from public.reservation_item_lots a
            join public.reservations ar on ar.id = a.reservation_id
            where ar.pharmacie_id = r.pharmacie_id
              and ar.id <> v_reservation
              and a.produit_id = v_item.produit_id
              and a.restauree_at is null
              and ar.statut in ('en_attente','confirmee')
              and ar.expires_at > now()
              and ar.consumed_at is null
              and ar.stock_restored = false
              and ar.stock_decremented = false
          ), 0), 0)::integer
        into v_unallocated
        from public.reservation_items ri
        join public.reservations ar on ar.id = ri.reservation_id
        where ar.pharmacie_id = r.pharmacie_id
          and ar.id <> v_reservation
          and ri.produit_id = v_item.produit_id
          and ar.statut in ('en_attente','confirmee')
          and ar.expires_at > now()
          and ar.consumed_at is null
          and ar.stock_restored = false
          and ar.stock_decremented = false;

        v_need := v_item.quantite;

        for v_lot in
          select sl.id,
            greatest(sl.quantite - coalesce((
              select sum(a.quantite)::integer
              from public.reservation_item_lots a
              join public.reservations active_r on active_r.id = a.reservation_id
              where a.lot_id = sl.id
                and a.restauree_at is null
                and active_r.id <> v_reservation
                and active_r.statut in ('en_attente','confirmee')
                and active_r.expires_at > now()
                and active_r.consumed_at is null
                and active_r.stock_restored = false
                and active_r.stock_decremented = false
            ), 0), 0)::integer as disponible
          from public.stocks_lots sl
          where sl.pharmacie_id = r.pharmacie_id
            and sl.produit_id = v_item.produit_id
            and sl.quantite > 0
            and coalesce(sl.bloque, false) = false
            and sl.date_peremption is not null
            and sl.date_peremption >= current_date
          order by sl.date_peremption, sl.numero_lot, sl.id
          for update
        loop
          exit when v_need = 0;
          v_take := least(v_need, greatest(v_lot.disponible - v_unallocated, 0));
          v_unallocated := greatest(v_unallocated - v_lot.disponible, 0);

          if v_take > 0 then
            insert into public.reservation_item_lots(
              reservation_id, produit_id, lot_id, quantite
            ) values (
              v_reservation, v_item.produit_id, v_lot.id, v_take
            );

            update public.stocks_lots
            set quantite = quantite - v_take, updated_at = now()
            where id = v_lot.id
              and pharmacie_id = r.pharmacie_id
              and produit_id = v_item.produit_id
              and quantite >= v_take;

            if not found then
              raise exception 'Le lot FEFO a changé pendant l’approbation ; opération annulée';
            end if;

            v_need := v_need - v_take;
          end if;
        end loop;

        if v_need <> 0 then
          raise exception 'Lots FEFO disponibles insuffisants pour débiter le crédit';
        end if;
      end if;

      -- Après débit des lots, le trigger de cohérence contrôle l'égalité
      -- entre stock agrégé et somme des lots.
      update public.stocks
      set quantite = quantite - v_item.quantite,
          updated_at = now()
      where pharmacie_id = r.pharmacie_id
        and produit_id = v_item.produit_id
        and quantite >= v_item.quantite;

      if not found then
        raise exception 'Stock physique insuffisant au moment de l’approbation';
      end if;
    end loop;

    update public.reservations
    set client_id = r.client_id,
        credit_request_id = r.id,
        mode = 'reservation',
        statut = 'confirmee'::public.resa_statut,
        preparation_statut = 'non_commencee',
        stock_decremented = true,
        stock_restored = false
    where id = v_reservation;

    update public.client_credit_requests
    set statut = 'approuvee',
        decided_by = auth.uid(),
        decided_at = now(),
        reservation_id = v_reservation
    where id = r.id;

    return;
  end if;

  -- Conserver le parcours historique des demandes de dépassement issues de la caisse.
  select * into c
  from public.client_credits
  where id = r.credit_id
  for update;

  if not found then raise exception 'Crédit client introuvable'; end if;

  update public.client_credits set updated_at = now() where id = c.id;
  update public.client_credit_requests
  set statut = 'approuvee', decided_by = auth.uid(), decided_at = now()
  where id = r.id;
end
$function$;do $verify$ begin
 if not exists(select 1 from pg_class where oid='public.naxa_responsable_credit_limits'::regclass and relrowsecurity) or has_table_privilege('anon','public.naxa_responsable_credit_limits','SELECT') or has_table_privilege('authenticated','public.naxa_responsable_credit_limits','INSERT,UPDATE,DELETE') then raise exception 'Credit limits ACL mismatch'; end if;
 if public.naxa_can_approve_client_credit(null,0) is distinct from false then raise exception 'Approval fail closed'; end if;
 if public.is_admin() is distinct from false then raise exception 'Admin no-session fail closed'; end if;
 if has_function_privilege('authenticated','public.client_credit_rembourser(uuid,integer,text,text)','EXECUTE') or has_function_privilege('authenticated','public.client_credit_rembourser(uuid,integer,public.mode_paiement_caisse,text,text)','EXECUTE') then raise exception 'Legacy refund bypass'; end if;
 if has_function_privilege('anon','public.naxa_patient_credit_submit_once(uuid,text,jsonb,text,date)','EXECUTE') or not has_function_privilege('authenticated','public.naxa_patient_credit_submit_once(uuid,text,jsonb,text,date)','EXECUTE') then raise exception 'Native credit ACL mismatch'; end if;
end $verify$;
