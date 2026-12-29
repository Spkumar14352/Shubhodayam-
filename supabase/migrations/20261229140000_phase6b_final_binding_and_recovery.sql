-- Phase 6B Final Billing Corrections — additive, idempotent migration.
-- 1. Preserves original_play_account_binding_hash separately from the current app
--    account owner binding (account_binding_hash) so repeated legitimate recoveries
--    across multiple reinstalls (A -> B -> C) succeed while blocking unauthorized transfers.
-- 2. Enforces Google Play obfuscatedExternalAccountId binding on first-time purchase
--    ownership claims (missing or mismatched binding is rejected atomically).
-- 3. Keeps RLS enabled with ZERO public/anon/authenticated policies and service_role-only RPCs.
-- Status: NOT YET APPLIED REMOTELY (apply after owner review following
-- 20261229000000_phase6b_subscriptions_and_quotas.sql and
-- 20261229120000_phase6b_hotfix_atomic_billing.sql).

alter table public.subscription_entitlements
  add column if not exists original_play_account_binding_hash text;

-- Backfill immutable original Play binding for any pre-existing row that already has a binding hash.
update public.subscription_entitlements
set original_play_account_binding_hash = account_binding_hash
where original_play_account_binding_hash is null
  and account_binding_hash is not null;

create index if not exists idx_subscription_entitlements_original_play_binding_hash
  on public.subscription_entitlements (original_play_account_binding_hash)
  where original_play_account_binding_hash is not null;

alter table public.subscription_deletion_tombstones
  add column if not exists original_play_account_binding_hash text;

-- Replace atomic ownership RPC with strict first-claim binding & immutable original Play binding.
create or replace function public.verify_and_upsert_subscription(
  p_user_id uuid,
  p_purchase_token_hash text,
  p_package_name text,
  p_product_id text,
  p_base_plan_id text,
  p_subscription_state text,
  p_tier text,
  p_status text,
  p_auto_renewing boolean,
  p_acknowledged boolean,
  p_expiry_time timestamptz,
  p_source text,
  p_event_key text,
  p_account_binding_hash text default null,
  p_external_account_id_hash text default null,
  p_recovery_code_hash text default null,
  p_new_recovery_code_hash text default null
) returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_now timestamptz := now();
  v_existing public.subscription_entitlements%rowtype;
  v_tombstone_exists boolean := false;
  v_outcome text;
  v_effective_source text;
  v_effective_event_type text;
  v_is_valid_recovery boolean := false;
begin
  if p_user_id is null
    or p_purchase_token_hash is null
    or length(p_purchase_token_hash) < 32
    or p_package_name <> 'com.spk.shubhodaya'
    or p_product_id <> 'shubhodayam_gold'
  then
    return jsonb_build_object('outcome', 'invalid_entitlement');
  end if;

  if p_tier not in ('FREE', 'GOLD')
    or p_status not in ('FREE', 'GOLD', 'PENDING', 'EXPIRED_OR_REVOKED')
    or p_source not in ('client_verify', 'restore', 'rtdn', 'reconcile')
  then
    return jsonb_build_object('outcome', 'invalid_entitlement');
  end if;

  -- Gold access strictly requires allowed base plan and valid non-null unexpired expiry.
  if p_tier = 'GOLD' then
    if p_status <> 'GOLD'
      or p_base_plan_id is null
      or p_base_plan_id not in ('monthly', 'yearly')
      or p_expiry_time is null
      or p_expiry_time <= v_now
    then
      return jsonb_build_object('outcome', 'invalid_entitlement');
    end if;
  end if;

  -- Serialize all concurrent operations on this purchase token hash for this transaction.
  perform pg_advisory_xact_lock(hashtextextended(p_purchase_token_hash, 0));

  -- Explicit tombstone handling: never silently re-claim a token belonging to a deleted account.
  select exists(
    select 1
    from public.subscription_deletion_tombstones
    where purchase_token_hash = p_purchase_token_hash
  ) into v_tombstone_exists;

  if v_tombstone_exists then
    insert into public.subscription_events_audit (
      event_key,
      purchase_token_hash,
      source,
      event_type,
      resulting_status
    ) values (
      coalesce(nullif(p_event_key, ''), 'tombstone:' || p_purchase_token_hash || ':' || extract(epoch from v_now)::text),
      p_purchase_token_hash,
      p_source,
      'TOMBSTONED_CLAIM_BLOCKED',
      'REJECTED'
    ) on conflict (event_key) do nothing;

    return jsonb_build_object('outcome', 'tombstoned_deleted_account');
  end if;

  select *
  into v_existing
  from public.subscription_entitlements
  where purchase_token_hash = p_purchase_token_hash
  for update;

  v_effective_source := p_source;
  v_effective_event_type := p_subscription_state;

  if not found then
    -- FIRST-TIME PURCHASE OWNERSHIP:
    -- Strictly require Google Play externalAccountIdentifiers.obfuscatedExternalAccountId
    -- AND verify it matches the requesting authenticated user's server-derived HMAC binding.
    if p_account_binding_hash is null
      or length(p_account_binding_hash) <> 64
      or p_external_account_id_hash is null
      or length(p_external_account_id_hash) <> 64
      or p_external_account_id_hash <> p_account_binding_hash
    then
      insert into public.subscription_events_audit (
        event_key,
        purchase_token_hash,
        source,
        event_type,
        resulting_status
      ) values (
        'binding_mismatch:' || p_purchase_token_hash || ':' || extract(epoch from v_now)::text || ':' || gen_random_uuid()::text,
        p_purchase_token_hash,
        p_source,
        'FIRST_CLAIM_BINDING_MISMATCH',
        'REJECTED'
      ) on conflict (event_key) do nothing;

      return jsonb_build_object('outcome', 'account_binding_mismatch');
    end if;

    insert into public.subscription_entitlements (
      user_id,
      purchase_token_hash,
      package_name,
      product_id,
      base_plan_id,
      subscription_state,
      tier,
      status,
      auto_renewing,
      acknowledged,
      expiry_time,
      last_verified_at,
      last_event_source,
      account_binding_hash,
      original_play_account_binding_hash,
      created_at,
      updated_at
    ) values (
      p_user_id,
      p_purchase_token_hash,
      p_package_name,
      p_product_id,
      p_base_plan_id,
      p_subscription_state,
      p_tier,
      p_status,
      p_auto_renewing,
      p_acknowledged,
      p_expiry_time,
      v_now,
      p_source,
      p_account_binding_hash,
      p_external_account_id_hash,
      v_now,
      v_now
    );
    v_outcome := 'created';

  elsif v_existing.user_id = p_user_id then
    -- SAME OWNER REFRESH: preserve original_play_account_binding_hash immutably.
    -- If an original Play binding exists, reject any contradictory Play binding.
    if v_existing.original_play_account_binding_hash is not null
      and (
        p_external_account_id_hash is null
        or length(p_external_account_id_hash) <> 64
        or v_existing.original_play_account_binding_hash <> p_external_account_id_hash
      )
    then
      insert into public.subscription_events_audit (
        event_key,
        purchase_token_hash,
        source,
        event_type,
        resulting_status
      ) values (
        'binding_mismatch:' || p_purchase_token_hash || ':' || extract(epoch from v_now)::text || ':' || gen_random_uuid()::text,
        p_purchase_token_hash,
        p_source,
        'SAME_OWNER_BINDING_MISMATCH',
        'REJECTED'
      ) on conflict (event_key) do nothing;

      return jsonb_build_object('outcome', 'account_binding_mismatch');
    end if;

    update public.subscription_entitlements
    set package_name = p_package_name,
        product_id = p_product_id,
        base_plan_id = p_base_plan_id,
        subscription_state = p_subscription_state,
        tier = p_tier,
        status = p_status,
        auto_renewing = p_auto_renewing,
        acknowledged = p_acknowledged,
        expiry_time = p_expiry_time,
        last_verified_at = v_now,
        last_event_source = p_source,
        account_binding_hash = coalesce(nullif(p_account_binding_hash, ''), v_existing.account_binding_hash),
        -- original_play_account_binding_hash is immutable once established.
        updated_at = v_now
    where id = v_existing.id;
    v_outcome := 'updated_same_owner';

  else
    -- CROSS-ACCOUNT RECOVERY:
    -- NEVER transfer ownership solely from purchaseToken or isRestore=true.
    -- Strictly require:
    --   1. Current single-use recovery_code_hash matches stored hash,
    --   2. Rotated new recovery_code_hash is supplied and differs from the old hash,
    --   3. Play Developer API v2 reports externalAccountIdentifiers.obfuscatedExternalAccountId,
    --   4. Stored IMMUTABLE original_play_account_binding_hash matches Play's reported binding.
    -- On success, update user_id and current owner account_binding_hash while PRESERVING
    -- original_play_account_binding_hash untouched so repeated reinstalls (A -> B -> C) succeed.
    v_is_valid_recovery := (
      p_recovery_code_hash is not null
      and length(p_recovery_code_hash) = 64
      and v_existing.recovery_code_hash is not null
      and v_existing.recovery_code_hash = p_recovery_code_hash
      and p_new_recovery_code_hash is not null
      and length(p_new_recovery_code_hash) = 64
      and p_new_recovery_code_hash <> p_recovery_code_hash
      and p_account_binding_hash is not null
      and length(p_account_binding_hash) = 64
      and p_external_account_id_hash is not null
      and length(p_external_account_id_hash) = 64
      and v_existing.original_play_account_binding_hash is not null
      and v_existing.original_play_account_binding_hash = p_external_account_id_hash
    );

    if not v_is_valid_recovery then
      if p_recovery_code_hash is not null then
        update public.subscription_entitlements
        set recovery_attempts = recovery_attempts + 1,
            updated_at = v_now
        where id = v_existing.id;
      end if;

      insert into public.subscription_events_audit (
        event_key,
        purchase_token_hash,
        source,
        event_type,
        resulting_status
      ) values (
        'conflict:' || p_purchase_token_hash || ':' || extract(epoch from v_now)::text || ':' || gen_random_uuid()::text,
        p_purchase_token_hash,
        p_source,
        'OWNERSHIP_CONFLICT_BLOCKED',
        'REJECTED'
      ) on conflict (event_key) do nothing;

      return jsonb_build_object('outcome', 'conflict_owned_by_another_user');
    end if;

    update public.subscription_entitlements
    set user_id = p_user_id,
        package_name = p_package_name,
        product_id = p_product_id,
        base_plan_id = p_base_plan_id,
        subscription_state = p_subscription_state,
        tier = p_tier,
        status = p_status,
        auto_renewing = p_auto_renewing,
        acknowledged = p_acknowledged,
        expiry_time = p_expiry_time,
        last_verified_at = v_now,
        last_event_source = 'restore',
        account_binding_hash = p_account_binding_hash,
        -- original_play_account_binding_hash is intentionally NOT modified here.
        recovery_code_hash = p_new_recovery_code_hash,
        recovery_attempts = recovery_attempts + 1,
        last_recovery_at = v_now,
        updated_at = v_now
    where id = v_existing.id;

    v_effective_source := 'restore';
    v_effective_event_type := 'RECOVERY_LINK';
    v_outcome := 'recovered';
  end if;

  insert into public.subscription_events_audit (
    event_key,
    purchase_token_hash,
    source,
    event_type,
    resulting_status
  ) values (
    coalesce(nullif(p_event_key, ''), v_effective_source || ':' || p_purchase_token_hash || ':' || p_subscription_state),
    p_purchase_token_hash,
    v_effective_source,
    v_effective_event_type,
    p_status
  ) on conflict (event_key) do nothing;

  return jsonb_build_object(
    'outcome', v_outcome,
    'hasRecoveryCode', (
      case
        when v_outcome = 'recovered' then true
        else (v_existing.recovery_code_hash is not null)
      end
    )
  );
end;
$$;

-- Preserve both current owner binding and immutable original Play binding in deletion tombstones.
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
    insert into public.subscription_deletion_tombstones (
      purchase_token_hash,
      product_id,
      last_status,
      reason,
      account_binding_hash,
      original_play_account_binding_hash,
      deleted_at
    )
    select
      purchase_token_hash,
      product_id,
      status,
      'account_deleted',
      account_binding_hash,
      original_play_account_binding_hash,
      now()
    from public.subscription_entitlements
    where user_id = p_user_id
    on conflict (purchase_token_hash) do update
    set last_status = excluded.last_status,
        reason = excluded.reason,
        account_binding_hash = coalesce(excluded.account_binding_hash, subscription_deletion_tombstones.account_binding_hash),
        original_play_account_binding_hash = coalesce(
          subscription_deletion_tombstones.original_play_account_binding_hash,
          excluded.original_play_account_binding_hash
        ),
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

revoke all on function public.verify_and_upsert_subscription(
  uuid, text, text, text, text, text, text, text, boolean, boolean, timestamptz, text, text, text, text, text, text
) from public, anon, authenticated;
grant execute on function public.verify_and_upsert_subscription(
  uuid, text, text, text, text, text, text, text, boolean, boolean, timestamptz, text, text, text, text, text, text
) to service_role;

revoke all on function public.delete_user_account_data(uuid) from public, anon, authenticated;
grant execute on function public.delete_user_account_data(uuid) to service_role;
