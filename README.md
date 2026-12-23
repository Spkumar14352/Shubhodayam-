# Shubhodayam (శుభోదయం)

Native Android (Kotlin, Jetpack Compose, Material 3) Telugu spiritual, Panchangam, festival, and daily lifestyle companion (`com.spk.shubhodaya`).

## Key Features

- **Daily Panchangam & Muhurthams:** Tithi, Nakshatram, Yogam, Karanam, sunrise/sunset, Rahu Kalam, Yamagandam, Gulika Kalam, and location-aware calculations across Indian and international cities.
- **Festival Calendar & Companion (Phase 4B):** Rolling 14-month lunar calendar powered by `FestivalCalendar` / `data/festivalRules.ts`, enriched with regional variations, preparation checklists, linked poojas and prayers, favorites, and shareable summaries.
- **Pooja Vidhanam & Guided Mode (Phase 4B):** 14 offline household pooja guides across 5 categories, interactive **Samagri Checklist** (required/optional, custom items with duplicate protection, search, reset, Sharesheet export), and step-by-step **Guided Pooja Mode** (resume incomplete session, adjustable `14sp–28sp` font size, reading mode, optional `FLAG_KEEP_SCREEN_ON`, zero ads).
- **Vrathams & Cultural Observances (Phase 4B):** 10 traditional observances presented strictly as cultural and spiritual information with explicit non-medical wellness disclaimers.
- **Devotional Library & Audio (Phase 4A):** 23 offline bilingual entries across 8 categories and 10 deities with Unicode NFC Telugu/English search, favorites, history, daily devotional card, and shared Media3 audio playback infrastructure.
- **Temple Directory, GIS Discovery & Pilgrimage Planner (Phase 4D):** 24 curated offline bilingual temples across Andhra Pradesh (12) and Telangana (12) with Haversine straight-line distance & bearing from any reference city (zero GPS permissions), NFC search & multi-filter chips, official `https://` portal links, zero-permission `geo:`/Maps directions, local favorites/visited/notes, multi-stop Pilgrimage Planner with straight-line route optimization & bilingual share export, and ad-free Home dashboard integration.
- **Advanced Telugu Calendar, Family Profiles & Reminder Center (Phase 4C):** 4-view rotation-safe calendar (`Daily`, `Monthly`, `Yearly`, `Agenda`) backed by `CalendarPanchangCache` and 19/19 rule-backed festivals (`guru_purnima`, `navaratri` + offsets, `ratha_saptami`); local-only `More → My Family` profiles & recurring personal events (with leap-day & short-month clamping); `More → Reminders` with OS status checks, festival subscriptions, privacy-safe widget opt-in (default `false`), and bounded delivery history; customizable Home dashboard layout; zero exact-alarm permissions.
- **Opt-In Local Reminders:** WorkManager-based notifications (daily prayer, festival preparation 2 days ahead, festival day, observances, personal events, subscribed festivals) deduplicated only after confirmed OS delivery, with zero exact-alarm permissions.
- **Live TV, Telugu Radio, News, Cricket, Horoscope & AI Vedic Pandit:** Existing Phase 1–3.1 features backed by Supabase Edge Functions (`ai-proxy`, `cricket-proxy`, `live-status`) with offline fallbacks, RLS policies, and JWT verification.
- **Utilities & Cultural Tools:** Telugu Baby Names, Grahanam (Eclipses), Shubhalekha Invitation Maker, Greetings & Cards, Numerology, and Calculators.

## Tech Stack & Configuration

- **Application ID:** `com.spk.shubhodaya`
- **SDK:** `minSdk = 24`, `targetSdk = 36`, `compileSdk = 36.1`
- **UI:** Jetpack Compose, Material Design 3, Temple Teal & Gold theme, Telugu (`te`) & English (`en`)
- **Background & Media:** WorkManager, Media3 ExoPlayer, SharedPreferences (versioned local-only Phase 4A–4D storage; excluded from cloud backup via `backup_rules.xml` allowlist)
- **Backend:** Supabase (`vdumcpaxmdgjzmfxeplu`, Mumbai region, RLS + JWT Edge Functions)
- **Ads:** Google AdMob (official test IDs strictly enforced in debug builds; ads suppressed during active devotional reading, pooja guidance, checklists, family/reminders/temples/planner screens, and audio playback)

## Verification Commands

```bash
./gradlew :app:assembleDebug --no-daemon
./gradlew :app:testDebugUnitTest --no-daemon
./gradlew :app:lintDebug --no-daemon
node --test supabase/tests/backend_contracts.test.mjs
```

## Backend Guidelines (Supabase)

All current and future backend work must reuse the existing **Shubhodayam** Supabase project (`vdumcpaxmdgjzmfxeplu`, Mumbai region, Free plan) and existing Edge Functions (`ai-proxy`, `cricket-proxy`, `live-status`) with version-controlled backward-compatible SQL migrations under `supabase/migrations/`, RLS enabled on all application tables, zero `service_role`/provider secrets in the APK, and a Backend Change Summary in every phase report.

## Phase 4E Documentation (Release Stabilization & QA)

Latest verified Phase 4E baseline: **37 suites / 196 Android tests passed**, **6/6 backend contract tests passed**, **0 lint errors / 123 warnings / 1 hint**, **33.03 MiB debug APK** (`0fec0a909798...`), **0 banned permissions**, **0 secrets**. Live Supabase checks, physical device QA, and remote GitHub CI remain **Not Executed / Pending**.

- `docs/phase4e/IMPLEMENTATION_REPORT.md`
- `docs/phase4e/MASTER_DEFECT_REGISTER.md`
- `docs/phase4e/FUNCTIONAL_TEST_MATRIX.md`
- `docs/phase4e/QA_TEST_REPORT.md`
- `docs/phase4e/SECURITY_AUDIT.md`
- `docs/phase4e/PERFORMANCE_REPORT.md`
- `docs/phase4e/GIS_DATA_QUALITY_REPORT.md`
- `docs/phase4e/CONTENT_VERIFICATION_REPORT.md`
- `docs/phase4e/BACKEND_CHANGE_SUMMARY.md`
- `docs/phase4e/DEVICE_QA_CHECKLIST.md`
- `docs/phase4e/RELEASE_READINESS_REPORT.md`
- `docs/phase4e/KNOWN_LIMITATIONS.md`

## Phase 4D Documentation

- `docs/phase4d/IMPLEMENTATION_REPORT.md`
- `docs/phase4d/QA_TEST_REPORT.md`
- `docs/phase4d/GIS_ARCHITECTURE.md`
- `docs/phase4d/TEMPLE_DATA_QUALITY.md`
- `docs/phase4d/SOURCE_VERIFICATION.md`
- `docs/phase4d/KNOWN_LIMITATIONS.md`
- `docs/phase4d/BACKEND_CHANGE_SUMMARY.md`

## Phase 4C Documentation

- `docs/phase4c/IMPLEMENTATION_REPORT.md`
- `docs/phase4c/QA_TEST_REPORT.md`
- `docs/phase4c/CALENDAR_RULE_VERIFICATION.md`
- `docs/phase4c/DATA_STORAGE_AND_PRIVACY.md`
- `docs/phase4c/KNOWN_LIMITATIONS.md`
- `docs/phase4c/BACKEND_CHANGE_SUMMARY.md`

## Phase 4B Documentation

- `docs/phase4b/IMPLEMENTATION_REPORT.md`
- `docs/phase4b/QA_TEST_REPORT.md`
- `docs/phase4b/CONTENT_SOURCE_REGISTER.md`
- `docs/phase4b/KNOWN_LIMITATIONS.md`
