-- Minimal table fixture for the real existing naxa_rate_limit_v1 function.
-- Disposable local stack only: actual function and scope constraint are loaded
-- from the repository's existing migrations, not reimplemented by the test.
create table public.tentatives_code(
 scope text not null,
 key_hash text not null,
 failures integer not null default 0,
 window_started_at timestamptz not null default clock_timestamp(),
 blocked_until timestamptz,
 block_seconds integer not null default 30,
 last_seen_at timestamptz not null default clock_timestamp(),
 primary key(scope,key_hash)
);
alter table public.tentatives_code enable row level security;
revoke all on public.tentatives_code from public,anon,authenticated;
