import assert from "node:assert/strict";
import fs from "node:fs";
import path from "node:path";
import test from "node:test";
import {
  ALLOWED_BASE_PLANS,
  buildNextUtcMidnightIso,
  checkTokenOwnership,
  DEFAULT_FREE_AI_DAILY_LIMIT,
  DEFAULT_GOLD_AI_DAILY_LIMIT,
  describeRtdnNotificationType,
  EXPECTED_PACKAGE_NAME,
  EXPECTED_PRODUCT_ID,
  parsePlaySubscriptionV2,
  resolvePanditDailyLimit,
} from "../functions/_shared/billing.ts";

const ROOT = path.resolve(import.meta.dirname, "../..");

test("Play API v2 parser unlocks Gold only for verified active/grace/unexpired canceled subscriptions", () => {
  const futureIso = new Date(Date.now() + 7 * 24 * 60 * 60 * 1000).toISOString();
  const pastIso = new Date(Date.now() - 24 * 60 * 60 * 1000).toISOString();

  const active = parsePlaySubscriptionV2({
    subscriptionState: "SUBSCRIPTION_STATE_ACTIVE",
    acknowledgementState: "ACKNOWLEDGEMENT_STATE_PENDING",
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
    lineItems: [{ productId: EXPECTED_PRODUCT_ID, expiryTime: futureIso }],
  });
  assert.equal(canceledPaidPeriod.tier, "GOLD");
  assert.equal(canceledPaidPeriod.autoRenewing, false);

  const expiredCanceled = parsePlaySubscriptionV2({
    subscriptionState: "SUBSCRIPTION_STATE_CANCELED",
    lineItems: [{ productId: EXPECTED_PRODUCT_ID, expiryTime: pastIso }],
  });
  assert.equal(expiredCanceled.tier, "FREE");
  assert.equal(expiredCanceled.status, "EXPIRED_OR_REVOKED");
  assert.equal(expiredCanceled.shouldAcknowledge, false);
});

test("Play API v2 parser blocks pending, hold, paused, expired, and mismatched products", () => {
  const futureIso = new Date(Date.now() + 3 * 24 * 60 * 60 * 1000).toISOString();

  const pending = parsePlaySubscriptionV2({
    subscriptionState: "SUBSCRIPTION_STATE_PENDING",
    lineItems: [{ productId: EXPECTED_PRODUCT_ID, expiryTime: futureIso }],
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
      lineItems: [{ productId: EXPECTED_PRODUCT_ID, expiryTime: futureIso }],
    });
    assert.equal(parsed.tier, "FREE", `expected FREE for ${state}`);
    assert.equal(parsed.status, "EXPIRED_OR_REVOKED", `expected EXPIRED_OR_REVOKED for ${state}`);
    assert.equal(parsed.shouldAcknowledge, false);
  }

  const mismatch = parsePlaySubscriptionV2({
    subscriptionState: "SUBSCRIPTION_STATE_ACTIVE",
    lineItems: [{ productId: "other_product", expiryTime: futureIso }],
  });
  assert.equal(mismatch.valid, false);
  assert.equal(mismatch.tier, "FREE");
  assert.equal(mismatch.reason, "product_mismatch");
});

test("Token ownership guard prevents cross-user replay while permitting owner restore", () => {
  assert.deepEqual(checkTokenOwnership(null, "user-a"), { allowed: true });
  assert.deepEqual(checkTokenOwnership("user-a", "user-a"), { allowed: true });
  assert.deepEqual(checkTokenOwnership("user-a", "user-b"), {
    allowed: false,
    reason: "token_owned_by_another_user",
  });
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

test("Phase 6B migration enforces RLS, hashed tokens, service_role-only RPCs, and tombstones", () => {
  const sql = fs.readFileSync(
    path.join(ROOT, "supabase/migrations/20261229000000_phase6b_subscriptions_and_quotas.sql"),
    "utf8",
  );
  assert.match(sql, /alter table public\.subscription_entitlements enable row level security/i);
  assert.match(sql, /alter table public\.subscription_events_audit enable row level security/i);
  assert.match(sql, /alter table public\.subscription_deletion_tombstones enable row level security/i);
  assert.match(sql, /revoke all on table public\.subscription_entitlements from public, anon, authenticated/i);
  assert.match(sql, /purchase_token_hash text not null unique/i);
  assert.match(sql, /event_key text not null unique/i);
  assert.match(sql, /try_consume_ai_pandit_quota/i);
  assert.match(sql, /refund_ai_pandit_quota/i);
  assert.match(sql, /delete_user_account_data/i);
  assert.doesNotMatch(sql, /\braw_purchase_token\b/i);
});

test("Edge Functions never log raw purchase tokens and enforce billing/quota contracts", () => {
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
  }
  assert.match(verifyFn, /GOOGLE_PLAY_SERVICE_ACCOUNT_JSON/);
  assert.match(verifyFn, /checkTokenOwnership/);
  assert.match(verifyFn, /409/);
  assert.match(statusFn, /get_user_active_entitlement/);
  assert.match(rtdnFn, /verifyPubSubOidc/);
  assert.match(aiProxyFn, /try_consume_ai_pandit_quota/);
  assert.match(aiProxyFn, /refund_ai_pandit_quota/);
  assert.match(aiProxyFn, /global_capacity_reached/);
  assert.match(aiProxyFn, /daily_quota_exceeded/);
  assert.match(deleteFn, /subscriptionNote/);
  assert.match(deleteFn, /Google Play/i);
});
