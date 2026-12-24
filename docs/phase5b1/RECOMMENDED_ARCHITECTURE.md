# Recommended Vedic Astrology Architecture (Phase 5B.1)

**Design Principle:** Strict separation of **deterministic astronomy**, **Vedic calculation rules**, **local birth profile storage**, and **optional AI interpretation** — zero paid APIs, 100% offline chart computation, privacy-first.

## 1. High-Level Component Diagram

```text
┌─────────────────────────────────────────────────────────────────────────┐
│                    Presentation Layer (Jetpack Compose)                 │
│  Birth Profile Picker · D1/D9 Chart View · Dasha List · Match Summary   │
│  (Strict separation: Birthplace != Current GPS Location)                │
└───────────────────────────────┬─────────────────────────────────────────┘
                                │ StateFlow<AstrologyUiState>
┌───────────────────────────────▼─────────────────────────────────────────┐
│                Local-Only Birth Profile Repository                      │
│  (Encrypted/Allowlisted local store — NO cloud sync in Phase 5B.2)      │
│  Links optionally to existing FamilyProfile via profileId               │
└───────────────────────────────┬─────────────────────────────────────────┘
                                │ BirthProfile (UTC Instant + Lat/Lon)
┌───────────────────────────────▼─────────────────────────────────────────┐
│          Layer A: Deterministic Astronomical Adapter (Pure Kotlin)      │
│  Engine: io.github.cosinekitty:astronomy:2.1.19 (MIT, 210 KB, offline)  │
│  Outputs: JD (UT/TT), ΔT, GAST, true ecliptic-of-date longitudes &      │
│           speeds (Sun–Saturn), rise/set, lunar node crossings           │
│  TZ conversion: java.time.ZoneId (historical TZDB via desugar_jdk_libs) │
└───────────────────────────────┬─────────────────────────────────────────┘
                                │ TropicalChartSnapshot
┌───────────────────────────────▼─────────────────────────────────────────┐
│          Layer B: Vedic Calculation Engine (Pure Kotlin, Testable)      │
│  • Configurable Ayanamsa (Lahiri/Chitrapaksha default)                  │
│  • Sidereal longitudes, retrograde flag, Rahu/Ketu (Mean default, True) │
│  • Lagna (Ascendant) & Bhavas (Whole Sign default, Equal/Sripathi opt)  │
│  • 12 Rashis, 27 Nakshatras, 4 Padas, D1 Rashi & D9 Navamsa             │
│  • Vimshottari Dasha / Antardasha / Pratyantardasha                     │
│  • Ashta-Koota compatibility scoring (36-point Gun Milan)               │
└───────────────────┬─────────────────────────────────┬───────────────────┘
                    │ Local PDF (on-device PdfDocument)│ Opt-in Summary ONLY
┌───────────────────▼──────────────────┐   ┌──────────▼───────────────────┐
│  Offline Chart & PDF Report Export   │   │ Layer C: Optional AI Summary │
│  (Zero server upload; user controls  │   │ Existing Supabase `ai-proxy` │
│   share intent)                      │   │ (JWT + Rate Limit + Gemini)  │
│                                      │   │ Sends ONLY derived chart     │
│                                      │   │ signs/dashas — NO name, DOB  │
│                                      │   │ exact timestamp, or lat/lon  │
└──────────────────────────────────────┘   └──────────────────────────────┘
```

## 2. Verified Engine Adapter Details (Phase 5B.1 Probe)

During Phase 5B.1, an **isolated, unwired** probe (`app/src/main/java/com/example/astrology/prototype/AstronomyEngineProbe.kt`) empirically verified on the actual Gradle/JVM classpath:

| Capability | Verified Public API (`io.github.cosinekitty:astronomy:2.1.19`) | Note Caught During Compilation |
|---|---|---|
| Time conversion | `Time.fromMillisecondsSince1970(epochMs)` | `Time.ut` and `Time.tt` are days from J2000.0 |
| ΔT (`TT - UT`) | `(time.tt - time.ut) * 86_400.0` | **Caught:** `deltaT(ut)` is `internal` and NOT callable externally! |
| Sidereal Time (GAST) | `siderealTime(time)` | Returns hours in `[0, 24)` |
| Sun (apparent tropical) | `sunPosition(time)` | Returns `Ecliptic(vec, elat, elon)` |
| Moon (geocentric tropical) | `eclipticGeoMoon(time)` | Returns `Spherical(lat, lon, dist)` |
| Planets (Mercury–Saturn) | `geoVector(body, time, Aberration.Corrected)` + `rotationEqjEct(time).rotate(vec)` | Gives true ecliptic-of-date `(x, y, z)` vector |
| Obliquity | Extract from `rotationEqjEct(time)` / `Time.nutationEps()` | **Caught:** `EarthTilt` class is package-private! |
| Lunar Nodes | `searchMoonNode(time)` / `nextMoonNode(node)` + analytical Mean/True Rahu formula | Analytical Mean/True node recommended for continuous instantaneous longitude |

**Verification:** `Phase5B1AstronomyProbeTest` passed `3/3` tests offline (total suite: `50` suites, `275` tests, `0` failures).

## 3. Clean Interface for Future Engine Swappability

Define a small Kotlin interface in Phase 5B.2:

```kotlin
interface EphemerisProvider {
    val engineId: String
    val engineVersion: String
    fun computeTropicalSnapshot(utcInstant: Instant): TropicalEphemerisSnapshot
}
```

- **Default implementation:** `AstronomyEngineProvider` wrapping `io.github.cosinekitty:astronomy:2.1.19`.
- **Future optional server/pro implementation:** If the owner ever purchases Swiss Ephemeris Professional Edition (CHF 700), it can plug in behind the exact same interface without changing Layer B, Layer C, or UI code.

## 4. Compatibility & Performance
- **minSdk 24 → targetSdk 36:** Pure JVM Kotlin bytecode; zero native `.so` binaries added (preserves 16 KB page alignment & APK size).
- **Historical Time Zones:** `desugar_jdk_libs:2.1.5` already enabled (`app/build.gradle.kts:400`), providing IANA TZDB history (e.g., `Asia/Kolkata` 1942–1945 War Time `+06:30`, pre-1906 offsets). Note: verify specific pre-1940 `Asia/Kolkata` / `Asia/Calcutta` behavior in JVM/Robolectric tests in Phase 5B.2.
- **On-device latency:** Analytical evaluations run in sub-millisecond time per chart on main background dispatcher (`Dispatchers.Default`).
