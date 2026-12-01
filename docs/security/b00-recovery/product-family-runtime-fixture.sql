-- Only on the disposable loopback stack. Minimal contract fixture, not real business schema.
create table public.profiles(
 id uuid primary key references auth.users(id), role text not null, actif boolean not null,
 age_verified boolean not null, username text, first_name text, last_name text, phone text,
 date_of_birth date, consent_accepted_at timestamptz
);
alter table public.profiles enable row level security;
grant select on public.profiles to authenticated;
create policy b00_runtime_self on public.profiles for select to authenticated using(id=auth.uid());
create function public.naxa_business_function() returns text language sql stable security invoker set search_path='' as $$
 select role from public.profiles where id=auth.uid() and actif=true
$$;
revoke all on function public.naxa_business_function() from public,anon;
grant execute on function public.naxa_business_function() to authenticated;
notify pgrst,'reload schema';
