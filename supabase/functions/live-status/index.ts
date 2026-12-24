import {
  authenticateRequest,
  enforceRateAndQuota,
  jsonResponse,
  readPositiveIntEnv,
} from "../_shared/security.ts";
import {
  DEFAULT_CONCURRENCY,
  DEFAULT_TIMEOUT_MS,
  refreshLiveStatuses,
} from "./discovery.ts";

const CACHE_MS = 10 * 60 * 1000;
const MAX_STALE_MS = 30 * 60 * 1000;

// Keep in sync with enabled youtubeChannelId entries in app/src/main/java/com/example/data/model/Channel.kt.
// The list lives on the server so callers can't spend quota on arbitrary channels.
const CHANNEL_IDS = [
  "UCSzOZ97LOpU-_AVlGfmD4rQ", // Bhakthi TV
  "UCS2Y83GD-fc7qqgNW5uj41g", // SVBC TTD
  "UCPXTXMecYqnRKNdqdVOGSFg", // TV9 Telugu Live
  "UCumtYpCY26F6Jr3satUgMvA", // NTV Telugu
  "UC_2irx_BQR7RsBKmUV9fePQ", // ABN Telugu
  "UCDCMjD1XIAsCZsYHNMGVcog", // V6 News Telugu
  "UCQ_FATLW83q-4xJ2fsi8qAw", // Sakshi TV Live
  "UCGDQNvybfDDeGTf4GtigXaw", // DD India
  "UCISgnSNwqQ2i8lhCun3KtQg", // Sansad TV
  "UC9CYT9gSNLevX5ey2_6CK0Q", // NDTV India
  "UC3Dvbf4eEov7YORy5nEioTA", // ETV Cinema
];

function logSanitizedSummary(event: string, meta: Record<string, string | number | boolean | null>) {
  // Never log API keys, URLs, query strings, headers, or authentication tokens.
  console.warn(JSON.stringify({ event, ...meta }));
}

function staleOrErrorResponse(
  cached: { payload: unknown; fetched_at: string } | null,
  cacheIsUsableStale: boolean,
  errorReason: string | null,
  upstreamStatus: number | null,
) {
  const extraHeaders: Record<string, string> = {};
  if (errorReason) extraHeaders["X-Upstream-Error-Reason"] = errorReason;
  if (cacheIsUsableStale && cached) {
    return jsonResponse(cached.payload, 200, {
      "Cache-Control": "private, max-age=60",
      "X-Cache": "STALE",
      "X-Fetched-At": String(cached.fetched_at),
      ...extraHeaders,
    });
  }
  const status = upstreamStatus === 429 ? 429 : 502;
  return jsonResponse(
    {
      error: "Live status temporarily unavailable",
      ...(errorReason ? { reason: errorReason } : {}),
    },
    status,
    {
      ...extraHeaders,
      ...(status === 429 ? { "Retry-After": "300" } : {}),
    },
  );
}

Deno.serve(async (req) => {
  if (req.method !== "GET") {
    return jsonResponse({ error: "Method not allowed" }, 405, { Allow: "GET" });
  }

  const url = new URL(req.url);
  if ([...url.searchParams.keys()].length > 0) {
    return jsonResponse({ error: "Unexpected query parameters" }, 400);
  }

  const auth = await authenticateRequest(req);
  if (!auth.ok) return auth.response;

  const readLimitCheck = await enforceRateAndQuota(
    auth.ctx,
    {
      scope: "live_status_read",
      perUserPerMinute: readPositiveIntEnv("LIVE_STATUS_RATE_LIMIT_USER_PER_MIN", 12),
      perIpPerMinute: readPositiveIntEnv("LIVE_STATUS_RATE_LIMIT_IP_PER_MIN", 30),
    },
    { checkGlobalUpstreamQuota: false },
  );

  // Always enforce per-user and per-IP rate limits BEFORE serving fresh or stale cache.
  if (!readLimitCheck.allowed) {
    return jsonResponse(
      { error: "Too many requests. Please try again shortly." },
      429,
      { "Retry-After": "60" },
    );
  }

  // The cache is a table because each function instance has its own memory.
  const { data: cached } = await auth.ctx.db
    .from("live_status_cache")
    .select("payload, fetched_at")
    .eq("id", 1)
    .maybeSingle();

  const cachedAgeMs = cached?.fetched_at ? Date.now() - Date.parse(cached.fetched_at) : Number.POSITIVE_INFINITY;
  const cacheIsUsableStale = Boolean(cached && cachedAgeMs >= 0 && cachedAgeMs <= MAX_STALE_MS);

  if (cached && cachedAgeMs >= 0 && cachedAgeMs < CACHE_MS) {
    return jsonResponse(cached.payload, 200, {
      "Cache-Control": "private, max-age=120",
      "X-Cache": "HIT",
      "X-Fetched-At": String(cached.fetched_at),
    });
  }

  // Global daily upstream YouTube quota guard on cache misses.
  const upstreamQuotaCheck = await enforceRateAndQuota(
    auth.ctx,
    {
      scope: "live_status_upstream",
      perUserPerMinute: readPositiveIntEnv("LIVE_STATUS_RATE_LIMIT_USER_PER_MIN", 12),
      perIpPerMinute: readPositiveIntEnv("LIVE_STATUS_RATE_LIMIT_IP_PER_MIN", 30),
      globalPerDay: readPositiveIntEnv("YOUTUBE_DAILY_UPSTREAM_LIMIT", 120),
    },
    { checkRateLimits: false, checkGlobalUpstreamQuota: true },
  );

  if (!upstreamQuotaCheck.allowed) {
    return cacheIsUsableStale
      ? jsonResponse(cached!.payload, 200, {
        "Cache-Control": "private, max-age=120",
        "X-Cache": "STALE",
        "X-Fetched-At": String(cached!.fetched_at),
        "X-Upstream-Error-Reason": "quota_guard_limit",
      })
      : jsonResponse(
        { error: "Live status quota temporarily reached", reason: "quota_guard_limit" },
        429,
        { "Retry-After": "300", "X-Upstream-Error-Reason": "quota_guard_limit" },
      );
  }

  const apiKey = Deno.env.get("YOUTUBE_API_KEY")?.trim();
  if (!apiKey) {
    logSanitizedSummary("live_status_missing_api_key", { cacheUsable: cacheIsUsableStale });
    return cacheIsUsableStale
      ? jsonResponse(cached!.payload, 200, {
        "X-Cache": "STALE",
        "X-Fetched-At": String(cached!.fetched_at),
        "X-Upstream-Error-Reason": "missing_api_key",
      })
      : jsonResponse(
        { error: "Live status service is not configured on backend", reason: "missing_api_key" },
        503,
        { "X-Upstream-Error-Reason": "missing_api_key" },
      );
  }

  try {
    const checkedAt = new Date().toISOString();
    const searchFallbackEnabled = Deno.env.get("YOUTUBE_ENABLE_SEARCH_FALLBACK") === "true";
    const maxSearchFallback = searchFallbackEnabled
      ? readPositiveIntEnv("YOUTUBE_SEARCH_FALLBACK_MAX_PER_REFRESH", 2)
      : 0;
    const concurrency = readPositiveIntEnv("YOUTUBE_CHECK_CONCURRENCY", DEFAULT_CONCURRENCY);
    const timeoutMs = readPositiveIntEnv("YOUTUBE_TIMEOUT_MS", DEFAULT_TIMEOUT_MS);

    const outcome = await refreshLiveStatuses({
      channelIds: CHANNEL_IDS,
      previousPayload: cached?.payload,
      checkedAt,
      apiKey,
      searchFallbackEnabled,
      maxSearchFallbackPerRefresh: maxSearchFallback,
      concurrency,
      timeoutMs,
    });

    const unavailableCount = outcome.payload.filter((item) => item.status === "unavailable").length;
    const liveCount = outcome.payload.filter((item) => item.isLive).length;
    if (unavailableCount > 0 || outcome.globalErrorReason) {
      logSanitizedSummary("live_status_refresh_degraded", {
        liveCount,
        unavailableCount,
        totalChannels: CHANNEL_IDS.length,
        errorReason: outcome.globalErrorReason,
        upstreamStatus: outcome.globalErrorStatus,
      });
    }

    if (!outcome.anySucceeded) {
      return staleOrErrorResponse(
        cached,
        cacheIsUsableStale,
        outcome.globalErrorReason,
        outcome.globalErrorStatus,
      );
    }

    const { error } = await auth.ctx.db.from("live_status_cache").upsert({
      id: 1,
      payload: outcome.payload,
      fetched_at: checkedAt,
    });
    if (error) {
      logSanitizedSummary("live_status_cache_upsert_failed", { code: error.code ?? "unknown" });
    }

    const degradedReason = outcome.payload.find((item) => item.status === "unavailable" && item.errorReason)?.errorReason ?? null;
    return jsonResponse(outcome.payload, 200, {
      "Cache-Control": "private, max-age=120",
      "X-Cache": "MISS",
      "X-Fetched-At": checkedAt,
      ...(degradedReason ? { "X-Upstream-Error-Reason": degradedReason } : {}),
    });
  } catch (error) {
    const reason = error instanceof Error ? error.name : "unknown";
    logSanitizedSummary("live_status_refresh_exception", { reason });
    return staleOrErrorResponse(cached, cacheIsUsableStale, "internal_error", null);
  }
});
