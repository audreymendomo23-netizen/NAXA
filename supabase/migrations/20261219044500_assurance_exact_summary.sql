-- The exact same four assurance totals are used on Web and Android.
-- The existing dossier/link RLS remains in force: this function cannot elevate a session.
create or replace function public.assurance_resume_dossiers(p_network boolean, p_office uuid default null)
returns jsonb
language plpgsql
stable
security invoker
set search_path = ''
as $function$
declare
  v_user uuid := auth.uid();
  v_role text := public.naxa_business_function();
  v_office uuid;
  v_result jsonb;
begin
  if v_user is null or v_role is null or v_role not in ('promoteur','pharmacien','responsable','caisse','comptable') or p_network is null then
    raise exception 'Accès Assurance non autorisé' using errcode='42501';
  end if;

  if p_network then
    if v_role <> 'promoteur' or p_office is not null then
      raise exception 'Accès réseau Assurance non autorisé' using errcode='42501';
    end if;
  elsif v_role = 'promoteur' then
    v_office := p_office;
    if v_office is null or not exists (
      select 1 from public.promoteur_pharmacies l
      where l.promoteur_id = v_user and l.pharmacie_id = v_office and l.actif is true
    ) then
      raise exception 'Pharmacie hors réseau actif' using errcode='42501';
    end if;
  else
    v_office := public.naxa_active_role_pharmacy();
    if v_office is null or (p_office is not null and p_office <> v_office) then
      raise exception 'Pharmacie hors du poste actif' using errcode='42501';
    end if;
  end if;

  select jsonb_build_object(
    'dossiers', count(*)::text,
    'a_traiter', (count(*) filter (where d.statut in ('brouillon','soumis')))::text,
    'remboursements_fcfa', round(coalesce(sum(coalesce(d.montant_rembourse,0)) filter (where d.statut = 'accepte'),0),0)::text,
    'creances_fcfa', round(coalesce(sum(greatest(0,coalesce(d.montant_prise_en_charge,0)-coalesce(d.montant_rembourse,0))) filter (where d.statut = 'accepte'),0),0)::text
  ) into v_result
  from public.dossiers_assurance d
  where (not p_network and d.pharmacie_id = v_office)
     or (p_network and exists (
       select 1 from public.promoteur_pharmacies l
       where l.promoteur_id = v_user and l.actif is true and l.pharmacie_id = d.pharmacie_id
     ));
  return v_result;
end;
$function$;

revoke all on function public.assurance_resume_dossiers(boolean,uuid) from public, anon;
grant execute on function public.assurance_resume_dossiers(boolean,uuid) to authenticated;
