# Shubhodayam — Phase 4C Implementation Report

## Overview

Phase 4C delivers **Advanced Telugu Calendar, Family Profiles, Personalization & Smart Reminder Management** on top of the existing Shubhodayam Android app (`com.spk.shubhodaya`, `minSdk = 24`, `targetSdk = 36`, `compileSdk = 36.1`). All existing Phase 1–4B features, Temple Teal & Gold Material 3 styling, bilingual Telugu/English UI, signing configs, and AdMob test/prod separation are preserved.

## Summary of Implemented Features

### 1. Festival Rule Stabilization (19/19 Rule-Backed)
- Added three verified lunar festival rules to `data/festivalRules.ts`:
  - `guru_purnima` — Ashadha Shukla Purnima (`tithi: 15`, `kala: "sunrise"`)
  - `navaratri` — Ashwayuja Shukla Pratipada (`tithi: 1`, `kala: "sunrise"`) with offsets `durgashtami` (`+7` days) and `mahanavami` (`+8` days)
  - `ratha_saptami` — Magha Shukla Saptami (`tithi: 7`, `kala: "sunrise"`)
- Updated `FestivalCompanionCatalog.kt` so all **19/19** festival entries have `isRuleBacked = true` with updated `sourceReference` metadata.

### 2. Advanced Telugu Calendar Views
- Upgraded `PanchangScreen.kt` to a 4-segment rotation-safe toggle (`rememberSaveable`): **Daily**, **Monthly**, **Yearly**, and **Agenda**.
- Created `CalendarViews.kt`:
  - **Monthly View:** Telugu lunar month subtitle, Purnima/Amavasya/Festival/Observance/Personal Event dots, Prev/Next month, Today jump, Month/Year picker, background cached loading via `CalendarPanchangCache`.
  - **Yearly View:** 12-month overview grid with festival and personal event counts; tap any month to open Monthly View.
  - **Agenda View:** 120-day chronological list with filter chips and empty states.
  - **Date Detail Panel:** Tithi/nakshatra, sunrise/sunset, Rahu Kalam/Yamagandam/Gulika, city + timezone label, cross-midnight AM end-time note, transparent note that Varjyam is not calculated by the current astronomy engine, linked festivals, personal events, `+ Add Event`, and `Open Full Daily`.
- Added thread-safe bounded LRU `CalendarPanchangCache` (`maxEntries = 400`) keyed by `cityId|date|zoneId|calcVersion`, invalidated on city change.

### 3. Local-Only Family Profiles & Personal Events
- Created `Phase4CModels.kt` (`FamilyProfile`, `RelationshipPreset`, `EventCategory` × 7, `RecurrenceType` × 3, `PersonalEvent`, `EventRecurrencePolicy`, `NotificationDeliveryStatus`, `ReminderExecutionRecord`, `HomeSectionId` × 10, `HomeDashboardConfig`, `CalendarPanchangCache`).
- Created `FamilyAndEventsRepository.kt` with strict local-only persistence (`shubhodaya_family_profiles_prefs`, `shubhodaya_personal_events_prefs`):
  - Optional birth date/time/city; manual Rasi & Nakshatra selectors explicitly labeled manual.
  - Duplicate-ID and corrupt-JSON resilience; deleting a profile unlinks linked events instead of deleting them.
  - Non-destructive, idempotent `importFromNumerology()` and `clearAllLocalData()`.
- Created `FamilyProfilesScreen.kt` (`More → My Family`) and `PersonalEventsScreen.kt` (editor dialog with HH:mm validation, recurrence disclosure for leap-day/short-month clamping, advance offsets `0/1/2/3/7` days, and local-only privacy banner).

### 4. Smart Reminder Center & Notification Delivery Integrity
- Created `ReminderCenterRepository.kt` (`shubhodaya_reminder_center_prefs`):
  - Individual festival subscriptions (19 entries from `FestivalCompanionCatalog`).
  - `showUpcomingEventOnWidget` privacy toggle defaulting to `false`.
  - Bounded delivery history log (`MAX_HISTORY = 30`).
- Created `Phase4CReminderWorker.kt` & `Phase4CReminderScheduler` (unique work `"shubhodaya_phase4c_personal_reminders"`):
  - Evaluates enabled personal events (with `advanceOffsetDays` and linked profile `remindersEnabled`) and individually subscribed festivals.
  - Deduplicates per occurrence date, prunes dedup keys older than 7 days, avoids duplicating legacy `FestivalReminderWorker` alerts.
  - Uses zero exact-alarm permissions.
- Upgraded `LocalNotificationScheduler.kt`, `DailyMorningReminderWorker.kt`, `RahuKalamReminderWorker.kt`, `FestivalReminderWorker.kt`, `Phase4BReminderWorker.kt`, and `BootAndTimeChangeReceiver.kt`:
  - Dedup keys are written only when `safeNotify()` returns `true` (`posted == true`).
  - Records `POSTED` / `SKIPPED_PERMISSION` outcomes honestly in `ReminderCenterRepository`.
  - `FestivalReminderScheduler` and `Phase4BReminderScheduler` signatures include `cityId` and `zone.id`.
- Created `ReminderCenterScreen.kt` (`More → Reminders`) with OS notification status banner, API-guarded shortcut to system notification settings (`ACTION_APP_NOTIFICATION_SETTINGS` on API 26+, `ACTION_APPLICATION_DETAILS_SETTINGS` on API 24–25), battery-delay transparency note, all reminder toggles, test notification triggers, individual festival subscriptions, upcoming preview, and delivery history log.

### 5. Home Dashboard Customization & Widget Privacy
- Created `HomeDashboardRepository.kt` (`shubhodaya_dashboard_prefs`), `CustomizeHomeDialog.kt`, and `HomePersonalEventsCard.kt`.
- Updated `HomeScreen.kt` to render optional sections dynamically via `homeDashboardConfig.visibleSections()` while keeping Hero, Banners, and Today's Panchangam pinned.
- Updated `widget_panchang.xml`, `WidgetUpdater.kt`, and `PanchangWidgetProvider.kt`:
  - Preserved exact-day `"festival"` JSON contract and added separate `"upcomingFestival"` fallback for widget display.
  - Added `"maasam"` subtitle and privacy-gated `widget_personal_event` (`visibility="gone"` unless `showUpcomingEventOnWidget == true`).

### 6. AdMob Safety & Navigation Wiring
- Updated `Enums.kt` (`MoreDestination.MY_FAMILY`, `MoreDestination.REMINDERS`), `MoreScreen.kt`, `MainViewModel.kt`, and `MainActivity.kt`.
- Interstitial ads remain suppressed on `DEVOTIONAL`, `POOJA`, `VRATHAMS`, `MY_FAMILY`, `REMINDERS`, active guided pooja sessions, and active audio playback.

## Backend Change Summary

No Supabase database or Edge Function changes required for this phase.
