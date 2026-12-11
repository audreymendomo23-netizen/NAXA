-- One delivery request per quote. Recovery serializes with submission and
-- retires an unconsumed quote before the user starts another request.
create function public.naxa_patient_delivery_once(
  p_pharmacie uuid,
  p_devis uuid,
  p_items jsonb default null,
  p_adresse jsonb default null
) returns jsonb
language plpgsql
security definer
set search_path = ''
as $function$
declare
  v_client uuid := auth.uid();
  v_quote public.naxa_delivery_quotes%rowtype;
  v_order uuid;
  v_items jsonb;
  v_address jsonb;
  v_result jsonb;
  v_uuid_pattern constant text := '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$';
begin
  if v_client is null or not exists (
    select 1 from public.profiles
    where id = v_client and role = 'client' and actif is true and age_verified is true
  ) or public.naxa_business_function() is distinct from 'client' then
    raise exception 'Compte client majeur vérifié requis' using errcode = '42501';
  end if;
  if p_pharmacie is null or p_devis is null then
    raise exception 'Devis invalide' using errcode = '22023';
  end if;

  if not exists (
    select 1 from public.naxa_delivery_quotes
    where id = p_devis and client_id = v_client and pharmacie_id = p_pharmacie
  ) then
    raise exception 'Devis inconnu pour cette pharmacie' using errcode = '42501';
  end if;
  perform pg_advisory_xact_lock(hashtextextended('naxa-delivery:' || p_devis::text, 0));

  select id into v_order from public.reservations
  where delivery_quote_id = p_devis and client_id = v_client and pharmacie_id = p_pharmacie
    and mode = 'commande';
  if v_order is not null then
    return jsonb_build_object('id', v_order);
  end if;

  if p_items is null and p_adresse is null then
    update public.naxa_delivery_quotes
    set consomme_le = now()
    where id = p_devis and client_id = v_client and pharmacie_id = p_pharmacie and consomme_le is null;

    -- A request placed through the existing Web flow may have finished while
    -- the preceding UPDATE waited for its transaction.
    select id into v_order from public.reservations
    where delivery_quote_id = p_devis and client_id = v_client and pharmacie_id = p_pharmacie
      and mode = 'commande';
    return jsonb_build_object('id', v_order);
  end if;

  select * into strict v_quote from public.naxa_delivery_quotes
  where id = p_devis and client_id = v_client and pharmacie_id = p_pharmacie;
  if v_quote.consomme_le is not null or v_quote.expire_le <= now() then
    raise exception 'Devis expiré ou déjà utilisé' using errcode = '22023';
  end if;
  if jsonb_typeof(p_items) is distinct from 'array' or jsonb_typeof(p_adresse) is distinct from 'object' then
    raise exception 'Demande de livraison invalide' using errcode = '22023';
  end if;
  if jsonb_array_length(p_items) not between 1 and 10 then
    raise exception 'Panier invalide' using errcode = '22023';
  end if;
  if exists (
    select 1 from jsonb_array_elements(p_items) as items(item)
    where jsonb_typeof(item) is distinct from 'object'
      or coalesce(item->>'produit_id', '') !~* v_uuid_pattern
      or jsonb_typeof(item->'quantite') is distinct from 'number'
      or coalesce(item->>'quantite', '') !~ '^([1-9]|10)$'
  ) or (select count(distinct lower(item->>'produit_id'))
        from jsonb_array_elements(p_items) as items(item)) <> jsonb_array_length(p_items) then
    raise exception 'Article ou quantité invalide' using errcode = '22023';
  end if;
  select jsonb_agg(
    jsonb_build_object('produit_id', lower(item->>'produit_id'), 'quantite', (item->>'quantite')::integer, 'mode', 'commande')
    order by lower(item->>'produit_id')
  ) into v_items from jsonb_array_elements(p_items) as items(item);
  v_address := jsonb_build_object(
    'ville', p_adresse->>'ville', 'quartier', p_adresse->>'quartier',
    'rue', p_adresse->>'rue', 'repere', p_adresse->>'repere', 'telephone', p_adresse->>'telephone',
    'latitude', v_quote.latitude_client, 'longitude', v_quote.longitude_client, 'delivery_quote_id', p_devis
  );
  v_result := public.creer_transactions_client(p_pharmacie, v_items, null, v_address);
  if jsonb_typeof(v_result) is distinct from 'array' then
    raise exception 'Demande sans référence';
  end if;
  if jsonb_array_length(v_result) <> 1
    or coalesce(v_result->0->>'id', '') !~* v_uuid_pattern
    or v_result->0->>'mode' is distinct from 'commande' then
    raise exception 'Résultat de livraison invalide';
  end if;
  v_order := (v_result->0->>'id')::uuid;
  if not exists (
    select 1 from public.reservations
    where id = v_order and delivery_quote_id = p_devis and client_id = v_client and pharmacie_id = p_pharmacie
  ) then
    raise exception 'Le devis a changé. Calculez un nouveau devis.' using errcode = '22023';
  end if;
  return jsonb_build_object('id', v_order);
end;
$function$;

revoke all on function public.naxa_patient_delivery_once(uuid, uuid, jsonb, jsonb) from public, anon, authenticated;
grant execute on function public.naxa_patient_delivery_once(uuid, uuid, jsonb, jsonb) to authenticated;
