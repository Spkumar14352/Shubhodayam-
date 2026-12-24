# Astronomy Engine Architecture (Phase 5B.2-A)

## 1. Layering & Module Boundaries

```text
app/src/main/java/com/example/astrology/
├── engine/
│   ├── EphemerisModels.kt             # EphemerisProvider interface, EphemerisBody, Snapshot, RiseSet
│   ├── AstronomyEngineProvider.kt     # MIT Astronomy Engine 2.1.19 adapter (Sun–Saturn, ΔT, GAST, velocities, rise/set)
│   └── HistoricalTimeZoneConverter.kt # Strict IANA java.time.ZoneId resolver (Valid/Ambiguous/InvalidGap/InvalidZone)
└── vedic/
    ├── VedicFoundation.kt             # Angle math, Lahiri Ayanamsa, Mean Rahu/Ketu, Rashi/Nakshatra/Pada, boundary flags
    └── TraditionalPanchangamRules.kt  # Daytime Durmuhurtham, 60 Samvatsarams, Ayanam, Rutuvu, Unavailable markers
```

Existing `app/src/main/java/com/example/data/AstronomyEngine.kt` now delegates all solar/lunar longitude, Julian Day, Ayanamsa, and rise/set math to `AstronomyEngineProvider` + `LahiriAyanamsaCalculator` + `HistoricalTimeZoneConverter` while keeping backward-compatible method signatures (`KOLKATA_ZONE` default parameter) for `LunarCalendar`, `FestivalCalculator`, `Muhurtham`, `WidgetUpdater`, and `RahuKalamReminderWorker`.

## 2. Coordinate Frame & Time Scales
- **Time Scales:**
  - `JD_UT = 2440587.5 + epochMillis / 86_400_000.0`
  - `deltaTSeconds = (time.tt - time.ut) * 86_400.0` (derived from public `Time` fields because `deltaT(ut)` is `internal` in `astronomy:2.1.19`).
  - `JD_TT = 2451545.0 + time.tt`
  - `GAST = siderealTime(time)` in `[0, 24)` hours.
- **Coordinate Reference Frame:**
  - Sun: `sunPosition(time).elon` (apparent geocentric ecliptic longitude, true equinox of date).
  - Moon: `eclipticGeoMoon(time).lon` (geocentric ecliptic longitude, true equinox of date).
  - Mercury–Saturn: `geoVector(body, time, Aberration.Corrected)` rotated into true ecliptic of date via `rotationEqjEct(time).rotate(vec)`.
- **Angular Velocity & Retrograde:**
  - Central finite difference over `±30 minutes` (`1/24 day`), unwrapped via `VedicAngleMath.signedDeltaDegrees`.
  - `isRetrograde = body.supportsRetrograde && speedDegPerDay < 0.0` (always `false` for Sun and Moon).
- **Topocentric Rise/Set:**
  - `searchRiseSet(body, Observer(lat, lon, 0.0), direction, dayStartUtc, windowDays + 0.05)` strictly filtered to `[dayStartUtc, nextDayStartUtc)`.
  - Missing events (e.g., ~1 day/lunar month with no moonrise or moonset, or polar latitudes) genuinely return `null` and format as `"—"`.

## 3. Vedic Foundation Conventions (Phase 5B.2-A Scope)
- **Ayanamsa (Default):** Mean **Lahiri (Chitrapaksha)** anchored at J2000.0 TT = `23° 51′ 25.532″` (`23.8570922°`) with IAU 1976 general precession polynomial in `T = (JD_TT - 2451545.0) / 36525.0`. Omits short-period nutation terms (`~±17″` max periodic difference vs true ayanamsa).
- **Lunar Nodes (Default):** Mean ascending node **Rahu** via Meeus Ch. 47 (`125.04452 - 1934.136261*T + 0.0020708*T^2 + T^3/450000`); **Ketu** = `normalize360(Rahu + 180.0)`.
- **Classification:** 12 Rashis (`30°`), 27 Nakshatras (`13°20′`), 4 Padas per Nakshatra (`3°20′`).
- **Boundary Uncertainty:** Flags any longitude within `0.1°` (`6′`, configurable) of a Rashi, Nakshatra, or Pada cusp.

## 4. Intentionally Deferred (Not Implemented in Phase 5B.2-A)
- Ascendant / Lagna and 12 Bhavas (house systems).
- D1 Rashi & D9 Navamsa chart calculation and UI.
- Vimshottari Dasha / Antardasha / Pratyantardasha.
- Ashta-Koota compatibility scoring.
- Birth profile storage & UI.
- AI Kundali interpretations (`ai-proxy` unchanged).
