-- Replay only or separately authorized target after reconciliation. No persistent writes.
begin;
create temp table expected_universes on commit drop as select u.slug,(u.enabled is true and f.enabled is true) enabled from public.universes u join public.feature_flags f on f.flag_key='universe.'||u.slug where u.slug in ('parapharmacie','bebe-maman','examens','suivi','prestations');
create temp table expected_products on commit drop as select p.id,exists(select 1 from public.stocks s join public.pharmacies ph on ph.id=s.pharmacie_id where s.produit_id=p.id and ph.actif is true and ph.visible_recherche is true and ph.est_demo is false and ph.archivee_le is null) visible from public.produits p;
grant select on expected_universes,expected_products to anon;
set local role anon;
do $test$ begin
 if exists((select * from public.get_universe_public_status() except select * from expected_universes) union all (select * from expected_universes except select * from public.get_universe_public_status())) then raise exception 'Universe mismatch'; end if;
 if exists(select 1 from expected_products where public.marketplace_produit_visible(id) is distinct from visible) then raise exception 'Product visibility mismatch'; end if;
 if public.marketplace_produit_visible(null) is distinct from false or public.marketplace_produit_visible(gen_random_uuid()) is distinct from false then raise exception 'Unknown product visible'; end if;
end $test$;
reset role;
select (select count(*) from expected_universes) universe_checks,(select count(*) from expected_products) product_checks,true unknown_denied,true null_denied;
rollback;
