import { createClient } from "npm:@supabase/supabase-js@2";
import { createRemoteJWKSet, jwtVerify } from "npm:jose@5";
import { jsonResponse, sha256Hex } from "../_shared/security.ts";
import {
  describeRtdnNotificationType,
  EXPECTED_PACKAGE_NAME,
  EXPECTED_PRODUCT_ID,
  fetchPlaySubscriptionV2,
  getPlayApiAccessToken,
  parsePlaySubscriptionV2,
} from "../_shared/billing.ts";

const GOOGLE_JWKS = createRemoteJWKSet(
  new URL("https://www.googleapis.com/oauth2/v3/certs"),
);

interface PubSubPushEnvelope {
  message?: {
    data?: string;
    messageId?: string;
  };
}

interface DeveloperNotification {
  packageName?: string;
  eventTimeMillis?: string;
  subscriptionNotification?: {
    notificationType?: number;
    purchaseToken?: string;
    subscriptionId?: string;
  };
}

function logSanitized(event: string, meta: Record<string, string | number | boolean | null>) {
  // Never log raw purchase tokens or OIDC tokens.
  console.warn(JSON.stringify({ event, ...meta }));
}

async function verifyPubSubOidc(req: Request): Promise<boolean> {
  const expectedAudience = Deno.env.get("GOOGLE_PLAY_RTDN_AUDIENCE")?.trim();
  const expectedServiceEmail = Deno.env.get("GOOGLE_PLAY_RTDN_SERVICE_ACCOUNT_EMAIL")?.trim();
  if (!expectedAudience) return false;

  const authHeader = req.headers.get("authorization") ?? req.headers.get("Authorization") ?? "";
  const match = /^Bearer\s+([A-Za-z0-9\-_]+\.[A-Za-z0-9\-_]+\.[A-Za-z0-9\-_]+)$/i.exec(authHeader.trim());
  if (!match) return false;

  try {
    const { payload } = await jwtVerify(match[1], GOOGLE_JWKS, {
      issuer: ["https://accounts.google.com", "accounts.google.com"],
      audience: expectedAudience,
    });
    if (expectedServiceEmail && payload.email !== expectedServiceEmail) {
      return false;
    }
    return payload.email_verified !== false;
  } catch {
    return false;
  }
}

Deno.serve(async (req) => {
  if (req.method !== "POST") {
    return jsonResponse({ error: "Method not allowed" }, 405, { Allow: "POST" });
  }

  const supabaseUrl = Deno.env.get("SUPABASE_URL")?.trim();
  const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")?.trim();
  const serviceAccountJson = Deno.env.get("GOOGLE_PLAY_SERVICE_ACCOUNT_JSON")?.trim();
  if (!supabaseUrl || !serviceKey || !serviceAccountJson) {
    return jsonResponse({ error: "rtdn_backend_not_configured" }, 503);
  }

  const verifiedSender = await verifyPubSubOidc(req);
  if (!verifiedSender) {
    return jsonResponse({ error: "unauthorized_rtdn_sender" }, 401);
  }

  let envelope: PubSubPushEnvelope;
  try {
    envelope = (await req.json()) as PubSubPushEnvelope;
  } catch {
    return jsonResponse({ error: "invalid_json" }, 400);
  }

  const encodedData = envelope.message?.data?.trim();
  const messageId = envelope.message?.messageId?.trim() || "";
  if (!encodedData) {
    return jsonResponse({ ok: true, ignored: "empty_message_data" }, 200);
  }

  let notif: DeveloperNotification;
  try {
    notif = JSON.parse(atob(encodedData)) as DeveloperNotification;
  } catch {
    return jsonResponse({ error: "invalid_rtdn_payload" }, 400);
  }

  const subNotif = notif.subscriptionNotification;
  if (!subNotif || notif.packageName !== EXPECTED_PACKAGE_NAME) {
    return jsonResponse({ ok: true, ignored: "non_subscription_or_other_package" }, 200);
  }

  const purchaseToken = subNotif.purchaseToken?.trim() ?? "";
  const subscriptionId = subNotif.subscriptionId?.trim() ?? EXPECTED_PRODUCT_ID;
  const notificationType = Number(subNotif.notificationType ?? -1);
  if (!purchaseToken || subscriptionId !== EXPECTED_PRODUCT_ID) {
    return jsonResponse({ ok: true, ignored: "unsupported_product_or_missing_token" }, 200);
  }

  const tokenHash = await sha256Hex(`play:${EXPECTED_PACKAGE_NAME}:${purchaseToken}`);
  const db = createClient(supabaseUrl, serviceKey, {
    auth: { persistSession: false, autoRefreshToken: false },
  });

  const eventKey = `rtdn:${messageId || `${tokenHash}:${notificationType}:${notif.eventTimeMillis ?? "0"}`}`;
  const { data: existingEvent } = await db
    .from("subscription_events_audit")
    .select("id")
    .eq("event_key", eventKey)
    .maybeSingle();
  if (existingEvent) {
    return jsonResponse({ ok: true, deduplicated: true }, 200);
  }

  const { data: existingRow } = await db
    .from("subscription_entitlements")
    .select("user_id")
    .eq("purchase_token_hash", tokenHash)
    .maybeSingle();
  if (!existingRow?.user_id) {
    // Token has not yet been linked to an authenticated user; client verify/restore will sync it.
    logSanitized("rtdn_unlinked_token", { notificationType });
    return jsonResponse({ ok: true, ignored: "unlinked_token" }, 200);
  }

  let accessToken: string;
  try {
    accessToken = await getPlayApiAccessToken(serviceAccountJson);
  } catch {
    return jsonResponse({ error: "play_auth_failed" }, 503);
  }

  const playRes = await fetchPlaySubscriptionV2(EXPECTED_PACKAGE_NAME, purchaseToken, accessToken);
  if (!playRes.ok) {
    logSanitized("rtdn_play_api_failed", { status: playRes.status, notificationType });
    return jsonResponse({ error: playRes.reason }, 503);
  }

  const parsed = parsePlaySubscriptionV2(playRes.data, EXPECTED_PRODUCT_ID);
  const nowIso = new Date().toISOString();
  const { error: updateErr } = await db
    .from("subscription_entitlements")
    .update({
      base_plan_id: parsed.basePlanId,
      subscription_state: parsed.subscriptionState,
      tier: parsed.tier,
      status: parsed.status,
      auto_renewing: parsed.autoRenewing,
      acknowledged: parsed.acknowledged,
      expiry_time: parsed.expiryTimeIso,
      last_verified_at: nowIso,
      last_event_source: "rtdn",
      updated_at: nowIso,
    })
    .eq("purchase_token_hash", tokenHash);

  if (updateErr) {
    logSanitized("rtdn_update_failed", { code: updateErr.code ?? "unknown" });
    return jsonResponse({ error: "db_update_failed" }, 503);
  }

  await db.from("subscription_events_audit").upsert(
    {
      event_key: eventKey,
      purchase_token_hash: tokenHash,
      source: "rtdn",
      event_type: describeRtdnNotificationType(notificationType),
      resulting_status: parsed.status,
    },
    { onConflict: "event_key", ignoreDuplicates: true },
  );

  return jsonResponse({ ok: true, status: parsed.status, tier: parsed.tier }, 200);
});
