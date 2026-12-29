import {
  authenticateRequest,
  enforceRateAndQuota,
  jsonResponse,
  readPositiveIntEnv,
  sha256Hex,
} from "../_shared/security.ts";
import {
  buildNextUtcMidnightIso,
  computeObfuscatedAccountId,
  EXPECTED_PACKAGE_NAME,
  EXPECTED_PRODUCT_ID,
  fetchPlaySubscriptionV2,
  generateRecoveryCode,
  getPlayApiAccessToken,
  normalizeRecoveryCode,
  parsePlaySubscriptionV2,
  resolvePanditDailyLimit,
} from "../_shared/billing.ts";

interface VerifyRequestBody {
  packageName?: unknown;
  productId?: unknown;
  purchaseToken?: unknown;
  isRestore?: unknown;
  recoveryCode?: unknown;
}

const TOKEN_FORMAT_REGEX = /^[A-Za-z0-9._\-:=+/]{16,4096}$/;

function logSanitized(event: string, meta: Record<string, string | number | boolean | null>) {
  // Never log raw purchase tokens, recovery codes, credentials, or user JWTs.
  console.warn(JSON.stringify({ event, ...meta }));
}

Deno.serve(async (req) => {
  if (req.method !== "POST") {
    return jsonResponse({ error: "Method not allowed" }, 405, { Allow: "POST" });
  }

  const auth = await authenticateRequest(req);
  if (!auth.ok) return auth.response;
  const { ctx } = auth;

  const rate = await enforceRateAndQuota(
    ctx,
    {
      scope: "billing_verify",
      perUserPerMinute: readPositiveIntEnv("BILLING_VERIFY_RATE_USER_PER_MIN", 10),
      perIpPerMinute: readPositiveIntEnv("BILLING_VERIFY_RATE_IP_PER_MIN", 25),
    },
    { checkRateLimits: true, checkGlobalUpstreamQuota: false },
  );
  if (!rate.allowed) {
    return jsonResponse(
      { error: "rate_limited", message: "Too many verification attempts. Please retry shortly." },
      429,
      { "Retry-After": "60" },
    );
  }

  let body: VerifyRequestBody;
  try {
    body = (await req.json()) as VerifyRequestBody;
  } catch {
    return jsonResponse({ error: "invalid_json", message: "Malformed JSON request." }, 400);
  }

  const packageName = typeof body.packageName === "string" ? body.packageName.trim() : "";
  const productId = typeof body.productId === "string" ? body.productId.trim() : "";
  const purchaseToken = typeof body.purchaseToken === "string" ? body.purchaseToken.trim() : "";
  const isRestore = body.isRestore === true;
  const rawRecoveryCode = body.recoveryCode;
  const hasRecoveryInput = typeof rawRecoveryCode === "string" && rawRecoveryCode.trim().length > 0;
  const normalizedRecoveryCode = hasRecoveryInput ? normalizeRecoveryCode(rawRecoveryCode) : null;

  if (packageName !== EXPECTED_PACKAGE_NAME || productId !== EXPECTED_PRODUCT_ID) {
    return jsonResponse(
      { error: "invalid_product", message: "Unsupported package or subscription product." },
      400,
    );
  }
  if (!TOKEN_FORMAT_REGEX.test(purchaseToken)) {
    return jsonResponse(
      { error: "invalid_purchase_token", message: "Invalid purchase token format." },
      400,
    );
  }
  if (hasRecoveryInput && !normalizedRecoveryCode) {
    return jsonResponse(
      { error: "invalid_recovery_code", message: "Recovery code format is invalid." },
      400,
    );
  }

  // Apply stricter rate limits whenever a recovery code claim is attempted.
  if (normalizedRecoveryCode) {
    const recoveryRate = await enforceRateAndQuota(
      ctx,
      {
        scope: "billing_recovery",
        perUserPerMinute: readPositiveIntEnv("BILLING_RECOVERY_RATE_USER_PER_MIN", 5),
        perIpPerMinute: readPositiveIntEnv("BILLING_RECOVERY_RATE_IP_PER_MIN", 10),
      },
      { checkRateLimits: true, checkGlobalUpstreamQuota: false },
    );
    if (!recoveryRate.allowed) {
      return jsonResponse(
        { error: "rate_limited", message: "Too many recovery attempts. Please wait a minute and retry." },
        429,
        { "Retry-After": "60" },
      );
    }
  }

  const serviceAccountJson = Deno.env.get("GOOGLE_PLAY_SERVICE_ACCOUNT_JSON")?.trim();
  if (!serviceAccountJson) {
    logSanitized("billing_verify_missing_secret", { productId });
    return jsonResponse(
      {
        error: "billing_backend_not_configured",
        message: "Google Play verification is not yet configured on the server.",
      },
      503,
    );
  }

  let accessToken: string;
  try {
    accessToken = await getPlayApiAccessToken(serviceAccountJson);
  } catch {
    logSanitized("billing_verify_oauth_failed", { productId });
    return jsonResponse(
      { error: "play_auth_failed", message: "Unable to authenticate with Google Play." },
      503,
    );
  }

  const playRes = await fetchPlaySubscriptionV2(packageName, purchaseToken, accessToken);
  if (!playRes.ok) {
    logSanitized("billing_verify_play_api_failed", { status: playRes.status, reason: playRes.reason });
    const httpCode = playRes.status === 400 || playRes.status === 404 || playRes.status === 410 ? 400 : 503;
    return jsonResponse(
      {
        error: playRes.reason,
        message: "Google Play could not confirm this purchase token.",
      },
      httpCode,
    );
  }

  const parsed = parsePlaySubscriptionV2(playRes.data, EXPECTED_PRODUCT_ID);
  if (!parsed.valid) {
    logSanitized("billing_verify_parse_rejected", { reason: parsed.reason ?? "invalid" });
    return jsonResponse(
      { error: parsed.reason ?? "invalid_subscription", message: "Purchase does not match Shubhodayam Gold." },
      400,
    );
  }

  const tokenHash = await sha256Hex(`play:${packageName}:${purchaseToken}`);
  const accountPepper = Deno.env.get("BILLING_ACCOUNT_BINDING_PEPPER")?.trim() || "shubhodayam_play_v1";
  const expectedObfuscatedId = await computeObfuscatedAccountId(ctx.userId, accountPepper);
  const accountBindingHash = await sha256Hex(`acct_bind:${expectedObfuscatedId}`);
  const externalAccountIdHash = parsed.obfuscatedExternalAccountId
    ? await sha256Hex(`acct_bind:${parsed.obfuscatedExternalAccountId}`)
    : null;

  const recoveryCodeHash = normalizedRecoveryCode
    ? await sha256Hex(`recovery:${normalizedRecoveryCode}`)
    : null;
  const rotatedRecoveryCode = recoveryCodeHash ? generateRecoveryCode() : null;
  const rotatedNormalized = rotatedRecoveryCode ? normalizeRecoveryCode(rotatedRecoveryCode) : null;
  const newRecoveryCodeHash = rotatedNormalized
    ? await sha256Hex(`recovery:${rotatedNormalized}`)
    : null;

  const nowIso = new Date().toISOString();
  const source = isRestore ? "restore" : "client_verify";
  const eventKey = `${source}:${tokenHash}:${parsed.subscriptionState}:${parsed.expiryTimeIso ?? "none"}`;

  // Single atomic, advisory-locked database transaction preventing concurrent ownership races.
  const { data: rpcData, error: rpcErr } = await ctx.db.rpc("verify_and_upsert_subscription", {
    p_user_id: ctx.userId,
    p_purchase_token_hash: tokenHash,
    p_package_name: packageName,
    p_product_id: parsed.productId,
    p_base_plan_id: parsed.basePlanId,
    p_subscription_state: parsed.subscriptionState,
    p_tier: parsed.tier,
    p_status: parsed.status,
    p_auto_renewing: parsed.autoRenewing,
    p_acknowledged: parsed.acknowledged,
    p_expiry_time: parsed.expiryTimeIso,
    p_source: source,
    p_event_key: eventKey,
    p_account_binding_hash: accountBindingHash,
    p_external_account_id_hash: externalAccountIdHash,
    p_recovery_code_hash: recoveryCodeHash,
    p_new_recovery_code_hash: newRecoveryCodeHash,
  });

  if (rpcErr) {
    logSanitized("billing_verify_rpc_failed", { code: rpcErr.code ?? "unknown" });
    return jsonResponse({ error: "persistence_failed", message: "Unable to save verified subscription." }, 503);
  }

  const outcome = String((rpcData as Record<string, unknown> | null)?.outcome ?? "");
  if (outcome === "account_binding_mismatch") {
    logSanitized("billing_verify_binding_mismatch", { productId, isRestore });
    return jsonResponse(
      {
        error: "account_binding_mismatch",
        message: "This purchase is not bound to the verified Google Play account for this claim.",
      },
      409,
    );
  }
  if (outcome === "conflict_owned_by_another_user") {
    logSanitized("billing_verify_replay_blocked", { productId, isRestore, hasRecoveryInput });
    return jsonResponse(
      {
        error: "token_owned_by_another_user",
        message: hasRecoveryInput
          ? "Recovery code did not match this subscription's owning account."
          : "This subscription is already linked to another account. Enter your saved Recovery Code to transfer it.",
      },
      409,
    );
  }
  if (outcome === "tombstoned_deleted_account") {
    logSanitized("billing_verify_tombstoned_blocked", { productId });
    return jsonResponse(
      {
        error: "token_tombstoned_deleted_account",
        message: "This purchase belonged to a deleted account and cannot be claimed automatically. Contact support for assistance.",
      },
      409,
    );
  }
  if (outcome !== "created" && outcome !== "updated_same_owner" && outcome !== "recovered") {
    logSanitized("billing_verify_invalid_outcome", { outcome: outcome || "empty" });
    return jsonResponse(
      { error: "invalid_subscription", message: "Subscription verification failed validation checks." },
      400,
    );
  }

  const dailyLimit = resolvePanditDailyLimit(
    parsed.tier,
    Deno.env.get("AI_PANDIT_FREE_DAILY_LIMIT"),
    Deno.env.get("AI_PANDIT_GOLD_DAILY_LIMIT"),
  );
  const quotaRes = await ctx.db.rpc("get_ai_pandit_quota_status", {
    p_quota_key: `ai_pandit:user:${ctx.userId}`,
    p_max_requests: dailyLimit,
  });
  const quotaData = (quotaRes.data ?? {}) as Record<string, unknown>;

  const responseBody: Record<string, unknown> = {
    userId: ctx.userId,
    outcome,
    entitlement: {
      tier: parsed.tier,
      status: parsed.status,
      productId: parsed.productId,
      basePlanId: parsed.basePlanId,
      expiryTime: parsed.expiryTimeIso,
      expiryTimeEpochMs: parsed.expiryTimeEpochMs,
      autoRenewing: parsed.autoRenewing,
      verified: true,
      lastVerifiedAt: nowIso,
      hasRecoveryCode: Boolean((rpcData as Record<string, unknown> | null)?.hasRecoveryCode),
    },
    quota: {
      tier: parsed.tier,
      used: Number(quotaData.used ?? 0),
      limit: Number(quotaData.limit ?? dailyLimit),
      remaining: Number(quotaData.remaining ?? dailyLimit),
      resetAt: String(quotaData.resetAt ?? buildNextUtcMidnightIso()),
    },
    shouldAcknowledge: parsed.shouldAcknowledge,
  };

  if (outcome === "recovered" && rotatedRecoveryCode) {
    // Return the newly rotated single-use recovery code once over HTTPS no-store.
    responseBody.rotatedRecoveryCode = rotatedRecoveryCode;
  }

  return jsonResponse(responseBody);
});
