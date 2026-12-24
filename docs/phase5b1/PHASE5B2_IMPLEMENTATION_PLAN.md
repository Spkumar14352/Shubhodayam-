# Phase 5B.2 Implementation Plan (Pending Owner Approval)

**Do NOT start Phase 5B.2 until the owner approves this plan and confirms the licence decisions in `COMMERCIAL_LICENSE_REVIEW.md`.**

## 1. Exact Scope of Phase 5B.2 (Core Verified Engine & Local Birth Profiles)
Phase 5B.2 delivers the **offline, zero-cost deterministic astrology engine**, **validated golden test suite**, and **local-only Birth Profile UI** — keeping AI narrative integration (`ai-proxy` changes), PDF export styling, and monetization/billing cleanly gated for Phase 5B.3/5B.4.

### Planned File Layout
```text
app/src/main/java/com/example/astrology/
├── model/
│   ├── BirthProfile.kt              # Privacy-minimized local model + validation
│   ├── AstrologyConvention.kt       # AyanamsaSystem, HouseSystem, NodeMode
│   └── KundaliModels.kt             # PlanetPlacement, Lagna, House, Dasha, AshtaKoota
├── engine/
│   ├── EphemerisProvider.kt         # Swappable interface (Astronomy Engine default)
│   ├── AstronomyEngineProvider.kt   # Evolves Phase 5B.1 probe (adds speeds + retrograde)
│   ├── AyanamsaCalculator.kt        # Lahiri (Chitrapaksha) default, Raman/KP optional
│   ├── LunarNodeCalculator.kt       # Mean (default) & True Rahu/Ketu
│   ├── LagnaAndBhavaCalculator.kt   # Tropical/sidereal Ascendant + Whole Sign/Equal
│   ├── VedicChartCalculator.kt      # D1 Rashi, D9 Navamsa, Nakshatra, Pada, cusp flags
│   ├── VimshottariDashaCalculator.kt# Mahadasha, Antardasha, balance at birth
│   └── CompatibilityCalculator.kt   # Deterministic Ashta-Koota (36 points)
├── data/
│   └── BirthProfileRepository.kt    # Local-only Keystore/private store (no cloud sync)
└── ui/
    ├── BirthProfileListScreen.kt    # Multi-profile CRUD + delete all
    ├── BirthProfileEditorSheet.kt   # DOB, time + accuracy, offline birthplace picker
    ├── KundaliSummaryScreen.kt      # South Indian D1/D9 chart + planets + Dasha list
    └── CompatibilityScreen.kt       # Offline Ashta-Koota score breakdown
```

### Also Included in Phase 5B.2
- Remove/replace `astrology/prototype/AstronomyEngineProbe.kt` once promoted into `AstronomyEngineProvider.kt`.
- Add **Astronomy Engine (Don Cross) — MIT License** attribution entry to Open Source Notices / Legal screen.
- Audit & update `app/src/main/res/xml/backup_rules.xml` and `data_extraction_rules.xml` to exclude local birth profiles from unencrypted cloud backups.
- Fix Panchangam audit minor item **only if requested**: `PanchangNames.kt:100` (`"Shubhra"` → `"Shukla"` for Yoga #24).

### Explicitly Out of Scope for Phase 5B.2
- No `supabase/functions/ai-proxy/` backend changes (scheduled for Phase 5B.3 after explicit approval).
- No Supabase tables or cloud sync for birth profiles.
- No Play Billing / Razorpay / subscriptions.
- No Swiss Ephemeris purchase (`CHF 700`).
- No Google Routes API / paid maps.
- No background location permission.

## 2. Milestones & Exit Gates

| Milestone | Deliverable | Exit Gate |
|---|---|---|
| **M1: Golden Reference Fixtures** | Offline Python/Skyfield (or JPL Horizons) script generating `test/resources/astrology/golden_vectors.json` | 20+ verified cases spanning 1900–2050, India War Time 1943, DST, Southern Hemisphere, retrograde stations |
| **M2: Deterministic Kotlin Engine** | `EphemerisProvider` + Ayanamsa + Nodes + Lagna + D1/D9 + Dasha + Ashta-Koota | 100% pass within tolerances in `ACCURACY_VALIDATION_STRATEGY.md` |
| **M3: Local Birth Profile Store** | Privacy-minimized local storage + backup exclusion rules + unit tests | Zero GPS coupling, zero network calls, delete-all verified |
| **M4: Core Offline UI (TE & EN)** | Birth profile editor, South Indian D1/D9 chart, Dasha timeline, Compatibility screen | `compile_applet`, `testDebugUnitTest`, `check_static_hygiene.mjs` pass |
| **M5: Domain SME Spot-Check** | Human check of 5 sample charts against *Indian Astronomical Ephemeris* / standard Telugu Panchangam | Sign-off before Phase 5B.3 AI narration |

## 3. Approval Gates Needed Before Coding Phase 5B.2
1. Confirm **`io.github.cosinekitty:astronomy:2.1.19` (MIT)** as primary zero-cost engine (and confirm **no** CHF 700 Swiss Ephemeris purchase).
2. Confirm **Lahiri (Chitrapaksha) + Whole Sign + Mean Rahu/Ketu + 365.2425-day Vimshottari year** as defaults.
3. Confirm **South Indian 4×4 chart style** as Telugu default.
4. Confirm **local-only birth profile storage** (no cloud sync).
5. Confirm whether existing minor Panchangam label (`Shubhra` → `Shukla`) should be corrected in Phase 5B.2.
