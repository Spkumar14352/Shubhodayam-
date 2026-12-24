# Live TV Root Cause Analysis (Phase 5A.3-A)

## 1. Backend HTTP 400 Storm (88 Logged Entries)
**Confirmed code defects in `supabase/functions/live-status/index.ts`:**
1. **Error body discarded:** `youtube()` called `response.body?.cancel()` and threw only `HTTP 400`, hiding YouTube's actual reason (`API_KEY_INVALID`, `keyInvalid`, `invalidParameter`, `playlistNotFound`, `quotaExceeded`, `accessNotConfigured`).
2. **Unverified uploads playlist assumption:** The function blindly computed `UU${channelId.slice(2)}` for all 11 channels without checking `channels.list?part=contentDetails,status&id=...`. Any renamed, terminated, or misconfigured channel produced repeated HTTP 400/404 requests.
3. **No short-circuit on global fatal errors:** The serial loop continued firing 11 channel requests per refresh even after a global key/quota/API error. Eight refreshes × 11 channels produces 88 HTTP 400 entries immediately.
4. **No duplicate ID filtering:** `playlistItems` video IDs were passed to `videos.list` without deduplication.

**Status:** All four code defects are fixed in `discovery.ts` and `index.ts`. **Note:** Live YouTube API key validity and Google Cloud API restrictions in the deployed Supabase project cannot be queried from this container and remain documented in `PENDING_VERIFICATION.md`.

## 2. Live Status Accuracy & Unverified Broadcasts
**Confirmed code defects:**
1. `videos.list` requested only `part=snippet,liveStreamingDetails` (omitted `status`).
   - Private/unlisted streams were not rejected.
   - Non-embeddable streams (`status.embeddable === false`) were still marked `isLive: true`.
2. `liveFromVideoItem()` did not require `liveStreamingDetails.actualStartTime` to be present, allowing incomplete or scheduled metadata through if `liveBroadcastContent === "live"`.
3. `searchFallback` accepted `search.items[0]` directly without re-verifying via `videos.list`.

**Fix:** `videos.list` now requests `part=snippet,status,liveStreamingDetails`; active live status requires `videoId` valid, `liveBroadcastContent === "live"`, valid `actualStartTime`, no `actualEndTime`, and `privacyStatus === "public"`. Search fallback candidates must pass `videos.list` verification.

## 3. Android Playback Failure ("Live TV videos are not playing")
**Confirmed code defects in `LiveTvScreen.kt`:**
1. **Replaced internal `WebViewClient` indiscriminately:** `guardAgainstRendererCrash` replaced `webView.webViewClient` with an implementation whose `shouldOverrideUrlLoading` intercepted **every** main-frame URL and launched an external Intent, breaking internal YouTube iframe navigations/redirects and discarding the library's own client callbacks.
2. **Fullscreen explicitly disabled:** `IFramePlayerOptions.Builder(context).fullscreen(0)` disabled fullscreen playback completely.
3. **No upfront `embeddable` check:** Non-embeddable streams attempted WebView playback and only showed fallback after player error callbacks.

**Fix:** Extracted `LiveTvPlayer.kt` with host-scoped delegation preserving YouTube/Google iframe hosts (`youtube.com`, `youtube-nocookie.com`, `googlevideo.com`, `ytimg.com`, `gstatic.com`, `google.com`), enabled `.fullscreen(1)` with `FullscreenListener` + `BackHandler`, and mapped `embeddable == false` directly to `PLAYBACK_RESTRICTED` with the official **Watch on YouTube** fallback.

## 4. Offline & Unconfigured Channels Shown by Default
**Confirmed code defects:**
1. `LiveTvScreen` displayed `ChannelsData.allChannels` (all 15 channels, including 4 unconfigured channels with empty `youtubeChannelId`) with no `Live Now` filter.
2. `HomeScreen` and `MainViewModel` also referenced `ChannelsData.allChannels`.

**Fix:** Added `enabled` / `isVerified` flags on `Channel`, exposed `ChannelsData.enabledChannels` (11 verified channels), updated `HomeScreen` and `MainViewModel`, and implemented three tabs in `LiveTvScreen` with **Live Now** as the default displaying strictly verified active broadcasts.
