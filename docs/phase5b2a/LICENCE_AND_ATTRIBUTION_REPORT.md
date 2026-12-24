# Licence and Attribution Report — Phase 5B.2-A

## 1. Summary

Phase 5B.2-A uses an **offline-first, MIT-licensed** astronomical engine and **public-domain** NASA JPL Horizons test reference fixtures. No commercial licences were purchased, no copyleft (GPL/AGPL) dependencies were added, and no paid astrology or routing APIs were introduced.

---

## 2. Production Runtime Dependency

| Component | Coordinate / Source | Licence | Commercial Use | Fee | Distribution |
|---|---|---|---|---|---|
| **Astronomy Engine** | `io.github.cosinekitty:astronomy:2.1.19` | **MIT License** | Permitted (commercial & closed-source allowed with copyright/licence notice) | $0 | Bundled in app (`210 KB` JAR) |
| **Java Time / IANA TZDB** | `com.android.tools:desugar_jdk_libs:2.1.5` | **GPLv2 with Classpath Exception** | Permitted for standard linking | $0 | Existing project dependency |

### Verbatim MIT Attribution Added in App

The verbatim **MIT License** text for **Astronomy Engine** (`Copyright (c) 2019-2025 Don Cross <cosinekitty@gmail.com>`), retrieved directly from the official `cosinekitty/astronomy` repository `LICENSE` file, has been added to the **Open Source Notices** section inside the app's **About** dialog:

- **File:** `app/src/main/java/com/example/screens/MoreSubScreens.kt` (around line 2394)
- **Displayed Attribution:** `Astronomy Engine (io.github.cosinekitty:astronomy:2.1.19)` with full copyright line, permission notice, and warranty disclaimer.

---

## 3. Test & Validation Fixtures (Non-Runtime)

| Asset | Location | Source | Licence / Status | Bundled in APK? |
|---|---|---|---|---|
| Golden ephemeris vectors (24 epochs × 7 bodies = 168 vectors) | `app/src/test/resources/astrology/jpl_horizons_golden_fixtures.json` | NASA JPL Horizons DE441 (`CENTER='500@399'`, `QUANTITIES='31'`) | Public Domain (U.S. Government work; NASA JPL) | **No** (`src/test` only) |
| Topocentric rise/set fixtures (4 cases × 4 events = 16 events) | `app/src/test/resources/astrology/jpl_horizons_rise_set_fixtures.json` | NASA JPL Horizons DE441 | Public Domain (U.S. Government work; NASA JPL) | **No** (`src/test` only) |
| Reproducible fixture fetcher | `tools/fetch_jpl_horizons_fixtures.py` | Project tooling (zero personal data) | Repository source | **No** |

---

## 4. Explicitly Rejected / Excluded Dependencies

| Candidate | Reason Excluded |
|---|---|
| **Swiss Ephemeris** (AGPL / Commercial licence `CHF 700`) | Excluded per approved Phase 5B.1 / 5B.2-A direction; no licence purchased, zero AGPL obligation introduced. |
| **Paid Astrology APIs** | Excluded; all Phase 5B.2-A calculations execute offline on-device. |
| **Google Routes API / Paid Map Routing** | Postponed; no routing proxy or paid map service added. |

---

## 5. Compliance Check

- Required MIT copyright and permission notice is preserved in user-accessible Open Source Notices (`MoreSubScreens.kt`).
- No GPL/AGPL code introduced into the codebase or APK.
- No personal user data is stored in test fixtures or tooling scripts.
