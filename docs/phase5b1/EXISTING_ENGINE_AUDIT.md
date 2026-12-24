# Existing Panchangam & Astronomy Engine Audit (Phase 5B.1)

**Status:** VERIFIED from repository inspection on `com.spk.shubhodaya` (`versionName = "1.0.0-rc1"`, `versionCode = 2`).

## 1. Inspected Source Files & Dependencies

| Component | Path | Purpose |
|---|---|---|
| Core Panchangam Engine | `app/src/main/java/com/example/data/AstronomyEngine.kt` | Hand-coded Sun/Moon longitudes, Tithi, Nakshatra, Yoga, Karana, sunrise/sunset, synthetic moonrise/moonset, Rahu/Yamagandam/Gulika/Abhijit |
| Lunar Calendar (Amanta) | `app/src/main/java/com/example/data/LunarCalendar.kt` | Telugu lunar months, Adhika Masa detection, Sankrantis built on `AstronomyEngine` |
| Bilingual Names | `app/src/main/java/com/example/data/PanchangNames.kt` | 30 Tithis, 27 Nakshatras, 27 Yogas, 11 Karanas (TE/EN) |
| Panchangam Model | `app/src/main/java/com/example/data/model/PanchangData.kt` | Maps `RealPanchangCalculation` to UI model |
| Eclipse Calculator | `app/src/main/java/com/example/data/eclipses/EclipseCalculator.kt` | Solar/lunar eclipses & visibility using **`io.github.cosinekitty:astronomy:2.1.19`** |
| Family Profile Model | `app/src/main/java/com/example/data/phase4c/Phase4CModels.kt` | Local-only `FamilyProfile` with optional manual Rasi/Nakshatra |
| Dependency Catalog | `gradle/libs.versions.toml` (lines 23, 50, 82, 116) & `app/build.gradle.kts` (lines 400, 452) | `io.github.cosinekitty:astronomy:2.1.19` and `desugar_jdk_libs:2.1.5` |

## 2. Detailed Method-by-Method Findings

| Area | Current Implementation | Accuracy & Natal-Chart Suitability |
|---|---|---|
| **Solar Longitude** | Truncated Meeus Ch. 25 (3-term equation of center, `AstronomyEngine.kt:131-137`). | Acceptable for coarse calendar display; lacks aberration, nutation, and higher-order planetary perturbation terms required for precise natal cusp/Sankranti checks. |
| **Lunar Longitude** | Truncated Meeus Ch. 47 — **12 periodic terms only** (`AstronomyEngine.kt:140-163`). | **Not suitable for Janma Kundali.** Can deviate by several arcminutes, which is sufficient to flip a Nakshatra Pada (3°20′) or Navamsa (D9) sign near boundaries. |
| **Planetary Positions** | **Absent.** Only Sun and Moon are computed. | Cannot compute Mars, Mercury, Jupiter, Venus, Saturn, Rahu/Ketu, retrograde states, or divisional charts. |
| **Ascendant (Lagna) & Bhavas** | **Absent.** | Cannot construct natal charts. |
| **Ayanamsa (Lahiri)** | Linear approximation: `23.853 + (decimalYear - 2000.0) * 0.013969` (`AstronomyEngine.kt:166-167`). | **Not suitable for natal astrology.** Omits nutation, IAU precession curvature, and exact epoch alignment with the *Indian Astronomical Ephemeris* / Chitrapaksha anchor star Spica. |
| **Tithi / Nakshatra / Yoga / Karana** | `floor(diff/12)+1`, `floor(moon/(360/27))+1`, `floor((sun+moon)/(360/27))+1`, `floor(diff/6)` (`AstronomyEngine.kt:181-200`). End times stepped in 10-min then 1-min increments (`259-317`). | Formulas are structurally correct; accuracy is entirely bounded by upstream Sun/Moon/Ayanamsa precision. |
| **Sunrise & Sunset** | Single-term equation of time `(dayOfYear - 81)` and `23.45 * sin(b)` declination; hardcoded **82.5° E** IST meridian (`AstronomyEngine.kt:205-231`). Clamps `riseH`/`setH` with `coerceIn(0, 23)`. | Rough (±5–15 min drift possible; breaks completely for non-IST birthplaces and extreme latitudes). |
| **Moonrise & Moonset** | **Synthetic placeholder:** `moonLagMinutes = ((date.dayOfMonth * 48) % (24 * 60))` (`AstronomyEngine.kt:234-239`). | Not astronomical; must never be used for natal/muhurtham logic. |
| **Time Zone & ΔT Handling** | **Hardcoded `-5:30` offset** (`kolkataDateTime.minusHours(5).minusMinutes(30)`, `AstronomyEngine.kt:126`). No ΔT (`TT - UT`) separation in `toJulianDay`. | **Fatal flaw for natal astrology.** Fails for historical Indian offsets (pre-1906 LMT, 1942–1945 War Time `+6:30`) and all international birthplaces. |
| **Ephemeris Data Bundled** | Zero external ephemeris files. However, **`io.github.cosinekitty:astronomy:2.1.19` (210 KB JAR)** is already bundled via Gradle. | Analytical embedded VSOP87/ELP-derived models cover Sun, Moon, and major planets with no data downloads. |
| **Hardcoded Defaults / Placeholders** | `RealPanchangCalculation` defaults `samvatsaram/ayanam/rutuvu/maasam` to `Sri Krodhi / Dakshinayanam / Sharad / Karthika` (`AstronomyEngine.kt:78-85`). `PanchangData.kt:99-100` maps `durmuhurtham = yamagandam.displayStr` and `amritKalam = abhijitMuhurtham.displayStr`. `PanchangNames.kt:100` labels Yoga #24 as `"Shubhra"` / `"శుభ్ర"` (traditionally Shukla). | Documented as follow-up Panchangam quality fixes; **left untouched** in Phase 5B.1 to preserve existing behavior. |

## 3. Reusable Existing Components

**Safe to reuse for the future Vedic astrology module:**
- **`io.github.cosinekitty:astronomy:2.1.19` (MIT)** — already compiled into the APK (`app/build.gradle.kts:452`), currently used only by `EclipseCalculator.kt`.
- **`coreLibraryDesugaring` (`desugar_jdk_libs:2.1.5`)** — already enabled (`app/build.gradle.kts:400`), providing `java.time.ZoneId` / `ZonedDateTime` historical TZDB support down to `minSdk = 24`.
- **`PanchangNames.kt`** — bilingual Tithi, Nakshatra, Yoga (review Yoga #24 label in 5B.2), and Karana names.
- **`LunarCalendar.SIGN_NAMES_EN / SIGN_NAMES_TE`** — 12 Rashi names (`Mesha`–`Meena`).
- **`CityData`** — 28 verified offline AP/TS & metro cities (seed for manual birthplace selector, distinct from live GPS origin).
- **`FamilyProfile` concept** — optional local-only family records (keep separate or link via `linkedFamilyProfileId` without mutating existing persisted data).

**Do NOT reuse for natal astrology:**
- Hand-coded `AstronomyEngine.getCelestialPositions()`, `toJulianDay()`, `computeSunMoonTimes()`, or the linear Lahiri formula. Retain them untouched for legacy Panchangam parity until Phase 5B.2+ fixture-verified migration.

## 4. Phase 5B.1 Related UI Verification
All Haversine temple distances in `TempleDirectoryScreen.kt`, `HomeTempleDiscoveryCard.kt`, `TempleDetailScreen.kt`, and `PilgrimagePlannerScreen.kt` were updated to explicitly display **straight-line** / **సరళ రేఖ** in English and Telugu. No Google Routes API or paid routing proxy was added.
