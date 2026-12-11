-- Phase B candidate: install only after the Marketplace credit engine is reconciled.
-- Do not replay the already installed Phase A table DDL. No data migration.
begin;
set local lock_timeout='5s';
set local statement_timeout='30s';
do $guard$
begin
  if to_regclass('private.native_patient_credit_requests') is null
     or to_regprocedure('public.client_credit_marketplace_soumettre(uuid,jsonb,text,date,text)') is null
     or to_regprocedure('public.naxa_can_approve_client_credit(uuid,integer)') is null
     or to_regprocedure('public.vente_credit_finaliser(uuid,text)') is null
     or to_regprocedure('public.client_credit_rembourser(uuid,integer,mode_paiement_caisse,text,text,uuid,boolean,boolean,boolean)') is null then
    raise exception 'Phase B blocked: dependent credit engine not reconciled';
  end if;
  if to_regprocedure('public.naxa_patient_credit_submit_once(uuid,text,jsonb,text,date)') is not null then
    raise exception 'Phase B wrapper already exists; compare before applying';
  end if;
  if not exists(select 1 from pg_class where oid=to_regclass('private.native_patient_credit_requests') and relrowsecurity)
     or has_table_privilege('anon','private.native_patient_credit_requests','SELECT,INSERT,UPDATE,DELETE')
     or has_table_privilege('authenticated','private.native_patient_credit_requests','SELECT,INSERT,UPDATE,DELETE') then
    raise exception 'Phase B blocked: private idempotency security mismatch';
  end if;
end $guard$;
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

commit;
