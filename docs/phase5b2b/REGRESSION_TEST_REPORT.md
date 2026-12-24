# Regression Test Report — Phase 5B.2-B

## 1. Baseline Preservation

- **Phase 5B.2-A Android test baseline:** `279` tests (`50` suites).
- **Phase 5B.2-B Android test result:** **`286` tests (`51` suites), `0` failures, `0` errors, `0` skipped** (`+7` new tests in `Phase5B2BBirthProfileTest`).
- No existing test was removed, disabled, or weakened.

## 2. Module Regression Status

| Feature Area | Status | Evidence |
|---|---|---|
| **Astronomy Engine & Panchangam (Phase 5B.2-A)** | **PASS** | `Phase5B2AAstronomyValidationTest` (`7/7` passed); unchanged ephemeris, rise/set, Durmuhurtham, Amrit Kalam unavailable, Yoga #24 `Shukla`/`శుక్ల` |
| **AI Pandit & Gemini Proxy** | **PASS** | `ai_proxy_pandit.test.mjs` (`8/8` passed); zero birth profile data sent to AI |
| **Live TV & YouTube Status** | **PASS** | `live_status_discovery.test.mjs` (`12/12` passed); untouched |
| **Backend Contracts & Delete Account Flow** | **PASS** | `backend_contracts.test.mjs` (`9/9` passed); existing JWT/confirmation/partial-failure safeguards preserved |
| **Static Manifest & Secret Hygiene** | **PASS** | `check_static_hygiene.mjs` (`0` findings); `check_static_hygiene.test.mjs` (`7/7` passed) |
| **Family Profiles & Personal Events** | **PASS** | Existing `Phase4CFamilyProfileTest` passing; optional `linkedFamilyProfileId` is read-only and unlinked non-destructively |
| **GPS Temple Discovery & Pilgrimage Planner** | **PASS** | Existing tests passing; zero location changes or GPS permission coupling |
| **Ads & Protected Screens** | **PASS** | `MoreDestination.BIRTH_PROFILES` added to ad-protected set in `MainActivity.kt` |
