# Shubhodayam Phase 5A.3-A — Implementation Summary

**Scope:** Live TV Recovery & Verified Live Channel Discovery only.  
**Repository:** `https://github.com/Spkumar14352/Shubhodayam-`  
**Existing Supabase Project:** `https://vdumcpaxmdgjzmfxeplu.supabase.co` (`vdumcpaxmdgjzmfxeplu`)  
**App Version:** `com.spk.shubhodaya` (`versionName = "1.0.0-rc1"`, `versionCode = 2`)

## What Was Changed

### 1. Supabase `live-status` Edge Function (`supabase/functions/live-status/`)
- Extracted pure, unit-testable discovery engine into `supabase/functions/live-status/discovery.ts`.
- Added batched `channels.list?part=contentDetails,status&id=...` verification (1 quota unit) to validate official channel existence and retrieve authoritative `relatedPlaylists.uploads` instead of guessing `UU${id.slice(2)}`.
- Updated `videos.list` calls (both recent uploads and `recheckKnownLiveVideos`) to request `part=snippet,status,liveStreamingDetails` and strictly require:
  - valid 11-character video ID
  - `snippet.liveBroadcastContent === "live"`
  - valid `liveStreamingDetails.actualStartTime` present
  - `liveStreamingDetails.actualEndTime` absent
  - `status.privacyStatus === "public"`
- Surfaced `embeddable`, `actualStartTime`, `actualEndTime`, `privacyStatus`, `liveBroadcastContent`, `errorReason` (sanitized code only), and `upstreamStatus` per channel.
- Added `extractYouTubeErrorInfo` to parse sanitized YouTube error reason codes (never logging keys, URLs, query parameters, or tokens).
- Added global fatal-error short-circuiting (`API_KEY_INVALID`, `keyInvalid`, `keyExpired`, `accessNotConfigured`, `quotaExceeded`, `dailyLimitExceeded`, `ipRefererBlocked`, HTTP 429 `rateLimitExceeded`) to stop error amplification across 11 channels per refresh.
- Added bounded concurrency (`YOUTUBE_CHECK_CONCURRENCY`, default `3`), per-request timeout (`YOUTUBE_TIMEOUT_MS`, default `10000` ms), deduplicated video IDs, and mandatory `videos.list` re-verification when `YOUTUBE_ENABLE_SEARCH_FALLBACK=true`.
- Added `X-Upstream-Error-Reason` response header and sanitized JSON structured logs.
- Preserved Supabase JWT verification (`verify_jwt = true`), per-user/IP rate limits before cache reads, global daily upstream quota guard, RLS-protected `live_status_cache`, `CACHE_MS` (10m), and `MAX_STALE_MS` (30m).

### 2. Channel Catalogue (`app/src/main/java/com/example/data/model/Channel.kt`)
- Added `enabled`, `isVerified`, and `verificationNote` fields to `Channel`.
- Kept 11 officially confirmed channels enabled (`ChannelsData.enabledChannels`).
- Disabled 4 unconfigured channels with empty `youtubeChannelId` (`dd_yadagiri`, `hindu_dharmam`, `gemini_comedy`, `maa_gold`) without inventing channel IDs.
- Updated `HomeScreen.kt` (Live TV section) and `MainViewModel.kt` (default `selectedChannel`) to use `ChannelsData.enabledChannels`.

### 3. Android Repository, ViewModel & UI
- **`LiveStatusRepository.kt`:** Added `BAD_REQUEST` (HTTP 400) and `TIMEOUT` (`SocketTimeoutException` / HTTP 504) failure reasons, parsed `embeddable`, `actualStartTimeMs`, `actualEndTimeMs`, `privacyStatus`, `liveBroadcastContent`, `errorReason`, and `X-Upstream-Error-Reason`; strictly disqualifies ended, scheduled, private/unlisted, and non-live entries.
- **`LiveTvViewModel.kt`:** Added `LiveTvTab` (`LIVE_NOW` default, `ALL_CHANNELS`, `FAVORITES`), `isRefreshing`, `activeTab`, `searchQuery`, `embeddable == false` → `PLAYBACK_RESTRICTED`, `filterChannels(...)`, and `liveCount(...)`.
- **`LiveTvPlayer.kt` (extracted from `LiveTvScreen.kt`):**
  - Fixed `WebViewClient` wrapper so internal YouTube/Google iframe hosts (`youtube.com`, `youtube-nocookie.com`, `googlevideo.com`, `ytimg.com`, `gstatic.com`, `google.com`) delegate properly instead of being hijacked to external browser intents, while preserving API 26+ `onRenderProcessGone` crash protection.
  - Enabled native fullscreen (`.fullscreen(1)` + `FullscreenListener` + fullscreen overlay + `BackHandler`).
  - Kept `PLAYING` badge strictly gated on `PlayerConstants.PlayerState.PLAYING`.
  - Preserved official "Watch on YouTube" fallback for `embeddable == false` and YouTube player errors (`101/150/152/153`, `VIDEO_NOT_PLAYABLE_IN_EMBEDDED_PLAYER`, `HTML_5_PLAYER`, `RENDERER_GONE`).
- **`LiveTvScreen.kt`:** Added 3 tabs (`Live Now`, `All Channels`, `Favorites`), search bar, `PullToRefreshBox`, refresh icon button, live count badge (fresh verified only), verification/stale warning strip, existing bilingual category chips, and meaningful empty states.
- **`Translations.kt`:** Added complete Telugu and English strings for all new Live TV UI elements.

## Safeguards Preserved
- Supabase JWT auth, rate limits, global daily quota guard, RLS, and static secret hygiene checks remain intact.
- No YouTube API keys or Supabase service-role credentials are embedded in Android.
- No unrelated features (AI Pandit, Temple Discovery, etc.) were modified.
- No database schema migrations were altered or required (new fields ride inside existing `live_status_cache.payload jsonb`).

## Build Artifact
- **Debug APK:** `app/build/outputs/apk/debug/app-debug.apk`
- **Size:** `33,339,037` bytes (`31.79 MiB`)
- **SHA-256:** `f8d0ff379d58880b3b7fa4bd4470be1aa25d72784f29917312057a79d7e41d60`
- **Native Libraries:** `8/8` uncompressed `.so` entries
