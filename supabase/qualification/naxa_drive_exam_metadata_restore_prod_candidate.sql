-- Qualification candidate ONLY; not a migration. The HTTP archive adapter
-- verifies the original encrypted archive and consent. Direct RPC callers still have existing RLS rights.
-- Existing RLS remains authoritative; no service_role bypass, stock or money writes.
begin;
-- Private RPC helper bound to the caller. No historical payment alone can authorize a restore.
create function private.naxa_drive_exam_access(p_center uuid)
returns boolean language plpgsql stable security definer set search_path='' as $access$
declare owner_key uuid; blocked boolean;
begin
 if auth.uid() is null or to_regclass('public.promoteur_suspensions_disciplinaires') is null then return false; end if;
 select d.promoteur_id into owner_key
 from public.exam_centers ec
 join public.partners pa on pa.id=ec.partner_id and pa.partner_type='centre_examen' and pa.status='active'
 join public.partner_members m on m.partner_id=pa.id and m.user_id=auth.uid() and m.member_role in ('owner','manager')
 join public.admin_partner_dossiers d on d.partner_id=pa.id and d.universe_slug='examens' and d.dossier_status='validated'
 join public.profiles pr on pr.id=d.promoteur_id and pr.actif
 join public.partner_universes u on u.partner_id=pa.id and u.universe_slug=d.universe_slug and u.enabled
 join public.partner_subscriptions sub on sub.partner_id=pa.id and sub.universe_slug=d.universe_slug
 where ec.id=p_center and ec.status='active' and sub.status='active'
   and sub.first_confirmed_payment_at is not null and sub.first_confirmed_payment_at<=now()
   and (now() at time zone 'Africa/Douala')::date between sub.period_start and sub.due_date;
 if owner_key is null then return false; end if;
 -- A missing or wholly empty registry is not proof of clearance.
 execute 'select not exists(select 1 from public.promoteur_suspensions_disciplinaires)
   or exists(select 1 from public.promoteur_suspensions_disciplinaires where promoteur_id=$1 and statut=''active'')'
 into blocked using owner_key;
 return blocked is false;
end $access$;
revoke all on function private.naxa_drive_exam_access(uuid) from public,anon,service_role;
grant execute on function private.naxa_drive_exam_access(uuid) to authenticated;
create function public.naxa_drive_restore_exam_service_metadata(p_center uuid,p_changes jsonb)
returns integer language plpgsql security invoker set search_path='' as $restore$
declare
 actor uuid:=auth.uid();
 item jsonb;
 current_row public.exam_services%rowtype;
 target_row public.exam_services%rowtype;
 seen uuid[]:=array[]::uuid[];
 row_id uuid;
 updated integer:=0;
begin
 if actor is null or p_center is null or public.naxa_business_function() is distinct from 'client'
 or not exists(select 1 from public.exam_staff_assignments where user_id=actor and center_id=p_center and role_key='directeur' and is_active and active_role and revoked_at is null)
 or not exists(
   select 1 from public.exam_centers ec
   join public.partner_members pm on pm.partner_id=ec.partner_id
   join public.profiles p on p.id=pm.user_id
   where ec.id=p_center and ec.status='active' and p.id=actor and p.actif is true
     and pm.member_role in ('owner','manager')
     and private.naxa_partner_has_confirmed_payment(ec.partner_id) is true
     and private.naxa_drive_exam_access(ec.id) is true
 ) then raise exception 'DRIVE_RESTORE_DENIED'; end if;
 if p_changes is null or jsonb_typeof(p_changes)<>'array' or octet_length(p_changes::text)>262144 then raise exception 'DRIVE_RESTORE_INVALID'; end if;
 if jsonb_array_length(p_changes) not between 1 and 100 then raise exception 'DRIVE_RESTORE_INVALID'; end if;
 -- Stable lock ordering; all changes are in the caller's one transaction.
 for item in select value from pg_catalog.jsonb_array_elements(p_changes) order by lower(value->>'id') loop
   if jsonb_typeof(item)<>'object' or not(item ?& array['id','expected','target']) or (item-array['id','expected','target'])<>'{}'::jsonb
     or jsonb_typeof(item->'id') is distinct from 'string'
     or coalesce(item->>'id','') !~* '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
     or jsonb_typeof(item->'expected') is distinct from 'object'
     or jsonb_typeof(item->'target') is distinct from 'object'
     or ((item->'expected')-array['name','category'])<>'{}'::jsonb
     or ((item->'target')-array['name','category'])<>'{}'::jsonb
     or not((item->'expected') ?& array['name','category'])
     or not((item->'target') ?& array['name','category'])
     or jsonb_typeof(item->'expected'->'name') is distinct from 'string'
     or jsonb_typeof(item->'expected'->'category') is distinct from 'string'
     or jsonb_typeof(item->'target'->'name') is distinct from 'string'
     or jsonb_typeof(item->'target'->'category') is distinct from 'string'
     or length(btrim(item->'target'->>'name')) not between 2 and 180
     or length(coalesce(item->'target'->>'category',''))>256 then raise exception 'DRIVE_RESTORE_INVALID'; end if;
   row_id:=(item->>'id')::uuid;
   if row_id=any(seen) then raise exception 'DRIVE_RESTORE_DUPLICATE'; end if;
   seen:=array_append(seen,row_id);
   select * into current_row from public.exam_services where id=row_id and center_id=p_center for update;
   if not found then raise exception 'DRIVE_RESTORE_MISSING_OR_DENIED'; end if;
   -- Idempotent retry: exact target is already installed. Otherwise compare the
   -- complete selected metadata against the previously reviewed live snapshot.
   if jsonb_build_object('name',current_row.name,'category',current_row.category)=item->'target' then continue; end if;
   if jsonb_build_object('name',current_row.name,'category',current_row.category) is distinct from item->'expected' then raise exception 'DRIVE_RESTORE_CONFLICT'; end if;
   select * into target_row from pg_catalog.jsonb_populate_record(null::public.exam_services,item->'target');
   update public.exam_services set name=target_row.name,category=target_row.category where id=row_id and center_id=p_center;
   if not found then raise exception 'DRIVE_RESTORE_DENIED'; end if;
   updated:=updated+1;
 end loop;
 if not exists(select 1 from public.exam_staff_assignments where user_id=actor and center_id=p_center and role_key='directeur' and is_active and active_role and revoked_at is null)
 or public.naxa_business_function() is distinct from 'client'
 or not exists(
   select 1 from public.exam_centers ec
   join public.partner_members pm on pm.partner_id=ec.partner_id
   join public.profiles p on p.id=pm.user_id
   where ec.id=p_center and ec.status='active' and p.id=actor and p.actif is true
     and pm.member_role in ('owner','manager')
     and private.naxa_partner_has_confirmed_payment(ec.partner_id) is true
     and private.naxa_drive_exam_access(ec.id) is true
 ) then raise exception 'DRIVE_RESTORE_DENIED'; end if;
 return updated;
end $restore$;
revoke all on function public.naxa_drive_restore_exam_service_metadata(uuid,jsonb) from public,anon,service_role;
grant execute on function public.naxa_drive_restore_exam_service_metadata(uuid,jsonb) to authenticated;
commit;
