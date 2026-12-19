\set ON_ERROR_STOP on
begin;
create role anon;
create role authenticated;
create schema auth;
grant usage on schema auth to authenticated;
create function auth.uid() returns uuid language sql stable as $$
select nullif(current_setting('fixture.uid', true),'')::uuid
$$;
create function public.naxa_business_function() returns text language sql stable as $$
select nullif(current_setting('fixture.role', true),'')
$$;
create function public.naxa_active_role_pharmacy() returns uuid language sql stable as $$
select nullif(current_setting('fixture.office', true),'')::uuid
$$;
create table public.promoteur_pharmacies(promoteur_id uuid,pharmacie_id uuid,actif boolean);
create table public.dossiers_assurance(pharmacie_id uuid,statut text,montant_rembourse numeric(14,0),montant_prise_en_charge numeric(14,2));
alter table public.promoteur_pharmacies enable row level security;
alter table public.dossiers_assurance enable row level security;
grant select on public.promoteur_pharmacies,public.dossiers_assurance to authenticated;
create policy fixture_link_owner on public.promoteur_pharmacies for select to authenticated using (promoteur_id=auth.uid());
-- The fifth site has an active link but is intentionally blocked by dossier RLS.
create policy fixture_dossier_read on public.dossiers_assurance for select to authenticated using
 (pharmacie_id <> 'eeeeeeee-eeee-4eee-8eee-eeeeeeeeeeee');
\i supabase/migrations/20261219044500_assurance_exact_summary.sql

insert into public.promoteur_pharmacies values
 ('99999999-9999-4999-8999-999999999999','aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa',true),
 ('99999999-9999-4999-8999-999999999999','bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb',true),
 ('99999999-9999-4999-8999-999999999999','cccccccc-cccc-4ccc-8ccc-cccccccccccc',false),
 ('88888888-8888-4888-8888-888888888888','dddddddd-dddd-4ddd-8ddd-dddddddddddd',true),
 ('99999999-9999-4999-8999-999999999999','eeeeeeee-eeee-4eee-8eee-eeeeeeeeeeee',true);
insert into public.dossiers_assurance
select 'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa','accepte',40,100 from generate_series(1,1234);
insert into public.dossiers_assurance values
 ('aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa','brouillon',900,900),
 ('bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb','soumis',900,900),
 ('bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb','refuse',900,900),
 ('bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb','accepte',100,99.20),
 ('bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb','accepte',0,0.61),
 ('cccccccc-cccc-4ccc-8ccc-cccccccccccc','accepte',10000,20000),
 ('dddddddd-dddd-4ddd-8ddd-dddddddddddd','accepte',10000,20000),
 ('eeeeeeee-eeee-4eee-8eee-eeeeeeeeeeee','accepte',10000,20000);
set local role authenticated;
select set_config('fixture.uid','99999999-9999-4999-8999-999999999999',true);
select set_config('fixture.role','promoteur',true);
do $$
declare data jsonb;
begin
 data:=public.assurance_resume_dossiers(true,null);
 if data <> '{"dossiers":"1239","a_traiter":"2","remboursements_fcfa":"49460","creances_fcfa":"74041"}'::jsonb then
   raise exception 'expected exact full-network totals with bounds and RLS: %',data;
 end if;
 data:=public.assurance_resume_dossiers(false,'bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb');
 if data <> '{"dossiers":"4","a_traiter":"1","remboursements_fcfa":"100","creances_fcfa":"1"}'::jsonb then
   raise exception 'expected active scoped totals: %',data;
 end if;
 begin
   perform public.assurance_resume_dossiers(false,'cccccccc-cccc-4ccc-8ccc-cccccccccccc');
   raise exception 'inactive link accepted';
 exception when insufficient_privilege then null;
 end;
 begin
   perform public.assurance_resume_dossiers(false,'dddddddd-dddd-4ddd-8ddd-dddddddddddd');
   raise exception 'foreign link accepted';
 exception when insufficient_privilege then null;
 end;
end$$;
select set_config('fixture.role','caisse',true);
select set_config('fixture.office','bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb',true);
do $$
begin
 if public.assurance_resume_dossiers(false,null)->>'dossiers' <> '4' then raise exception 'active office not resolved'; end if;
 begin
   perform public.assurance_resume_dossiers(true,null);
   raise exception 'non-promoteur network accepted';
 exception when insufficient_privilege then null;
 end;
 begin
   perform public.assurance_resume_dossiers(false,'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa');
   raise exception 'unassigned office accepted';
 exception when insufficient_privilege then null;
 end;
end$$;
select set_config('fixture.role','client',true);
do $$
begin
 begin
   perform public.assurance_resume_dossiers(false,null);
   raise exception 'client professional summary accepted';
 exception when insufficient_privilege then null;
 end;
end$$;
select set_config('fixture.uid','',true);
select set_config('fixture.role','promoteur',true);
do $$
begin
 begin
   perform public.assurance_resume_dossiers(true,null);
   raise exception 'anonymous principal accepted';
 exception when insufficient_privilege then null;
 end;
end$$;
reset role;
do $$
begin
 if has_function_privilege('anon','public.assurance_resume_dossiers(boolean,uuid)','EXECUTE') then raise exception 'anon grant'; end if;
 if (select prosecdef from pg_proc where oid='public.assurance_resume_dossiers(boolean,uuid)'::regprocedure) then raise exception 'RLS bypass'; end if;
end$$;
rollback;
\echo PASS exact assurance aggregate over 1239 visible records and scoped role refusal
