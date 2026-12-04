-- Laboratory B2 only: PostgreSQL 17, disposable database, no real data/credentials.
-- Actual inventory RPC migration 234 + exact two role-anchor replacements of 298.
-- Dependency tables and auth/scope helpers below are deliberately synthetic.
-- This is NOT full Supabase replay, RLS, or production certification.
\set ON_ERROR_STOP on
create role anon nologin;
create role authenticated nologin;
create schema auth;
create table auth.users(id uuid primary key);
create function auth.uid() returns uuid language sql stable as $$ select nullif(current_setting('b2.fixture_actor',true),'')::uuid $$;
create type public.inventaire_type as enum ('complet','cible');
create type public.inventaire_statut as enum ('brouillon','en_cours','cloture','annule');
create table public.profiles(id uuid primary key references auth.users,role text,fonction_interne text,actif boolean not null);
create table public.pharmacies(id uuid primary key);
create table public.produits(id uuid primary key);
create table public.stocks(pharmacie_id uuid references pharmacies,produit_id uuid references produits,quantite integer not null check(quantite>=0),primary key(pharmacie_id,produit_id));
create table public.stocks_couts(pharmacie_id uuid,produit_id uuid,cout_unitaire integer not null check(cout_unitaire>=0),primary key(pharmacie_id,produit_id));
create table public.stocks_lots(id uuid primary key,pharmacie_id uuid,produit_id uuid,quantite integer not null check(quantite>=0),updated_at timestamptz default now());
create table public.inventaires(id uuid primary key default gen_random_uuid(),pharmacie_id uuid references pharmacies,type inventaire_type not null,statut inventaire_statut not null,reference text,started_at timestamptz,created_by uuid references auth.users,closed_at timestamptz,closed_by uuid references auth.users,updated_at timestamptz default now(),unique(pharmacie_id,reference));
create table public.inventaire_lignes(id uuid primary key default gen_random_uuid(),inventaire_id uuid references inventaires,produit_id uuid references produits,lot_id uuid references stocks_lots,quantite_theorique integer not null,quantite_comptee integer,cout_unitaire integer not null default 0 check(cout_unitaire>=0),valeur_theorique integer generated always as (quantite_theorique*cout_unitaire) stored,valeur_comptee integer generated always as (coalesce(quantite_comptee,0)*cout_unitaire) stored,unique(inventaire_id,produit_id,lot_id));
create function public.naxa_scope_allows(u uuid,p uuid,s text) returns boolean language sql stable as $$ select coalesce(u='00000000-0000-0000-0000-000000000001'::uuid and p='00000000-0000-0000-0000-000000000011'::uuid and s='PHARMACIE',false) $$;
create function public.naxa_has_active_professional_assignment(u uuid,p uuid,f text) returns boolean language sql stable as $$ select public.naxa_scope_allows(u,p,'PHARMACIE') and f='gestionnaire_stock' $$;
create function public.naxa_has_privilege(v text,p uuid,s text) returns boolean language sql stable as $$ select false $$;
create function public.is_admin() returns boolean language sql stable as $$ select false $$;
create function public.naxa_business_function(u uuid) returns text language sql stable as $$ select case when u='00000000-0000-0000-0000-000000000001'::uuid then 'gestionnaire_stock' else 'client' end $$;
\ir ../../supabase/migration_234_assignment_inventory_transaction_guards.sql
-- Reproduce the exact relevant identity substitutions from migration 298,
-- not the unrelated service/admin modifications, which are outside this fixture.
do $role298$
declare sig text; body text;
begin
 foreach sig in array array[
  'public.gestionnaire_stock_inventaire_demarrer(uuid,public.inventaire_type,text)',
  'public.gestionnaire_stock_inventaire_ajouter_produit(uuid,uuid)',
  'public.gestionnaire_stock_inventaire_compter(uuid,integer)',
  'public.gestionnaire_stock_inventaire_annuler(uuid)',
  'public.inventaire_cloturer(uuid)'] loop
  body:=pg_get_functiondef(sig::regprocedure);
  if position($a$coalesce(v_profile.role::text,'')$a$ in body)=0 or position($a$coalesce(v_profile.fonction_interne,'')$a$ in body)=0 then raise exception '298 identity anchor absent: %',sig; end if;
  body:=replace(body,$a$coalesce(v_profile.role::text,'')$a$,'public.naxa_business_function(v_user)');
  body:=replace(body,$a$coalesce(v_profile.fonction_interne,'')$a$,'public.naxa_business_function(v_user)');
  execute body;
 end loop;
end;
$role298$;
insert into auth.users values ('00000000-0000-0000-0000-000000000001'),('00000000-0000-0000-0000-000000000002');
insert into profiles values ('00000000-0000-0000-0000-000000000001','client',null,true),('00000000-0000-0000-0000-000000000002','client',null,true);
insert into pharmacies values ('00000000-0000-0000-0000-000000000011'),('00000000-0000-0000-0000-000000000012');
insert into produits values ('00000000-0000-0000-0000-000000000021'),('00000000-0000-0000-0000-000000000022'),('00000000-0000-0000-0000-000000000023');
insert into stocks values
 ('00000000-0000-0000-0000-000000000011','00000000-0000-0000-0000-000000000021',4),
 ('00000000-0000-0000-0000-000000000011','00000000-0000-0000-0000-000000000022',5),
 ('00000000-0000-0000-0000-000000000011','00000000-0000-0000-0000-000000000023',1);
insert into stocks_couts values
 ('00000000-0000-0000-0000-000000000011','00000000-0000-0000-0000-000000000021',500),
 ('00000000-0000-0000-0000-000000000011','00000000-0000-0000-0000-000000000022',700),
 ('00000000-0000-0000-0000-000000000012','00000000-0000-0000-0000-000000000021',999);
insert into stocks_lots(id,pharmacie_id,produit_id,quantite) values
 ('00000000-0000-0000-0000-000000000031','00000000-0000-0000-0000-000000000011','00000000-0000-0000-0000-000000000022',2),
 ('00000000-0000-0000-0000-000000000032','00000000-0000-0000-0000-000000000011','00000000-0000-0000-0000-000000000022',3);
select set_config('b2.fixture_actor','00000000-0000-0000-0000-000000000001',false);
-- Contradiction: actually reproduce original missing cost before applying patch.
do $baseline$
declare inv uuid; p constant uuid:='00000000-0000-0000-0000-000000000011'; a constant uuid:='00000000-0000-0000-0000-000000000021'; line uuid;
begin
 inv:=public.gestionnaire_stock_inventaire_demarrer(p,'cible','LAB-HISTORY');
 perform public.gestionnaire_stock_inventaire_ajouter_produit(inv,a);
 select id into strict line from inventaire_lignes where inventaire_id=inv;
 if (select cout_unitaire from inventaire_lignes where id=line)<>0 then raise exception 'Baseline no longer reproduces zero cost'; end if;
 perform public.gestionnaire_stock_inventaire_compter(line,4);
 perform public.inventaire_cloturer(inv);
 raise notice 'B2_LAB BASELINE_ZERO PASS';
end;
$baseline$;
create temporary table b2_acl_before as
 select oid,proacl,proowner,prosecdef,proconfig from pg_proc where oid in
 ('public.gestionnaire_stock_inventaire_demarrer(uuid,public.inventaire_type,text)'::regprocedure,'public.gestionnaire_stock_inventaire_ajouter_produit(uuid,uuid)'::regprocedure);
\ir ../../supabase/migrations/20261204174500_naxa_inventory_freeze_purchase_cost.sql
-- A repeated deployment must preserve the already patched definitions.
\ir ../../supabase/migrations/20261204174500_naxa_inventory_freeze_purchase_cost.sql
do $checks$
declare p constant uuid:='00000000-0000-0000-0000-000000000011'; a constant uuid:='00000000-0000-0000-0000-000000000021'; b constant uuid:='00000000-0000-0000-0000-000000000022'; c constant uuid:='00000000-0000-0000-0000-000000000023'; inv uuid; line uuid; denied boolean;
begin
 if exists(select 1 from b2_acl_before old left join pg_proc new on new.oid=old.oid where new.oid is null or (new.proacl,new.proowner,new.prosecdef,new.proconfig) is distinct from (old.proacl,old.proowner,old.prosecdef,old.proconfig)) then raise exception 'ACL/owner/security changed'; end if;
 if has_function_privilege('anon','public.gestionnaire_stock_inventaire_demarrer(uuid,public.inventaire_type,text)','execute') or not has_function_privilege('authenticated','public.gestionnaire_stock_inventaire_demarrer(uuid,public.inventaire_type,text)','execute') then raise exception 'Execute ACL changed'; end if;
 raise notice 'B2_LAB ACL_UNCHANGED PASS';
 if not exists(select 1 from inventaire_lignes l join inventaires i on i.id=l.inventaire_id where i.reference='LAB-HISTORY' and i.statut='cloture' and l.cout_unitaire=0) then raise exception 'Historical line changed'; end if;
 raise notice 'B2_LAB HISTORY_UNCHANGED PASS';
 inv:=public.gestionnaire_stock_inventaire_demarrer(p,'complet','LAB-FULL');
 if (select count(*) from inventaire_lignes where inventaire_id=inv)<>4 then raise exception 'Full inventory line count'; end if;
 if not exists(select 1 from inventaire_lignes where inventaire_id=inv and produit_id=a and lot_id is null and cout_unitaire=500 and valeur_theorique=2000) then raise exception 'Full aggregate cost'; end if;
 if (select count(*) from inventaire_lignes where inventaire_id=inv and produit_id=b and lot_id is not null and cout_unitaire=700)<>2 or (select sum(valeur_theorique) from inventaire_lignes where inventaire_id=inv and produit_id=b)<>3500 then raise exception 'Full lot costs'; end if;
 if not exists(select 1 from inventaire_lignes where inventaire_id=inv and produit_id=c and cout_unitaire=0) then raise exception 'Missing cost compatibility changed'; end if;
 perform public.gestionnaire_stock_inventaire_annuler(inv);
 raise notice 'B2_LAB FULL_AGGREGATE_LOTS_MISSING_COST PASS';
 inv:=public.gestionnaire_stock_inventaire_demarrer(p,'cible','LAB-TARGET');
 if public.gestionnaire_stock_inventaire_ajouter_produit(inv,a)<>1 or public.gestionnaire_stock_inventaire_ajouter_produit(inv,b)<>2 then raise exception 'Target line count'; end if;
 if (select count(*) from inventaire_lignes where inventaire_id=inv and produit_id=b and cout_unitaire=700 and lot_id is not null)<>2 then raise exception 'Target lot valuation'; end if;
 select id into strict line from inventaire_lignes where inventaire_id=inv and produit_id=a;
 if not exists(select 1 from inventaire_lignes where id=line and cout_unitaire=500 and valeur_theorique=2000) then raise exception 'Target aggregate valuation'; end if;
 denied:=false;
 begin perform public.gestionnaire_stock_inventaire_ajouter_produit(inv,a); exception when raise_exception then if sqlerrm not like 'Cette référence est déjà présente%' then raise; end if; denied:=true; end;
 if not denied then raise exception 'Duplicate accepted'; end if;
 raise notice 'B2_LAB TARGET_AGGREGATE_LOTS_DUPLICATE PASS';
 perform set_config('b2.fixture_actor','00000000-0000-0000-0000-000000000002',false);
 denied:=false;
 begin perform public.gestionnaire_stock_inventaire_compter(line,3); exception when raise_exception then if sqlerrm not like '%hors périmètre%' then raise; end if; denied:=true; end;
 if not denied then raise exception 'Synthetic client accepted'; end if;
 perform set_config('b2.fixture_actor','00000000-0000-0000-0000-000000000001',false);
 raise notice 'B2_LAB SYNTHETIC_SCOPE_DENIAL PASS';
 update stocks_couts set cout_unitaire=600 where pharmacie_id=p and produit_id=a;
 perform public.gestionnaire_stock_inventaire_compter(line,3);
 perform public.gestionnaire_stock_inventaire_compter(id,quantite_theorique) from inventaire_lignes where inventaire_id=inv and produit_id=b;
 perform public.inventaire_cloturer(inv);
 if not exists(select 1 from inventaire_lignes where id=line and cout_unitaire=500 and valeur_theorique=2000 and valeur_comptee=1500) then raise exception 'Frozen purchase cost changed'; end if;
 if not exists(select 1 from inventaire_ajustements where ligne_id=line and ecart=-1) or (select quantite from stocks where pharmacie_id=p and produit_id=a)<>3 then raise exception 'Negative stock adjustment wrong'; end if;
 raise notice 'B2_LAB FROZEN_COST_NONZERO_DELTA PASS';
 inv:=public.gestionnaire_stock_inventaire_demarrer(p,'cible','LAB-RESTORE');
 perform public.gestionnaire_stock_inventaire_ajouter_produit(inv,a);
 select id into strict line from inventaire_lignes where inventaire_id=inv;
 perform public.gestionnaire_stock_inventaire_compter(line,4);
 perform public.inventaire_cloturer(inv);
 if not exists(select 1 from inventaire_lignes where id=line and cout_unitaire=600 and valeur_theorique=1800 and valeur_comptee=2400) or (select quantite from stocks where pharmacie_id=p and produit_id=a)<>4 then raise exception 'Restore or new cost wrong'; end if;
 if not exists(select 1 from inventaire_ajustements where ligne_id=line and ecart=1) then raise exception 'Positive adjustment missing'; end if;
 raise notice 'B2_LAB POSITIVE_DELTA_RESTORE PASS';
end;
$checks$;
select 'B2_LAB PASS: baseline + 7 post-patch groups; synthetic PostgreSQL only' as result;
