# Shubhodayam — Phase 6A.1: Live TV Production Playback Stabilization Report

**Application ID:** `com.spk.shubhodaya`  
**Version:** `1.0.0` (proposed `versionCode = 3`)  
**Player Library Audited:** `com.pierfrancescosoffritti.androidyoutubeplayer:core:13.1.0`  
**Backend Project:** `https://vdumcpaxmdgjzmfxeplu.supabase.co`  
**Feature Scope:** Stabilization only (Phase 6A feature freeze preserved)

---

## 1. Root Causes Identified

### A. YouTube Error Classification Bug (`LiveTvPlayer.kt`)
Bytecode inspection of `android-youtube-player:13.1.0` (`YouTubePlayerBridge.parsePlayerError`) confirmed the exact library mapping:
- `"2"` → `INVALID_PARAMETER_IN_REQUEST`
- `"5"` → `HTML_5_PLAYER`
- `"100"` → `VIDEO_NOT_FOUND`
- `"101"` / `"150"` → `VIDEO_NOT_PLAYABLE_IN_EMBEDDED_PLAYER`
- `"153"` → `REQUEST_MISSING_HTTP_REFERER`
- other (including `"152"`) → `UNKNOWN`

Previously, `isEmbedRestrictionError(...)` falsely classified `HTML_5_PLAYER`, `RENDERER_GONE`, `ERROR_152`, and `ERROR_153` as broadcaster embedding restrictions and ignored `REQUEST_MISSING_HTTP_REFERER` entirely.

### B. Client Identification / Referer & WebView Diagnostics (`LiveTvPlayer.kt`)
- `IFramePlayerOptions.Builder(context)` sets `origin = "https://<packageName>"` and `WebViewYouTubePlayer.initWebView(...)` loads via `loadDataWithBaseURL(origin, html, "text/html", "utf-8", null)`.
- Updated initialization to explicitly validate and pass the app's real package-based origin (`https://com.spk.shubhodaya`, never spoofed) via `buildCompliantYouTubeOrigin(context.packageName)`.
- Enabled `domStorageEnabled = true` on the embedded player `WebView` settings.
- Preserved `shouldInterceptRequest`, `onReceivedError`, and `onReceivedHttpError` delegation on the `WebViewClient` crash-guard wrapper, adding sanitized diagnostic logs (video ID, host, main-frame flag, error/HTTP status code — no secrets or full query strings).

### C. Channel-Wide Permanent Restriction & Non-Recreating Retry (`LiveTvViewModel.kt`, `LiveTvPlayer.kt`, `LiveTvScreen.kt`)
- Previously, `_restrictedChannelIds` permanently locked an entire channel ID for the session even after a new embeddable broadcast started.
- Replaced with per-active-video-ID tracking (`_restrictedVideoIds: StateFlow<Set<String>>`) that automatically prunes obsolete video IDs on every fresh `LiveStatusResult.Success` and never blocks offline, unavailable, or invalid-video states.
- Added `retryNonce` inside `key(videoId, retryNonce)` so tapping **Retry** genuinely destroys and re-initializes the `YouTubePlayerView` even when `videoId` is unchanged.
- Preserved **Watch on YouTube** fallback using the verified active `videoId`, hid `LiveStatusPill(isLive = true)` whenever `playerError != null`, and added accurate bilingual (English + Telugu) messages for errors `153`, `5`, `100`, `2`, renderer crashes, and unknown errors.

### D. Panchangam City Timezone Regression (`City.kt`, `Phase4CModels.kt`, `CalendarViews.kt`, `PanchangScreen.kt`)
- `CalendarViews.kt:107` previously used `ZoneId.systemDefault()`, causing Hyderabad to display and compute with `America/Los_Angeles` inside environments running in Pacific Time.
- `Phase4CModels.kt` defaulted cache keys to `ZoneId.systemDefault()` and omitted `zoneId` when calling `PanchangProvider.getPanchangForDate(date, city)`.
- Added `timeZoneId: String = "Asia/Kolkata"` and `zoneId(): ZoneId` to `City` (falling back safely to `Asia/Kolkata`).
- Updated `CalendarViews.kt`, `PanchangScreen.kt`, and `CalendarPanchangCache` to consistently use `city.zoneId()` for Panchangam calculation, cache keys, header display (`Hyderabad • Asia/Kolkata`), and `today` highlighting.

### E. Supabase `live-status` Edge Function Audit
Reviewed `supabase/functions/live-status/index.ts` and `discovery.ts`:
- `CHANNEL_IDS` matches all 11 enabled verified `UC...` channel IDs in `Channel.kt`.
- Strict `isActiveLive` validation (`videoId`, `broadcastContent === "live"`, `actualStartTime`, no `actualEndTime`, `privacyStatus === "public"`).
- Propagates `embeddable` accurately; preserves caching (`10m` fresh / `30m` stale), daily quota guards, rate limits, JWT auth, and zero API key exposure in the Android client.
- No backend changes were required.

---

## 2. Verification Results

| Check | Result | Notes |
| --- | --- | --- |
| Static hygiene (`check_static_hygiene.mjs`) | **PASS (0 findings)** | Executed locally |
| Node contract & discovery tests | **PASS (44 / 44)** | `backend_contracts`, `live_status_discovery`, `ai_proxy_pandit`, `ai_proxy_personalized`, `check_static_hygiene` |
| Android JVM / Robolectric tests (`:app:testDebugUnitTest`) | **PASS (59 suites / 375 tests / 0 failures / 0 skipped)** | +1 suite / +8 tests in `Phase6A1LiveTvAndTimezoneTest` |
| Android Lint (`:app:lintDebug`) | **PASS (0 errors / 141 warnings / 2 hints)** | Matches Phase 6A baseline |
| Debug APK (`:app:assembleDebug`) | **PASS** | `36,484,369` B, SHA-256 `caa584c4e69d9c66a2eeff2bc093dd1de70ccf2a8c030c6448f83098cf8411ff` |

*(Note: Updated legacy assertions in `Phase5A3ALiveTvRecoveryTest` and `Phase5ALiveTvAddendumTest` that previously expected `HTML_5_PLAYER`, `RENDERER_GONE`, `ERROR_152`, and `ERROR_153` to be classified as broadcaster embed restrictions.)*

---

## 3. Environment Limitations & Manual Device Checklist

### AI Studio Preview vs Native Android
- The AI Studio preview runs in a browser-streamed environment hosted in `America/Los_Angeles` and may strip or alter WebView `Referer` headers or media codecs compared with native Android System WebView.
- Errors observed in preview (such as Error `153`) are now accurately surfaced instead of being mislabeled as broadcaster embedding restrictions.

### Physical Android Device Validation (**NOT EXECUTED** in this container)
No Android emulator or ADB is available in this build container. Before Google Play production rollout, test the built APK on at least one physical Android device covering:
1. Open Live TV → verify Bhakthi TV, TV9 Telugu, and at least one other currently live channel load via the official IFrame player (or surface exact diagnostic error code in Logcat under tag `LiveTvPlayer`).
2. Confirm channels returning `101`/`150` show `Restricted` with working **Watch on YouTube** fallback using the verified active video ID.
3. Confirm Error `153` / `5` / `100` / renderer crash show their distinct error title/description and **Retry** reloads the player cleanly.
4. Confirm Panchangam calendar header displays `Hyderabad • Asia/Kolkata` even if device timezone is temporarily changed to `America/Los_Angeles`.

### GitHub Sync Status
- **Not pushed from this container:** Workspace contains no `.git` repository and no `gh` CLI credentials. All Phase 6A.1 changes are complete and verified in the local workspace, ready to commit and push via GitHub sync.
