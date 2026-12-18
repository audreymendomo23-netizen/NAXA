-- Qualifications only. These helpers are private to the reports candidate, not replacements for global production permissions.
begin;
create function private.naxa_reports_owner_clear_for_access(p_owner_id uuid)
returns boolean language plpgsql stable security definer set search_path='' as $gate$
declare active_suspension boolean;
begin
 if p_owner_id is null or to_regclass('public.promoteur_suspensions_disciplinaires') is null then return false; end if;
 execute 'select not exists(select 1 from public.promoteur_suspensions_disciplinaires) or exists(select 1 from public.promoteur_suspensions_disciplinaires where promoteur_id=$1 and statut=''active'')'
 into active_suspension using p_owner_id;
 return active_suspension is false;
end $gate$;

CREATE FUNCTION private.naxa_reports_partner_has_current_entitlement(p_partner_id uuid,p_universe text)
 RETURNS boolean
 LANGUAGE sql
 STABLE SECURITY DEFINER
 SET search_path TO ''
AS $function$
  select exists (
    select 1
    from public.admin_partner_dossiers d
    join public.partners pa on pa.id=d.partner_id and pa.status='active'
    join public.partner_universes pu on pu.partner_id=pa.id
      and pu.universe_slug=d.universe_slug and pu.enabled=true
    join public.profiles owner_profile on owner_profile.id=d.promoteur_id and owner_profile.actif=true
    join public.partner_subscriptions s on s.partner_id=d.partner_id and s.universe_slug=d.universe_slug
    where d.partner_id=p_partner_id and d.universe_slug=p_universe
      and d.dossier_status='validated'
      and private.naxa_reports_owner_clear_for_access(d.promoteur_id)
      and (
        (s.status='active' and s.first_confirmed_payment_at is not null and s.first_confirmed_payment_at<=now()
          and s.period_start<=(now() at time zone 'Africa/Douala')::date
          and s.due_date>=(now() at time zone 'Africa/Douala')::date)
        or (s.status in ('pending_payment','active') and s.first_confirmed_payment_at is null
          and s.legacy_access_until is not null
          and s.legacy_access_until>=(now() at time zone 'Africa/Douala')::date)
      )
  );
$function$;
CREATE FUNCTION private.naxa_reports_partner_business_function(p_profile uuid)
 RETURNS text
 LANGUAGE sql
 STABLE SECURITY DEFINER
 SET search_path TO ''
AS $function$
 select case when pa.partner_type='professionnel_domicile' then 'prestations' else ar.role_code end
 from public.naxa_profile_active_roles ar
 join public.profiles p on p.id=ar.profile_id and p.actif=true
 join public.partners pa on pa.id=ar.partner_id and pa.status='active'
 where ar.profile_id=p_profile and ar.partner_id is not null and ar.pharmacie_id is null
   and private.naxa_reports_partner_has_current_entitlement(pa.id,case when pa.partner_type='professionnel_domicile' then 'prestations' else 'parapharmacie' end)
   and (
     (pa.partner_type='parapharmacie'
      and ar.role_code<>'prestations'
      and exists(select 1 from public.naxa_professional_account_domains d
        where d.profile_id=p.id and d.domain_code='PARAPHARMACIE')
      and exists(select 1 from public.naxa_partner_architectures aa
        where aa.partner_id=pa.id and aa.active=true)
      and (
        (ar.role_code='promoteur' and exists(select 1 from public.partner_members pm
          where pm.partner_id=pa.id and pm.user_id=p.id and pm.member_role='owner'))
        or exists(select 1 from public.naxa_partner_professional_assignments a
          where a.profile_id=p.id and a.partner_id=pa.id and a.role_code=ar.role_code
            and a.statut='active' and a.commence_at<=now()
            and (a.expire_at is null or a.expire_at>now()))
      ))
     or
     (pa.partner_type='professionnel_domicile' and ar.role_code='prestations'
      and exists(select 1 from public.partner_universes pu
        where pu.partner_id=pa.id and pu.universe_slug='prestations' and pu.enabled=true)
      and exists(select 1 from public.partner_members pm
        where pm.partner_id=pa.id and pm.user_id=p.id
          and pm.member_role in ('owner','manager','operator')))
   )
 limit 1
$function$;
revoke all on function private.naxa_reports_owner_clear_for_access(uuid),
private.naxa_reports_partner_has_current_entitlement(uuid,text),
private.naxa_reports_partner_business_function(uuid) from public,anon,authenticated,service_role;
commit;
