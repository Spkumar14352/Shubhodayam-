-- Phase 3 idempotent security hardening, cleanup maintenance RPC, and AI content reporting table.
-- Reconciles defense-in-depth grants without modifying earlier applied migrations.

-- 1. Defense-in-depth: revoke all direct table privileges from anon/authenticated on internal tables
--    (RLS is already enabled with zero public policies).
do $$
declare
  tbl text;
begin
  foreach tbl in array array[
    'live_status_cache',
    'cricket_cache',
    'ai_response_cache',
    'api_rate_limits',
    'api_daily_quotas'
  ] loop
    if to_regclass('public.' || tbl) is not null then
      execute format('alter table public.%I enable row level security', tbl);
      execute format('revoke all on table public.%I from public, anon, authenticated', tbl);
      execute format('grant all on table public.%I to service_role', tbl);
    end if;
  end loop;
end $$;

-- 2. Simplify redundant CASE branch in consume_rate_limit while keeping exact atomic behavior.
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
  v_window_sec integer := greatest(p_window_seconds, 1);
  v_max integer := greatest(p_max_requests, 1);
  v_count integer;
begin
  insert into public.api_rate_limits (client_key, window_start, request_count)
  values (p_client_key, v_now, 1)
  on conflict (client_key) do update
  set
    window_start = case
      when api_rate_limits.window_start <= v_now - make_interval(secs => v_window_sec)
        then v_now
      else api_rate_limits.window_start
    end,
    request_count = case
      when api_rate_limits.window_start <= v_now - make_interval(secs => v_window_sec)
        then 1
      else api_rate_limits.request_count + 1
    end
  returning request_count into v_count;

  return v_count <= v_max;
end;
$$;

revoke all on function public.consume_rate_limit(text, integer, integer) from public, anon, authenticated;
grant execute on function public.consume_rate_limit(text, integer, integer) to service_role;

-- 3. Maintenance cleanup RPC for expired cache, stale rate-limit windows, and old daily quota rows.
create or replace function public.cleanup_expired_backend_records(
  p_quota_retention_days integer default 30,
  p_rate_limit_retention_hours integer default 24
) returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_deleted_ai_cache integer := 0;
  v_deleted_rate_limits integer := 0;
  v_deleted_quotas integer := 0;
begin
  if to_regclass('public.ai_response_cache') is not null then
    delete from public.ai_response_cache
    where expires_at < now();
    get diagnostics v_deleted_ai_cache = row_count;
  end if;

  if to_regclass('public.api_rate_limits') is not null then
    delete from public.api_rate_limits
    where window_start < now() - make_interval(hours => greatest(p_rate_limit_retention_hours, 1));
    get diagnostics v_deleted_rate_limits = row_count;
  end if;

  if to_regclass('public.api_daily_quotas') is not null then
    delete from public.api_daily_quotas
    where quota_date < (now() at time zone 'utc')::date - greatest(p_quota_retention_days, 7);
    get diagnostics v_deleted_quotas = row_count;
  end if;

  return jsonb_build_object(
    'deleted_ai_cache', v_deleted_ai_cache,
    'deleted_rate_limits', v_deleted_rate_limits,
    'deleted_quotas', v_deleted_quotas,
    'cleaned_at', now()
  );
end;
$$;

revoke all on function public.cleanup_expired_backend_records(integer, integer) from public, anon, authenticated;
grant execute on function public.cleanup_expired_backend_records(integer, integer) to service_role;

-- 4. AI Content Reports table for Google Play GenAI Policy compliance (in-app user reporting).
--    Only Edge Functions (service_role) insert after JWT verification and rate limiting;
--    no public read/update/delete access is permitted.
create table if not exists public.ai_content_reports (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null,
  feature text not null check (feature in ('pandit', 'baby_names', 'greeting', 'invitation')),
  reason text not null check (reason in ('inaccurate', 'inappropriate', 'offensive', 'misleading', 'other')),
  excerpt text not null check (char_length(excerpt) <= 600),
  user_note text not null default '' check (char_length(user_note) <= 400),
  language text not null check (language in ('te', 'en')),
  source_kind text not null default 'ai' check (source_kind in ('ai', 'offline_fallback')),
  created_at timestamptz not null default now()
);

create index if not exists idx_ai_content_reports_created_at
  on public.ai_content_reports (created_at desc);

alter table public.ai_content_reports enable row level security;
revoke all on table public.ai_content_reports from public, anon, authenticated;
grant all on table public.ai_content_reports to service_role;
