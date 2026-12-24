# Historical Time Zone Validation Report — Phase 5B.2-A

## 1. Objective

Replace fixed UTC offset assumptions (notably hardcoded `-5:30` / IST arithmetic) with validated IANA time zone resolution suitable for Indian historical offsets, international locations, DST transitions, leap years, and UTC date boundaries—without silently guessing ambiguous or non-existent local wall-clock times.

---

## 2. Implementation Overview

- **Class:** `com.example.astrology.engine.HistoricalTimeZoneConverter` (`app/src/main/java/com/example/astrology/engine/HistoricalTimeZoneConverter.kt`)
- **Result Model:** `sealed interface LocalTimeResolution` with four explicit outcomes:
  - `Valid(zonedDateTime, utcInstant, offsetSeconds, isDaylightSaving)`
  - `Ambiguous(zoneId, localDateTime, earlierOffset, laterOffset, reason)`
  - `InvalidGap(zoneId, localDateTime, offsetBefore, offsetAfter, reason)`
  - `InvalidZone(zoneId, reason)`
- **Backing Database:** `java.time.ZoneId` / `ZoneRules` via core library desugaring (`desugar_jdk_libs:2.1.5`), ensuring full IANA TZDB support down to Android `minSdk = 24`.
- **No Silent Guessing Policy:**
  - During DST **fall-back** (`validOffsets.size > 1`), `resolve()` returns `LocalTimeResolution.Ambiguous` unless the caller explicitly provides a valid `explicitOffset`.
  - During DST **spring-forward** (`validOffsets.size == 0`), `resolve()` returns `LocalTimeResolution.InvalidGap` rather than shifting the time implicitly.
  - Unrecognized IANA IDs return `LocalTimeResolution.InvalidZone`.
  - `requireInstant()` throws explicitly on `Ambiguous`, `InvalidGap`, or `InvalidZone`.

---

## 3. Verified Test Cases

Validated in `Phase5B2AAstronomyValidationTest.historicalTimeZoneConverter_handlesWarTimeDstAmbiguityAndGaps()` (`@RunWith(RobolectricTestRunner::class)`, `@Config(sdk = [34])`):

| Scenario | Zone ID | Local Input | Explicit Offset | Expected Result | Status |
|---|---|---|---|---|---|
| Historical India War Time (1942–1945) | `Asia/Kolkata` | `1943-08-15T12:00` | None | `Valid`, `+06:30` (`23,400 s`) | PASS |
| Modern Indian Standard Time | `Asia/Kolkata` | `2026-11-06T06:00` | None | `Valid`, `+05:30` (`19,800 s`) | PASS |
| International Summer DST (BST) | `Europe/London` | `2026-07-04T12:00` | None | `Valid`, `isDaylightSaving = true`, `+01:00` (`3,600 s`) | PASS |
| International Winter Standard Time (GMT) | `Europe/London` | `2026-01-15T12:00` | None | `Valid`, `isDaylightSaving = false`, `+00:00` (`0 s`) | PASS |
| Ambiguous DST Fall-Back (no offset) | `America/New_York` | `2024-11-03T01:30` | None | `Ambiguous` (never guessed) | PASS |
| Ambiguous DST Fall-Back (disambiguated) | `America/New_York` | `2024-11-03T01:30` | `-05:00` | `Valid`, `-05:00` (`-18,000 s`) | PASS |
| Invalid DST Spring-Forward Gap | `America/New_York` | `2024-03-10T02:30` | None | `InvalidGap` | PASS |
| Invalid IANA Zone ID | `Mars/Olympus_Mons` | `2026-01-01T12:00` | None | `InvalidZone` | PASS |
| Leap Day & UTC Date Boundary | `Asia/Kolkata` | `2024-02-29T23:30` | None | `Valid`, `2024-02-29T18:00:00Z` | PASS |

Additional DST-aware rise/set verification:
- `lon_2026_07_04` (`Europe/London`, BST `+01:00`) in `jplHorizonsRiseSet_matchesRealSunriseSunsetMoonriseMoonset()` matched NASA JPL Horizons DE441 topocentric events within `10 s` (sunrise), `23 s` (sunset), `60 s` (moonrise), and `40 s` (moonset).

---

## 4. Integration Into Panchangam Calculations

- `AstronomyEngine.getCelestialPositions(...)` accepts an optional `zoneId: ZoneId = KOLKATA_ZONE`.
- `PanchangProvider.getPanchangForDate(...)` accepts an optional `zoneId: ZoneId = ASIA_KOLKATA`.
- `AstronomyEngine.findTithiEndTime(...)` and `findNakshatraEndTime(...)` now step strictly in **UTC `Instant`** rather than local wall-clock time, preventing DST gaps or ambiguities from crashing or distorting searches in international time zones.
- `HistoricalTimeZoneConverter.startOfDayUtc(date, zoneId)` anchors local calendar day boundaries for topocentric rise/set searches in `AstronomyEngineProvider.computeRiseSet(...)`.

---

## 5. Known Limitations

- Pre-1906 regional Indian local mean times (e.g., Madras Time / Bombay Time) follow whatever historical entries are compiled into the Android/desugar IANA TZDB version on the host device.
- Birth profile UI capture (prompting the user to pick earlier vs. later offset on `Ambiguous` or fix `InvalidGap`) is deferred to a later Phase 5B.2-B+ sub-phase.
- `desugar_jdk_libs` TZDB updates track JDK library updates rather than live dynamic OS downloads.
