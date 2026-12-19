create role anon;
create role authenticated;
create schema auth;
create schema private;
grant usage on schema auth,private to authenticated;
create function auth.uid() returns uuid language sql stable as $$select nullif(current_setting('request.jwt.claim.sub',true),'')::uuid$$;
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
