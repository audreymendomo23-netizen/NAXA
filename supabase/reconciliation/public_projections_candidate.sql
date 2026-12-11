-- Targeted recovery from qualified Replay. Production application requires explicit release authorization.
-- No data migration. Do not replace existing definitions silently.
begin;
set local lock_timeout='5s';
set local statement_timeout='30s';
do $guard$ begin
 if to_regprocedure('public.get_universe_public_status()') is not null or to_regprocedure('public.marketplace_produit_visible(uuid)') is not null then raise exception 'Public projection already exists: reconcile definition first'; end if;
 if (select count(*) from public.universes u join public.feature_flags f on f.flag_key='universe.'||u.slug where u.slug in ('parapharmacie','bebe-maman','examens','suivi','prestations'))<>5 then raise exception 'Universe configuration incomplete'; end if;
end $guard$;
CREATE OR REPLACE FUNCTION public.get_universe_public_status()
 RETURNS TABLE(slug text, enabled boolean)
 LANGUAGE sql
 STABLE SECURITY DEFINER
 SET search_path TO ''
AS $function$
  select u.slug, (u.enabled is true and f.enabled is true) as enabled
  from public.universes u
  join public.feature_flags f
    on f.flag_key = 'universe.' || u.slug
  where u.slug in ('parapharmacie','bebe-maman','examens','suivi','prestations')
  order by u.display_order, u.slug;
$function$;
revoke all on function public.get_universe_public_status() from public,anon,authenticated,service_role;
grant execute on function public.get_universe_public_status() to anon,authenticated,service_role;

CREATE OR REPLACE FUNCTION public.marketplace_produit_visible(p_produit uuid)
 RETURNS boolean
 LANGUAGE sql
 STABLE SECURITY DEFINER
 SET search_path TO ''
AS $function$
  select p_produit is not null and exists (
    select 1
    from public.stocks s
    join public.pharmacies ph on ph.id=s.pharmacie_id
    where s.produit_id=p_produit
      and ph.actif is true
      and ph.visible_recherche is true
      and ph.est_demo is false
      and ph.archivee_le is null
  );
$function$;
revoke all on function public.marketplace_produit_visible(uuid) from public,anon,authenticated,service_role;
grant execute on function public.marketplace_produit_visible(uuid) to anon,authenticated,service_role;

do $verify$ begin
 if (select count(*) from public.get_universe_public_status())<>5 or public.marketplace_produit_visible(null) is distinct from false or public.marketplace_produit_visible(gen_random_uuid()) is distinct from false then raise exception 'Public projection contract failed'; end if;
end $verify$;
commit;
