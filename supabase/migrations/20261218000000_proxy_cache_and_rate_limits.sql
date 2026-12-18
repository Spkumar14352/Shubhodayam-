-- Shared caches, atomic sliding-window rate limits, and daily quota counters
-- for Shubhodaya backend Edge Functions.
-- RLS is enabled with no public policies so only the Edge Functions' service role
-- can read or mutate tables.

create table if not exists public.cricket_cache (
  id integer primary key default 1 check (id = 1),
  payload jsonb not null,
  fetched_at timestamptz not null
);

alter table public.cricket_cache enable row level security;

create table if not exists public.ai_response_cache (
  cache_key text primary key,
  task text not null,
  response_text text not null,
  created_at timestamptz not null default now(),
  expires_at timestamptz not null
);

alter table public.ai_response_cache enable row level security;

create table if not exists public.api_rate_limits (
  client_key text primary key,
  window_start timestamptz not null,
  request_count integer not null default 1
);

alter table public.api_rate_limits enable row level security;

create table if not exists public.api_daily_quotas (
  quota_key text not null,
  quota_date date not null default (now() at time zone 'utc')::date,
  request_count integer not null default 1,
  primary key (quota_key, quota_date)
);

alter table public.api_daily_quotas enable row level security;

-- Atomically checks and increments a fixed/sliding per-client rate window.
create or replace function public.consume_rate_limit(
  p_client_key text,
  p_window_seconds integer,
  p_max_requests integer
) returns boolean
language plpgsql
security definer
set search_path = public
as $$
declare
  v_now timestamptz := now();
  v_count integer;
begin
  insert into public.api_rate_limits (client_key, window_start, request_count)
  values (p_client_key, v_now, 1)
  on conflict (client_key) do update
  set
    window_start = case
      when api_rate_limits.window_start <= v_now - make_interval(secs => greatest(p_window_seconds, 1))
        then v_now
      else api_rate_limits.window_start
    end,
    request_count = case
      when api_rate_limits.window_start <= v_now - make_interval(secs => greatest(p_window_seconds, 1))
        then 1
      when api_rate_limits.request_count < greatest(p_max_requests, 1)
        then api_rate_limits.request_count + 1
      else api_rate_limits.request_count + 1
    end
  returning request_count into v_count;

  return v_count <= greatest(p_max_requests, 1);
end;
$$;

-- Atomically checks and increments a UTC daily quota bucket (per user or global upstream).
create or replace function public.consume_daily_quota(
  p_quota_key text,
  p_max_requests integer
) returns boolean
language plpgsql
security definer
set search_path = public
as $$
declare
  v_today date := (now() at time zone 'utc')::date;
  v_count integer;
begin
  insert into public.api_daily_quotas (quota_key, quota_date, request_count)
  values (p_quota_key, v_today, 1)
  on conflict (quota_key, quota_date) do update
  set request_count = api_daily_quotas.request_count + 1
  returning request_count into v_count;

  return v_count <= greatest(p_max_requests, 1);
end;
$$;

revoke all on function public.consume_rate_limit(text, integer, integer) from public, anon, authenticated;
grant execute on function public.consume_rate_limit(text, integer, integer) to service_role;

revoke all on function public.consume_daily_quota(text, integer) from public, anon, authenticated;
grant execute on function public.consume_daily_quota(text, integer) to service_role;
