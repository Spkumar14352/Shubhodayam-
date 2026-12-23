import {
  authenticateRequest,
  enforceRateAndQuota,
  jsonResponse,
  readPositiveIntEnv,
} from "../_shared/security.ts";

const CACHE_MS = 10 * 60 * 1000;
const MAX_STALE_MS = 30 * 60 * 1000;
// Playlist lookups cost 1 quota unit for up to 50 items; checking 25 catches broadcasts older than the last 10 uploads.
const RECENT_UPLOADS = 25;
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

const VIDEO_ID_REGEX = /^[A-Za-z0-9_-]{11}$/;

interface ChannelStatus {
  channelId: string;
  isLive: boolean;
  status: "live" | "offline" | "unavailable";
  videoId: string | null;
  title: string | null;
  thumbnail: string | null;
  checkedAt: string;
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

function liveFromVideoItem(channelId: string, video: Record<string, any>, checkedAt: string): ChannelStatus {
  const videoId = typeof video.id === "string" && VIDEO_ID_REGEX.test(video.id) ? video.id : null;
  const thumbnails = video.snippet?.thumbnails ?? {};
  const isActiveLive =
    videoId !== null &&
    video.snippet?.liveBroadcastContent === "live" &&
    !video.liveStreamingDetails?.actualEndTime;

  if (!isActiveLive) {
    return {
      channelId,
      isLive: false,
      status: "offline",
      videoId: null,
      title: null,
      thumbnail: null,
      checkedAt,
    };
  }
  return {
    channelId,
    isLive: true,
    status: "live",
    videoId,
    title: video.snippet?.title ?? null,
    thumbnail: (thumbnails.high ?? thumbnails.medium ?? thumbnails.default)?.url ?? null,
    checkedAt,
  };
}

/**
 * Re-verifies previously active live video IDs in a single batched `videos.list` call (1 unit total).
 * This keeps long-running 24x7 streams detected even after they drop out of the recent uploads window.
 */
async function recheckKnownLiveVideos(
  previousPayload: unknown,
  apiKey: string,
  checkedAt: string,
): Promise<Map<string, ChannelStatus>> {
  const stillLive = new Map<string, ChannelStatus>();
  if (!Array.isArray(previousPayload)) return stillLive;

  const knownVideoToChannel = new Map<string, string>();
  for (const item of previousPayload) {
    if (
      item &&
      typeof item === "object" &&
      typeof (item as any).channelId === "string" &&
      CHANNEL_IDS.includes((item as any).channelId) &&
      (item as any).isLive === true &&
      typeof (item as any).videoId === "string" &&
      VIDEO_ID_REGEX.test((item as any).videoId)
    ) {
      knownVideoToChannel.set((item as any).videoId, (item as any).channelId);
    }
  }
  if (knownVideoToChannel.size === 0) return stillLive;

  try {
    const videos = await youtube("videos", {
      part: "snippet,liveStreamingDetails",
      id: [...knownVideoToChannel.keys()].slice(0, 50).join(","),
    }, apiKey);
    for (const video of videos?.items ?? []) {
      const channelId = knownVideoToChannel.get(video.id);
      if (!channelId) continue;
      const status = liveFromVideoItem(channelId, video, checkedAt);
      if (status.isLive) {
        stillLive.set(channelId, status);
      }
    }
  } catch (error) {
    console.warn("Previous live re-check skipped:", error instanceof Error ? error.message : error);
  }
  return stillLive;
}

async function checkChannel(
  channelId: string,
  apiKey: string,
  checkedAt: string,
  allowSearchFallback: boolean,
): Promise<ChannelStatus> {
  const offline: ChannelStatus = {
    channelId,
    isLive: false,
    status: "offline",
    videoId: null,
    title: null,
    thumbnail: null,
    checkedAt,
  };
  const unavailable: ChannelStatus = {
    channelId,
    isLive: false,
    status: "unavailable",
    videoId: null,
    title: null,
    thumbnail: null,
    checkedAt,
  };

  try {
    const uploads = await youtube("playlistItems", {
      part: "contentDetails",
      playlistId: `UU${channelId.slice(2)}`,
      maxResults: String(RECENT_UPLOADS),
    }, apiKey);
    const videoIds = (uploads?.items ?? [])
      .map((item) => item?.contentDetails?.videoId)
      .filter((id): id is string => typeof id === "string" && VIDEO_ID_REGEX.test(id));

    if (videoIds.length > 0) {
      const videos = await youtube("videos", {
        part: "snippet,liveStreamingDetails",
        id: videoIds.slice(0, 50).join(","),
      }, apiKey);
      const liveItem = videos?.items?.find((video) =>
        video.snippet?.liveBroadcastContent === "live" &&
        !video.liveStreamingDetails?.actualEndTime &&
        typeof video.id === "string" &&
        VIDEO_ID_REGEX.test(video.id)
      );
      if (liveItem) {
        return liveFromVideoItem(channelId, liveItem, checkedAt);
      }
    }

    // Optional quota-guarded fallback: off by default so free YouTube quota (10,000 units/day) stays safe.
    // Set YOUTUBE_ENABLE_SEARCH_FALLBACK=true only when quota permits search.list (100 units/channel).
    if (allowSearchFallback) {
      const search = await youtube("search", {
        part: "snippet",
        channelId,
        eventType: "live",
        type: "video",
        maxResults: "1",
      }, apiKey);
      const item = search?.items?.[0];
      const videoId = item?.id?.videoId;
      if (typeof videoId === "string" && VIDEO_ID_REGEX.test(videoId)) {
        const thumbnails = item?.snippet?.thumbnails ?? {};
        return {
          channelId,
          isLive: true,
          status: "live",
          videoId,
          title: item?.snippet?.title ?? null,
          thumbnail: (thumbnails.high ?? thumbnails.medium ?? thumbnails.default)?.url ?? null,
          checkedAt,
        };
      }
    }

    return offline;
  } catch (error) {
    console.warn(`Channel check unavailable (${channelId}):`, error instanceof Error ? error.message : error);
    // A failed check for one channel must never be falsely reported as confirmed "offline".
    return unavailable;
  }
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
      })
      : jsonResponse({ error: "Live status quota temporarily reached" }, 429, { "Retry-After": "300" });
  }

  const apiKey = Deno.env.get("YOUTUBE_API_KEY")?.trim();
  if (!apiKey) {
    return cacheIsUsableStale
      ? jsonResponse(cached!.payload, 200, {
        "X-Cache": "STALE",
        "X-Fetched-At": String(cached!.fetched_at),
      })
      : jsonResponse({ error: "Live status service is not configured on backend" }, 503);
  }

  try {
    const checkedAt = new Date().toISOString();
    const stillLiveMap = await recheckKnownLiveVideos(cached?.payload, apiKey, checkedAt);
    const searchFallbackEnabled = Deno.env.get("YOUTUBE_ENABLE_SEARCH_FALLBACK") === "true";
    const maxSearchFallback = searchFallbackEnabled
      ? readPositiveIntEnv("YOUTUBE_SEARCH_FALLBACK_MAX_PER_REFRESH", 2)
      : 0;
    let searchFallbackBudget = maxSearchFallback;

    const payload: ChannelStatus[] = [];
    for (const id of CHANNEL_IDS) {
      const preservedLive = stillLiveMap.get(id);
      if (preservedLive) {
        payload.push(preservedLive);
        continue;
      }
      const allowSearch = searchFallbackBudget > 0;
      const result = await checkChannel(id, apiKey, checkedAt, allowSearch);
      if (allowSearch && !result.isLive && result.status === "offline") {
        searchFallbackBudget--;
      }
      payload.push(result);
    }

    const anySucceeded = payload.some((item) => item.status !== "unavailable");
    if (!anySucceeded) {
      return cacheIsUsableStale
        ? jsonResponse(cached!.payload, 200, {
          "Cache-Control": "private, max-age=60",
          "X-Cache": "STALE",
          "X-Fetched-At": String(cached!.fetched_at),
        })
        : jsonResponse({ error: "Live status temporarily unavailable" }, 502);
    }

    const { error } = await auth.ctx.db.from("live_status_cache").upsert({
      id: 1,
      payload,
      fetched_at: checkedAt,
    });
    if (error) console.error("Could not save live status cache", error.message);
    return jsonResponse(payload, 200, {
      "Cache-Control": "private, max-age=120",
      "X-Cache": "MISS",
      "X-Fetched-At": checkedAt,
    });
  } catch (error) {
    console.error("Live status refresh failed", error instanceof Error ? error.message : error);
    // Older data beats none only within MAX_STALE_MS, and failed checks are never reported as "Offline".
    return cacheIsUsableStale
      ? jsonResponse(cached!.payload, 200, {
        "Cache-Control": "private, max-age=60",
        "X-Cache": "STALE",
        "X-Fetched-At": String(cached!.fetched_at),
      })
      : jsonResponse({ error: "Live status temporarily unavailable" }, 502);
  }
});
