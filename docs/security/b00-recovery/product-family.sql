-- Staged B00 product integration. Run only against disposable/authorized Replay.
begin;
create schema naxa_family;
revoke all on schema naxa_family from public,anon,authenticated;
grant usage on schema naxa_family to service_role,authenticated;
create table naxa_family.sessions(
 session_id uuid primary key,
 user_id uuid not null references auth.users(id) on delete cascade,
 upstream_cipher text not null,
 expires_at timestamptz not null,
 revoked_at timestamptz,
 pending_id uuid,
 pending_at timestamptz
);
create table naxa_family.tokens(
 token_hash text primary key check(token_hash ~ '^[0-9a-f]{64}$'),
 session_id uuid not null references naxa_family.sessions on delete cascade,
 consumed_at timestamptz
);
create unique index one_live_token on naxa_family.tokens(session_id) where consumed_at is null;
alter table naxa_family.sessions enable row level security;
alter table naxa_family.tokens enable row level security;
revoke all on all tables in schema naxa_family from public,anon,authenticated;
grant select,insert,update,delete on all tables in schema naxa_family to service_role;

-- auth.sessions is not generally readable by service_role; use a narrowly scoped
-- private definer for the verified session/user pair instead of granting auth access.
create function naxa_family.provider_exists(p_sid uuid,p_uid uuid)
returns boolean language sql stable security definer set search_path=pg_catalog as $$
 select exists(select 1 from auth.sessions where id=p_sid and user_id=p_uid and (not_after is null or not_after>now()))
$$;
revoke all on function naxa_family.provider_exists(uuid,uuid) from public,anon,authenticated;
grant execute on function naxa_family.provider_exists(uuid,uuid) to service_role;
create function public.naxa_family_register(p_sid uuid,p_uid uuid,p_hash text,p_cipher text)
returns boolean language plpgsql security invoker set search_path=pg_catalog,naxa_family as $$
begin
 if not naxa_family.provider_exists(p_sid,p_uid) then return false; end if;
 insert into naxa_family.sessions(session_id,user_id,upstream_cipher,expires_at)
 values(p_sid,p_uid,p_cipher,clock_timestamp()+interval '30 days') on conflict do nothing;
 if not found then return false; end if;
 insert into naxa_family.tokens(token_hash,session_id) values(p_hash,p_sid);
 return true;
end $$;
create function public.naxa_family_claim(p_hash text,p_attempt uuid)
returns jsonb language plpgsql security invoker set search_path=pg_catalog,naxa_family as $$
declare sid uuid; f naxa_family.sessions%rowtype; t naxa_family.tokens%rowtype;
begin
 select session_id into sid from naxa_family.tokens where token_hash=p_hash;
 if not found then return jsonb_build_object('status','DENIED'); end if;
 select * into f from naxa_family.sessions where session_id=sid for update;
 if not found or f.revoked_at is not null then return jsonb_build_object('status','REVOKED'); end if;
 if f.expires_at<=clock_timestamp() or not naxa_family.provider_exists(sid,f.user_id) then
   update naxa_family.sessions set revoked_at=clock_timestamp(),upstream_cipher='' where session_id=sid;
   return jsonb_build_object('status','REVOKED');
 end if;
 select * into t from naxa_family.tokens where token_hash=p_hash;
 if t.consumed_at is not null then
  if t.consumed_at>clock_timestamp()-interval '10 seconds' then return jsonb_build_object('status','CONFLICT'); end if;
  update naxa_family.sessions set revoked_at=clock_timestamp(),upstream_cipher='' where session_id=sid;
  return jsonb_build_object('status','REVOKED');
 end if;
 if f.pending_id is not null then return jsonb_build_object('status','CONFLICT'); end if;
 update naxa_family.tokens set consumed_at=clock_timestamp() where token_hash=p_hash;
 update naxa_family.sessions set pending_id=p_attempt,pending_at=clock_timestamp() where session_id=sid;
 return jsonb_build_object('status','CLAIMED','sid',sid,'uid',f.user_id,'cipher',f.upstream_cipher);
end $$;
create function public.naxa_family_finish(p_sid uuid,p_attempt uuid,p_hash text,p_cipher text)
returns boolean language plpgsql security invoker set search_path=pg_catalog,naxa_family as $$
begin
 update naxa_family.sessions set upstream_cipher=p_cipher,pending_id=null,pending_at=null
 where session_id=p_sid and pending_id=p_attempt and revoked_at is null and expires_at>clock_timestamp()
 and pending_at>clock_timestamp()-interval '60 seconds';
 if not found then return false; end if;
 insert into naxa_family.tokens(token_hash,session_id) values(p_hash,p_sid);
 return true;
end $$;
create function public.naxa_family_abort(p_sid uuid,p_attempt uuid)
returns void language sql security invoker set search_path=pg_catalog,naxa_family as $$
 update naxa_family.sessions set revoked_at=coalesce(revoked_at,clock_timestamp()),upstream_cipher='',pending_id=null,pending_at=null
 where session_id=p_sid and pending_id=p_attempt
$$;
create function public.naxa_family_revoke(p_sid uuid,p_uid uuid,p_scope text)
returns void language sql security invoker set search_path=pg_catalog,naxa_family as $$
 update naxa_family.sessions set revoked_at=coalesce(revoked_at,clock_timestamp()),upstream_cipher=''
 where user_id=p_uid and (p_scope='global' or (p_scope='local' and session_id=p_sid) or (p_scope='others' and session_id<>p_sid))
$$;
create function naxa_family.active()
returns boolean language sql stable security definer set search_path=pg_catalog as $$
 select auth.uid() is not null and exists(
 select 1 from naxa_family.sessions f join auth.sessions s on s.id=f.session_id and s.user_id=f.user_id
 where f.user_id=auth.uid() and f.session_id::text=auth.jwt()->>'session_id'
 and f.revoked_at is null and f.expires_at>now() and (f.pending_at is null or f.pending_at>now()-interval '60 seconds')
 and (s.not_after is null or s.not_after>now()))
$$;
revoke all on function naxa_family.active() from public,anon,authenticated;
grant execute on function naxa_family.active() to authenticated;
create function public.naxa_family_active()
returns boolean language sql stable security invoker set search_path=pg_catalog as $$ select naxa_family.active() $$;
revoke all on function public.naxa_family_active() from public,anon,authenticated;
grant execute on function public.naxa_family_active() to authenticated;
revoke all on function public.naxa_family_register(uuid,uuid,text,text), public.naxa_family_claim(text,uuid), public.naxa_family_finish(uuid,uuid,text,text), public.naxa_family_abort(uuid,uuid), public.naxa_family_revoke(uuid,uuid,text) from public,anon,authenticated;
grant execute on function public.naxa_family_register(uuid,uuid,text,text), public.naxa_family_claim(text,uuid), public.naxa_family_finish(uuid,uuid,text,text), public.naxa_family_abort(uuid,uuid), public.naxa_family_revoke(uuid,uuid,text) to service_role;
commit;
notify pgrst,'reload schema';
