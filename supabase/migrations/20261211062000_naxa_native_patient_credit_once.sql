-- Native Patient credit: preserve the existing Marketplace decision and stock engine.
-- A request is identified by the exact private proof path, not by mutable cart state.
create table private.native_patient_credit_requests (
  client_id uuid not null references auth.users(id) on delete cascade,
  proof_path text not null,
  pharmacie_id uuid not null,
  payload_digest text,
  result_id uuid,
  abandoned boolean not null default false,
  created_at timestamptz not null default now(),
  primary key (client_id, proof_path),
  check (not abandoned or result_id is null)
);
alter table private.native_patient_credit_requests enable row level security;
revoke all on private.native_patient_credit_requests from public, anon, authenticated;

create function public.naxa_patient_credit_submit_once(
  p_pharmacie uuid, p_justificatif_path text,
  p_items jsonb default null, p_telephone text default null,
  p_date_remboursement date default null
) returns uuid
language plpgsql security definer set search_path = ''
as $function$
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
revoke all on function public.naxa_patient_credit_submit_once(uuid,text,jsonb,text,date) from public,anon,authenticated;
grant execute on function public.naxa_patient_credit_submit_once(uuid,text,jsonb,text,date) to authenticated;
