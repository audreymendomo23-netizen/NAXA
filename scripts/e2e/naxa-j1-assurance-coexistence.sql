\set ON_ERROR_STOP on
-- Synthetic fixtures from the separately qualified J-1 and Assurance lots.
-- Shared auth.uid equivalent accepts the original fixture claim of either test.
create role anon;
create role authenticated;
create role fixture_outsider;
create schema auth;
create schema private;
grant usage on schema auth,private to authenticated;
create function auth.uid() returns uuid language sql stable as $$select coalesce(nullif(current_setting('request.jwt.claim.sub',true),''),nullif(current_setting('fixture.uid',true),''))::uuid$$;
create table public.exam_centers(id uuid primary key,status text);
create table public.exam_staff_assignments(center_id uuid,user_id uuid,role_key text,is_active bool,active_role bool,revoked_at timestamptz);
create table public.exam_slots(id uuid primary key,starts_at timestamptz);
create table public.exam_appointments(id uuid primary key,center_id uuid,slot_id uuid,client_id uuid,status text,item_name text);
create table public.exam_ai_action_audit(id uuid primary key default gen_random_uuid(),center_id uuid,actor_id uuid,actor_role text,action_key text,scope_summary text,status text,result_summary text);
create table public.exam_notifications(center_id uuid,user_id uuid,appointment_id uuid,notification_type text,title text,body text);
create unique index exam_notification_once on exam_notifications(appointment_id,notification_type) where appointment_id is not null;
grant select on exam_centers,exam_staff_assignments,exam_appointments,exam_slots to authenticated;
grant select,insert,update on exam_ai_action_audit to authenticated;
grant select,insert on exam_notifications to authenticated;
create function private.exam_has_capability(center uuid, capability text) returns bool language sql stable as $$
  select exists(select from public.exam_staff_assignments where center_id=center and user_id=auth.uid()
    and is_active and active_role and revoked_at is null and (role_key='directeur' or
       (role_key='comptable' and capability in ('ai_use','appointments_read'))))
$$;
alter table exam_ai_action_audit enable row level security;
create policy audit_actor on exam_ai_action_audit to authenticated using (actor_id=auth.uid()) with check (actor_id=auth.uid());
alter table exam_notifications enable row level security;
create policy notifications_write on exam_notifications for insert to authenticated with check (private.exam_has_capability(center_id,'communications_write'));
create policy notifications_test_read on exam_notifications for select to authenticated using (private.exam_has_capability(center_id,'communications_write'));

insert into exam_centers values ('aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa','active'),('bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb','active');
insert into exam_staff_assignments values
 ('aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa','11111111-1111-4111-8111-111111111111','directeur',true,true,null),
 ('aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa','22222222-2222-4222-8222-222222222222','directeur',true,true,null),
 ('aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa','33333333-3333-4333-8333-333333333333','comptable',true,true,null);
insert into exam_slots select id::uuid,now()+delta from (values
 ('44444444-4444-4444-8444-444444444444',interval '2 hours'),
 ('55555555-5555-4555-8555-555555555555',interval '26 hours'),
 ('66666666-6666-4666-8666-666666666666',interval '3 hours')) t(id,delta);
insert into exam_appointments values
 ('11111111-1111-4111-8111-111111111110','aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa','44444444-4444-4444-8444-444444444444','99999999-9999-4999-8999-999999999990','confirmed','Fixture autorisée'),
 ('22222222-2222-4222-8222-222222222220','aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa','55555555-5555-4555-8555-555555555555','99999999-9999-4999-8999-999999999990','booked','Fixture hors fenêtre'),
 ('33333333-3333-4333-8333-333333333330','aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa','66666666-6666-4666-8666-666666666666','99999999-9999-4999-8999-999999999990','booked','Fixture annulation tardive'),
 ('44444444-4444-4444-8444-444444444440','bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb','44444444-4444-4444-8444-444444444444','99999999-9999-4999-8999-999999999990','confirmed','Fixture autre centre');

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

create temp table fixture_table_policies as select * from pg_policies where schemaname='public';
create temp table fixture_table_acl as select oid,relacl,relrowsecurity,relforcerowsecurity from pg_class where relnamespace='public'::regnamespace and relkind='r';
\i supabase/migrations/20261219035557_exam_j1_reminders_shared_command.sql
\i /tmp/naxa-assurance-20261219044500.sql
do $$
declare item record;
begin
 for item in select p.oid,p.proname,p.prosecdef from pg_proc p join pg_namespace n on n.oid=p.pronamespace where n.nspname='public' and p.proname in ('exam_j1_reminders','assurance_resume_dossiers') loop
   if item.prosecdef or not has_function_privilege('authenticated',item.oid,'EXECUTE') or has_function_privilege('anon',item.oid,'EXECUTE') or has_function_privilege('fixture_outsider',item.oid,'EXECUTE') then
     raise exception 'Unexpected function privileges on %', item.proname;
   end if;
 end loop;
 if (select count(*) from pg_proc where oid in ('public.exam_j1_reminders(uuid,text,uuid)'::regprocedure,'public.assurance_resume_dossiers(boolean,uuid)'::regprocedure)) <> 2 then raise exception 'RPC missing'; end if;
 if exists ((select * from fixture_table_policies except select * from pg_policies where schemaname='public') union all
            (select * from pg_policies where schemaname='public' except select * from fixture_table_policies)) then raise exception 'Table policies changed'; end if;
 if exists (select from fixture_table_acl s join pg_class c on c.oid=s.oid where (s.relacl,s.relrowsecurity,s.relforcerowsecurity) is distinct from (c.relacl,c.relrowsecurity,c.relforcerowsecurity)) then raise exception 'Table privileges or RLS changed'; end if;
end $$;

create temp table fixture_rpc_baseline as select oid,proacl,pg_get_functiondef(oid) ddl from pg_proc where oid in ('public.exam_j1_reminders(uuid,text,uuid)'::regprocedure,'public.assurance_resume_dossiers(boolean,uuid)'::regprocedure);
\i supabase/migrations/20261219035557_exam_j1_reminders_shared_command.sql
\i /tmp/naxa-assurance-20261219044500.sql
do $$
declare item record;
begin
 for item in select p.oid,p.proname,p.prosecdef from pg_proc p join pg_namespace n on n.oid=p.pronamespace where n.nspname='public' and p.proname in ('exam_j1_reminders','assurance_resume_dossiers') loop
   if item.prosecdef or not has_function_privilege('authenticated',item.oid,'EXECUTE') or has_function_privilege('anon',item.oid,'EXECUTE') or has_function_privilege('fixture_outsider',item.oid,'EXECUTE') then
     raise exception 'Unexpected function privileges on %', item.proname;
   end if;
 end loop;
 if (select count(*) from pg_proc where oid in ('public.exam_j1_reminders(uuid,text,uuid)'::regprocedure,'public.assurance_resume_dossiers(boolean,uuid)'::regprocedure)) <> 2 then raise exception 'RPC missing'; end if;
 if exists ((select * from fixture_table_policies except select * from pg_policies where schemaname='public') union all
            (select * from pg_policies where schemaname='public' except select * from fixture_table_policies)) then raise exception 'Table policies changed'; end if;
 if exists (select from fixture_table_acl s join pg_class c on c.oid=s.oid where (s.relacl,s.relrowsecurity,s.relforcerowsecurity) is distinct from (c.relacl,c.relrowsecurity,c.relforcerowsecurity)) then raise exception 'Table privileges or RLS changed'; end if;
end $$;

do $$
begin
 if exists(select from fixture_rpc_baseline b left join pg_proc p on p.oid=b.oid where p.oid is null or (b.proacl,b.ddl) is distinct from (p.proacl,pg_get_functiondef(p.oid)))
 then raise exception 'RPC definition or privileges changed in second pass'; end if;
end $$;
\echo PASS order J-1 then Assurance, repeatability, ACL and RLS unchanged
do $$
declare c uuid:='aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa'; d uuid:='bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb'; r jsonb; token uuid; token2 uuid; n int;
begin
  if has_function_privilege('anon','public.exam_j1_reminders(uuid,text,uuid)','EXECUTE') then raise exception 'anon admission'; end if;
  set local role authenticated;
  perform set_config('request.jwt.claim.sub','33333333-3333-4333-8333-333333333333',true);
  begin perform exam_j1_reminders(c,'prepare'); raise exception 'capacité communication manquante contournée'; exception when insufficient_privilege then null; end;
  perform set_config('request.jwt.claim.sub','11111111-1111-4111-8111-111111111111',true);
  begin perform exam_j1_reminders(d,'prepare'); raise exception 'centre étranger admis'; exception when insufficient_privilege then null; end;
  r:=exam_j1_reminders(c,'prepare');
  token:=(r->>'audit_id')::uuid;
  if (r->>'eligible')::int<>2 or (select count(*) from exam_notifications)<>0 then raise exception 'préparation non pure ou mauvais périmètre'; end if;
  perform set_config('request.jwt.claim.sub','22222222-2222-4222-8222-222222222222',true);
  begin perform exam_j1_reminders(c,'confirm',token); raise exception 'auteur étranger admis'; exception when insufficient_privilege then null; end;
  reset role;
  update exam_appointments set status='cancelled' where item_name='Fixture annulation tardive';
  set local role authenticated;
  perform set_config('request.jwt.claim.sub','11111111-1111-4111-8111-111111111111',true);
  if (exam_j1_reminders(c,'confirm',token)->>'created')::int<>1 then raise exception 'confirmation incorrecte'; end if;
  begin perform exam_j1_reminders(c,'confirm',token); raise exception 'rejeu du jeton admis'; exception when insufficient_privilege then null; end;
  token2:=(exam_j1_reminders(c,'prepare')->>'audit_id')::uuid;
  if (exam_j1_reminders(c,'confirm',token2)->>'created')::int<>0 then raise exception 'doublon créé'; end if;
  select count(*) into n from exam_notifications;
  if n<>1 then raise exception 'périmètre de création incorrect'; end if;
  token2:=(exam_j1_reminders(c,'prepare')->>'audit_id')::uuid;
  reset role;
  update exam_staff_assignments set revoked_at=now() where user_id='11111111-1111-4111-8111-111111111111';
  set local role authenticated;
  begin perform exam_j1_reminders(c,'confirm',token2); raise exception 'droits révoqués admis'; exception when insufficient_privilege then null; end;
end
$$;
select 'PASS: pas de rappel avant accord, fenêtre J-1, annulation, isolation, révocation et déduplication';

begin;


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
commit;
\echo PASS exact assurance aggregate over 1239 visible records and scoped role refusal
