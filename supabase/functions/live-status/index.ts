import {
  authenticateRequest,
  enforceRateAndQuota,
  jsonResponse,
  readPositiveIntEnv,
} from "../_shared/security.ts";

const CACHE_MS = 10 * 60 * 1000;
const RECENT_UPLOADS = 10;
const YOUTUBE_API = "https://www.googleapis.com/youtube/v3";

// Keep in sync with youtubeChannelId in app/src/main/java/com/example/data/model/Channel.kt.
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

interface ChannelStatus {
  channelId: string;
  isLive: boolean;
  videoId: string | null;
  title: string | null;
  thumbnail: string | null;
}

interface YouTubeList {
  items?: Array<Record<string, any>>;
}

// A missing playlist returns null so one bad channel can't fail the whole refresh.
async function youtube(
  resource: string,
  params: Record<string, string>,
  apiKey: string,
): Promise<YouTubeList | null> {
  const query = new URLSearchParams({ ...params, key: apiKey });
  const response = await fetch(`${YOUTUBE_API}/${resource}?${query}`, {
    signal: AbortSignal.timeout(12_000),
  });
  if (response.status === 404) {
    await response.body?.cancel();
    return null;
  }
  if (!response.ok) {
    await response.body?.cancel();
    throw new Error(`YouTube ${resource} returned HTTP ${response.status}`);
  }
  return await response.json();
}

async function checkChannel(channelId: string, apiKey: string): Promise<ChannelStatus> {
  const offline: ChannelStatus = {
    channelId,
    isLive: false,
    videoId: null,
    title: null,
    thumbnail: null,
  };

  const uploads = await youtube("playlistItems", {
    part: "contentDetails",
    playlistId: `UU${channelId.slice(2)}`,
    maxResults: String(RECENT_UPLOADS),
  }, apiKey);
  const videoIds = uploads?.items?.map((item) => item.contentDetails.videoId) ?? [];
  if (videoIds.length === 0) return offline;

  const videos = await youtube("videos", {
    part: "snippet,liveStreamingDetails",
    id: videoIds.join(","),
  }, apiKey);
  const live = videos?.items?.find((video) => video.snippet.liveBroadcastContent === "live");
  if (!live) return offline;

  const thumbnails = live.snippet.thumbnails ?? {};
  return {
    channelId,
    isLive: true,
    videoId: live.id,
    title: live.snippet.title,
    thumbnail: (thumbnails.high ?? thumbnails.medium ?? thumbnails.default)?.url ?? null,
  };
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

  // The cache is a table because each function instance has its own memory.
  const { data: cached } = await auth.ctx.db
    .from("live_status_cache")
    .select("payload, fetched_at")
    .eq("id", 1)
    .maybeSingle();

  if (cached && Date.now() - Date.parse(cached.fetched_at) < CACHE_MS) {
    if (!readLimitCheck.allowed) {
      return jsonResponse({ error: "Too many requests. Please try again shortly." }, 429, { "Retry-After": "60" });
    }
    return jsonResponse(cached.payload, 200, {
      "Cache-Control": "private, max-age=120",
      "X-Cache": "HIT",
    });
  }

  if (!readLimitCheck.allowed) {
    return cached
      ? jsonResponse(cached.payload, 200, { "Cache-Control": "private, max-age=120", "X-Cache": "STALE" })
      : jsonResponse({ error: "Too many requests. Please try again shortly." }, 429, { "Retry-After": "60" });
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
    return cached
      ? jsonResponse(cached.payload, 200, { "Cache-Control": "private, max-age=300", "X-Cache": "STALE" })
      : jsonResponse({ error: "Live status quota temporarily reached" }, 429, { "Retry-After": "300" });
  }

  const apiKey = Deno.env.get("YOUTUBE_API_KEY")?.trim();
  if (!apiKey) {
    return cached
      ? jsonResponse(cached.payload, 200, { "X-Cache": "STALE" })
      : jsonResponse({ error: "Live status service is not configured on backend" }, 503);
  }

  try {
    const payload = await Promise.all(CHANNEL_IDS.map((id) => checkChannel(id, apiKey)));
    const { error } = await auth.ctx.db.from("live_status_cache").upsert({
      id: 1,
      payload,
      fetched_at: new Date().toISOString(),
    });
    if (error) console.error("Could not save live status cache", error.message);
    return jsonResponse(payload, 200, {
      "Cache-Control": "private, max-age=120",
      "X-Cache": "MISS",
    });
  } catch (error) {
    console.error("Live status refresh failed", error instanceof Error ? error.message : error);
    // Older data beats none, and a failed check must never be reported as "Offline".
    return cached
      ? jsonResponse(cached.payload, 200, { "Cache-Control": "private, max-age=120", "X-Cache": "STALE" })
      : jsonResponse({ error: "Live status temporarily unavailable" }, 502);
  }
});
