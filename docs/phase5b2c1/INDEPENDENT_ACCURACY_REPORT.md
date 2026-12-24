# Phase 5B.2-C.1 Independent Accuracy Validation Report

All reference data was fetched live from public-domain / open scientific authorities via `tools/fetch_phase5b2c1_independent_refs.py` into `app/src/test/resources/astrology/phase5b2c1_independent_validation_refs.json`. No proprietary APIs or paid ephemerides were used.

## 1. Independent Ascendant (Lagna) Validation via JPL Horizons DE441 Airless Sunrise

At the exact instant of **topocentric airless geometric center sunrise** (`elevation = 0°`, `APPARENT='AIRLESS'`, `QUANTITIES='4,31'`), spherical geometry dictates that the true tropical Ascendant equals the Sun's apparent ecliptic longitude of date (up to solar parallax `~0.002°` and minor nutation).

| Location | Latitude | Airless Sunrise (UTC) | JPL Sun Lon (°) | Residual Before Arctic Fix | Residual After Arctic Fix |
|---|---:|---|---:|---:|---:|
| Singapore (Equatorial) | `1.3521°N` | `2026-03-21T23:11:40.910Z` | `1.344767` | `0.00021°` (0.76″) | **`0.00021°` (0.76″)** |
| Ongole (India) | `15.5057°N` | `2026-06-21T00:13:53.408Z` | `89.677089` | `0.00017°` (0.61″) | **`0.00017°` (0.61″)** |
| Hyderabad (India) | `17.3850°N` | `2026-01-15T01:23:07.682Z` | `294.893907` | `0.00041°` (1.48″) | **`0.00041°` (1.48″)** |
| London (Mid-Lat North) | `51.5074°N` | `2026-09-23T05:53:27.698Z` | `180.238703` | `0.00056°` (2.02″) | **`0.00056°` (2.02″)** |
| Sydney (Mid-Lat South) | `33.8688°S` | `2026-12-21T18:45:43.137Z` | `269.913912` | `0.00179°` (6.44″) | **`0.00179°` (6.44″)** |
| Tromsø (Arctic, Equinox) | `69.6492°N` | `2026-03-21T04:48:56.268Z` | `0.581650` | **`179.95994°` (BUG)** | **`0.04006°`** |

### Root Cause & Fix for High-Latitude Defect
Inside the Arctic/Antarctic circles (`|φ| > 90° - ε ≈ 66.56°`), the classic `atan2(cos θ, -(sin ε tan φ + cos ε sin θ))` formula can return the **western setting intersection (Descendant)** instead of the **eastern rising intersection (Ascendant)**.

`AscendantCalculator.kt` now verifies the altitude derivative sign (`dh/dt = -cos(φ)cos(δ)sin(H) > 0`, i.e., `sin(RAMC - RA(λ)) < 0`). Whenever `sin(H) > 0`, it flips `tropicalAsc + 180°` to select the true rising eastern horizon point.

## 2. Mean Rahu / Ketu vs JPL Horizons DE441 Geocentric Lunar Osculating Node (`OM`)

Compared `MeanLunarNodeCalculator` (Meeus Ch. 47) against JPL DE441 geocentric osculating ascending node `OM` (converted from mean ecliptic of J2000 to mean ecliptic of date using general precession) across **15 epochs spanning 1950–2030**.

| Epoch (UTC) | `|Mean − Osculating|` (°) | Notes |
|---|---:|---|
| `1950-01-01T00:00:00Z` | `0.4253°` | Within solar perturbation envelope |
| `1960-01-01T00:00:00Z` | `0.7001°` | Within solar perturbation envelope |
| `1970-01-01T00:00:00Z` | `1.2190°` | Within solar perturbation envelope |
| `1980-01-01T00:00:00Z` | `1.4408°` | Within solar perturbation envelope |
| `1988-06-15T00:00:00Z` | `0.4610°` | Within solar perturbation envelope |
| `1995-03-21T00:00:00Z` | `1.5695°` | Within solar perturbation envelope |
| `2000-01-01T12:00:00Z` | `1.0864°` | Within solar perturbation envelope |
| `2005-07-01T00:00:00Z` | `0.7110°` | Within solar perturbation envelope |
| `2010-01-01T00:00:00Z` | `0.5678°` | Within solar perturbation envelope |
| `2015-09-23T00:00:00Z` | `0.1037°` | Near solar alignment |
| `2020-01-01T00:00:00Z` | `0.1761°` | Near solar alignment |
| `2024-04-08T18:00:00Z` | **`0.0089°`** | Total solar eclipse day (solar perturbation vanishes) |
| `2025-01-01T00:00:00Z` | `0.6163°` | Within solar perturbation envelope |
| `2026-12-24T00:00:00Z` | `1.6747°` | Near peak solar nodal perturbation |
| `2030-01-01T00:00:00Z` | `0.6594°` | Within solar perturbation envelope |

**Interpretation:** Mean Node tracks secular lunar nodal regression accurately across 80 years; residuals of `0.009°–1.675°` are the expected physical difference between Mean and Osculating (True) lunar nodes caused by solar perturbation. The app explicitly labels Rahu/Ketu as **Mean Lunar Nodes** (not physical planets, not True Nodes).

## 3. Lahiri Ayanamsa: `IAU 1976` vs `IAU 2006` vs Proper-Motion Spica (`1950–2050`)

| Year | Mean Lahiri IAU 1976 (°) | Mean Lahiri IAU 2006 (°) | Spica Opp. IAU 2006 + PM (°) | `1976 − 2006` (″) | `Mean Lahiri − Spica Opp.` (″) |
|---:|---:|---:|---:|---:|---:|
| 1950 | `23.158684` | `23.158725` | `23.143701` | `-0.149″` | `+53.937″` |
| 1960 | `23.298353` | `23.298386` | `23.283220` | `-0.119″` | `+54.479″` |
| 1970 | `23.438029` | `23.438054` | `23.422745` | `-0.090″` | `+55.022″` |
| 1980 | `23.577710` | `23.577727` | `23.562276` | `-0.060″` | `+55.565″` |
| 1990 | `23.717398` | `23.717407` | `23.701813` | `-0.030″` | `+56.107″` |
| 2000 | `23.857092` | `23.857092` | `23.841356` | `0.000″` | `+56.650″` |
| 2010 | `23.996792` | `23.996784` | `23.980905` | `+0.030″` | `+57.193″` |
| 2020 | `24.136499` | `24.136482` | `24.120461` | `+0.060″` | `+57.737″` |
| 2026 | `24.220326` | `24.220304` | `24.204197` | `+0.078″` | `+58.063″` |
| 2030 | `24.276211` | `24.276186` | `24.260022` | `+0.091″` | `+58.282″` |
| 2040 | `24.415930` | `24.415896` | `24.399590` | `+0.121″` | `+58.823″` |
| 2050 | `24.555655` | `24.555613` | `24.539164` | `+0.152″` | `+59.367″` |

## Accuracy Separation & Status Labels

- **Tropical planetary positions** (`AstronomyEngineProvider` vs JPL DE441, Phase 5B.2-C): `≤ 1.08″` (Sun), `≤ 3.17″` (Moon), `≤ 9.22″` (planets), 137/137 retrograde checks exact.
- **Tropical Ascendant** (vs JPL DE441 airless sunrise): `0.61″–6.44″` at low/mid latitudes; `0.040°` at Arctic equinox (after branch-flip fix).
- **Sidereal / Janma Kundali values**: **PRELIMINARY** — Mean Lahiri omits short-period nutation (`±17″`), differs from exact Spica opposite by `~54″–59″`, and **printed official Indian Astronomical Ephemeris (IAE) annual table comparison remains PENDING** (see `PENDING_VERIFICATION.md`).
