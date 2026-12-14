-- Les comptes professionnels modernes ont souvent role=client : l'affectation active est la source d'autorité.
create or replace function private.naxa_service_report_targets(p_pharmacie uuid,p_owner uuid)
returns setof uuid language sql stable security definer set search_path=''
as $$
 select p.id from public.profiles p where p.actif is true and (
   p.id=p_owner
   or (exists(select 1 from public.pharmacies ph where ph.id=p_pharmacie and ph.actif) and (
     (p.role::text='promoteur' and private.naxa_promoteur_valide(p.id)
       and exists(select 1 from public.promoteur_pharmacies pp
       where pp.promoteur_id=p.id and pp.pharmacie_id=p_pharmacie and pp.actif is true))
     or exists(select 1 from public.naxa_professional_assignments a
       where a.profile_id=p.id and a.pharmacie_id=p_pharmacie and a.role_code='responsable'
       and a.statut='active' and a.commence_at<=now() and (a.expire_at is null or a.expire_at>now()))
     or (p.role::text='pharmacie' and p.fonction_interne='responsable' and p.pharmacie_id=p_pharmacie
       and private.naxa_scope_allows(p.id,p_pharmacie,'PHARMACIE'))
   ))
 )
$$;
revoke all on function private.naxa_service_report_targets(uuid,uuid) from public,anon,authenticated;
