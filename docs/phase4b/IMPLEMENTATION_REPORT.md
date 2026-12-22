# Phase 4B Implementation Report — Pooja, Vratham & Festival Companion

**Application:** Shubhodayam (`com.spk.shubhodaya`)  
**Scope:** Phase 4A stabilization + Phase 4B offline-first Pooja Vidhanam, Samagri Checklist, Festival Companion, Vratham Library, Home integration, and opt-in WorkManager reminders.  
**Constraints Preserved:** `applicationId`, `minSdk = 24`, `targetSdk = 36`, Temple Teal & Gold theme, signing configuration, AdMob debug/release separation, Supabase Phase 3/3.1 backend security, zero new cloud tables, zero exact-alarm permissions, zero ads during sacred reading/guidance/checklists/playback.

## 1. Phase 4A Stabilization Completed

- `RadioPlayerManager.kt` & `RadioPlaybackService.kt`
  - Added `performerOrSource`, `license`, `sourceUrl` metadata and HTTPS validation (including `sourceUrl` HTTPS check in `validateMetadata()`).
  - Added `AudioTrackItem.buildAuthorizedQueue(entries)` ensuring only verified, authorized HTTPS tracks are queued.
  - Added `clearSleepTimerCallbacks()` when switching between Radio and Devotional modes or stopping.
  - Preserved active playback state when rejecting invalid/non-HTTPS/unauthorized tracks or stations.
  - Cleared `pendingQueue` on mode switch, stop, and service destruction.
  - Added `hasEnded` replay from `0L` in `resumeInternal()` and remaining timer `MM:SS` tracking via `sleepTimerDurationMinutes` / `sleepTimerRemainingMs()`.
- `DevotionalModels.kt`, `DevotionalCatalog.kt`, `DevotionalReaderScreen.kt`
  - Bumped `CATALOG_VERSION` to `"1.1.0"`.
  - Added `DevotionalTextType`, `VerificationStatus`, `sourceReference`, and evidence-based nullable `verifiedDate: String?`.
  - Added Unicode NFC + zero-width character stripping in `DevotionalCatalog.normalizeForSearch()`.
  - Updated reader attribution UI and localized Telugu/English audio playback controls & accessibility descriptions.

## 2. Phase 4B Architecture & Files

### Data & Catalogs (`app/src/main/java/com/example/data/pooja/`)
- `PoojaModels.kt` — Data structures for categories (5), completeness, `SamagriItem`, `PoojaStep`, `PoojaEntry`, `GuidedPoojaSession`, `VrathamEntry` (with default bilingual wellness notes), and `FestivalCompanionMeta`.
- `PoojaCatalog.kt` — 14 offline household pooja guides (`CATALOG_VERSION = "1.0.0"`), weekday `suggestedForDate()`, Unicode search, bilingual `formatShareableChecklist()`, and `validateCatalog()`.
- `VrathamCatalog.kt` — 10 traditional observances with non-medical wellness disclaimers, linked pooja/devotional IDs, and `validateCatalog()`.
- `FestivalCompanionCatalog.kt` — 19 festival companion metadata records enriching the existing `FestivalCalendar` / `data/festivalRules.ts` engine (honestly flagging `guru_purnima`, `navaratri`, and `ratha_saptami` as `isRuleBacked = false`).

### Persistence & Notifications
- `PoojaCompanionRepository.kt` — Local versioned `SharedPreferences("shubhodaya_pooja_companion_prefs")` (`SCHEMA_VERSION = 1`) with corrupt-JSON recovery, stale ID pruning, favorites, MRU history (cap 15), custom samagri with duplicate prevention, `GuidedPoojaSession`, text size (`14sp–28sp`), reading mode, and opt-in `Phase4BReminderPreferences` (all default `false`).
- `Phase4BReminderWorker.kt` — Opt-in WorkManager job & `Phase4BReminderScheduler` (daily prayer, festival prep 2 days ahead, festival day, observances), per-date deduplication, timezone-aware initial delay, zero exact-alarm permissions.
- `LocalNotificationScheduler.kt` & `BootAndTimeChangeReceiver.kt` — Added notification IDs `1004–1007`, deep-link destinations `DEST_POOJA` / `DEST_VRATHAMS`, and boot/timezone resync.

### UI & Navigation
- `HomePoojaCompanionCard.kt` — Compact ad-free Home dashboard entry showing today's weekday pooja, one-tap resume for incomplete guided sessions, upcoming observance note, and Vrathams shortcut.
- `PoojaVidhanamScreen.kt` — Hub with search, All/Favorites/Recent tabs, 5 category chips, resume session banner, Vrathams shortcut, and opt-in daily prayer reminder toggle.
- `PoojaDetailScreen.kt` — Overview, interactive `SamagriChecklistContent` (search, check/uncheck, mark all/clear all, custom add/remove, reset, Sharesheet export), and `GuidedPoojaContent` (Prev/Next/Finish, progress bar, step completion, `14sp–28sp` font slider, reading mode, optional `FLAG_KEEP_SCREEN_ON` persisting live step index/completion and cleaned in `DisposableEffect`).
- `VrathamLibraryScreen.kt` — Expandable 10-entry cultural observance library with non-medical disclaimer banner and opt-in observance reminder toggle.
- `FestivalDetailScreen.kt` — City-aware festival details driven strictly by `FestivalCalendarItem`, Panchangam tithi, regional variations, prep/day reminder toggles, checklist, linked pooja/devotional prayers, shareable summary, and source reference.
- Wiring: `Enums.kt` (`POOJA`, `VRATHAMS`), `MainViewModel.kt`, `HomeScreen.kt`, `MoreScreen.kt`, `MoreSubScreens.kt`, and `MainActivity.kt` (interstitials suppressed when exiting `DEVOTIONAL`, `POOJA`, `VRATHAMS`, or while a guided session is active).

## 3. Defects Caught & Fixed During Verification

1. **Test-caught broken devotional ID references (29 refs):** Aligned IDs across `PoojaCatalog.kt` (16), `VrathamCatalog.kt` (4), and `FestivalCompanionCatalog.kt` (9) to the canonical IDs in `DevotionalCatalog.kt`.
2. **Optional `sourceUrl` HTTPS check:** Added HTTPS validation for non-blank `sourceUrl` in `AudioTrackItem.validateMetadata()`.
3. **Keep-screen-awake session persistence:** Updated `GuidedPoojaContent` callback so toggling `keepScreenAwake` saves live `currentIndex` and `completed` steps rather than stale initial session values.
4. **Cleanup:** Removed a stray conditional expression from `FestivalCompanionCatalog.kt` Akshaya Tritiya `linkedDevotionalIds`.

## 4. Backend Change Summary (Supabase)

**No Supabase database or Edge Function changes required for this phase.**

- **Project:** Shubhodayam (`vdumcpaxmdgjzmfxeplu`, `https://vdumcpaxmdgjzmfxeplu.supabase.co`, Mumbai, Free plan)
- **New or modified tables:** None (Phase 4B uses local on-device `SharedPreferences` only)
- **SQL migrations:** None added; existing 4 migrations preserved (`20261109000000_live_status_cache.sql`, `20261218000000_proxy_cache_and_rate_limits.sql`, `20261221000000_phase3_security_hardening_and_reports.sql`, `20261222000000_phase3_1_report_idempotency_and_maintenance.sql`)
- **RLS policies:** Unchanged (Phase 3 / 3.1 RLS policies and `service_role`-only grants preserved)
- **Edge Functions:** Unchanged (`ai-proxy`, `cricket-proxy`, `live-status`)
- **Required secrets:** None added; zero `service_role` or third-party secrets present in `app/src/`
- **Deployment status:** No deployment required for Phase 4B; remote live Supabase state was **not** modified or queried from this container
- **Verification results:** Local contract tests `node --test supabase/tests/backend_contracts.test.mjs` passed (**6/6**), confirming rate limiting, JWT verification, channel ID alignment, and RLS / `service_role` migration rules remain intact
- **Pending manual actions:** Sync updated Phase 4B files and docs to GitHub (no `.git` directory in container)

