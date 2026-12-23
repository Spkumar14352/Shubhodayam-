# Phase 5A Addendum — Live TV Correction & Temple Sunrise Splash Screen

- **Application:** Shubhodayam (`com.spk.shubhodaya`)
- **Version:** `1.0.0-rc1` (`versionCode = 2`)
- **Existing Supabase Project:** `https://vdumcpaxmdgjzmfxeplu.supabase.co` (`vdumcpaxmdgjzmfxeplu`, Mumbai, Free)
- **Live Status Endpoint:** `https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/live-status`

## 1. Summary of Completed Changes

### Live TV Backend Configuration & Playback-State Fixes
- **Derived & Validated Endpoints (`app/build.gradle.kts`, `.env.example`, `.github/workflows/android.yml`):**
  - `LIVE_STATUS_URL`, `AI_PROXY_URL`, and `CRICKET_PROXY_URL` automatically derive from `SUPABASE_URL` when individually blank.
  - Added `REQUIRE_CONNECTED_BACKEND=true` Gradle enforcement and CI guard (`build_connected_qa` input + release candidate job) so connected QA/RC builds fail loudly if `SUPABASE_ANON_KEY` is missing instead of silently generating an offline-only APK.
  - All private provider keys (`GEMINI_API_KEY`, `CRICKET_API_KEY`, `YOUTUBE_API_KEY`) remain strictly server-side in Supabase Edge Function secrets; zero `service_role` keys or secrets exist in Android source or APK.
- **Honest Availability States (`LiveStatusRepository.kt`, `LiveTvViewModel.kt`, `LiveTvScreen.kt`, `HomeScreen.kt`):**
  - Removed fake `LIVE` badge fallback based solely on `youtubeChannelId.isNotBlank()` on both `LiveTvScreen` and `HomeScreen`.
  - Implemented 7 explicit availability states: `CHECKING`, `LIVE`, `OFFLINE`, `STATUS_UNAVAILABLE`, `NOT_CONFIGURED`, `PLAYBACK_RESTRICTED`, `NETWORK_ERROR`.
  - Displays `LIVE` only from a fresh, successful response with a valid 11-character YouTube `videoId`. Never treats omitted channels, stale caches, or failed requests as confirmed `OFFLINE`.
- **Distinct Player Lifecycle & Clean UI (`LiveTvScreen.kt`, `Translations.kt`):**
  - Displays `PLAYING` only after `PlayerConstants.PlayerState.PLAYING`; displays `SELECTED` (or `BUFFERING`) while selected and not yet playing.
  - Handles HTTP `401` single retry with refreshed auth session (`SupabaseSessionProvider.defaultAuthHeaders(forceRefresh = true)`), `403`, `429`, `503`, `IOException`, malformed JSON, embed restrictions (`101/150/152/153` / `HTML_5_PLAYER` / `RENDERER_GONE`), Retry, and official external YouTube links.
  - Removed the `BuildConfig.DEBUG` diagnostic text bar from the player viewport; retained sanitized logging only.
- **Edge Function Robustness (`supabase/functions/live-status/index.ts`):**
  - Increased `RECENT_UPLOADS` to `25`, added `recheckKnownLiveVideos()` (batched `videos.list` call so 24×7 broadcasts stay detected after rolling out of recent uploads), verified `!actualEndTime`, added quota-guarded optional `search.list` fallback (off by default), preserved `status: "unavailable"` instead of coercing failures to offline, and emitted `X-Fetched-At` with `MAX_STALE_MS` ceiling.

### Branded "Temple Sunrise" Splash Screen
- **Single-Activity AndroidX SplashScreen API (`androidx.core:core-splashscreen:1.0.1`):**
  - Configured `Theme.Shubhodaya.Splash` (`#062F30` deep teal, `@drawable/ic_splash_logo` wrapping `@drawable/shubhodaya_icon`) directly on `.MainActivity` — zero duplicate splash Activity.
  - Created `TempleSunriseSplash.kt` (`StartupCoordinator` + `TempleSunriseSplashOverlay`) using exact Temple Sunrise palette (`#062F30`, `#144645`, `#D6A344`, `#FFF8E9`), radial sunrise glow, circular gold-rimmed medallion, bilingual copy (`శుభోదయం`, `Shubhodayam`, `ప్రతి రోజు శుభంగా ప్రారంభించండి`, `Panchangam · Bhakti · Daily Life`, localized loading label, `Made with devotion in India`), smooth fade-out, and API 24-safe reduced-motion handling.
  - Never blocks on Supabase, AdMob, or network feeds; skips overlay on warm launch, configuration change, and notification deep-link launches; includes bounded safety timeout so startup can never hang.

## 2. Verification Results (Executed Locally)

| Check | Result |
| --- | --- |
| `./gradlew :app:assembleDebug --no-daemon` | **PASS** (`33,586,192 bytes` / `32.03 MiB`) |
| Debug APK SHA-256 | `ecc0ad2f4c40ceccd7481c0968f8fba8a489122e196147d4a72dcc5df1ddadf4` |
| `./gradlew :app:testDebugUnitTest --no-daemon` | **PASS** (`44 suites / 226 tests`, `0` failures, `0` errors, `0` skipped) |
| `./gradlew :app:lintDebug --no-daemon` | **PASS** (`0` errors, `123` warnings, `1` hint) |
| `node --test supabase/tests/backend_contracts.test.mjs` | **PASS** (`7/7` tests) |
| Manifest & Permissions Check | **PASS** (`1` Activity: `.MainActivity`, `0` disallowed permissions) |
| Bundled Native `.so` Packaging | **PASS** (`8` `.so` files, `0` compressed) |

*Note:* Lint initially caught `ValueAnimator.areAnimatorsEnabled()` requiring API 26 (`minSdk = 24`); fixed with a `Build.VERSION.SDK_INT >= Build.VERSION_CODES.O` guard and re-verified with zero lint errors.

## 3. Unverified / Blocked Items (Honest Status)

1. **Connected QA APK (`SUPABASE_ANON_KEY`):** Not present in this container environment (only `.env.example` exists). No key was fabricated or hardcoded. To produce a live-authenticated QA APK, supply the real publishable `SUPABASE_ANON_KEY` via local `.env` or GitHub Actions Secrets (`build_connected_qa = true` or `release/**` branch).
2. **Supabase Edge Function Deployment & Live API Smoke Test:** Deployment of updated `supabase/functions/live-status/index.ts` and live authenticated HTTP checks against `https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/live-status` require authorized Supabase CLI/dashboard access and have **not** been executed here.
3. **Physical Device QA:** Real-device testing of YouTube playback callbacks, embed restriction fallback, cold/warm/deep-link splash transitions, and reduced-motion behavior remains pending on device.
4. **Remote GitHub Push & CI Execution:** Push to `Spkumar14352/Shubhodayam-` and remote GitHub Actions verification are pending user action via the AI Studio GitHub panel.
5. **Production Release Gate:** Remains **NO-GO** until upload keystore signing, live Supabase checks, device QA, and Play Console / privacy hosting prerequisites are completed.
