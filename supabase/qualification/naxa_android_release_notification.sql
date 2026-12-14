-- Qualification candidate: delivery ledger only; no production installation here.
begin;
create table public.naxa_android_release_delivery(
  version_code bigint primary key check(version_code>0),
  apk_sha256 text not null check(apk_sha256 ~ '^[a-f0-9]{64}$'),
  claim_id uuid not null,
  lease_until timestamptz not null,
  delivered_at timestamptz,
  attempts integer not null default 1 check(attempts>0)
);
alter table public.naxa_android_release_delivery enable row level security;
revoke all on public.naxa_android_release_delivery from public,anon,authenticated;
grant select,insert,update on public.naxa_android_release_delivery to service_role;
create function public.naxa_android_release_claim(p_version bigint,p_sha text,p_claim uuid)
returns boolean language plpgsql security invoker set search_path='' as $$
begin
  if p_version is null or p_version<1 or p_sha is null or p_sha !~ '^[a-f0-9]{64}$' or p_claim is null then return false; end if;
  -- Never send an older release after a newer one has been declared.
  perform pg_catalog.pg_advisory_xact_lock(184506129);
  if exists(select 1 from public.naxa_android_release_delivery where version_code>p_version) then return false; end if;
  insert into public.naxa_android_release_delivery(version_code,apk_sha256,claim_id,lease_until)
    values(p_version,p_sha,p_claim,clock_timestamp()+interval '5 minutes')
  on conflict(version_code) do update set claim_id=excluded.claim_id,lease_until=excluded.lease_until,
    attempts=naxa_android_release_delivery.attempts+1
    where naxa_android_release_delivery.delivered_at is null and
      naxa_android_release_delivery.lease_until<=clock_timestamp() and
      naxa_android_release_delivery.apk_sha256=excluded.apk_sha256;
  return found;
end $$;
create function public.naxa_android_release_finish(p_version bigint,p_claim uuid,p_sent boolean)
returns boolean language plpgsql security invoker set search_path='' as $$
begin
 update public.naxa_android_release_delivery set delivered_at=case when p_sent is true then clock_timestamp() else null end,
   lease_until=case when p_sent is true then lease_until else clock_timestamp()+interval '5 minutes' end
   where version_code=p_version and claim_id=p_claim and delivered_at is null;
 return found;
end $$;
revoke all on function public.naxa_android_release_claim(bigint,text,uuid),public.naxa_android_release_finish(bigint,uuid,boolean) from public,anon,authenticated;
grant execute on function public.naxa_android_release_claim(bigint,text,uuid),public.naxa_android_release_finish(bigint,uuid,boolean) to service_role;
commit;
