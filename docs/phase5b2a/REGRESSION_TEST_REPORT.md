# Regression Test & Verification Report — Phase 5B.2-A

## 1. Build, Unit Test & Lint Summary

Command executed: `./gradlew assembleDebug testDebugUnitTest lintDebug --no-daemon` — **BUILD SUCCESSFUL**

| Check | Result | Details |
|---|---|---|
| **Debug APK Build (`assembleDebug`)** | **PASS** | `44,881,569` bytes (`42.80 MiB`), SHA-256 `b63b753692ac41a704bbeedbbafe7cda23588c08dbd58cbf249cd87e0e4d9b9d` |
| **Unit Tests (`testDebugUnitTest`)** | **PASS** | `50` suites, `279` tests, `0` failures, `0` errors, `0` skipped |
| **Android Lint (`lintDebug`)** | **PASS** | `0` errors, `130` warnings, `1` hint |
| **Connected Preview (`compile_applet`)** | **PASS** | Build succeeded — the applet is compiled |

---

## 2. Phase 5B.2-A Validation Test Suite

**Test Class:** `app/src/test/java/com/example/astrology/Phase5B2AAstronomyValidationTest.kt` (`@RunWith(RobolectricTestRunner::class)`, `@Config(sdk = [34])`) — **7/7 PASSED**

1. `jplHorizonsGoldenFixtures_168VectorsMatchWithinTolerance` — **PASS** (24 epochs, 1900–2026, 7 bodies = 168 NASA JPL Horizons DE441 vectors):
   - `SUN`: max `0.027′ (1.6″)` at `1956_mar_21` | mean `0.009′` (tol `≤ 1.5′`)
   - `MOON`: max `0.064′ (3.8″)` at `2026_jan_01_midnight` | mean `0.032′` (tol `≤ 2.0′`)
   - `MERCURY`: max `0.132′ (7.9″)` at `2024_aug_15_merc_retro` | mean `0.036′` (tol `≤ 2.0′`)
   - `VENUS`: max `0.255′ (15.3″)` at `2026_nov_06_panchang` | mean `0.036′` (tol `≤ 2.0′`)
   - `MARS`: max `0.048′ (2.9″)` at `2025_jan_15_mars_retro` | mean `0.016′` (tol `≤ 2.0′`)
   - `JUPITER`: max `0.083′ (5.0″)` at `1943_aug_15` | mean `0.049′` (tol `≤ 2.0′`)
   - `SATURN`: max `0.170′ (10.2″)` at `2026_nov_06_panchang` | mean `0.096′` (tol `≤ 2.0′`)
2. `retrogradeStations_matchKnownAstronomicalRetrogradeEpochs` — **PASS** (Mercury Apr/Aug 2024, Saturn Sep 2024, Jupiter Dec 2024, Mars Jan 2025, Venus Mar 2025 all retrograde with negative speed; Sun & Moon always direct).
3. `jplHorizonsRiseSet_matchesRealSunriseSunsetMoonriseMoonset` — **PASS** (16 topocentric DE441 events, tol `≤ 180 s`):
   - `hyd_2026_11_06`: sunrise `30 s`, sunset `23 s`, moonrise `39 s`, moonset `3 s`
   - `hyd_2026_12_24`: sunrise `18 s`, sunset `43 s`, moonrise `24 s`, moonset `15 s`
   - `vja_2026_06_21`: sunrise `13 s`, sunset `27 s`, moonrise `49 s`, moonset `20 s`
   - `lon_2026_07_04` (BST): sunrise `10 s`, sunset `23 s`, moonrise `60 s`, moonset `40 s`
4. `j2000DeltaT_andGastSanity` — **PASS** (`JD_UT = 2451545.0`, ΔT near `63.83 s`, GAST in `[0, 24)`, `JD_TT > JD_UT`).
5. `historicalTimeZoneConverter_handlesWarTimeDstAmbiguityAndGaps` — **PASS** (1943 India War Time `+06:30`, modern IST `+05:30`, London BST/GMT, NYC DST ambiguous fall-back & explicit disambiguation, spring-forward gap, invalid zone ID, leap day `2024-02-29`).
6. `vedicFoundation_anglesAyanamsaNodesClassificationAndBoundaries` — **PASS** (angle normalization/wrap-around, Lahiri J2000.0 & 1956 check, Mean Rahu/Ketu exact `180°` opposition & retrograde motion, Rashi/Nakshatra/Pada boundaries, uncertainty detection).
7. `panchangamDefectFixes_yogaLabelDurmuhurthamAmritKalamAndMetadata` — **PASS** (Yoga #24 `Shukla`/`శుక్ల`, 60 Samvatsarams, Ugadi-anchored 2024/2025/2026 transitions, `ayanamEn` seasonal shift, Durmuhurtham distinct from Yamagandam, Amrit Kalam honestly unavailable, AI Pandit prompt context omits unavailable fields, real calendar day without moonrise returns `null` / `"—"`).

---

## 3. Static Hygiene & Backend Contract Tests

| Suite | Result |
|---|---|
| `check_static_hygiene.mjs` | **PASS** (`0` findings) |
| `check_static_hygiene.test.mjs` | **PASS** (`7/7`) |
| `ai_proxy_pandit.test.mjs` | **PASS** (`8/8`) |
| `backend_contracts.test.mjs` | **PASS** (`9/9`) |
| `live_status_discovery.test.mjs` | **PASS** (`12/12`) |

---

## 4. Existing Feature Preservation Check

No regressions introduced across preserved modules:
- **Live TV & YouTube integration** — unchanged, tests passing.
- **AI Pandit & Gemini integration (`ai-proxy`)** — proxy untouched; `PanchangPromptContext` filters unavailable markers (`"—"`, `"-"`, `"n/a"`, `"unavailable"`, `"అందుబాటులో లేదు"`) and continues omitting `durmuhurtham` and `amritKalam` as required by `Phase5A3BAiPanditRecoveryTest`.
- **GPS Temple Discovery & straight-line distance labels** — preserved from Phase 5B.1.
- **Pilgrimage Planner, Festivals, Greeting Cards, Devotional, Auth, Account Deletion & local storage** — unchanged, tests passing.
