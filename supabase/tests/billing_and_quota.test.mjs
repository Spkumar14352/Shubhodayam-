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
  evaluateOwnershipClaim,
  EXPECTED_PACKAGE_NAME,
  EXPECTED_PRODUCT_ID,
  generateRecoveryCode,
  isGoldEntitlementValid,
  normalizeRecoveryCode,
  parsePlaySubscriptionV2,
  resolveBillingReadiness,
  resolvePanditDailyLimit,
  verifyPlayApiAuthorization,
} from "../functions/_shared/billing.ts";

const ROOT = path.resolve(import.meta.dirname, "../..");

const HASH_A = "a".repeat(64);
const HASH_B = "b".repeat(64);
const HASH_C = "c".repeat(64);
const HASH_R1 = "1".repeat(64);
const HASH_R2 = "2".repeat(64);
const HASH_R3 = "3".repeat(64);
const HASH_ATTACKER = "f".repeat(64);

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
  }

  const mismatch = parsePlaySubscriptionV2({
    subscriptionState: "SUBSCRIPTION_STATE_ACTIVE",
    lineItems: [{ productId: "other_product", expiryTime: futureIso, offerDetails: { basePlanId: "monthly" } }],
  });
  assert.equal(mismatch.valid, false);
  assert.equal(mismatch.reason, "product_mismatch");
});

test("First-time claim strictly enforces Google Play obfuscated account binding", () => {
  // Missing external account binding from Play -> rejected.
  const missingPlayBinding = evaluateOwnershipClaim(null, {
    requestingUserId: "user-a",
    currentOwnerBindingHash: HASH_A,
    externalAccountIdHash: null,
  });
  assert.equal(missingPlayBinding.outcome, "account_binding_mismatch");
  assert.equal(missingPlayBinding.nextState, null);

  // Mismatched external account binding (token hijacked before buyer verified) -> rejected.
  const wrongUserClaim = evaluateOwnershipClaim(null, {
    requestingUserId: "user-attacker",
    currentOwnerBindingHash: HASH_ATTACKER,
    externalAccountIdHash: HASH_A,
  });
  assert.equal(wrongUserClaim.outcome, "account_binding_mismatch");
  assert.equal(wrongUserClaim.nextState, null);

  // Matching binding -> created with immutable originalPlayAccountBindingHash.
  const validFirstClaim = evaluateOwnershipClaim(null, {
    requestingUserId: "user-a",
    currentOwnerBindingHash: HASH_A,
    externalAccountIdHash: HASH_A,
  });
  assert.equal(validFirstClaim.outcome, "created");
  assert.equal(validFirstClaim.nextState.ownerUserId, "user-a");
  assert.equal(validFirstClaim.nextState.currentOwnerBindingHash, HASH_A);
  assert.equal(validFirstClaim.nextState.originalPlayAccountBindingHash, HASH_A);
});

test("Repeated legitimate recovery works across multiple reinstalls (A -> B -> C) while preserving immutable original Play binding and blocking unauthorized transfers", () => {
  // Initial purchase bound to Play account A.
  const created = evaluateOwnershipClaim(null, {
    requestingUserId: "user-a",
    currentOwnerBindingHash: HASH_A,
    externalAccountIdHash: HASH_A,
  });
  assert.equal(created.outcome, "created");
  const stateWithR1 = { ...created.nextState, recoveryCodeHash: HASH_R1 };

  // Unauthorized transfer attempts (no code, wrong code, missing Play binding, mismatched Play binding).
  assert.equal(
    evaluateOwnershipClaim(stateWithR1, {
      requestingUserId: "user-attacker",
      currentOwnerBindingHash: HASH_ATTACKER,
      externalAccountIdHash: HASH_A,
    }).outcome,
    "conflict_owned_by_another_user",
  );
  assert.equal(
    evaluateOwnershipClaim(stateWithR1, {
      requestingUserId: "user-attacker",
      currentOwnerBindingHash: HASH_ATTACKER,
      externalAccountIdHash: HASH_A,
      recoveryCodeHash: HASH_ATTACKER,
      newRecoveryCodeHash: HASH_R2,
    }).outcome,
    "conflict_owned_by_another_user",
  );
  assert.equal(
    evaluateOwnershipClaim(stateWithR1, {
      requestingUserId: "user-b",
      currentOwnerBindingHash: HASH_B,
      externalAccountIdHash: null,
      recoveryCodeHash: HASH_R1,
      newRecoveryCodeHash: HASH_R2,
    }).outcome,
    "conflict_owned_by_another_user",
  );
  assert.equal(
    evaluateOwnershipClaim(stateWithR1, {
      requestingUserId: "user-b",
      currentOwnerBindingHash: HASH_B,
      externalAccountIdHash: HASH_B,
      recoveryCodeHash: HASH_R1,
      newRecoveryCodeHash: HASH_R2,
    }).outcome,
    "conflict_owned_by_another_user",
  );

  // Reinstall #1: A -> B with valid R1 and Play still reporting original binding A.
  const rec1 = evaluateOwnershipClaim(stateWithR1, {
    requestingUserId: "user-b",
    currentOwnerBindingHash: HASH_B,
    externalAccountIdHash: HASH_A,
    recoveryCodeHash: HASH_R1,
    newRecoveryCodeHash: HASH_R2,
  });
  assert.equal(rec1.outcome, "recovered");
  assert.equal(rec1.nextState.ownerUserId, "user-b");
  assert.equal(rec1.nextState.currentOwnerBindingHash, HASH_B);
  assert.equal(rec1.nextState.originalPlayAccountBindingHash, HASH_A);
  assert.equal(rec1.nextState.recoveryCodeHash, HASH_R2);

  // Stale recovery code R1 cannot be replayed after rotation.
  const staleReplay = evaluateOwnershipClaim(rec1.nextState, {
    requestingUserId: "user-attacker",
    currentOwnerBindingHash: HASH_ATTACKER,
    externalAccountIdHash: HASH_A,
    recoveryCodeHash: HASH_R1,
    newRecoveryCodeHash: HASH_R3,
  });
  assert.equal(staleReplay.outcome, "conflict_owned_by_another_user");

  // Same-owner refresh for B preserves original Play binding A (does NOT overwrite with B).
  const refreshB = evaluateOwnershipClaim(rec1.nextState, {
    requestingUserId: "user-b",
    currentOwnerBindingHash: HASH_B,
    externalAccountIdHash: HASH_A,
  });
  assert.equal(refreshB.outcome, "updated_same_owner");
  assert.equal(refreshB.nextState.originalPlayAccountBindingHash, HASH_A);
  assert.equal(refreshB.nextState.currentOwnerBindingHash, HASH_B);

  // Reinstall #2: B -> C with rotated code R2 and Play STILL reporting original binding A!
  const rec2 = evaluateOwnershipClaim(refreshB.nextState, {
    requestingUserId: "user-c",
    currentOwnerBindingHash: HASH_C,
    externalAccountIdHash: HASH_A,
    recoveryCodeHash: HASH_R2,
    newRecoveryCodeHash: HASH_R3,
  });
  assert.equal(rec2.outcome, "recovered");
  assert.equal(rec2.nextState.ownerUserId, "user-c");
  assert.equal(rec2.nextState.currentOwnerBindingHash, HASH_C);
  assert.equal(rec2.nextState.originalPlayAccountBindingHash, HASH_A);
  assert.equal(rec2.nextState.recoveryCodeHash, HASH_R3);
});

test("verifyPlayApiAuthorization and resolveBillingReadiness reject credential-presence-only readiness and keep checkout disabled by default", async () => {
  const validCredsJson = JSON.stringify({
    client_email: "billing-test@example.iam.gserviceaccount.com",
    private_key: "placeholder_test_value_not_a_real_key",
  });

  // Missing or malformed credentials -> not authorized.
  assert.equal(
    (await verifyPlayApiAuthorization(EXPECTED_PACKAGE_NAME, EXPECTED_PRODUCT_ID, "")).reason,
    "credentials_missing",
  );
  assert.equal(
    (await verifyPlayApiAuthorization(EXPECTED_PACKAGE_NAME, EXPECTED_PRODUCT_ID, "{bad-json")).reason,
    "credentials_invalid",
  );
  assert.equal(
    (await verifyPlayApiAuthorization(EXPECTED_PACKAGE_NAME, EXPECTED_PRODUCT_ID, JSON.stringify({ client_email: "a@b" }))).reason,
    "credentials_invalid",
  );

  // OAuth failure -> not authorized.
  const oauthFail = await verifyPlayApiAuthorization(EXPECTED_PACKAGE_NAME, EXPECTED_PRODUCT_ID, validCredsJson, {
    getAccessTokenFn: async () => {
      throw new Error("invalid_grant");
    },
  });
  assert.equal(oauthFail.authorized, false);
  assert.equal(oauthFail.reason, "oauth_failed");

  // Play API 403 unauthorized -> not authorized even with valid OAuth token.
  const playForbidden = await verifyPlayApiAuthorization(EXPECTED_PACKAGE_NAME, EXPECTED_PRODUCT_ID, validCredsJson, {
    getAccessTokenFn: async () => "fake-access-token",
    fetchFn: async () => new Response("{}", { status: 403 }),
  });
  assert.equal(playForbidden.authorized, false);
  assert.equal(playForbidden.reason, "play_unauthorized");

  // Play API 404 product missing -> not authorized.
  const playNotFound = await verifyPlayApiAuthorization(EXPECTED_PACKAGE_NAME, EXPECTED_PRODUCT_ID, validCredsJson, {
    getAccessTokenFn: async () => "fake-access-token",
    fetchFn: async () => new Response("{}", { status: 404 }),
  });
  assert.equal(playNotFound.authorized, false);
  assert.equal(playNotFound.reason, "product_not_found");

  // Play API 200 authorized, BUT BILLING_CHECKOUT_ENABLED omitted -> billingReady stays FALSE.
  const playOk = await verifyPlayApiAuthorization(EXPECTED_PACKAGE_NAME, EXPECTED_PRODUCT_ID, validCredsJson, {
    getAccessTokenFn: async () => "fake-access-token",
    fetchFn: async () => new Response(JSON.stringify({ productId: EXPECTED_PRODUCT_ID }), { status: 200 }),
  });
  assert.equal(playOk.authorized, true);
  assert.equal(playOk.reason, "authorized");

  const disabledByDefault = resolveBillingReadiness({ playApiCheck: playOk });
  assert.equal(disabledByDefault.billingReady, false);
  assert.equal(disabledByDefault.playApiAuthorized, true);
  assert.equal(disabledByDefault.checkoutEnabled, false);
  assert.equal(disabledByDefault.reason, "checkout_disabled_pending_verification");

  const blockedWhenUnauthorized = resolveBillingReadiness({
    playApiCheck: playForbidden,
    checkoutEnabledEnv: "true",
  });
  assert.equal(blockedWhenUnauthorized.billingReady, false);
  assert.equal(blockedWhenUnauthorized.playApiAuthorized, false);

  const readyWhenBothTrue = resolveBillingReadiness({
    playApiCheck: playOk,
    checkoutEnabledEnv: "true",
  });
  assert.equal(readyWhenBothTrue.billingReady, true);
  assert.equal(readyWhenBothTrue.playApiAuthorized, true);
  assert.equal(readyWhenBothTrue.checkoutEnabled, true);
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

test("Token ownership guard, recovery code formatting, and obfuscated account IDs preserve invariants", async () => {
  assert.deepEqual(checkTokenOwnership(null, "user-a", { originalPlayBindingMatches: true }), {
    allowed: true,
    transferred: false,
  });
  assert.deepEqual(checkTokenOwnership(null, "user-a", { originalPlayBindingMatches: false }), {
    allowed: false,
    reason: "account_binding_mismatch",
  });
  assert.deepEqual(checkTokenOwnership("user-a", "user-b"), {
    allowed: false,
    reason: "token_owned_by_another_user",
  });
  assert.deepEqual(checkTokenOwnership("user-a", "user-b", { recoveryProofVerified: true, originalPlayBindingMatches: true }), {
    allowed: true,
    transferred: true,
  });

  const code = generateRecoveryCode();
  assert.match(code, /^SHUB-[2-9A-HJ-NP-Z]{4}-[2-9A-HJ-NP-Z]{4}-[2-9A-HJ-NP-Z]{4}-[2-9A-HJ-NP-Z]{4}$/);
  assert.ok(normalizeRecoveryCode(code));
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

test("Final binding migration and Edge Functions enforce first-claim binding, immutable Play binding, live API authorization, and zero secret logging", () => {
  const finalSql = fs.readFileSync(
    path.join(ROOT, "supabase/migrations/20261229140000_phase6b_final_binding_and_recovery.sql"),
    "utf8",
  );
  assert.match(finalSql, /original_play_account_binding_hash text/i);
  assert.match(finalSql, /FIRST_CLAIM_BINDING_MISMATCH/i);
  assert.match(finalSql, /SAME_OWNER_BINDING_MISMATCH/i);
  assert.match(finalSql, /account_binding_mismatch/i);
  assert.match(finalSql, /p_external_account_id_hash <> p_account_binding_hash/i);
  assert.match(finalSql, /v_existing\.original_play_account_binding_hash = p_external_account_id_hash/i);
  assert.match(finalSql, /p_new_recovery_code_hash <> p_recovery_code_hash/i);
  assert.match(finalSql, /original_play_account_binding_hash is intentionally NOT modified/i);
  assert.match(finalSql, /revoke all on function public\.verify_and_upsert_subscription[\s\S]*from public, anon, authenticated/i);
  assert.doesNotMatch(finalSql, /\braw_purchase_token\b/i);

  const verifyFn = fs.readFileSync(path.join(ROOT, "supabase/functions/billing-verify/index.ts"), "utf8");
  const statusFn = fs.readFileSync(path.join(ROOT, "supabase/functions/billing-status/index.ts"), "utf8");
  const rtdnFn = fs.readFileSync(path.join(ROOT, "supabase/functions/billing-rtdn/index.ts"), "utf8");

  for (const [name, src] of [
    ["billing-verify", verifyFn],
    ["billing-status", statusFn],
    ["billing-rtdn", rtdnFn],
  ]) {
    assert.doesNotMatch(src, /console\.(log|warn|error)\([^)]*purchaseToken/i, `${name} must not log purchaseToken`);
    assert.doesNotMatch(src, /console\.(log|warn|error)\([^)]*recoveryCode/i, `${name} must not log recoveryCode`);
  }

  assert.doesNotMatch(verifyFn, /\.from\("subscription_entitlements"\)/);
  assert.match(verifyFn, /rpc\("verify_and_upsert_subscription"/);
  assert.match(verifyFn, /account_binding_mismatch/);
  assert.match(verifyFn, /token_tombstoned_deleted_account/);
  assert.match(verifyFn, /token_owned_by_another_user/);

  assert.match(statusFn, /verifyPlayApiAuthorization/);
  assert.match(statusFn, /resolveBillingReadiness/);
  assert.match(statusFn, /BILLING_CHECKOUT_ENABLED/);
  assert.match(statusFn, /playApiAuthorized/);
  assert.match(statusFn, /checkoutEnabled/);
  assert.match(statusFn, /billingReadinessReason/);
  assert.doesNotMatch(
    statusFn,
    /const billingReady = Boolean\(Deno\.env\.get\("GOOGLE_PLAY_SERVICE_ACCOUNT_JSON"\)/,
  );

  assert.match(rtdnFn, /verifyPubSubOidc/);
  assert.match(rtdnFn, /update_subscription_from_rtdn/);
});
