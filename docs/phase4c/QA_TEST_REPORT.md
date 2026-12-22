# Shubhodayam — Phase 4C QA & Test Report

## Verification Results Summary

| Check | Status | Details |
| :--- | :--- | :--- |
| `./gradlew :app:assembleDebug --no-daemon` | **Passed** | Exit 0; `33,896,221` bytes (`32.33 MiB`), `17` DEX files, SHA-256 `15ffb570c6a0c82db6717c3d7bf9940a7ad45c57bff7cc3c3bde63ea4b7163ef` |
| `./gradlew :app:testDebugUnitTest --no-daemon` | **Passed** | **28 suites, 172 tests, 0 failures, 0 errors, 0 skipped** |
| `./gradlew :app:lintDebug --no-daemon` | **Passed** | **0 errors**, 135 warnings, 4 hints |
| `node --test supabase/tests/backend_contracts.test.mjs` | **Passed** | **6/6 passed** |
| Exact-alarm permission audit (`AndroidManifest.xml` source + merged) | **Passed** | `0` matches for `SCHEDULE_EXACT_ALARM` / `USE_EXACT_ALARM` |
| Secret exposure audit (`service_role` in `app/src/`) | **Passed** | `0` matches |
| Manual device / emulator interactive QA | **Not Executed** | No Android emulator or ADB available in this build environment |
| Remote GitHub push | **Pending** | Container has no `.git` remote; user must push via GitHub action panel |

## Phase 4C Test Suites Added / Updated

| Test Suite | Tests | Failures | Coverage |
| :--- | :---: | :---: | :--- |
| `Phase4CCalendarTest` (new) | 4 | 0 | `guru_purnima`, `navaratri` (`+7`/`+8` offsets), `ratha_saptami` once/year across 2025–2028; leap day & year boundary Panchangam; `CalendarPanchangCache` isolation, LRU eviction & invalidation; multi-city coordinates |
| `Phase4CFamilyProfileTest` (new) | 4 | 0 | `FamilyAndEventsRepository` CRUD, validation, profile-delete unlinking, toggle, `clearAllLocalData()`; non-destructive idempotent `importFromNumerology()`; corrupt JSON & duplicate ID recovery; `EventRecurrencePolicy` (`ONE_TIME`, `ANNUAL` leap-day Feb 29 → Feb 28, `MONTHLY` day-31 clamping) |
| `Phase4CReminderTest` (new) | 3 | 0 | `ReminderCenterRepository` widget privacy default `false`, subscriptions, bounded history (`MAX_HISTORY = 30`), clear/reload; `Phase4CReminderScheduler` `shouldRun()`, signature changes, IST & `America/New_York` DST spring-forward delay math; bilingual delivery status labels & stable notification IDs |
| `Phase4CDashboardTest` (new) | 2 | 0 | `HomeDashboardConfig` move up/down, boundary no-ops, hide/show, normalize; `HomeDashboardRepository` persistence, reset, migration of missing/removed section IDs |
| `Phase4BPoojaFestivalTest` (updated) | 8 | 0 | Asserts all 19/19 `FestivalCompanionCatalog` entries are now `isRuleBacked = true` |
| `WidgetUpdaterTest` (regression) | 3 | 0 | Verified exact-day `"festival"` contract preserved after separating `"upcomingFestival"` |

## Issues Found & Fixed During QA

1. **`WidgetUpdaterTest.festivalIsFilledOnlyOnFestivalDates` failure:** Initially failed because `WidgetUpdater` returned the upcoming festival inside the `"festival"` key on non-festival days. Fixed by keeping `"festival"` exact-day only and adding `"upcomingFestival"` as a separate JSON field read by `PanchangWidgetProvider`.
2. **`ReminderCenterScreen.kt` `InlinedApi` Lint warnings (API 24–25 compatibility):** `Settings.ACTION_APP_NOTIFICATION_SETTINGS` / `EXTRA_APP_PACKAGE` require API 26+. Guarded with `Build.VERSION.SDK_INT >= Build.VERSION_CODES.O`, falling back to `Settings.ACTION_APPLICATION_DETAILS_SETTINGS` with `package:` URI on API 24–25.
3. **`ReminderCenterScreen.kt` deprecation warning:** Replaced `Icons.Filled.OpenInNew` with `Icons.AutoMirrored.Filled.OpenInNew`.

## Remaining Phase 4C Lint Warnings

Only 3 low-priority `UseKtx` style warnings remain in Phase 4C files (`Phase4CReminderWorker.kt` lines 193, 282, 290). Total project lint: **0 errors, 135 warnings, 4 hints** (down from 137 warnings before the `InlinedApi` fix).

## Backend Change Summary

No Supabase database or Edge Function changes required for this phase.
