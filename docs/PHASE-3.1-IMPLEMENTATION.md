# Phase 3.1 Implementation Summary — Shubhodayam RC1

**Date:** 2026-12-22
**Accepted Baseline Commit:** `df0203558f3166f87761b739ccd1a196c661fda7` (`main`)
**Application ID:** `com.spk.shubhodaya` (`minSdk 24`, `targetSdk 36`, `compileSdk 36.1`, `versionCode 1`, `versionName 1.0`)
**RC1 Status:** `RC1 ENGINEERING COMPLETE — RELEASE APPROVAL PENDING`

## Scope Implemented

1. **Workstream A1 — Encrypted AI Report Queue & WorkManager Sync**
   - Upgraded `app/src/main/java/com/example/services/AiReportService.kt`:
     - Added `AiReportStatus` (`PENDING`, `SUBMITTED`, `FAILED`), `idempotencyKey` (UUID v4 sent as `clientReportId`), `attemptCount`, `lastAttemptAtMs`, `lastError`, and `serverReportId`.
     - Encrypted local queue storage via `SessionCipher` (`AndroidKeystoreSessionCipher("shubhodaya_ai_reports_v1")`, injectable for JVM/Robolectric tests) in `shubhodaya_ai_reports_queue` (excluded from Auto Backup and D2D transfer).
     - Added automatic one-time migration and wiping of legacy plaintext `pending_reports_json`, corruption recovery, and fail-closed persistence (returns `AiReportResult.Failed` if encryption fails; never writes plaintext).
     - Bounded retention: prunes `SUBMITTED` after 7 days, `PENDING`/`FAILED` after 30 days, and caps at 25 entries while prioritizing `PENDING` reports.
     - Scrubs sensitive `excerpt` and `note` text after confirmed HTTP 2xx server acceptance during `flushPendingReports()`.
     - Distinguishes non-retryable HTTP `400`/`413`/`415`/`422` (`FAILED`) from transient failures (`PENDING`, max 8 attempts).
   - Created `app/src/main/java/com/example/services/AiReportSyncWorker.kt`:
     - `CoroutineWorker` with `NetworkType.CONNECTED` constraint and `BackoffPolicy.EXPONENTIAL` (30s base).
     - `AiReportSyncScheduler.syncIfPending(context)` invoked from `MainActivity.onStart()`.
   - Updated `app/src/main/java/com/example/components/AiReportDialog.kt` with clear Telugu and English messages distinguishing confirmed submission (including deduplicated confirmation), encrypted local queueing pending sync, rejection failure, and invalid input.

2. **Workstream A2 & A3 — Backend Rate-Limit Consistency, Idempotency & Maintenance**
   - Updated `supabase/functions/cricket-proxy/index.ts` and `supabase/functions/live-status/index.ts` to enforce HTTP `429` (`Retry-After: 60`) before fresh or stale cache lookups whenever per-user or per-IP rate limits are breached. Reserved `200 STALE` strictly for upstream quota, missing key, and upstream error conditions.
   - Updated `supabase/functions/ai-proxy/index.ts` to accept and validate optional `clientReportId` (`/^[A-Za-z0-9_-]{8,64}$/`), handle unique-conflict `23505` deduplication (`200 { deduplicated: true }`), and fall back gracefully on missing-column errors (`42703`/`PGRST204`) if the optional migration is not yet applied remotely.
   - Added optional idempotent SQL migration `supabase/migrations/20261222000000_phase3_1_report_idempotency_and_maintenance.sql` (not yet applied remotely) with `client_report_id`, partial unique index, guarded `pg_cron` cleanup snippet, and read-only table-size monitoring query.
   - Added zero-dependency Node contract suite `supabase/tests/backend_contracts.test.mjs` and wired it into `.github/workflows/android.yml`.

3. **Workstream A4 — Lint & Deprecation Cleanup**
   - Replaced deprecated `LocalClipboardManager` in `app/src/main/java/com/example/utilities/tools/NumberWordsTool.kt` with `LocalClipboard` + `ClipEntry(ClipData.newPlainText(...))`, eliminating the last Kotlin compiler deprecation warning.
   - Fixed `RtlHardcoded`, `SmallSp`, and 5 `HardcodedText` warnings in `app/src/main/res/layout/widget_panchang.xml` and `app/src/main/res/values/strings.xml`.
   - Removed unused template colors from `app/src/main/res/values/colors.xml`, removed redundant `android:label` on `MainActivity` in `app/src/main/AndroidManifest.xml`, and switched `UserPreferencesRepository.setHasCompletedOnboarding()` from `commit()` to `apply()`.

## Preserved Guardrails
- No changes to `applicationId`, `minSdk`, `targetSdk`, `signingConfigs`, Temple Teal & Gold theme, AdMob debug/release separation, or previously applied Phase 3 migration `20261221000000_phase3_security_hardening_and_reports.sql`.
- No Phase 4 features, subscriptions, payment flows, or replacement signing keys were created.
- Local `.git` directory is absent in this workspace container; changes are ready to export/push via AI Studio GitHub sync.
