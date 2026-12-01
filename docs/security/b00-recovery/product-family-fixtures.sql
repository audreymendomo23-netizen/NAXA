-- Disposable fixtures only. Never apply to Replay or Production.
begin;
create table public.naxa_b00_public_probe(id integer primary key);
alter table public.naxa_b00_public_probe enable row level security;
insert into public.naxa_b00_public_probe values(1);
grant select on public.naxa_b00_public_probe to anon,authenticated;
create policy public_probe_read on public.naxa_b00_public_probe for select to anon,authenticated using(true);
create table public.naxa_b00_private_probe(id integer primary key);
alter table public.naxa_b00_private_probe enable row level security;
insert into public.naxa_b00_private_probe values(1);
revoke all on public.naxa_b00_private_probe from public,anon;
grant select on public.naxa_b00_private_probe to authenticated;
create policy private_probe_read on public.naxa_b00_private_probe for select to authenticated using(auth.uid() is not null);
insert into storage.buckets(id,name,public) values('naxa-b00-private','naxa-b00-private',false);
create policy b00_fixture_insert on storage.objects for insert to authenticated with check(bucket_id='naxa-b00-private' and auth.uid() is not null);
create policy b00_fixture_read on storage.objects for select to authenticated using(bucket_id='naxa-b00-private' and auth.uid() is not null);
commit;
notify pgrst,'reload schema';
