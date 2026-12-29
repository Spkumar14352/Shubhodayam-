-- Phase 6B additive, idempotent migration for Google Play Subscriptions (Shubhodayam Gold)
-- and server-verified plan-based AI Pandit daily quotas.
-- Status: NOT YET APPLIED REMOTELY (apply via Supabase Dashboard SQL Editor or `supabase db push`
-- after owner review). Does NOT drop or mutate existing user data.
-- Security: RLS enabled with ZERO public/anon/authenticated policies. Only `service_role` Edge
-- Functions may read or write subscription tables and execute billing/quota RPCs.

-- 1. Authoritative server-verified subscription entitlements.
--    Raw purchase tokens are NEVER stored or logged — only their SHA-256 hash.
create table if not exists public.subscription_entitlements (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null,
  purchase_token_hash text not null unique,
  package_name text not null,
  product_id text not null,
  base_plan_id text,
  subscription_state text not null,
  tier text not null check (tier in ('FREE', 'GOLD')),
  status text not null check (status in ('FREE', 'GOLD', 'PENDING', 'EXPIRED_OR_REVOKED')),
  auto_renewing boolean not null default false,
  acknowledged boolean not null default false,
  expiry_time timestamptz,
  last_verified_at timestamptz not null default now(),
  last_event_source text not null default 'client_verify',
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create index if not exists idx_subscription_entitlements_user_id
  on public.subscription_entitlements (user_id, updated_at desc);

create index if not exists idx_subscription_entitlements_active_lookup
  on public.subscription_entitlements (user_id, tier, status, expiry_time desc);

alter table public.subscription_entitlements enable row level security;
revoke all on table public.subscription_entitlements from public, anon, authenticated;
grant all on table public.subscription_entitlements to service_role;

-- 2. Idempotent audit ledger for verification & RTDN lifecycle events (no raw tokens, no PII).
create table if not exists public.subscription_events_audit (
  id uuid primary key default gen_random_uuid(),
  event_key text not null unique,
  purchase_token_hash text not null,
  source text not null check (source in ('client_verify', 'restore', 'rtdn', 'reconcile')),
  event_type text not null,
  resulting_status text not null,
  created_at timestamptz not null default now()
);

create index if not exists idx_subscription_events_audit_created_at
  on public.subscription_events_audit (created_at desc);

alter table public.subscription_events_audit enable row level security;
revoke all on table public.subscription_events_audit from public, anon, authenticated;
grant all on table public.subscription_events_audit to service_role;

-- 3. Minimal non-PII retention tombstone recorded when an account with subscription history is deleted.
--    Retains zero email, zero user_id, and zero raw purchase token while preserving replay-prevention
--    and required accounting auditability.
create table if not exists public.subscription_deletion_tombstones (
  id uuid primary key default gen_random_uuid(),
  purchase_token_hash text not null unique,
  product_id text not null,
  last_status text not null,
  deleted_at timestamptz not null default now()
);

alter table public.subscription_deletion_tombstones enable row level security;
revoke all on table public.subscription_deletion_tombstones from public, anon, authenticated;
grant all on table public.subscription_deletion_tombstones to service_role;

-- 4. Authoritative active entitlement lookup for a single authenticated user UUID.
create or replace function public.get_user_active_entitlement(
  p_user_id uuid
) returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_row public.subscription_entitlements%rowtype;
  v_now timestamptz := now();
begin
  if p_user_id is null then
    return jsonb_build_object(
      'tier', 'FREE',
      'status', 'FREE',
      'verified', true,
      'autoRenewing', false
    );
  end if;

  select *
  into v_row
  from public.subscription_entitlements
  where user_id = p_user_id
  order by
    case when tier = 'GOLD' and status = 'GOLD' and (expiry_time is null or expiry_time > v_now) then 0 else 1 end,
    coalesce(expiry_time, updated_at) desc,
    updated_at desc
  limit 1;

  if not found then
    return jsonb_build_object(
      'tier', 'FREE',
      'status', 'FREE',
      'verified', true,
      'autoRenewing', false
    );
  end if;

  if v_row.tier = 'GOLD' and v_row.status = 'GOLD' and (v_row.expiry_time is null or v_row.expiry_time > v_now) then
    return jsonb_build_object(
      'tier', 'GOLD',
      'status', 'GOLD',
      'productId', v_row.product_id,
      'basePlanId', v_row.base_plan_id,
      'expiryTime', v_row.expiry_time,
      'autoRenewing', v_row.auto_renewing,
      'verified', true,
      'lastVerifiedAt', v_row.last_verified_at
    );
  end if;

  if v_row.status = 'PENDING' then
    return jsonb_build_object(
      'tier', 'FREE',
      'status', 'PENDING',
      'productId', v_row.product_id,
      'basePlanId', v_row.base_plan_id,
      'expiryTime', v_row.expiry_time,
      'autoRenewing', false,
      'verified', true,
      'lastVerifiedAt', v_row.last_verified_at
    );
  end if;

  return jsonb_build_object(
    'tier', 'FREE',
    'status', 'EXPIRED_OR_REVOKED',
    'productId', v_row.product_id,
    'basePlanId', v_row.base_plan_id,
    'expiryTime', v_row.expiry_time,
    'autoRenewing', false,
    'verified', true,
    'lastVerifiedAt', v_row.last_verified_at
  );
end;
$$;

-- 5. Atomic read-only AI Pandit daily quota status.
create or replace function public.get_ai_pandit_quota_status(
  p_quota_key text,
  p_max_requests integer
) returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_today date := (now() at time zone 'utc')::date;
  v_reset_at timestamptz := ((v_today + 1)::timestamp at time zone 'utc');
  v_limit integer := greatest(p_max_requests, 1);
  v_used integer := 0;
begin
  select coalesce(request_count, 0)
  into v_used
  from public.api_daily_quotas
  where quota_key = p_quota_key and quota_date = v_today;

  v_used := greatest(coalesce(v_used, 0), 0);

  return jsonb_build_object(
    'used', least(v_used, v_limit),
    'limit', v_limit,
    'remaining', greatest(v_limit - v_used, 0),
    'resetAt', v_reset_at
  );
end;
$$;

-- 6. Atomic AI Pandit daily quota increment (does NOT increment past limit).
create or replace function public.consume_ai_pandit_quota(
  p_quota_key text,
  p_max_requests integer
) returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_today date := (now() at time zone 'utc')::date;
  v_reset_at timestamptz := ((v_today + 1)::timestamp at time zone 'utc');
  v_limit integer := greatest(p_max_requests, 1);
  v_used integer;
begin
  insert into public.api_daily_quotas (quota_key, quota_date, request_count)
  values (p_quota_key, v_today, 1)
  on conflict (quota_key, quota_date) do update
  set request_count = case
    when api_daily_quotas.request_count < v_limit then api_daily_quotas.request_count + 1
    else api_daily_quotas.request_count
  end
  returning request_count into v_used;

  -- Check if we actually consumed or were already at limit via xmax/subsequent condition:
  if v_used > v_limit then
    return jsonb_build_object(
      'allowed', false,
      'used', v_limit,
      'limit', v_limit,
      'remaining', 0,
      'resetAt', v_reset_at
    );
  end if;

  return jsonb_build_object(
    'allowed', true,
    'used', v_used,
    'limit', v_limit,
    'remaining', greatest(v_limit - v_used, 0),
    'resetAt', v_reset_at
  );
end;
$$;

-- Exact atomic reserve RPC preventing over-limit double-spend on concurrent calls.
create or replace function public.try_consume_ai_pandit_quota(
  p_quota_key text,
  p_max_requests integer
) returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_today date := (now() at time zone 'utc')::date;
  v_reset_at timestamptz := ((v_today + 1)::timestamp at time zone 'utc');
  v_limit integer := greatest(p_max_requests, 1);
  v_used integer;
  v_allowed boolean := false;
begin
  insert into public.api_daily_quotas (quota_key, quota_date, request_count)
  values (p_quota_key, v_today, 0)
  on conflict (quota_key, quota_date) do nothing;

  update public.api_daily_quotas
  set request_count = request_count + 1
  where quota_key = p_quota_key
    and quota_date = v_today
    and request_count < v_limit
  returning request_count into v_used;

  if found then
    v_allowed := true;
  else
    select coalesce(request_count, v_limit)
    into v_used
    from public.api_daily_quotas
    where quota_key = p_quota_key and quota_date = v_today;
    v_allowed := false;
  end if;

  return jsonb_build_object(
    'allowed', v_allowed,
    'used', least(coalesce(v_used, v_limit), v_limit),
    'limit', v_limit,
    'remaining', greatest(v_limit - coalesce(v_used, v_limit), 0),
    'resetAt', v_reset_at
  );
end;
$$;

-- 7. Atomic refund when an AI Pandit request fails upstream/times out/returns empty.
create or replace function public.refund_ai_pandit_quota(
  p_quota_key text
) returns void
language plpgsql
security definer
set search_path = public
as $$
declare
  v_today date := (now() at time zone 'utc')::date;
begin
  update public.api_daily_quotas
  set request_count = greatest(request_count - 1, 0)
  where quota_key = p_quota_key
    and quota_date = v_today
    and request_count > 0;
end;
$$;

-- 8. Backward-compatible update to delete_user_account_data:
--    removes user-linked subscription rows while leaving minimal non-PII retention tombstones.
create or replace function public.delete_user_account_data(
  p_user_id uuid
) returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_suffix text;
  v_deleted_reports integer := 0;
  v_deleted_rate_limits integer := 0;
  v_deleted_quotas integer := 0;
  v_deleted_subscriptions integer := 0;
begin
  if p_user_id is null then
    raise exception 'p_user_id must not be null';
  end if;

  v_suffix := '%:user:' || p_user_id::text;

  if to_regclass('public.ai_content_reports') is not null then
    delete from public.ai_content_reports
    where user_id = p_user_id;
    get diagnostics v_deleted_reports = row_count;
  end if;

  if to_regclass('public.api_rate_limits') is not null then
    delete from public.api_rate_limits
    where client_key like v_suffix;
    get diagnostics v_deleted_rate_limits = row_count;
  end if;

  if to_regclass('public.api_daily_quotas') is not null then
    delete from public.api_daily_quotas
    where quota_key like v_suffix;
    get diagnostics v_deleted_quotas = row_count;
  end if;

  if to_regclass('public.subscription_entitlements') is not null then
    insert into public.subscription_deletion_tombstones (purchase_token_hash, product_id, last_status)
    select purchase_token_hash, product_id, status
    from public.subscription_entitlements
    where user_id = p_user_id
    on conflict (purchase_token_hash) do update
    set last_status = excluded.last_status,
        deleted_at = now();

    delete from public.subscription_entitlements
    where user_id = p_user_id;
    get diagnostics v_deleted_subscriptions = row_count;
  end if;

  insert into public.account_deletion_audit (
    deleted_reports_count,
    deleted_rate_limit_count,
    deleted_quota_count,
    outcome
  ) values (
    v_deleted_reports,
    v_deleted_rate_limits,
    v_deleted_quotas,
    'completed'
  );

  return jsonb_build_object(
    'deleted_reports', v_deleted_reports,
    'deleted_rate_limits', v_deleted_rate_limits,
    'deleted_quotas', v_deleted_quotas,
    'deleted_subscriptions', v_deleted_subscriptions,
    'completed_at', now()
  );
end;
$$;

revoke all on function public.get_user_active_entitlement(uuid) from public, anon, authenticated;
grant execute on function public.get_user_active_entitlement(uuid) to service_role;

revoke all on function public.get_ai_pandit_quota_status(text, integer) from public, anon, authenticated;
grant execute on function public.get_ai_pandit_quota_status(text, integer) to service_role;

revoke all on function public.consume_ai_pandit_quota(text, integer) from public, anon, authenticated;
grant execute on function public.consume_ai_pandit_quota(text, integer) to service_role;

revoke all on function public.try_consume_ai_pandit_quota(text, integer) from public, anon, authenticated;
grant execute on function public.try_consume_ai_pandit_quota(text, integer) to service_role;

revoke all on function public.refund_ai_pandit_quota(text) from public, anon, authenticated;
grant execute on function public.refund_ai_pandit_quota(text) to service_role;

revoke all on function public.delete_user_account_data(uuid) from public, anon, authenticated;
grant execute on function public.delete_user_account_data(uuid) to service_role;
