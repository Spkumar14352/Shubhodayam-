# Production API & Security Configuration

## 1. Environment Variables & BuildConfig Injection

Declare keys in `.env` (excluded from Git) or AI Studio **Secrets panel**. Do **not** use `local.properties` or commit real credentials. Template placeholders live in `.env.example`.

| Key | Service / Feature | Recommended Production Architecture |
| --- | --- | --- |
| `LIVE_STATUS_URL` | Live TV YouTube channel live indicator | **Recommended:** HTTPS Supabase Edge Function (`live-status`) that holds the YouTube Data API key server-side. |
| `YOUTUBE_API_KEY` | Live TV fallback status check | Optional client fallback only when `LIVE_STATUS_URL` is blank. Prefer `LIVE_STATUS_URL` so the key is not shipped in APK. |
| `GEMINI_API_KEY` | AI Baby Names, Greeting Writer, Invitation Writer, AI Vedic Pandit | **Current:** `BuildConfig.GEMINI_API_KEY` via `x-goog-api-key` header. **Recommended before Play Store launch:** Move behind an authenticated backend proxy or Firebase AI Logic + App Check so the key cannot be extracted from compiled APK bytecode. |
| `CRICKET_API_KEY` | CricketData.org live scores | **Current:** `BuildConfig.CRICKET_API_KEY`. **Recommended:** Proxy behind a caching backend endpoint to protect quota and hide key from APK reverse engineering. |
| `ADMOB_APP_ID`, `ADMOB_BANNER_UNIT_ID`, `ADMOB_INTERSTITIAL_UNIT_ID`, `ADMOB_NATIVE_UNIT_ID` | Google Mobile Ads | See `docs/ADMOB-CONFIGURATION.md`. |

---

## 2. Transport & WebView Security Posture

- **Strict HTTPS (`app/src/main/res/xml/network_security_config.xml`):**
  - `cleartextTrafficPermitted="false"` applies app-wide; `android:usesCleartextTraffic="true"` was removed from `AndroidManifest.xml`.
  - `RadioRepository` filters out any discovered directory streams that do not use `https://`. Curated fallback stations in `FallbackRadioStations` all use `https://`.
  - `LiveStatusRepository` rejects non-HTTPS `LIVE_STATUS_URL` entries.
- **In-App News Browser (`NewsScreen.kt`):**
  - Enforces `https://` and `http://` only via `NewsRepository.sanitizeHttpUrl` before `loadUrl` and inside `WebViewClient.shouldOverrideUrlLoading`.
  - Disables local storage access flags (`allowFileAccess = false`, `allowContentAccess = false`, `javaScriptCanOpenWindowsAutomatically = false`).
  - Handles renderer crashes via `onRenderProcessGone`.
  - External browser `Intent.ACTION_VIEW` checks URL scheme and handles `ActivityNotFoundException`.
- **Log Hygiene:**
  - Services (`AiPanditService`, `BabyNamesAiService`, `GreetingAiService`, `InvitationAiService`, `CricketRepository`, `LiveStatusRepository`, `NewsRepository`, `RadioRepository`) log only HTTP status codes and exception class names — never full API URLs, headers, keys, or response payloads.

---

## 3. Backup & Data Extraction Rules

- `backup_rules.xml` and `data_extraction_rules.xml` restrict Android Auto Backup and D2D transfer strictly to `shubhodaya_user_prefs.xml`.
- Volatile caches (`shubhodaya_news_cache.xml`, `shubhodaya_cricket_cache.xml`, `shubhodaya_work_scheduler.xml`, `CapacitorStorage.xml`) are excluded from cloud backup.
