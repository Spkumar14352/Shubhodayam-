import assert from "node:assert/strict";
import fs from "node:fs";
import path from "node:path";
import test from "node:test";
import {
  ALLOWED_BASE_PLANS,
  buildNextUtcMidnightIso,
  checkTokenOwnership,
  computeObfuscatedAccountId,
  DEFAULT_FREE_AI_DAILY_LIMIT,
  DEFAULT_GOLD_AI_DAILY_LIMIT,
  describeRtdnNotificationType,
  EXPECTED_PACKAGE_NAME,
  EXPECTED_PRODUCT_ID,
  generateRecoveryCode,
  isGoldEntitlementValid,
  normalizeRecoveryCode,
  parsePlaySubscriptionV2,
  resolvePanditDailyLimit,
} from "../functions/_shared/billing.ts";

const ROOT = path.resolve(import.meta.dirname, "../..");

test("Play API v2 parser unlocks Gold only for verified active/grace/unexpired canceled subscriptions with allowed base plan and non-null expiry", () => {
  const futureIso = new Date(Date.now() + 7 * 24 * 60 * 60 * 1000).toISOString();
  const pastIso = new Date(Date.now() - 24 * 60 * 60 * 1000).toISOString();

  const active = parsePlaySubscriptionV2({
    subscriptionState: "SUBSCRIPTION_STATE_ACTIVE",
    acknowledgementState: "ACKNOWLEDGEMENT_STATE_PENDING",
    externalAccountIdentifiers: { obfuscatedExternalAccountId: "shb_abc123" },
    lineItems: [
      {
        productId: EXPECTED_PRODUCT_ID,
        expiryTime: futureIso,
        offerDetails: { basePlanId: "monthly" },
        autoRenewingPlan: { autoRenewEnabled: true },
      },
    ],
  });
  assert.equal(active.valid, true);
  assert.equal(active.tier, "GOLD");
  assert.equal(active.status, "GOLD");
  assert.equal(active.autoRenewing, true);
  assert.equal(active.shouldAcknowledge, true);
  assert.equal(active.basePlanId, "monthly");
  assert.equal(active.obfuscatedExternalAccountId, "shb_abc123");

  const grace = parsePlaySubscriptionV2({
    subscriptionState: "SUBSCRIPTION_STATE_IN_GRACE_PERIOD",
    acknowledgementState: "ACKNOWLEDGEMENT_STATE_ACKNOWLEDGED",
    lineItems: [
      {
        productId: EXPECTED_PRODUCT_ID,
        expiryTime: futureIso,
        offerDetails: { basePlanId: "yearly" },
      },
    ],
  });
  assert.equal(grace.tier, "GOLD");
  assert.equal(grace.shouldAcknowledge, false);

  const canceledPaidPeriod = parsePlaySubscriptionV2({
    subscriptionState: "SUBSCRIPTION_STATE_CANCELED",
    acknowledgementState: "ACKNOWLEDGEMENT_STATE_ACKNOWLEDGED",
    lineItems: [
      {
        productId: EXPECTED_PRODUCT_ID,
        expiryTime: futureIso,
        offerDetails: { basePlanId: "monthly" },
      },
    ],
  });
  assert.equal(canceledPaidPeriod.tier, "GOLD");
  assert.equal(canceledPaidPeriod.autoRenewing, false);

  const expiredCanceled = parsePlaySubscriptionV2({
    subscriptionState: "SUBSCRIPTION_STATE_CANCELED",
    lineItems: [
      {
        productId: EXPECTED_PRODUCT_ID,
        expiryTime: pastIso,
        offerDetails: { basePlanId: "monthly" },
      },
    ],
  });
  assert.equal(expiredCanceled.tier, "FREE");
  assert.equal(expiredCanceled.status, "EXPIRED_OR_REVOKED");
  assert.equal(expiredCanceled.shouldAcknowledge, false);
});

test("Play API v2 parser rejects missing expiry, invalid/missing base plans, pending, hold, paused, expired, and mismatched products", () => {
  const futureIso = new Date(Date.now() + 3 * 24 * 60 * 60 * 1000).toISOString();

  // Null/missing expiry MUST NOT unlock Gold.
  const missingExpiry = parsePlaySubscriptionV2({
    subscriptionState: "SUBSCRIPTION_STATE_ACTIVE",
    lineItems: [
      {
        productId: EXPECTED_PRODUCT_ID,
        offerDetails: { basePlanId: "monthly" },
      },
    ],
  });
  assert.equal(missingExpiry.tier, "FREE");
  assert.equal(missingExpiry.status, "EXPIRED_OR_REVOKED");
  assert.equal(missingExpiry.shouldAcknowledge, false);

  // Unknown or missing base plan ID MUST be rejected.
  const unknownBasePlan = parsePlaySubscriptionV2({
    subscriptionState: "SUBSCRIPTION_STATE_ACTIVE",
    lineItems: [
      {
        productId: EXPECTED_PRODUCT_ID,
        expiryTime: futureIso,
        offerDetails: { basePlanId: "lifetime_hack" },
      },
    ],
  });
  assert.equal(unknownBasePlan.valid, false);
  assert.equal(unknownBasePlan.reason, "invalid_base_plan");
  assert.equal(unknownBasePlan.tier, "FREE");

  const missingBasePlan = parsePlaySubscriptionV2({
    subscriptionState: "SUBSCRIPTION_STATE_ACTIVE",
    lineItems: [{ productId: EXPECTED_PRODUCT_ID, expiryTime: futureIso }],
  });
  assert.equal(missingBasePlan.valid, false);
  assert.equal(missingBasePlan.reason, "invalid_base_plan");

  const pending = parsePlaySubscriptionV2({
    subscriptionState: "SUBSCRIPTION_STATE_PENDING",
    lineItems: [
      {
        productId: EXPECTED_PRODUCT_ID,
        expiryTime: futureIso,
        offerDetails: { basePlanId: "yearly" },
      },
    ],
  });
  assert.equal(pending.tier, "FREE");
  assert.equal(pending.status, "PENDING");
  assert.equal(pending.shouldAcknowledge, false);

  for (const state of [
    "SUBSCRIPTION_STATE_ON_HOLD",
    "SUBSCRIPTION_STATE_PAUSED",
    "SUBSCRIPTION_STATE_EXPIRED",
    "SUBSCRIPTION_STATE_PENDING_PURCHASE_CANCELED",
  ]) {
    const parsed = parsePlaySubscriptionV2({
      subscriptionState: state,
      lineItems: [
        {
          productId: EXPECTED_PRODUCT_ID,
          expiryTime: futureIso,
          offerDetails: { basePlanId: "monthly" },
        },
      ],
    });
    assert.equal(parsed.tier, "FREE", `expected FREE for ${state}`);
    assert.equal(parsed.status, "EXPIRED_OR_REVOKED", `expected EXPIRED_OR_REVOKED for ${state}`);
    assert.equal(parsed.shouldAcknowledge, false);
  }

  const mismatch = parsePlaySubscriptionV2({
    subscriptionState: "SUBSCRIPTION_STATE_ACTIVE",
    lineItems: [{ productId: "other_product", expiryTime: futureIso, offerDetails: { basePlanId: "monthly" } }],
  });
  assert.equal(mismatch.valid, false);
  assert.equal(mismatch.tier, "FREE");
  assert.equal(mismatch.reason, "product_mismatch");
});

test("isGoldEntitlementValid requires verified status, exact product, allowed base plan, and future numeric expiry", () => {
  const now = 1_750_000_000_000;
  const base = {
    tier: "GOLD",
    status: "GOLD",
    productId: EXPECTED_PRODUCT_ID,
    basePlanId: "yearly",
    expiryTimeEpochMs: now + 60_000,
    verified: true,
  };
  assert.equal(isGoldEntitlementValid(base, now), true);
  assert.equal(isGoldEntitlementValid({ ...base, expiryTimeEpochMs: null }, now), false);
  assert.equal(isGoldEntitlementValid({ ...base, expiryTimeEpochMs: now - 1 }, now), false);
  assert.equal(isGoldEntitlementValid({ ...base, basePlanId: "promo_unlisted" }, now), false);
  assert.equal(isGoldEntitlementValid({ ...base, productId: "wrong" }, now), false);
  assert.equal(isGoldEntitlementValid({ ...base, verified: false }, now), false);
});

test("Token ownership guard requires verified recovery proof before any cross-account transfer", async () => {
  assert.deepEqual(checkTokenOwnership(null, "user-a"), { allowed: true, transferred: false });
  assert.deepEqual(checkTokenOwnership("user-a", "user-a"), { allowed: true, transferred: false });
  // Submitting token or setting isRestore without recovery proof MUST be blocked.
  assert.deepEqual(checkTokenOwnership("user-a", "user-b"), {
    allowed: false,
    reason: "token_owned_by_another_user",
  });
  assert.deepEqual(checkTokenOwnership("user-a", "user-b", { recoveryProofVerified: false }), {
    allowed: false,
    reason: "token_owned_by_another_user",
  });
  // Verified recovery proof permits explicit transfer.
  assert.deepEqual(checkTokenOwnership("user-a", "user-b", { recoveryProofVerified: true }), {
    allowed: true,
    transferred: true,
  });

  const code = generateRecoveryCode();
  assert.match(code, /^SHUB-[2-9A-HJ-NP-Z]{4}-[2-9A-HJ-NP-Z]{4}-[2-9A-HJ-NP-Z]{4}-[2-9A-HJ-NP-Z]{4}$/);
  assert.ok(normalizeRecoveryCode(code));
  assert.equal(normalizeRecoveryCode(code.toLowerCase().replaceAll("-", " ")), normalizeRecoveryCode(code));
  assert.equal(normalizeRecoveryCode("invalid-short"), null);

  const obfA = await computeObfuscatedAccountId("user-a", "test_pepper");
  const obfB = await computeObfuscatedAccountId("user-b", "test_pepper");
  assert.notEqual(obfA, obfB);
  assert.ok(obfA.length <= 64);
  assert.ok(!obfA.includes("user-a"));
});

test("Plan-based AI Pandit limits default to 3/day Free and 30/day Gold and allow env overrides", () => {
  assert.equal(DEFAULT_FREE_AI_DAILY_LIMIT, 3);
  assert.equal(DEFAULT_GOLD_AI_DAILY_LIMIT, 30);
  assert.equal(resolvePanditDailyLimit("FREE"), 3);
  assert.equal(resolvePanditDailyLimit("GOLD"), 30);
  assert.equal(resolvePanditDailyLimit("FREE", "5", "40"), 5);
  assert.equal(resolvePanditDailyLimit("GOLD", "5", "40"), 40);
  assert.equal(resolvePanditDailyLimit("FREE", "0", "-5"), 3);
  assert.equal(resolvePanditDailyLimit("GOLD", "abc", "0"), 30);
  assert.ok(Date.parse(buildNextUtcMidnightIso()) > Date.now());
  assert.equal(ALLOWED_BASE_PLANS.has("monthly"), true);
  assert.equal(ALLOWED_BASE_PLANS.has("yearly"), true);
  assert.equal(EXPECTED_PACKAGE_NAME, "com.spk.shubhodaya");
  assert.equal(describeRtdnNotificationType(2), "SUBSCRIPTION_RENEWED");
  assert.equal(describeRtdnNotificationType(12), "SUBSCRIPTION_REVOKED");
});

test("Hotfix migration enforces atomic advisory-locked ownership RPC, tombstones, non-null expiry, and recovery rotation", () => {
  const baseSql = fs.readFileSync(
    path.join(ROOT, "supabase/migrations/20261229000000_phase6b_subscriptions_and_quotas.sql"),
    "utf8",
  );
  assert.match(baseSql, /alter table public\.subscription_entitlements enable row level security/i);
  assert.match(baseSql, /purchase_token_hash text not null unique/i);
  assert.doesNotMatch(baseSql, /\braw_purchase_token\b/i);

  const hotfixSql = fs.readFileSync(
    path.join(ROOT, "supabase/migrations/20261229120000_phase6b_hotfix_atomic_billing.sql"),
    "utf8",
  );
  assert.match(hotfixSql, /verify_and_upsert_subscription/i);
  assert.match(hotfixSql, /update_subscription_from_rtdn/i);
  assert.match(hotfixSql, /set_subscription_recovery_code/i);
  assert.match(hotfixSql, /pg_advisory_xact_lock/i);
  assert.match(hotfixSql, /for update/i);
  assert.match(hotfixSql, /tombstoned_deleted_account/i);
  assert.match(hotfixSql, /conflict_owned_by_another_user/i);
  assert.match(hotfixSql, /expiry_time is not null\s+and expiry_time > v_now/i);
  assert.match(hotfixSql, /base_plan_id in \('monthly', 'yearly'\)/i);
  assert.match(hotfixSql, /RECOVERY_LINK/i);
  assert.match(hotfixSql, /recovery_code_hash = p_new_recovery_code_hash/i);
  assert.match(hotfixSql, /revoke all on function public\.verify_and_upsert_subscription[\s\S]*from public, anon, authenticated/i);
  assert.doesNotMatch(hotfixSql, /\braw_purchase_token\b/i);
});

test("Edge Functions use atomic RPCs, expose billingReady, and never log purchase tokens or recovery codes", () => {
  const verifyFn = fs.readFileSync(path.join(ROOT, "supabase/functions/billing-verify/index.ts"), "utf8");
  const statusFn = fs.readFileSync(path.join(ROOT, "supabase/functions/billing-status/index.ts"), "utf8");
  const rtdnFn = fs.readFileSync(path.join(ROOT, "supabase/functions/billing-rtdn/index.ts"), "utf8");
  const aiProxyFn = fs.readFileSync(path.join(ROOT, "supabase/functions/ai-proxy/index.ts"), "utf8");
  const deleteFn = fs.readFileSync(path.join(ROOT, "supabase/functions/delete-account/index.ts"), "utf8");

  for (const [name, src] of [
    ["billing-verify", verifyFn],
    ["billing-status", statusFn],
    ["billing-rtdn", rtdnFn],
  ]) {
    assert.doesNotMatch(src, /console\.(log|warn|error)\([^)]*purchaseToken/i, `${name} must not log purchaseToken`);
    assert.doesNotMatch(src, /console\.(log|warn|error)\([^)]*recoveryCode/i, `${name} must not log recoveryCode`);
  }

  // Verify separate lookup + upsert race pattern was eliminated from billing-verify.
  assert.doesNotMatch(verifyFn, /\.from\("subscription_entitlements"\)/);
  assert.match(verifyFn, /rpc\("verify_and_upsert_subscription"/);
  assert.match(verifyFn, /token_tombstoned_deleted_account/);
  assert.match(verifyFn, /token_owned_by_another_user/);
  assert.match(verifyFn, /rotatedRecoveryCode/);
  assert.match(verifyFn, /billing_recovery/);
  assert.match(verifyFn, /409/);

  assert.match(statusFn, /billingReady/);
  assert.match(statusFn, /obfuscatedAccountId/);
  assert.match(statusFn, /issue_recovery_code/);
  assert.match(statusFn, /set_subscription_recovery_code/);
  assert.match(statusFn, /get_user_active_entitlement/);

  assert.match(rtdnFn, /verifyPubSubOidc/);
  assert.match(rtdnFn, /update_subscription_from_rtdn/);
  assert.match(rtdnFn, /if \(!parsed\.valid\)/);

  assert.match(aiProxyFn, /try_consume_ai_pandit_quota/);
  assert.match(aiProxyFn, /refund_ai_pandit_quota/);
  assert.match(deleteFn, /subscriptionNote/);
});
