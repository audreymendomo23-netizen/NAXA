-- NAXA+ Android : réservation Patient avec reprise exacte d'une demande.
-- Le moteur transactionnel existant reste la seule voie de création du hold.
create table private.native_patient_reservation_requests (
  client_id uuid not null references auth.users(id) on delete cascade,
  request_id uuid not null,
  payload jsonb not null,
  result jsonb,
  created_at timestamptz not null default now(),
  primary key (client_id, request_id)
);

revoke all on table private.native_patient_reservation_requests from public, anon, authenticated;

create function public.naxa_patient_reserve_once(
  p_request_id uuid,
  p_pharmacie uuid,
  p_items jsonb
)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_client uuid := auth.uid();
  v_items jsonb;
  v_payload jsonb;
  v_stored_payload jsonb;
  v_result jsonb;
begin
  if v_client is null or not exists (
    select 1 from public.profiles
    where id = v_client and role = 'client' and actif is true and age_verified is true
  ) or public.naxa_business_function() is distinct from 'client' then
    raise exception 'Compte client majeur vérifié requis' using errcode = '42501';
  end if;

  if p_request_id is null or p_pharmacie is null or jsonb_typeof(p_items) is distinct from 'array' then
    raise exception 'Demande de réservation invalide' using errcode = '22023';
  end if;
  if jsonb_array_length(p_items) not between 1 and 10 then
    raise exception 'Panier invalide' using errcode = '22023';
  end if;

  if exists (
    select 1 from jsonb_array_elements(p_items) as items(item)
    where jsonb_typeof(item) is distinct from 'object'
      or coalesce(item->>'produit_id', '') !~* '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
      or jsonb_typeof(item->'quantite') is distinct from 'number'
      or coalesce(item->>'quantite', '') !~ '^([1-9]|10)$'
  ) then
    raise exception 'Article ou quantité invalide' using errcode = '22023';
  end if;

  if (select count(distinct lower(item->>'produit_id')) from jsonb_array_elements(p_items) as items(item))
      <> jsonb_array_length(p_items) then
    raise exception 'Un produit ne peut apparaître qu’une fois' using errcode = '22023';
  end if;

  select jsonb_agg(
    jsonb_build_object('produit_id', lower(item->>'produit_id'), 'quantite', (item->>'quantite')::integer, 'mode', 'reservation')
    order by lower(item->>'produit_id')
  ) into v_items
  from jsonb_array_elements(p_items) as items(item);

  v_payload := jsonb_build_object('pharmacie', p_pharmacie, 'articles', v_items);

  insert into private.native_patient_reservation_requests (client_id, request_id, payload)
  values (v_client, p_request_id, v_payload)
  on conflict (client_id, request_id) do nothing;

  select payload, result into strict v_stored_payload, v_result
  from private.native_patient_reservation_requests
  where client_id = v_client and request_id = p_request_id
  for update;

  if v_stored_payload is distinct from v_payload then
    raise exception 'Cette demande existe avec des articles différents' using errcode = '22023';
  end if;
  if v_result is not null then
    return v_result;
  end if;

  v_result := public.creer_transactions_client(p_pharmacie, v_items, 'a_convenir', '{}'::jsonb);
  if jsonb_typeof(v_result) is distinct from 'array' then
    raise exception 'Réservation sans référence';
  end if;
  if jsonb_array_length(v_result) <> 1
    or coalesce(v_result->0->>'id', '') !~* '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
    or coalesce(v_result->0->>'mode', '') <> 'reservation' then
    raise exception 'Résultat de réservation invalide';
  end if;

  v_result := jsonb_build_object('id', v_result->0->>'id', 'expires_at', v_result->0->>'expires_at');
  update private.native_patient_reservation_requests set result = v_result
  where client_id = v_client and request_id = p_request_id;
  return v_result;
end;
$$;

revoke all on function public.naxa_patient_reserve_once(uuid, uuid, jsonb) from public, anon, authenticated;
grant execute on function public.naxa_patient_reserve_once(uuid, uuid, jsonb) to authenticated;
