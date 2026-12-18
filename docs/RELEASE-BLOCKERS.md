# Shubhodayam — Remaining Production Release Blockers

The following items are required before submitting a production release APK/AAB to the Google Play Store. None of these items were fabricated or bypassed.

---

## 1. Live Supabase Backend Deployment & Anonymous Auth Activation (HIGH)
- **Implemented in Source:**
  - `supabase/config.toml` (`verify_jwt = true` on `live-status`, `cricket-proxy`, `ai-proxy`), `supabase/functions/_shared/security.ts`, `supabase/functions/ai-proxy/index.ts`, `supabase/functions/cricket-proxy/index.ts`, `supabase/functions/live-status/index.ts`, and `supabase/migrations/20261218000000_proxy_cache_and_rate_limits.sql`.
  - Android `SupabaseSessionProvider` establishes per-install Supabase Auth session JWTs (`Authorization: Bearer <jwt>`) without any static token embedded in the APK (`SHUBHODAYA_APP_TOKEN` removed), and `app/build.gradle.kts` strips `GEMINI_API_KEY`, `CRICKET_API_KEY`, and `YOUTUBE_API_KEY` (`""`) from release `BuildConfig`.
  - When proxy endpoints are unconfigured (`""`), the Android app builds and runs offline cleanly with curated fallbacks.
- **Remaining Operational Blocker (Not Deployed From This Environment):** This container lacks Supabase project credentials and the `supabase`/`deno` CLI, so live deployment and Deno type-checking were **not** executed:
  1. Enable **Anonymous Sign-Ins** in Supabase Auth Dashboard.
  2. Run `supabase db push` to apply `20261109000000_live_status_cache.sql` and `20261218000000_proxy_cache_and_rate_limits.sql`.
  3. Set backend-only secrets (`GEMINI_API_KEY`, `CRICKET_API_KEY`, `YOUTUBE_API_KEY`, optional `FIREBASE_PROJECT_NUMBER` for App Check enforcement).
  4. Run `supabase functions deploy live-status cricket-proxy ai-proxy`.
  5. Configure deployed HTTPS values (`SUPABASE_URL`, `SUPABASE_ANON_KEY`, `LIVE_STATUS_URL`, `AI_PROXY_URL`, `CRICKET_PROXY_URL`) when building release AABs. See `docs/PRODUCTION-API-CONFIGURATION.md`.

---

## 2. Production AdMob Consoles & Play Store Disclosures (MEDIUM)
- **Resolved in Code:** Debug builds exclusively use Google test IDs (`ca-app-pub-3940256099942544~3347511713` and `ca-app-pub-3940256099942544/9214589741`, `1033173712`, `2247696110`); release builds preserve configured production AdMob IDs from `.env` / Secrets / CI environment variables.
- **Remaining Console Actions:**
  1. Populate production `ADMOB_APP_ID`, `ADMOB_BANNER_UNIT_ID`, `ADMOB_INTERSTITIAL_UNIT_ID`, and `ADMOB_NATIVE_UNIT_ID` in CI secrets for `:app:bundleRelease`.
  2. Configure GDPR/UMP consent message in AdMob Privacy & Messaging for `com.spk.shubhodaya`.
  3. Publish `app-ads.txt` on your developer website and complete Play Data Safety & `AD_ID` disclosures.

---

## 3. Release Signing Keystore & Signed Bundle Verification (HIGH)
- **Missing Secrets:** Upload keystore (`KEYSTORE_PATH` / `my-upload-key.jks`), `STORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD` are not available in this container.
- **Required Action:** Run `./gradlew :app:bundleRelease` in a secure environment with upload keystore secrets prior to Play Console upload.

---

## 4. Git Repository Push & Remote CI Verification (HIGH)
- **Blocked in Container:** Workspace lacks `.git` metadata (`fatal: not a git repository`), so changes cannot be pushed to `https://github.com/Spkumar14352/Shubhodayam-` directly via `git` CLI from this shell. Use the GitHub workspace action or your local git clone to push and trigger `.github/workflows/android.yml`.

---

## 5. Device / Emulator End-to-End QA (MEDIUM)
- Container has no Android Emulator or `adb`. Manually verify on physical devices / emulators covering Android 7.0 (`API 24`), Android 12 (`API 31`), and Android 14–16 (`API 34–36`):
  - AdMob test ads in debug, UMP consent dialog, Privacy Options re-entry, and zero FM radio interruption.
  - Home-screen widget placement, multi-instance updates, manual refresh tap, `DEST_PANCHANG` launch, and midnight/timezone rollover.
  - Scheduled notifications (`DailyMorning`, `RahuKalam`, `FestivalEve`, `Eclipse`) after reboot.
  - Live deployed Supabase proxies (`live-status`, `cricket-proxy`, `ai-proxy`) + anonymous auth JWT refresh + offline fallback behavior.
