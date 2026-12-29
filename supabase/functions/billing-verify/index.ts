import {
  authenticateRequest,
  enforceRateAndQuota,
  jsonResponse,
  readPositiveIntEnv,
  sha256Hex,
} from "../_shared/security.ts";
import {
  buildNextUtcMidnightIso,
  checkTokenOwnership,
  EXPECTED_PACKAGE_NAME,
  EXPECTED_PRODUCT_ID,
  fetchPlaySubscriptionV2,
  getPlayApiAccessToken,
  parsePlaySubscriptionV2,
  resolvePanditDailyLimit,
} from "../_shared/billing.ts";

interface VerifyRequestBody {
  packageName?: unknown;
  productId?: unknown;
  purchaseToken?: unknown;
  isRestore?: unknown;
}

const TOKEN_FORMAT_REGEX = /^[A-Za-z0-9._\-:=+/]{16,4096}$/;

function logSanitized(event: string, meta: Record<string, string | number | boolean | null>) {
  // Never log raw purchase tokens, credentials, or user JWTs.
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

  const tokenHash = await sha256Hex(`play:${packageName}:${purchaseToken}`);

  // Reject cross-user token replay before updating entitlements.
  const { data: existingRow, error: existingErr } = await ctx.db
    .from("subscription_entitlements")
    .select("user_id, product_id, status")
    .eq("purchase_token_hash", tokenHash)
    .maybeSingle();

  if (existingErr) {
    logSanitized("billing_verify_lookup_failed", { code: existingErr.code ?? "unknown" });
    return jsonResponse({ error: "lookup_failed", message: "Unable to verify subscription state." }, 503);
  }

  const ownership = checkTokenOwnership(existingRow?.user_id as string | undefined, ctx.userId);
  if (!ownership.allowed) {
    logSanitized("billing_verify_replay_blocked", { productId, isRestore });
    return jsonResponse(
      {
        error: ownership.reason,
        message: "This subscription is already linked to another account.",
      },
      409,
    );
  }

  // Block replay of previously tombstoned (deleted-account) tokens by a different user if needed;
  // allow Play API check first to confirm current validity.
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

  const nowIso = new Date().toISOString();
  const { error: upsertErr } = await ctx.db
    .from("subscription_entitlements")
    .upsert(
      {
        user_id: ctx.userId,
        purchase_token_hash: tokenHash,
        package_name: packageName,
        product_id: parsed.productId,
        base_plan_id: parsed.basePlanId,
        subscription_state: parsed.subscriptionState,
        tier: parsed.tier,
        status: parsed.status,
        auto_renewing: parsed.autoRenewing,
        acknowledged: parsed.acknowledged,
        expiry_time: parsed.expiryTimeIso,
        last_verified_at: nowIso,
        last_event_source: isRestore ? "restore" : "client_verify",
        updated_at: nowIso,
      },
      { onConflict: "purchase_token_hash" },
    );

  if (upsertErr) {
    logSanitized("billing_verify_upsert_failed", { code: upsertErr.code ?? "unknown" });
    return jsonResponse({ error: "persistence_failed", message: "Unable to save verified subscription." }, 503);
  }

  const eventKey = `${isRestore ? "restore" : "verify"}:${tokenHash}:${parsed.subscriptionState}:${parsed.expiryTimeIso ?? "none"}`;
  await ctx.db
    .from("subscription_events_audit")
    .upsert(
      {
        event_key: eventKey,
        purchase_token_hash: tokenHash,
        source: isRestore ? "restore" : "client_verify",
        event_type: parsed.subscriptionState,
        resulting_status: parsed.status,
      },
      { onConflict: "event_key", ignoreDuplicates: true },
    );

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

  return jsonResponse({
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
    },
    quota: {
      tier: parsed.tier,
      used: Number(quotaData.used ?? 0),
      limit: Number(quotaData.limit ?? dailyLimit),
      remaining: Number(quotaData.remaining ?? dailyLimit),
      resetAt: String(quotaData.resetAt ?? buildNextUtcMidnightIso()),
    },
    shouldAcknowledge: parsed.shouldAcknowledge,
  });
});
