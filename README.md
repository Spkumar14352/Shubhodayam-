# Shubhodayam (శుభోదయం)

Native Android (Kotlin, Jetpack Compose, Material 3) Telugu spiritual, Panchangam, festival, and daily lifestyle companion (`com.spk.shubhodaya`).

> **Phase 6B Release Candidate Status:** Google Play Billing (`billing-ktx:7.1.1`) for `shubhodayam_gold` (`monthly`/`yearly`), centralized Free/Gold entitlements, Supabase server-side verification/RTDN functions, plan-based AI Pandit daily quotas (`3/day` Free, `30/day` Gold), Gold AdMob suppression, and contextual UI gating are implemented and verified locally (`381` Android tests, `50` Node tests, `0` lint errors). See [`docs/phase6b/PHASE_6B_RELEASE_REPORT.md`](docs/phase6b/PHASE_6B_RELEASE_REPORT.md) for required external deployment, Play Console setup, signing, and physical device UAT steps.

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

All current and future backend work must reuse the existing **Shubhodayam** Supabase project (`vdumcpaxmdgjzmfxeplu`, Mumbai region, Free plan) and existing Edge Functions (`ai-proxy`, `cricket-proxy`, `live-status`, `delete-account`) with version-controlled backward-compatible SQL migrations under `supabase/migrations/`, RLS enabled on all application tables, zero `service_role`/provider secrets in the APK, and a Backend Change Summary in every phase report.

## Phase 6A.1 Documentation — Live TV Production Playback Stabilization

Stabilization release update (feature freeze preserved): corrected YouTube IFrame error classification for `android-youtube-player:13.1.0` (`101`/`150` only for broadcaster embed restrictions; distinct handling for `153` missing HTTP Referer, `5` HTML5 player error, `100` video unavailable, `2` invalid parameter, renderer crash, and unknown/`152`), added compliant package-based `origin` configuration and sanitized WebView diagnostics, switched restriction tracking to per-active-video-ID with automatic pruning and reliable `Retry` recreation, added bilingual (EN/TE) playback error copy, and fixed the Panchangam city timezone regression so Hyderabad always uses `Asia/Kolkata` instead of the device default timezone. Verified locally: **59 suites / 375 Android tests passed**, **44/44 Node tests passed**, **static hygiene 0 findings**, **0 lint errors / 141 warnings / 2 hints**, **36,484,369 bytes debug APK** (`caa584c4e69d9c66a2eeff2bc093dd1de70ccf2a8c030c6448f83098cf8411ff`). Physical device playback testing and GitHub sync were **not executed** in this container.

- `docs/phase6a1/LIVE_TV_STABILIZATION_REPORT.md`

## Phase 6A Documentation — Final Production Readiness & Feature Freeze

Latest verified Phase 6A state (`versionName = "1.0.0"`, proposed `versionCode = 3`, baseline `baa533faa3529585ef66ccddac98436ad14ce770`): **feature freeze enforced**, **58 suites / 367 Android tests passed**, **44/44 Node tests passed** (`ai_proxy_personalized.test.mjs` now wired in CI), **static hygiene 0 findings**, **0 lint errors / 141 warnings / 2 hints**, **34,931,067 bytes (33.31 MiB) debug APK** (`0db16d0f97c6ed822c72c8c236129d05fa4121df162d086ea52744b54b7cb3ed`, `8/8` uncompressed `.so`, 16 KB aligned). CI `release-candidate` now fails closed if signing or production AdMob secrets are missing or use test IDs. **Final Decision: NO-GO for public production** pending upload keystore signing, production AdMob IDs, `app-ads.txt`, live `ai-proxy` deployment & `SUPABASE_ANON_KEY`, Play Console `versionCode` confirmation, remote CI, and physical device UAT.

- `docs/phase6a/IMPLEMENTATION_SUMMARY.md`
- `docs/phase6a/RELEASE_BLOCKER_REGISTER.md`
- `docs/phase6a/PRODUCTION_SECURITY_AUDIT.md`
- `docs/phase6a/BACKEND_DEPLOYMENT_CHECKLIST.md`
- `docs/phase6a/ADMOB_READINESS_REPORT.md`
- `docs/phase6a/PLAY_STORE_COMPLIANCE.md`
- `docs/phase6a/DATA_SAFETY_DRAFT.md`
- `docs/phase6a/QA_TEST_REPORT.md`
- `docs/phase6a/PHYSICAL_UAT_CHECKLIST.md`
- `docs/phase6a/APK_AAB_ARTIFACT_MANIFEST.json`
- `docs/phase6a/RELEASE_GO_NO_GO.md`

## Phase 5B.3 Documentation — Personalized AI Vedic Pandit & Astrology Intelligence

Latest verified Phase 5B.3 build (`1.0.0-rc1`, `versionCode = 2`, baseline commit `958eaede9f06decd1008210dfe1ea369e75049d4`): **58 suites / 367 Android tests passed**, **44/44 Node backend & hygiene tests passed**, **static hygiene 0 findings**, **0 lint errors / 141 warnings / 2 hints**, **35,004,960 bytes (33.38 MiB) debug APK** (`0ab95c552d9141cf974d516e49f964a7303a3ca321c609599572f19b1840b8ed`). Adds partial Rashi-only compatibility & honest sampled Dasha uncertainty updates, opt-in zero-PII personalized AI Vedic Pandit modes (`5b3-astro-ctx-v1`), ephemeral session consent with preview dialog, 12 EN/TE/Roman Telugu categories, client+server personalized report redaction, and hardened `supabase/functions/ai-proxy/` source. **Live `ai-proxy` deployment, live endpoint smoke tests, git push/remote CI, and physical device screenshots are NOT executed / unavailable in container** (`GO` for internal review; `NO-GO` for public production).

- `docs/phase5b3/IMPLEMENTATION_SUMMARY.md`
- `docs/phase5b3/AI_ARCHITECTURE.md`
- `docs/phase5b3/ASTROLOGY_CONTEXT_CONTRACT.md`
- `docs/phase5b3/PRIVACY_AND_SECURITY_REPORT.md`
- `docs/phase5b3/QA_TEST_REPORT.md`
- `docs/phase5b3/BACKEND_DEPLOYMENT_GUIDE.md`
- `docs/phase5b3/KNOWN_LIMITATIONS.md`
- `docs/phase5b3/RELEASE_READINESS_REPORT.md`
- `docs/phase5b3/APK_ARTIFACT_MANIFEST.json`

## Phase 5A.1 Documentation — Connected QA, Backend Security & Production Readiness

Latest verified Phase 5A.1 baseline (`1.0.0-rc1`, `versionCode = 2`): **45 suites / 238 Android tests passed**, **9/9 backend contract tests passed**, **0 lint errors / 128 warnings / 1 hint**, **35,040,135 bytes (33.42 MiB) debug APK** (`be15c92aefd9c50b8fc350d6dcd0dec41c76aeda81390c1c9584e812268a565b`), **1 Activity (`.MainActivity`)**, **0 disallowed permissions**, **8/8 uncompressed `.so` entries**. Includes atomic cleanup-before-Auth account deletion gate and seamless Temple Sunrise splash visibility fix. Live Supabase deployment (`20261223000000_phase5a1_account_deletion.sql`, `live-status`, `delete-account`), public `SUPABASE_ANON_KEY` in AI Studio Secrets panel, live HTTP smoke tests, signed release artifacts, physical device QA/screenshots, Play Console Data Safety, and remote GitHub CI remain **Pending / Not Executed** (`NO-GO` for public production until completed).

- `docs/phase5a1/IMPLEMENTATION_REPORT.md`
- `docs/phase5a1/BACKEND_CHANGE_SUMMARY.md`
- `docs/phase5a1/DATABASE_MIGRATION_REPORT.md`
- `docs/phase5a1/SECURITY_VERIFICATION.md`
- `docs/phase5a1/ACCOUNT_DELETION_REPORT.md`
- `docs/phase5a1/CONNECTED_QA_TEST_REPORT.md`
- `docs/phase5a1/LIVE_TV_VERIFICATION.md`
- `docs/phase5a1/DEVICE_QA_CHECKLIST.md`
- `docs/phase5a1/PRIVACY_COMPLIANCE_REPORT.md`
- `docs/phase5a1/APK_ARTIFACT_MANIFEST.json`
- `docs/phase5a1/RELEASE_BLOCKER_REGISTER.md`
- `docs/phase5a1/RELEASE_GATE_REPORT.md`

## Phase 5A RC1 & Addendum Documentation (`1.0.0-rc1`, `versionCode = 2`)

Latest verified Phase 5A Addendum baseline (Live TV fix + Temple Sunrise splash): **44 suites / 226 Android tests passed**, **7/7 backend contract tests passed**, **0 lint errors / 123 warnings / 1 hint**, **33,586,192 bytes (32.03 MiB) debug APK** (`ecc0ad2f4c40...`), **1 Activity (`MainActivity`, zero duplicate splash)**, **0 disallowed permissions**, **0 hardcoded secrets**, **8/8 native `.so` entries uncompressed**. Note: `SUPABASE_ANON_KEY` is not set in the container (connected QA builds require the real publishable key via `.env` or CI Secrets with `REQUIRE_CONNECTED_BACKEND=true`). Live Supabase deployment, signed release artifacts, physical device QA, and remote GitHub CI remain **Pending / Not Executed** (`NO-GO` for public production until completed).

- `docs/phase5a/ADDENDUM_LIVE_TV_AND_SPLASH.md`
- `docs/phase5a/RC1_IMPLEMENTATION_REPORT.md`
- `docs/phase5a/RELEASE_DEFECT_REGISTER.md`
- `docs/phase5a/FEATURE_FREEZE.md`
- `docs/phase5a/RELEASE_CONFIGURATION.md`
- `docs/phase5a/SIGNING_READINESS.md`
- `docs/phase5a/ARTIFACT_MANIFEST.md`
- `docs/phase5a/DEVICE_QA_MATRIX.md`
- `docs/phase5a/BACKEND_VERIFICATION.md`
- `docs/phase5a/GOOGLE_PLAY_COMPLIANCE.md`
- `docs/phase5a/DATA_SAFETY_WORKSHEET.md`
- `docs/phase5a/PRIVACY_POLICY_REVIEW.md`
- `docs/phase5a/STORE_LISTING_EN.md`
- `docs/phase5a/STORE_LISTING_TE.md`
- `docs/phase5a/RELEASE_NOTES.md`
- `docs/phase5a/RELEASE_GATE_REPORT.md`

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
