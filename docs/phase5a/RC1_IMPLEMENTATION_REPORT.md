# Shubhodayam — Phase 5A RC1 Implementation Report

**Version:** `1.0.0-rc1` (`versionCode = 2`)  
**Application ID:** `com.spk.shubhodaya`  
**Repository:** `Spkumar14352/Shubhodayam-`  
**Accepted Baseline:** `24480b3dc2584425e28bb7c040c80336b99d59de` (Phase 4E)  
**Scope Status:** **Feature Freeze Active** — Defect closure, compliance readiness, CI hardening, and RC1 documentation only. Phase 5B and Google Play publishing have **not** been started.

---

## 1. Executive Summary

Phase 5A closes all seven release-critical defects identified in the RC1 readiness review (`REL-001` through `REL-007`), adds 13 targeted automated regression tests across 5 new test suites, hardens the GitHub Actions CI pipeline with secret/permission checks and a secret-gated manual-review RC build job, verifies ELF 16 KB alignment across bundled native `.so` libraries, and produces the complete 15-document Google Play readiness package.

**Production Sign-Off Decision:** **NO-GO (Conditional RC1 Ready for Internal/Closed Testing)** — Automated code-level checks pass cleanly, but signed release artifacts (`AAB`/`APK`), physical-device QA, live Supabase smoke tests, hosted privacy policy/support URLs, and Google Play Console disclosures remain **Pending / Not Executed**.

---

## 2. Verification Metrics (RC1 vs Phase 4E Baseline)

| Check | Phase 4E Baseline | Phase 5A RC1 | Status |
|---|---|---|---|
| Android unit/Robolectric tests | 196 tests / 37 suites | **209 tests / 42 suites** | PASS (0 failures, 0 errors, 0 skipped) |
| Backend contract tests | 6 / 6 | **6 / 6** | PASS |
| Android Lint (`lintDebug`) | 0 errors / 123 warnings / 1 hint | **0 errors / 120 warnings / 1 hint** | PASS |
| Debug APK build | 33.03 MiB | **33,179,333 bytes (31.64 MiB)** | PASS (`SHA-256: 3b90bfd1...`) |
| Disallowed manifest permissions | 0 | **0** | PASS |
| Hardcoded secrets in APK/source | 0 | **0** | PASS |
| Native `.so` 16 KB ELF alignment | Not checked | **All 8 `.so` entries `0x4000` (16 KB) & uncompressed** | PASS (static check; device runtime pending) |
| Signed Release AAB/APK | Not Executed | **Not Executed (missing upload keystore)** | BLOCKED |
| Physical Device QA | Not Executed | **Not Executed (no device/ADB in container)** | PENDING |
| Live Supabase Verification | Not Executed | **Not Executed (no live credentials)** | PENDING |
| Remote GitHub CI Run | Passed on baseline | **Pending push to `Spkumar14352/Shubhodayam-`** | PENDING |

---

## 3. Key Code Changes

1. **Unified WorkManager Lifecycle & Festival Ledger (`ReminderScheduleCoordinator.kt`)**
   - Eliminated self-cancellation in all five daily workers (`DailyMorningReminderWorker`, `RahuKalamReminderWorker`, `FestivalReminderWorker`, `Phase4BReminderWorker`, `Phase4CReminderWorker`) using `ExistingWorkPolicy.APPEND_OR_REPLACE`.
   - Added monotonic `schedule_generation` guards so cancelled or superseded workers cannot resurrect deleted schedules.
   - Allowed legacy uninitialized workers (`workerGen < 0L` when `currentGeneration == 0L`) to migrate seamlessly while strictly rejecting cancelled/stale generations.
   - Implemented synchronized cross-worker festival delivery ledger keyed by `fest_occ|${festivalBaseId}|${occurrenceDate}|offset_${advanceOffsetDays}` with in-flight claim tracking, release on notification failure, and 14-day pruning.
2. **Per-Event Reminder Time Slots (`Phase4CModels.kt`, `FamilyAndEventsRepository.kt`, `PersonalEventsScreen.kt`, `ReminderCenterScreen.kt`, `Phase4CReminderWorker.kt`)**
   - Added optional backward-compatible `reminderTime: String? = null` (`HH:mm`) with fallback to global Reminder Center time (`08:00` default).
   - Scheduled distinct WorkManager unique slots (`slotUniqueWorkName(slot)`) and automatically cancelled obsolete slots.
   - Fixed UI form closing brace bug in `PersonalEventsScreen.kt`.
3. **Astronomical Rule Accuracy (`data/festivalRules.ts`, `FestivalCompanionCatalog.kt`, `Phase4CCalendarTest.kt`)**
   - Replaced fixed `+7`/`+8` offsets from Navaratri start with explicit `Ashwayuja Shukla 8` (`durgashtami`, `kala: "sunrise"`) and `Ashwayuja Shukla 9` (`mahanavami`, `kala: "aparahna"`) lunar rules.
   - Verified Hyderabad IST dates for 2025, 2026, and 2027 against published Drik Panchang references (note: 2027 Navaratri/Durgashtami/Mahanavami/Dasara match the engine's exact outputs: `2027-09-30`, `10-07`, `10-08`, `10-09`; 2026 Durgashtami matches `2026-10-19`).
4. **Honest Temple Provenance & Directions Caution (`TempleModels.kt`, `TempleCatalog.kt`, `TempleDetailScreen.kt`)**
   - Removed unsupported default `uncertaintyMeters = 1500` across all 24 temples (now `null`).
   - Updated `coordinateSource` to clearly state approximate locality reference (not field-surveyed entrance pin).
   - Added a bilingual caution `AlertDialog` before launching external map directions when `needsLocationCaution()` is true.
5. **RC1 Build Config & CI Hardening (`app/build.gradle.kts`, `app/proguard-rules.pro`, `.env.example`, `.github/workflows/android.yml`)**
   - Bumped `versionCode = 2` and `versionName = "1.0.0-rc1"` without altering `signingConfigs` or `signingConfig` assignments.
   - Added `PRIVACY_POLICY_URL` and `SUPPORT_EMAIL` `BuildConfig` fields (blank placeholders in `.env.example`).
   - Preserved `isMinifyEnabled = false` honestly until post-QA device validation, while preparing curated R8 keep rules in `app/proguard-rules.pro`.
   - Upgraded `.github/workflows/android.yml` with manifest permission check, secret hygiene check (excluding server-side `Deno.env.get`), APK SHA-256 recording, dependency graph snapshot, and secret-gated `release-candidate` job (never auto-publishes).

---

## 4. Supabase Backend Impact

- **Project Reused:** `Shubhodayam` (`vdumcpaxmdgjzmfxeplu`, Mumbai region, Free plan).
- **Schema / Migration Changes:** **None** (existing 4 migrations preserved).
- **Edge Function Changes:** **None** (`ai-proxy`, `cricket-proxy`, `live-status` preserved).
- **Live Verification:** Not executed in this container; see `BACKEND_VERIFICATION.md`.
