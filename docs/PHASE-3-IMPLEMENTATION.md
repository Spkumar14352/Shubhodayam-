# Shubhodayam — Phase 3 Implementation Summary

**Date:** 2026-12-22

## 1. CI Workflow Repair (`.github/workflows/android.yml`)
- Replaced multiline YAML block scalar `packages` with single space-separated string `"platform-tools platforms;android-36.1 build-tools;36.0.0"` for `android-actions/setup-android@v4`.
- Added environment diagnostics (`java -version`, `ANDROID_HOME`, `ANDROID_SDK_ROOT`, wrapper presence check, `sdkmanager --list_installed`).
- Added `--no-daemon` to CI Gradle steps and `if-no-files-found: warn` on artifact upload.

## 2. Backend Security & Rate-Limiting Hardening (`supabase/`)
- **`_shared/security.ts`:** Added optional `checkRateLimits?: boolean` flag (default `true`) to `enforceRateAndQuota` so upstream daily quota enforcement on cache misses does not double-count minute rate limits.
- **`ai-proxy/index.ts`:**
  - Enforced `ai_read` per-user/IP minute rate limits **before** `ai_response_cache` lookup/return.
  - Enforced `ai_upstream` daily per-user and global quotas **only on cache misses** before invoking Gemini.
  - Added validated `task: "report"` action saving user reports to `public.ai_content_reports` under a separate `ai_report` rate/daily cap (`5/min`, `25/day`).
- **`cricket-proxy/index.ts` & `live-status/index.ts`:** Passed `checkRateLimits: false` on the cache-miss upstream quota check while retaining atomic global daily upstream quota enforcement.
- **New idempotent migration `supabase/migrations/20261221000000_phase3_security_hardening_and_reports.sql`:**
  - Defense-in-depth `REVOKE ALL` from `public, anon, authenticated` + `GRANT ALL` to `service_role` on internal cache/rate-limit/quota tables (does not alter earlier applied migrations).
  - Simplified redundant CASE branch in `consume_rate_limit`.
  - Added `cleanup_expired_backend_records(p_quota_retention_days, p_rate_limit_retention_hours)` (`service_role` only).
  - Created `public.ai_content_reports` table with RLS enabled, strict CHECK constraints, and zero public read/write policies.

### Remote Migration Reconciliation Note
Earlier Supabase migrations were applied remotely via the management integration with different timestamps than repo filenames (`20261109000000_live_status_cache.sql`, `20261218000000_proxy_cache_and_rate_limits.sql`). The new Phase 3 migration (`20261221000000_phase3_security_hardening_and_reports.sql`) uses `if not exists`, `create or replace`, and `to_regclass(...)` guards so it can be safely applied without colliding with prior migration history.

## 3. Android Security & Encryption
- **New `SecureSessionStorage.kt`:** API 24+ Android Keystore AES-256-GCM (`AES/GCM/NoPadding`, 256-bit key, 128-bit GCM tag, non-exportable alias `shubhodaya_supabase_session_v1`).
  - Stores encrypted tokens in `shubhodaya_supabase_session_enc` (excluded from Auto Backup / D2D rules).
  - Automatically migrates legacy plaintext `shubhodaya_supabase_session` entries once and wipes legacy plaintext immediately.
  - Recovers cleanly from corrupted ciphertext or invalidated Keystore keys by wiping and allowing fresh session creation.
  - Never logs tokens, IVs, or key material.
- **`SupabaseSessionProvider.kt`:** Wired to `SecureSessionStorage.create(...)`, added `clearSession()`, and removed unused `PREFS_NAME` constant.

## 4. Feature Fixes, AI Reporting & Privacy Compliance
- **Home News (D1):** Made `InAppArticleBrowserDialog` `internal` in `NewsScreen.kt`; added `onOpenRssArticle` callback to `HomeScreen.kt`; wired `MainActivity.kt` so clicking a live headline on Home opens that **exact article** in the in-app browser dialog and clicking a sample fallback item renders a detail `AlertDialog`.
- **News Deduplication (D5):** `NewsRepository.kt` deduplicates articles across RSS feeds by normalized link (fragment stripped), `guid`, or normalized title before sorting and caching.
- **In-App AI Response Reporting (D7):**
  - New `AiReportService.kt`: validates inputs, submits reports via HTTPS authenticated `ai-proxy` (`task: "report"`), and falls back to a bounded local queue (`shubhodaya_ai_reports_queue`, max 25 items, excluded from backup) when offline/unconfigured/backend migration pending.
  - New `AiReportDialog.kt`: bilingual Material 3 dialog matching Temple Teal & Gold theme with reason chips (`inaccurate`, `inappropriate`, `offensive`, `misleading`, `other`), optional note, excerpt preview, and honest status confirmation.
  - Wired into `AiPanditSubScreen` (with `Offline / Curated Guidance` vs `AI Response` labels and `48.dp` min-height Report button), `BabyNamesScreen`, and `ShubhalekhaScreen`.
- **Privacy Policy (P3-H):** Added the missing Telugu and English `privacy_policy_body` strings in `Translations.kt` and updated `device_storage_notice` to accurately describe local storage vs. optional network services.
- **Accessibility & Warning Cleanup:** Increased Home bookmark `IconButton` touch target from `40.dp` to `48.dp`; removed redundant `nextFest != null` check in `HomeScreen.kt`.

## 5. Regression Tests Added
- New `app/src/test/java/com/example/phase3/Phase3SecurityAndRegressionTest.kt` (8 Robolectric/JVM tests covering encrypted session storage, migration, corruption recovery, AI report validation/submission/offline queue/cancellation, news deduplication, bilingual privacy policy disclosures, 2027 festival calendar, Panchangam year-boundary & leap-day calculations, cricket match ordering, and Live TV YouTube channel ID sync/format).
