// Shared pure billing helpers for Shubhodayam Google Play Subscriptions v2 verification.
// Zero raw purchase tokens, recovery codes, private keys, or service-account JSONs are ever logged.

export const EXPECTED_PACKAGE_NAME = "com.spk.shubhodaya";
export const EXPECTED_PRODUCT_ID = "shubhodayam_gold";
export const ALLOWED_BASE_PLANS_LIST = ["monthly", "yearly"] as const;
export const ALLOWED_BASE_PLANS = new Set<string>(ALLOWED_BASE_PLANS_LIST);

export const DEFAULT_FREE_AI_DAILY_LIMIT = 3;
export const DEFAULT_GOLD_AI_DAILY_LIMIT = 30;
export const DEFAULT_IP_AI_DAILY_ABUSE_LIMIT = 15;

const RECOVERY_CODE_ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
const RECOVERY_CODE_NORMALIZED_REGEX = /^SHUB[23456789ABCDEFGHJKLMNPQRSTUVWXYZ]{16}$/;
const SHA256_HEX_REGEX = /^[a-f0-9]{64}$/i;

export interface ParsedPlaySubscription {
  valid: boolean;
  reason?: string;
  productId: string;
  basePlanId: string | null;
  subscriptionState: string;
  tier: "FREE" | "GOLD";
  status: "FREE" | "GOLD" | "PENDING" | "EXPIRED_OR_REVOKED";
  autoRenewing: boolean;
  acknowledged: boolean;
  expiryTimeIso: string | null;
  expiryTimeEpochMs: number | null;
  shouldAcknowledge: boolean;
  obfuscatedExternalAccountId: string | null;
}

export interface QuotaSummary {
  tier: "FREE" | "GOLD";
  used: number;
  limit: number;
  remaining: number;
  resetAt: string;
}

export interface PlayApiAuthCheckResult {
  authorized: boolean;
  reason:
    | "authorized"
    | "credentials_missing"
    | "credentials_invalid"
    | "oauth_failed"
    | "play_unauthorized"
    | "product_not_found"
    | "play_probe_failed";
  checkedAtMs: number;
}

export interface BillingReadinessResult {
  billingReady: boolean;
  playApiAuthorized: boolean;
  checkoutEnabled: boolean;
  reason: string;
}

export interface OwnershipRecordState {
  ownerUserId: string;
  currentOwnerBindingHash: string;
  originalPlayAccountBindingHash: string;
  recoveryCodeHash: string | null;
}

export type OwnershipClaimOutcome =
  | {
      outcome: "created" | "updated_same_owner" | "recovered";
      nextState: OwnershipRecordState;
    }
  | {
      outcome: "account_binding_mismatch" | "conflict_owned_by_another_user";
      nextState: OwnershipRecordState | null;
    };

/** Resolves configurable daily AI Pandit question limit for a verified tier. */
export function resolvePanditDailyLimit(
  tier: "FREE" | "GOLD",
  envFreeRaw?: string,
  envGoldRaw?: string,
): number {
  const parsePos = (raw: string | undefined, fallback: number): number => {
    if (!raw) return fallback;
    const n = Number.parseInt(raw.trim(), 10);
    return Number.isFinite(n) && n > 0 ? n : fallback;
  };
  return tier === "GOLD"
    ? parsePos(envGoldRaw, DEFAULT_GOLD_AI_DAILY_LIMIT)
    : parsePos(envFreeRaw, DEFAULT_FREE_AI_DAILY_LIMIT);
}

/**
 * Checks whether an entitlement object strictly qualifies for active Gold access:
 * verified, GOLD tier & status, exact product, allowed base plan, and non-null unexpired expiry.
 */
export function isGoldEntitlementValid(
  entitlement: {
    tier?: unknown;
    status?: unknown;
    productId?: unknown;
    basePlanId?: unknown;
    expiryTimeEpochMs?: unknown;
    verified?: unknown;
  },
  nowMs = Date.now(),
): boolean {
  if (entitlement.verified === false) return false;
  if (entitlement.tier !== "GOLD" || entitlement.status !== "GOLD") return false;
  if (entitlement.productId !== EXPECTED_PRODUCT_ID) return false;
  if (typeof entitlement.basePlanId !== "string" || !ALLOWED_BASE_PLANS.has(entitlement.basePlanId)) {
    return false;
  }
  if (typeof entitlement.expiryTimeEpochMs !== "number" || !Number.isFinite(entitlement.expiryTimeEpochMs)) {
    return false;
  }
  return entitlement.expiryTimeEpochMs > nowMs;
}

/** Validates Google Play Developer API `subscriptionsv2.get` response safely. */
export function parsePlaySubscriptionV2(
  raw: Record<string, unknown> | null | undefined,
  expectedProductId = EXPECTED_PRODUCT_ID,
  nowMs = Date.now(),
): ParsedPlaySubscription {
  const emptyFail = (reason: string): ParsedPlaySubscription => ({
    valid: false,
    reason,
    productId: expectedProductId,
    basePlanId: null,
    subscriptionState: "SUBSCRIPTION_STATE_UNSPECIFIED",
    tier: "FREE",
    status: "EXPIRED_OR_REVOKED",
    autoRenewing: false,
    acknowledged: false,
    expiryTimeIso: null,
    expiryTimeEpochMs: null,
    shouldAcknowledge: false,
    obfuscatedExternalAccountId: null,
  });

  if (!raw || typeof raw !== "object") return emptyFail("empty_play_response");

  const lineItems = Array.isArray(raw.lineItems) ? raw.lineItems : [];
  const matchingItem = lineItems.find((item) => {
    if (!item || typeof item !== "object") return false;
    return (item as Record<string, unknown>).productId === expectedProductId;
  }) as Record<string, unknown> | undefined;

  if (!matchingItem) {
    return emptyFail("product_mismatch");
  }

  const offerDetails = (matchingItem.offerDetails ?? {}) as Record<string, unknown>;
  const rawBasePlanId = typeof offerDetails.basePlanId === "string"
    ? offerDetails.basePlanId.trim()
    : null;
  if (!rawBasePlanId || !ALLOWED_BASE_PLANS.has(rawBasePlanId)) {
    return emptyFail("invalid_base_plan");
  }
  const basePlanId = rawBasePlanId;

  const subscriptionState = typeof raw.subscriptionState === "string"
    ? raw.subscriptionState.trim()
    : "SUBSCRIPTION_STATE_UNSPECIFIED";

  const acknowledgementState = typeof raw.acknowledgementState === "string"
    ? raw.acknowledgementState.trim()
    : "ACKNOWLEDGEMENT_STATE_UNSPECIFIED";
  const acknowledged = acknowledgementState === "ACKNOWLEDGEMENT_STATE_ACKNOWLEDGED";

  const autoRenewingPlan = matchingItem.autoRenewingPlan as Record<string, unknown> | undefined;
  const autoRenewing = Boolean(autoRenewingPlan?.autoRenewEnabled === true);

  const externalIds = (raw.externalAccountIdentifiers ?? {}) as Record<string, unknown>;
  const rawExternalId = typeof externalIds.obfuscatedExternalAccountId === "string"
    ? externalIds.obfuscatedExternalAccountId.trim()
    : "";
  const obfuscatedExternalAccountId = rawExternalId.length > 0 && rawExternalId.length <= 128
    ? rawExternalId
    : null;

  const rawExpiry = typeof matchingItem.expiryTime === "string" ? matchingItem.expiryTime.trim() : null;
  const parsedExpiryMs = rawExpiry ? Date.parse(rawExpiry) : NaN;
  const expiryTimeEpochMs = Number.isFinite(parsedExpiryMs) ? parsedExpiryMs : null;
  const expiryTimeIso = expiryTimeEpochMs !== null ? new Date(expiryTimeEpochMs).toISOString() : null;
  // Null or missing expiry timestamps MUST NEVER grant Gold access.
  const hasValidUnexpiredExpiry = expiryTimeEpochMs !== null && expiryTimeEpochMs > nowMs;

  let tier: "FREE" | "GOLD" = "FREE";
  let status: "FREE" | "GOLD" | "PENDING" | "EXPIRED_OR_REVOKED" = "EXPIRED_OR_REVOKED";

  switch (subscriptionState) {
    case "SUBSCRIPTION_STATE_ACTIVE":
    case "SUBSCRIPTION_STATE_IN_GRACE_PERIOD":
      if (hasValidUnexpiredExpiry) {
        tier = "GOLD";
        status = "GOLD";
      } else {
        tier = "FREE";
        status = "EXPIRED_OR_REVOKED";
      }
      break;
    case "SUBSCRIPTION_STATE_CANCELED":
      // Canceled subscriptions remain active strictly until the verified paid expiry timestamp.
      if (hasValidUnexpiredExpiry) {
        tier = "GOLD";
        status = "GOLD";
      } else {
        tier = "FREE";
        status = "EXPIRED_OR_REVOKED";
      }
      break;
    case "SUBSCRIPTION_STATE_PENDING":
      tier = "FREE";
      status = "PENDING";
      break;
    case "SUBSCRIPTION_STATE_ON_HOLD":
    case "SUBSCRIPTION_STATE_PAUSED":
    case "SUBSCRIPTION_STATE_EXPIRED":
    case "SUBSCRIPTION_STATE_PENDING_PURCHASE_CANCELED":
    default:
      tier = "FREE";
      status = "EXPIRED_OR_REVOKED";
      break;
  }

  return {
    valid: true,
    productId: expectedProductId,
    basePlanId,
    subscriptionState,
    tier,
    status,
    autoRenewing: tier === "GOLD" && subscriptionState === "SUBSCRIPTION_STATE_ACTIVE" && autoRenewing,
    acknowledged,
    expiryTimeIso,
    expiryTimeEpochMs,
    shouldAcknowledge: tier === "GOLD" && status === "GOLD" && !acknowledged,
    obfuscatedExternalAccountId,
  };
}

/**
 * Pure ownership guard used for unit tests and pre-checks.
 * Ownership transfer is NEVER allowed solely from `isRestore = true` or submitting a token;
 * it strictly requires a verified recovery proof AND matching immutable original Play binding.
 */
export function checkTokenOwnership(
  existingOwnerUserId: string | null | undefined,
  requestingUserId: string,
  options?: { recoveryProofVerified?: boolean; originalPlayBindingMatches?: boolean },
):
  | { allowed: true; transferred: boolean }
  | { allowed: false; reason: "token_owned_by_another_user" | "account_binding_mismatch" } {
  if (!existingOwnerUserId) {
    if (options?.originalPlayBindingMatches === false) {
      return { allowed: false, reason: "account_binding_mismatch" };
    }
    return { allowed: true, transferred: false };
  }
  if (existingOwnerUserId === requestingUserId) {
    if (options?.originalPlayBindingMatches === false) {
      return { allowed: false, reason: "account_binding_mismatch" };
    }
    return { allowed: true, transferred: false };
  }
  if (options?.recoveryProofVerified === true && options?.originalPlayBindingMatches !== false) {
    return { allowed: true, transferred: true };
  }
  return { allowed: false, reason: "token_owned_by_another_user" };
}

/**
 * Exact behavioral mirror of `verify_and_upsert_subscription` ownership transitions.
 * - First-time claim requires Play obfuscatedAccountId hash == requesting user's binding hash.
 * - Repeated cross-account recoveries (A -> B -> C) update `currentOwnerBindingHash` and rotate
 *   `recoveryCodeHash` while keeping `originalPlayAccountBindingHash` strictly immutable.
 */
export function evaluateOwnershipClaim(
  existing: OwnershipRecordState | null,
  claim: {
    requestingUserId: string;
    currentOwnerBindingHash: string | null;
    externalAccountIdHash: string | null;
    recoveryCodeHash?: string | null;
    newRecoveryCodeHash?: string | null;
  },
): OwnershipClaimOutcome {
  const isHash = (v: string | null | undefined): v is string =>
    typeof v === "string" && SHA256_HEX_REGEX.test(v);

  if (!existing) {
    if (
      !isHash(claim.currentOwnerBindingHash) ||
      !isHash(claim.externalAccountIdHash) ||
      claim.externalAccountIdHash !== claim.currentOwnerBindingHash
    ) {
      return { outcome: "account_binding_mismatch", nextState: null };
    }
    return {
      outcome: "created",
      nextState: {
        ownerUserId: claim.requestingUserId,
        currentOwnerBindingHash: claim.currentOwnerBindingHash,
        originalPlayAccountBindingHash: claim.externalAccountIdHash,
        recoveryCodeHash: null,
      },
    };
  }

  if (existing.ownerUserId === claim.requestingUserId) {
    if (
      existing.originalPlayAccountBindingHash &&
      (!isHash(claim.externalAccountIdHash) ||
        existing.originalPlayAccountBindingHash !== claim.externalAccountIdHash)
    ) {
      return { outcome: "account_binding_mismatch", nextState: existing };
    }
    return {
      outcome: "updated_same_owner",
      nextState: {
        ...existing,
        currentOwnerBindingHash: isHash(claim.currentOwnerBindingHash)
          ? claim.currentOwnerBindingHash
          : existing.currentOwnerBindingHash,
        // originalPlayAccountBindingHash remains immutable.
      },
    };
  }

  const recoveryOk =
    isHash(claim.recoveryCodeHash) &&
    isHash(existing.recoveryCodeHash) &&
    existing.recoveryCodeHash === claim.recoveryCodeHash &&
    isHash(claim.newRecoveryCodeHash) &&
    claim.newRecoveryCodeHash !== claim.recoveryCodeHash &&
    isHash(claim.currentOwnerBindingHash) &&
    isHash(claim.externalAccountIdHash) &&
    isHash(existing.originalPlayAccountBindingHash) &&
    existing.originalPlayAccountBindingHash === claim.externalAccountIdHash;

  if (!recoveryOk) {
    return { outcome: "conflict_owned_by_another_user", nextState: existing };
  }

  return {
    outcome: "recovered",
    nextState: {
      ownerUserId: claim.requestingUserId,
      currentOwnerBindingHash: claim.currentOwnerBindingHash!,
      // Strictly preserve original Play account binding for subsequent reinstalls (B -> C -> ...).
      originalPlayAccountBindingHash: existing.originalPlayAccountBindingHash,
      recoveryCodeHash: claim.newRecoveryCodeHash!,
    },
  };
}

/**
 * Combines live Google Play API authorization with the explicit server checkout launch flag.
 * Credential presence alone NEVER enables paid checkout.
 */
export function resolveBillingReadiness(params: {
  playApiCheck: PlayApiAuthCheckResult;
  checkoutEnabledEnv?: string | undefined;
}): BillingReadinessResult {
  const checkoutEnabled = params.checkoutEnabledEnv?.trim().toLowerCase() === "true";
  const playApiAuthorized = params.playApiCheck.authorized === true;
  if (!playApiAuthorized) {
    return {
      billingReady: false,
      playApiAuthorized: false,
      checkoutEnabled,
      reason: params.playApiCheck.reason,
    };
  }
  if (!checkoutEnabled) {
    return {
      billingReady: false,
      playApiAuthorized: true,
      checkoutEnabled: false,
      reason: "checkout_disabled_pending_verification",
    };
  }
  return {
    billingReady: true,
    playApiAuthorized: true,
    checkoutEnabled: true,
    reason: "ready",
  };
}

/** Generates a CSPRNG user-storable recovery code: `SHUB-XXXX-XXXX-XXXX-XXXX`. */
export function generateRecoveryCode(): string {
  const bytes = new Uint8Array(16);
  crypto.getRandomValues(bytes);
  let raw = "";
  for (let i = 0; i < 16; i += 1) {
    raw += RECOVERY_CODE_ALPHABET[bytes[i] % RECOVERY_CODE_ALPHABET.length];
  }
  return `SHUB-${raw.slice(0, 4)}-${raw.slice(4, 8)}-${raw.slice(8, 12)}-${raw.slice(12, 16)}`;
}

/** Normalizes and validates a user-entered recovery code; returns null if malformed. */
export function normalizeRecoveryCode(raw: unknown): string | null {
  if (typeof raw !== "string") return null;
  const compact = raw.toUpperCase().replace(/[^A-Z0-9]/g, "");
  return RECOVERY_CODE_NORMALIZED_REGEX.test(compact) ? compact : null;
}

/** Derives an opaque, non-PII obfuscatedAccountId (<= 64 chars) for Google Play BillingFlowParams. */
export async function computeObfuscatedAccountId(userId: string, pepper = "shubhodayam_play_v1"): Promise<string> {
  const enc = new TextEncoder();
  const key = await crypto.subtle.importKey(
    "raw",
    enc.encode(pepper),
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["sign"],
  );
  const sig = new Uint8Array(await crypto.subtle.sign("HMAC", key, enc.encode(`uid:${userId}`)));
  const hex = Array.from(sig).map((b) => b.toString(16).padStart(2, "0")).join("");
  return `shb_${hex.slice(0, 44)}`;
}

/** Maps Google Play RTDN notification type integers to readable audit names. */
export function describeRtdnNotificationType(notificationType: number): string {
  switch (notificationType) {
    case 1: return "SUBSCRIPTION_RECOVERED";
    case 2: return "SUBSCRIPTION_RENEWED";
    case 3: return "SUBSCRIPTION_CANCELED";
    case 4: return "SUBSCRIPTION_PURCHASED";
    case 5: return "SUBSCRIPTION_ON_HOLD";
    case 6: return "SUBSCRIPTION_IN_GRACE_PERIOD";
    case 7: return "SUBSCRIPTION_RESTARTED";
    case 8: return "SUBSCRIPTION_PRICE_CHANGE_CONFIRMED";
    case 9: return "SUBSCRIPTION_DEFERRED";
    case 10: return "SUBSCRIPTION_PAUSED";
    case 11: return "SUBSCRIPTION_PAUSE_SCHEDULE_CHANGED";
    case 12: return "SUBSCRIPTION_REVOKED";
    case 13: return "SUBSCRIPTION_EXPIRED";
    case 20: return "SUBSCRIPTION_PENDING_PURCHASE_CANCELED";
    default: return `SUBSCRIPTION_EVENT_${notificationType}`;
  }
}

function base64UrlEncode(input: Uint8Array | string): string {
  const bytes = typeof input === "string" ? new TextEncoder().encode(input) : input;
  let binary = "";
  for (let i = 0; i < bytes.length; i += 1) {
    binary += String.fromCharCode(bytes[i]);
  }
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/g, "");
}

function pemToDerBytes(pem: string): ArrayBuffer {
  const normalized = pem.replace(/\\n/g, "\n");
  const cleaned = normalized
    .split(/\r?\n/)
    .map((line) => line.trim())
    .filter((line) => line.length > 0 && !line.startsWith("-----"))
    .join("");
  const binary = atob(cleaned);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i += 1) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes.buffer;
}

/**
 * Fetches an OAuth2 access token for the Google Play Developer API using the
 * `GOOGLE_PLAY_SERVICE_ACCOUNT_JSON` backend secret (RS256 service-account JWT exchange).
 */
export async function getPlayApiAccessToken(serviceAccountJsonRaw: string): Promise<string> {
  const creds = JSON.parse(serviceAccountJsonRaw) as {
    client_email?: string;
    private_key?: string;
    token_uri?: string;
  };
  const clientEmail = creds.client_email?.trim();
  const privateKeyPem = creds.private_key?.trim();
  const tokenUri = creds.token_uri?.trim() || "https://oauth2.googleapis.com/token";
  if (!clientEmail || !privateKeyPem) {
    throw new Error("invalid_play_service_account");
  }

  const nowSec = Math.floor(Date.now() / 1000);
  const header = base64UrlEncode(JSON.stringify({ alg: "RS256", typ: "JWT" }));
  const payload = base64UrlEncode(
    JSON.stringify({
      iss: clientEmail,
      scope: "https://www.googleapis.com/auth/androidpublisher",
      aud: tokenUri,
      iat: nowSec,
      exp: nowSec + 3600,
    }),
  );
  const signingInput = `${header}.${payload}`;
  const key = await crypto.subtle.importKey(
    "pkcs8",
    pemToDerBytes(privateKeyPem),
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["sign"],
  );
  const sig = new Uint8Array(
    await crypto.subtle.sign("RSASSA-PKCS1-v1_5", key, new TextEncoder().encode(signingInput)),
  );
  const assertion = `${signingInput}.${base64UrlEncode(sig)}`;

  const res = await fetch(tokenUri, {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion,
    }),
  });
  if (!res.ok) {
    throw new Error(`play_oauth_http_${res.status}`);
  }
  const tokenJson = (await res.json()) as { access_token?: string };
  if (!tokenJson.access_token) {
    throw new Error("play_oauth_missing_token");
  }
  return tokenJson.access_token;
}

/**
 * Verifies LIVE Google Play Developer API authorization against `monetization.subscriptions.get`
 * for the target package and subscription product. Credential presence alone is NEVER accepted.
 */
export async function verifyPlayApiAuthorization(
  packageName: string,
  productId: string,
  serviceAccountJsonRaw: string | undefined | null,
  options?: {
    nowMs?: number;
    timeoutMs?: number;
    getAccessTokenFn?: (rawJson: string) => Promise<string>;
    fetchFn?: typeof fetch;
  },
): Promise<PlayApiAuthCheckResult> {
  const nowMs = options?.nowMs ?? Date.now();
  const raw = serviceAccountJsonRaw?.trim() ?? "";
  if (!raw) {
    return { authorized: false, reason: "credentials_missing", checkedAtMs: nowMs };
  }
  try {
    const parsed = JSON.parse(raw) as { client_email?: unknown; private_key?: unknown };
    if (
      typeof parsed?.client_email !== "string" || !parsed.client_email.trim() ||
      typeof parsed?.private_key !== "string" || !parsed.private_key.trim()
    ) {
      return { authorized: false, reason: "credentials_invalid", checkedAtMs: nowMs };
    }
  } catch {
    return { authorized: false, reason: "credentials_invalid", checkedAtMs: nowMs };
  }

  let accessToken: string;
  try {
    const tokenFn = options?.getAccessTokenFn ?? getPlayApiAccessToken;
    accessToken = await tokenFn(raw);
    if (!accessToken?.trim()) {
      return { authorized: false, reason: "oauth_failed", checkedAtMs: nowMs };
    }
  } catch {
    return { authorized: false, reason: "oauth_failed", checkedAtMs: nowMs };
  }

  const probeUrl = `https://androidpublisher.googleapis.com/androidpublisher/v3/applications/${encodeURIComponent(
    packageName,
  )}/subscriptions/${encodeURIComponent(productId)}`;
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), options?.timeoutMs ?? 6_000);
  try {
    const doFetch = options?.fetchFn ?? fetch;
    const res = await doFetch(probeUrl, {
      method: "GET",
      headers: { Authorization: `Bearer ${accessToken}` },
      signal: controller.signal,
    });
    if (res.ok) {
      return { authorized: true, reason: "authorized", checkedAtMs: nowMs };
    }
    if (res.status === 401 || res.status === 403) {
      return { authorized: false, reason: "play_unauthorized", checkedAtMs: nowMs };
    }
    if (res.status === 404) {
      return { authorized: false, reason: "product_not_found", checkedAtMs: nowMs };
    }
    return { authorized: false, reason: "play_probe_failed", checkedAtMs: nowMs };
  } catch {
    return { authorized: false, reason: "play_probe_failed", checkedAtMs: nowMs };
  } finally {
    clearTimeout(timer);
  }
}

/**
 * Calls Google Play Developer API `purchases.subscriptionsv2.get` with a bounded timeout.
 */
export async function fetchPlaySubscriptionV2(
  packageName: string,
  purchaseToken: string,
  accessToken: string,
  timeoutMs = 10_000,
): Promise<{ ok: true; data: Record<string, unknown> } | { ok: false; status: number; reason: string }> {
  const url = `https://androidpublisher.googleapis.com/androidpublisher/v3/applications/${encodeURIComponent(
    packageName,
  )}/purchases/subscriptionsv2/tokens/${encodeURIComponent(purchaseToken)}`;
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeoutMs);
  try {
    const res = await fetch(url, {
      method: "GET",
      headers: { Authorization: `Bearer ${accessToken}` },
      signal: controller.signal,
    });
    if (!res.ok) {
      return { ok: false, status: res.status, reason: `play_api_http_${res.status}` };
    }
    const data = (await res.json()) as Record<string, unknown>;
    return { ok: true, data };
  } catch {
    return { ok: false, status: 504, reason: "play_api_unreachable" };
  } finally {
    clearTimeout(timer);
  }
}

export function buildNextUtcMidnightIso(nowMs = Date.now()): string {
  const d = new Date(nowMs);
  return new Date(Date.UTC(d.getUTCFullYear(), d.getUTCMonth(), d.getUTCDate() + 1, 0, 0, 0)).toISOString();
}
