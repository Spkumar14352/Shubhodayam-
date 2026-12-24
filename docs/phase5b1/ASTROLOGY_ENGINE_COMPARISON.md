# Astrology Engine Comparison Matrix (Phase 5B.1)

**Purpose:** Evaluate candidate astronomical calculation engines for Shubhodayam's future Janma Kundali, horoscope, compatibility, and PDF report features, prioritizing **zero recurring cost**, **commercial closed-source compatibility**, **Android offline execution**, and **verifiable accuracy**.

## Comparison Matrix

| Criterion | Existing `AstronomyEngine.kt` | **Astronomy Engine (`io.github.cosinekitty:astronomy:2.1.19`)** | Swiss Ephemeris (`swisseph` / Java port) | Orekit + NASA JPL `.bsp` | Skyfield (Python) | Paid Astrology APIs (e.g., Prokerala/AstrologyAPI) |
|---|---|---|---|---|---|---|
| **Commercial Closed-Source Safe?** | Yes (internal code) | **Yes — MIT License** | **No** under AGPL-3.0; **Yes** only with paid Professional Edition | Yes — Apache 2.0 (JPL kernels Public Domain) | Yes — MIT (Python stack) | Yes (per vendor ToS) |
| **Licence Obligations** | None | Retain copyright & MIT notice | **AGPL-3.0 requires open-sourcing full app/server**, or signed Astrodienst contract | Apache 2.0 notice + JPL attribution | MIT notice | Subscription terms, rate limits, privacy DPA |
| **One-Time Fee** | $0 | **$0** | **CHF 700** (~unlimited, 99-yr term per Astrodienst pricing) | $0 | $0 | $0 |
| **Recurring Fee** | $0 | **$0** | $0 (after CHF 700 Pro licence) | $0 | $0 | Ongoing per-request / monthly tiers |
| **Android Compatibility** | Native Kotlin | **Native Kotlin/JVM (already bundled)** | Requires C NDK or unofficial Java port | Pure Java (heavy runtime footprint) | **Not native JVM** (requires server or Chaquopy) | Network REST only |
| **Kotlin / JVM Interop** | Native | **Direct (`io.github.cosinekitty.astronomy`)** | JNI / Java wrapper (`swisseph` port) | Java interop | None natively | Retrofit/Ktor JSON |
| **Offline Functionality** | Yes | **100% offline** | 100% offline (with `.se1` files) | 100% offline (with `.bsp` files) | Offline on Python host | **No (online only)** |
| **Supported Bodies / Fields** | Sun, Moon only | **Sun, Moon, Mercury–Pluto, `geoVector`, `rotationEqjEct`, `siderealTime`, `searchRiseSet`, `searchMoonNode`, `Time.tt`/`ut`** | Full solar system, asteroids, Mean/True nodes, built-in ayanamsas & house systems | High-precision ephemeris state vectors (no astrology layer) | Full JPL DE421/DE440 (no astrology layer) | Pre-built Vedic endpoints |
| **Numerical Accuracy** | Poor for natal (12-term Moon, linear ayanamsa, no ΔT) | **~1 arcminute** (VSOP87/analytical; official README) | **~0.001 arcsecond** (JPL-derived Swiss ephemeris) | Sub-arcsecond (JPL ephemeris) | Sub-arcsecond (JPL DE421/DE440) | Vendor-dependent (black-box) |
| **Dependency Size** | 0 KB | **210 KB JAR (verified in Gradle cache; already in APK)** | ~1–2 MB + `.se1` ephemeris files (~1–10+ MB depending on year range) | Multi-MB library + large `.bsp` kernels (10–100+ MB) | Large Python runtime | ~0 KB (network overhead) |
| **External Data Files** | None | **None** | `.se1` files required for full accuracy & date span | `.bsp` / `tai-utc` / EOP data files | `.bsp` kernels (e.g., `de421.bsp`) | None (hosted) |
| **Maintenance Status** | Internal | Actively maintained multi-language project (Don Cross) | Mature, Astrodienst AGPL/commercial maintained | Actively maintained (CS Group) | Actively maintained (Brandon Rhodes) | Vendor-dependent |
| **Vedic Layer Built-In?** | Partial (Tithi/Nakshatra/Yoga/Karana only) | **No** (we build Ayanamsa, Rahu/Ketu, Lagna, Bhavas, Dashas, D9 in Kotlin) | Partial (ayanamsas, houses, nodes; no Dashas/compatibility) | No | No | Yes |
| **Testability** | Unit testable | **Unit testable on pure JVM (verified in Phase 5B.1 probe)** | Unit testable | Unit testable | Excellent **offline reference generator** | Hard (network/cost) |

## Recommendation Summary

- **Primary Engine (Phase 5B.2+):** **`io.github.cosinekitty:astronomy:2.1.19` (MIT)** — **ALREADY bundled**, 210 KB, zero fees, commercial closed-source friendly, 100% offline, ~1 arcminute precision for Sun/Moon/planets.
- **Offline CI/Validation Oracle:** **Skyfield (MIT, Python) + JPL DE421/DE440** (or NASA JPL Horizons web queries during dev/CI fixture generation only — never shipped inside the APK or called at runtime).
- **Optional Future Upgrade (Deferred):** **Swiss Ephemeris Professional Edition (CHF 700 one-time)** only if the owner explicitly approves the licence purchase (e.g., if sub-arcsecond cusp parity or server-side batch chart generation is commercially required later).
- **Rejected for Primary App:** Hand-coded `AstronomyEngine.kt` (insufficient precision), AGPL-3.0 Swiss Ephemeris (incompatible with closed-source commercial app), Orekit+`.bsp` (excessive APK/data complexity), Paid APIs (recurring cost + sends user birth data off-device).

## Verified Reference Sources
- Astronomy Engine repository & MIT licence: `https://github.com/cosinekitty/astronomy` (`io.github.cosinekitty:astronomy:2.1.19`)
- Swiss Ephemeris licensing & pricing (Astrodienst AG): `https://www.astro.com/swisseph/` (AGPL-3.0 free / CHF 700 Professional Edition one-time licence)
