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

