export const YOUTUBE_API = "https://www.googleapis.com/youtube/v3";
export const VIDEO_ID_REGEX = /^[A-Za-z0-9_-]{11}$/;
export const CHANNEL_ID_REGEX = /^UC[A-Za-z0-9_-]{22}$/;
export const RECENT_UPLOADS = 25;
export const DEFAULT_TIMEOUT_MS = 10_000;
export const DEFAULT_CONCURRENCY = 3;

export type ChannelState = "live" | "offline" | "unavailable";

export interface ChannelStatus {
  channelId: string;
  isLive: boolean;
  status: ChannelState;
  videoId: string | null;
  title: string | null;
  thumbnail: string | null;
  checkedAt: string;
  embeddable: boolean;
  actualStartTime: string | null;
  actualEndTime: string | null;
  privacyStatus: string | null;
  liveBroadcastContent: string | null;
  errorReason: string | null;
  upstreamStatus: number | null;
}

export interface YouTubeList {
  items?: Array<Record<string, any>>;
}

export interface YouTubeErrorInfo {
  httpStatus: number;
  reason: string;
  isGlobalFatal: boolean;
}

export class YouTubeApiError extends Error {
  readonly httpStatus: number;
  readonly reason: string;
  readonly isGlobalFatal: boolean;

  constructor(resource: string, info: YouTubeErrorInfo) {
    super(`YouTube ${resource} HTTP ${info.httpStatus} (${info.reason})`);
    this.name = "YouTubeApiError";
    this.httpStatus = info.httpStatus;
    this.reason = info.reason;
    this.isGlobalFatal = info.isGlobalFatal;
  }
}

const SANITIZED_CODE_REGEX = /^[A-Za-z0-9_.-]{1,64}$/;

const GLOBAL_FATAL_REASONS = new Set([
  "keyInvalid",
  "API_KEY_INVALID",
  "keyExpired",
  "API_KEY_EXPIRED",
  "accessNotConfigured",
  "SERVICE_DISABLED",
  "quotaExceeded",
  "dailyLimitExceeded",
  "dailyLimitExceededUnreg",
  "ipRefererBlocked",
  "API_KEY_IP_ADDRESS_BLOCKED",
  "API_KEY_HTTP_REFERRER_BLOCKED",
  "API_KEY_ANDROID_APP_BLOCKED",
  "API_KEY_IOS_APP_BLOCKED",
  "consumerInvalid",
]);

export function sanitizeErrorReason(raw: unknown, fallback: string): string {
  if (typeof raw !== "string") return fallback;
  const trimmed = raw.trim();
  return SANITIZED_CODE_REGEX.test(trimmed) ? trimmed : fallback;
}

export function isGlobalFatalReason(reason: string, httpStatus: number): boolean {
  if (GLOBAL_FATAL_REASONS.has(reason)) return true;
  if (httpStatus === 429 && reason === "rateLimitExceeded") return true;
  return false;
}

/** Extracts ONLY sanitized error code/reason from YouTube error JSON; never returns raw message/URLs/keys. */
export function extractYouTubeErrorInfo(httpStatus: number, rawBody: string): YouTubeErrorInfo {
  let reason = `http_${httpStatus}`;
  if (rawBody) {
    try {
      const parsed = JSON.parse(rawBody);
      const firstError = parsed?.error?.errors?.[0]?.reason;
      const detailsReason = Array.isArray(parsed?.error?.details)
        ? parsed.error.details.find((d: any) => typeof d?.reason === "string")?.reason
        : undefined;
      const statusField = parsed?.error?.status;
      if (typeof detailsReason === "string" && detailsReason.trim()) {
        reason = sanitizeErrorReason(detailsReason, reason);
      } else if (typeof firstError === "string" && firstError.trim()) {
        reason = sanitizeErrorReason(firstError, reason);
      } else if (typeof statusField === "string" && statusField.trim()) {
        reason = sanitizeErrorReason(statusField, reason);
      }
    } catch {
      // Ignore non-JSON error bodies.
    }
  }
  return {
    httpStatus,
    reason,
    isGlobalFatal: isGlobalFatalReason(reason, httpStatus),
  };
}

export function classifyThrownError(error: unknown): { reason: string; httpStatus: number | null; isGlobalFatal: boolean } {
  if (error instanceof YouTubeApiError) {
    return {
      reason: error.reason,
      httpStatus: error.httpStatus,
      isGlobalFatal: error.isGlobalFatal,
    };
  }
  const name = error instanceof Error ? error.name : "";
  if (name === "TimeoutError" || name === "AbortError") {
    return { reason: "timeout", httpStatus: 504, isGlobalFatal: false };
  }
  return { reason: "upstream_error", httpStatus: null, isGlobalFatal: false };
}

export function buildOfflineStatus(channelId: string, checkedAt: string): ChannelStatus {
  return {
    channelId,
    isLive: false,
    status: "offline",
    videoId: null,
    title: null,
    thumbnail: null,
    checkedAt,
    embeddable: true,
    actualStartTime: null,
    actualEndTime: null,
    privacyStatus: null,
    liveBroadcastContent: null,
    errorReason: null,
    upstreamStatus: null,
  };
}

export function buildUnavailableStatus(
  channelId: string,
  checkedAt: string,
  errorReason: string,
  upstreamStatus: number | null = null,
): ChannelStatus {
  return {
    channelId,
    isLive: false,
    status: "unavailable",
    videoId: null,
    title: null,
    thumbnail: null,
    checkedAt,
    embeddable: true,
    actualStartTime: null,
    actualEndTime: null,
    privacyStatus: null,
    liveBroadcastContent: null,
    errorReason: sanitizeErrorReason(errorReason, "unavailable"),
    upstreamStatus,
  };
}

function isValidIsoTimestamp(value: unknown): value is string {
  if (typeof value !== "string" || !value.trim()) return false;
  return !Number.isNaN(Date.parse(value));
}

/**
 * Strictly determines whether a YouTube `videos.list` item represents a verified,
 * currently active, public live broadcast.
 * Scheduled (`upcoming`), ended (`actualEndTime`), private/unlisted, or incomplete items
 * are NEVER classified as live.
 */
export function liveFromVideoItem(
  channelId: string,
  video: Record<string, any>,
  checkedAt: string,
): ChannelStatus {
  const videoId = typeof video?.id === "string" && VIDEO_ID_REGEX.test(video.id) ? video.id : null;
  const snippet = video?.snippet ?? {};
  const details = video?.liveStreamingDetails ?? {};
  const statusObj = video?.status ?? {};
  const thumbnails = snippet.thumbnails ?? {};

  const broadcastContent = typeof snippet.liveBroadcastContent === "string"
    ? snippet.liveBroadcastContent.toLowerCase()
    : null;
  const privacyStatus = typeof statusObj.privacyStatus === "string"
    ? statusObj.privacyStatus.toLowerCase()
    : null;
  const embeddable = statusObj.embeddable !== false;
  const actualStartTime = isValidIsoTimestamp(details.actualStartTime) ? details.actualStartTime : null;
  const actualEndTime = isValidIsoTimestamp(details.actualEndTime) ? details.actualEndTime : null;

  const isPublic = privacyStatus === null ? false : privacyStatus === "public";
  const hasStarted = actualStartTime !== null;
  const hasEnded = actualEndTime !== null;
  const isActiveLive =
    videoId !== null &&
    broadcastContent === "live" &&
    hasStarted &&
    !hasEnded &&
    isPublic;

  if (!isActiveLive) {
    return {
      ...buildOfflineStatus(channelId, checkedAt),
      embeddable,
      actualStartTime,
      actualEndTime,
      privacyStatus,
      liveBroadcastContent: broadcastContent,
    };
  }

  return {
    channelId,
    isLive: true,
    status: "live",
    videoId,
    title: typeof snippet.title === "string" ? snippet.title : null,
    thumbnail: (thumbnails.high ?? thumbnails.medium ?? thumbnails.default)?.url ?? null,
    checkedAt,
    embeddable,
    actualStartTime,
    actualEndTime: null,
    privacyStatus,
    liveBroadcastContent: broadcastContent,
    errorReason: embeddable ? null : "not_embeddable",
    upstreamStatus: null,
  };
}

export function dedupeValidVideoIds(rawIds: unknown[]): string[] {
  const seen = new Set<string>();
  const result: string[] = [];
  for (const raw of rawIds) {
    if (typeof raw === "string" && VIDEO_ID_REGEX.test(raw) && !seen.has(raw)) {
      seen.add(raw);
      result.push(raw);
    }
  }
  return result;
}

export type FetchLike = (url: string, init?: RequestInit) => Promise<Response>;

export interface YouTubeClientOptions {
  apiKey: string;
  fetchImpl?: FetchLike;
  timeoutMs?: number;
}

export async function callYouTube(
  resource: string,
  params: Record<string, string>,
  options: YouTubeClientOptions,
): Promise<YouTubeList | null> {
  const fetchImpl = options.fetchImpl ?? fetch;
  const timeoutMs = options.timeoutMs ?? DEFAULT_TIMEOUT_MS;
  const query = new URLSearchParams({ ...params, key: options.apiKey });
  const response = await fetchImpl(`${YOUTUBE_API}/${resource}?${query}`, {
    signal: AbortSignal.timeout(timeoutMs),
  });
  if (response.status === 404) {
    await response.body?.cancel?.();
    return null;
  }
  if (!response.ok) {
    let rawBody = "";
    try {
      rawBody = await response.text();
    } catch {
      rawBody = "";
    }
    const info = extractYouTubeErrorInfo(response.status, rawBody);
    throw new YouTubeApiError(resource, info);
  }
  return await response.json();
}

/**
 * Resolves authoritative uploads playlist IDs in a single batched `channels.list` request (1 quota unit).
 * Avoids guessing `UU...` for invalid, renamed, or terminated channels.
 */
export async function resolveUploadsPlaylists(
  channelIds: string[],
  options: YouTubeClientOptions,
): Promise<{
  playlists: Map<string, string>;
  missingChannels: Set<string>;
  fatalError: YouTubeErrorInfo | null;
  softError: { reason: string; httpStatus: number | null } | null;
}> {
  const playlists = new Map<string, string>();
  const missingChannels = new Set<string>();
  const validIds = channelIds.filter((id) => CHANNEL_ID_REGEX.test(id));
  for (const id of channelIds) {
    if (!CHANNEL_ID_REGEX.test(id)) missingChannels.add(id);
  }
  if (validIds.length === 0) {
    return { playlists, missingChannels, fatalError: null, softError: null };
  }

  try {
    const res = await callYouTube(
      "channels",
      {
        part: "contentDetails,status",
        id: validIds.slice(0, 50).join(","),
        maxResults: "50",
      },
      options,
    );
    const returned = new Set<string>();
    for (const item of res?.items ?? []) {
      const id = item?.id;
      const uploads = item?.contentDetails?.relatedPlaylists?.uploads;
      if (typeof id === "string" && validIds.includes(id)) {
        returned.add(id);
        if (typeof uploads === "string" && uploads.trim()) {
          playlists.set(id, uploads.trim());
        } else {
          missingChannels.add(id);
        }
      }
    }
    for (const id of validIds) {
      if (!returned.has(id)) missingChannels.add(id);
    }
    return { playlists, missingChannels, fatalError: null, softError: null };
  } catch (error) {
    const classified = classifyThrownError(error);
    if (classified.isGlobalFatal && error instanceof YouTubeApiError) {
      return {
        playlists,
        missingChannels,
        fatalError: {
          httpStatus: error.httpStatus,
          reason: error.reason,
          isGlobalFatal: true,
        },
        softError: null,
      };
    }
    return {
      playlists,
      missingChannels,
      fatalError: null,
      softError: { reason: classified.reason, httpStatus: classified.httpStatus },
    };
  }
}

export async function recheckKnownLiveVideos(
  previousPayload: unknown,
  channelIds: string[],
  checkedAt: string,
  options: YouTubeClientOptions,
): Promise<{ stillLive: Map<string, ChannelStatus>; fatalError: YouTubeErrorInfo | null }> {
  const stillLive = new Map<string, ChannelStatus>();
  if (!Array.isArray(previousPayload)) return { stillLive, fatalError: null };

  const allowedSet = new Set(channelIds);
  const knownVideoToChannel = new Map<string, string>();
  for (const item of previousPayload) {
    if (
      item &&
      typeof item === "object" &&
      typeof (item as any).channelId === "string" &&
      allowedSet.has((item as any).channelId) &&
      (item as any).isLive === true &&
      typeof (item as any).videoId === "string" &&
      VIDEO_ID_REGEX.test((item as any).videoId)
    ) {
      knownVideoToChannel.set((item as any).videoId, (item as any).channelId);
    }
  }
  if (knownVideoToChannel.size === 0) return { stillLive, fatalError: null };

  try {
    const videos = await callYouTube(
      "videos",
      {
        part: "snippet,status,liveStreamingDetails",
        id: [...knownVideoToChannel.keys()].slice(0, 50).join(","),
      },
      options,
    );
    for (const video of videos?.items ?? []) {
      const channelId = knownVideoToChannel.get(video.id);
      if (!channelId) continue;
      const status = liveFromVideoItem(channelId, video, checkedAt);
      if (status.isLive) {
        stillLive.set(channelId, status);
      }
    }
    return { stillLive, fatalError: null };
  } catch (error) {
    const classified = classifyThrownError(error);
    if (classified.isGlobalFatal && error instanceof YouTubeApiError) {
      return {
        stillLive,
        fatalError: {
          httpStatus: error.httpStatus,
          reason: error.reason,
          isGlobalFatal: true,
        },
      };
    }
    return { stillLive, fatalError: null };
  }
}

export async function verifyVideoIds(
  channelId: string,
  videoIds: string[],
  checkedAt: string,
  options: YouTubeClientOptions,
): Promise<ChannelStatus | null> {
  const uniqueIds = dedupeValidVideoIds(videoIds).slice(0, 50);
  if (uniqueIds.length === 0) return null;

  const videos = await callYouTube(
    "videos",
    {
      part: "snippet,status,liveStreamingDetails",
      id: uniqueIds.join(","),
    },
    options,
  );
  for (const video of videos?.items ?? []) {
    const candidate = liveFromVideoItem(channelId, video, checkedAt);
    if (candidate.isLive) {
      return candidate;
    }
  }
  return null;
}

export async function checkSingleChannel(
  channelId: string,
  uploadsPlaylistId: string | null,
  checkedAt: string,
  allowSearchFallback: boolean,
  options: YouTubeClientOptions,
): Promise<{ result: ChannelStatus; fatalError: YouTubeErrorInfo | null }> {
  if (!CHANNEL_ID_REGEX.test(channelId)) {
    return {
      result: buildUnavailableStatus(channelId, checkedAt, "invalidChannelId", 400),
      fatalError: null,
    };
  }
  if (!uploadsPlaylistId) {
    return {
      result: buildUnavailableStatus(channelId, checkedAt, "channelNotFound", 404),
      fatalError: null,
    };
  }

  try {
    const uploads = await callYouTube(
      "playlistItems",
      {
        part: "contentDetails",
        playlistId: uploadsPlaylistId,
        maxResults: String(RECENT_UPLOADS),
      },
      options,
    );
    if (uploads === null) {
      return {
        result: buildUnavailableStatus(channelId, checkedAt, "playlistNotFound", 404),
        fatalError: null,
      };
    }
    const videoIds = dedupeValidVideoIds(
      (uploads.items ?? []).map((item) => item?.contentDetails?.videoId),
    );
    if (videoIds.length > 0) {
      const active = await verifyVideoIds(channelId, videoIds, checkedAt, options);
      if (active) {
        return { result: active, fatalError: null };
      }
    }

    // Optional quota-guarded fallback: re-verifies search candidate through `videos.list`.
    if (allowSearchFallback) {
      const search = await callYouTube(
        "search",
        {
          part: "snippet",
          channelId,
          eventType: "live",
          type: "video",
          maxResults: "3",
        },
        options,
      );
      const searchVideoIds = dedupeValidVideoIds(
        (search?.items ?? []).map((item) => item?.id?.videoId),
      );
      if (searchVideoIds.length > 0) {
        const verified = await verifyVideoIds(channelId, searchVideoIds, checkedAt, options);
        if (verified) {
          return { result: verified, fatalError: null };
        }
      }
    }

    return { result: buildOfflineStatus(channelId, checkedAt), fatalError: null };
  } catch (error) {
    const classified = classifyThrownError(error);
    const fatalError = classified.isGlobalFatal && error instanceof YouTubeApiError
      ? { httpStatus: error.httpStatus, reason: error.reason, isGlobalFatal: true }
      : null;
    return {
      result: buildUnavailableStatus(channelId, checkedAt, classified.reason, classified.httpStatus),
      fatalError,
    };
  }
}

export async function runBoundedConcurrency<T, R>(
  items: T[],
  limit: number,
  worker: (item: T, index: number) => Promise<R>,
): Promise<R[]> {
  const safeLimit = Math.max(1, Math.min(limit, items.length || 1));
  const results = new Array<R>(items.length);
  let cursor = 0;

  async function runOne() {
    while (true) {
      const index = cursor++;
      if (index >= items.length) return;
      results[index] = await worker(items[index], index);
    }
  }

  await Promise.all(Array.from({ length: safeLimit }, () => runOne()));
  return results;
}

export interface RefreshOptions {
  channelIds: string[];
  previousPayload: unknown;
  checkedAt: string;
  apiKey: string;
  searchFallbackEnabled: boolean;
  maxSearchFallbackPerRefresh: number;
  concurrency?: number;
  timeoutMs?: number;
  fetchImpl?: FetchLike;
}

export interface RefreshOutcome {
  payload: ChannelStatus[];
  anySucceeded: boolean;
  globalErrorReason: string | null;
  globalErrorStatus: number | null;
}

export async function refreshLiveStatuses(opts: RefreshOptions): Promise<RefreshOutcome> {
  const clientOpts: YouTubeClientOptions = {
    apiKey: opts.apiKey,
    fetchImpl: opts.fetchImpl,
    timeoutMs: opts.timeoutMs ?? DEFAULT_TIMEOUT_MS,
  };

  // 1. Re-verify previously known active live streams (1 batched unit total).
  const recheck = await recheckKnownLiveVideos(
    opts.previousPayload,
    opts.channelIds,
    opts.checkedAt,
    clientOpts,
  );
  if (recheck.fatalError) {
    return {
      payload: opts.channelIds.map((id) =>
        buildUnavailableStatus(id, opts.checkedAt, recheck.fatalError!.reason, recheck.fatalError!.httpStatus)
      ),
      anySucceeded: false,
      globalErrorReason: recheck.fatalError.reason,
      globalErrorStatus: recheck.fatalError.httpStatus,
    };
  }

  const remainingIds = opts.channelIds.filter((id) => !recheck.stillLive.has(id));

  // 2. Validate channel existence & fetch authoritative uploads playlist IDs (1 batched unit total).
  const playlistRes = await resolveUploadsPlaylists(remainingIds, clientOpts);
  if (playlistRes.fatalError) {
    const payload = opts.channelIds.map((id) =>
      recheck.stillLive.get(id) ??
      buildUnavailableStatus(id, opts.checkedAt, playlistRes.fatalError!.reason, playlistRes.fatalError!.httpStatus)
    );
    return {
      payload,
      anySucceeded: recheck.stillLive.size > 0,
      globalErrorReason: playlistRes.fatalError.reason,
      globalErrorStatus: playlistRes.fatalError.httpStatus,
    };
  }

  // 3. Check remaining channels with bounded concurrency & fatal-error short-circuit.
  let fatalError: YouTubeErrorInfo | null = null;
  let searchFallbackBudget = opts.searchFallbackEnabled ? Math.max(0, opts.maxSearchFallbackPerRefresh) : 0;
  const resultsByChannel = new Map<string, ChannelStatus>();
  for (const [id, status] of recheck.stillLive.entries()) {
    resultsByChannel.set(id, status);
  }

  await runBoundedConcurrency(remainingIds, opts.concurrency ?? DEFAULT_CONCURRENCY, async (channelId) => {
    if (fatalError) {
      resultsByChannel.set(
        channelId,
        buildUnavailableStatus(channelId, opts.checkedAt, fatalError.reason, fatalError.httpStatus),
      );
      return;
    }

    if (playlistRes.softError && !playlistRes.playlists.has(channelId)) {
      resultsByChannel.set(
        channelId,
        buildUnavailableStatus(channelId, opts.checkedAt, playlistRes.softError.reason, playlistRes.softError.httpStatus),
      );
      return;
    }

    const uploadsPlaylist = playlistRes.missingChannels.has(channelId)
      ? null
      : (playlistRes.playlists.get(channelId) ?? null);
    const allowSearch = uploadsPlaylist !== null && searchFallbackBudget > 0;
    if (allowSearch) {
      // Reserve slot before awaiting so concurrent workers don't overshoot budget.
      searchFallbackBudget--;
    }

    const outcome = await checkSingleChannel(channelId, uploadsPlaylist, opts.checkedAt, allowSearch, clientOpts);
    if (outcome.fatalError && !fatalError) {
      fatalError = outcome.fatalError;
    }
    resultsByChannel.set(channelId, outcome.result);
  });

  const payload = opts.channelIds.map((id) =>
    resultsByChannel.get(id) ?? buildUnavailableStatus(id, opts.checkedAt, "unavailable", null)
  );
  const anySucceeded = payload.some((item) => item.status !== "unavailable");
  const firstErrorReason = fatalError?.reason
    ?? playlistRes.softError?.reason
    ?? payload.find((item) => item.status === "unavailable" && item.errorReason)?.errorReason
    ?? null;
  const firstErrorStatus = fatalError?.httpStatus
    ?? playlistRes.softError?.httpStatus
    ?? payload.find((item) => item.status === "unavailable" && item.upstreamStatus !== null)?.upstreamStatus
    ?? null;

  return {
    payload,
    anySucceeded,
    globalErrorReason: anySucceeded ? null : firstErrorReason,
    globalErrorStatus: anySucceeded ? null : firstErrorStatus,
  };
}
