# Pending Verification & Known Limitations — Phase 5B.2-B

## 1. On-Device / Emulator Checks Pending

This cloud environment does not expose ADB or an interactive Android emulator for manual QA screenshots. The following checks remain **pending manual verification on a physical device or emulator**:
- Fresh installation & upgrade install from the previous Phase 5B.2-A APK.
- End-to-end UI walkthrough of profile creation, editing, active switching, search, delete confirmation, and Clear All.
- App process kill & restart verifying real hardware Android Keystore AES-256-GCM decryption.
- Offline airplane-mode birthplace search & profile creation.
- Visual inspection of Telugu and English modes across Light and Dark themes on small-screen layouts (`~320–360 dp` width) and tablets.
- Runtime compatibility spot-check across API 24 through API 36.
- Actual screenshots (not available in this environment).
- Robolectric SDK 36 test execution (SDK 36 instrumented JAR is not cached offline in this container; test suite runs cleanly with `@Config(sdk = [34])`, matching existing Phase 5 tests).

## 2. Known Domain & Data Limitations

- **Birthplace Coverage:** Catalog contains **47 verified AP, Telangana & major Indian city/town centroids** (`~2–5 km` accuracy). Village-level coverage is not included; users enter unlisted places manually.
- **Pre-1906 Indian Birth Dates:** Flagged as `HistoricalVerificationRequired` pending independent verification against regional historical local mean time tables (Madras/Bombay/Calcutta time).
- **Manual Entry Verification:** User-entered coordinates are syntax/range-validated only and marked `MANUAL_USER_ENTRY` (unverified).
- **GitHub Sync & CI:** This workspace is not a `.git` repository, so no remote push, commit SHA, or GitHub Actions CI run could be verified locally.

## 3. Deferred Scope (Phase 5B.2-C and Later)

- Ascendant (**Lagna**), **Bhava** cusps, and **D1 / D9** Janma Kundali charts.
- **Vimshottari Dasha / Antardasha** timelines.
- **Ashta-Koota** marriage compatibility scoring.
- AI Kundali interpretations & personalized PDF reports.
- Subscription/entitlement billing and any cloud backup/sync.
