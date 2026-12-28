# Phase 5B.2-E — Regression Test Report

## Baseline Comparison
| Metric | Phase 5B.2-D Baseline | Phase 5B.2-E Result | Delta |
|---|---:|---:|---:|
| Test Suites | 55 | **56** | +1 (`Phase5B2EDashaTransitTest`) |
| Total Tests | 323 | **342** | +19 |
| Failures | 0 | **0** | 0 |
| Errors | 0 | **0** | 0 |
| Skipped | 0 | **0** | 0 |
| Lint Errors | 0 | **0** | 0 |
| Lint Warnings | 141 | **141** | 0 |
| Lint Hints | 2 | **2** | 0 |
| Node Contract Tests | 36/36 | **36/36** | 0 |
| Static Hygiene Findings | 0 | **0** | 0 |

## Intentional Test Update
- `Phase5B2DNavamsaBhavaTest.kt` line 444 previously asserted `assertEquals("5b2d-v1", loaded.conventionVersion)`. Because Phase 5B.2-E intentionally bumped `KundaliMethodInfo.CONVENTION_VERSION` to `"5b2e-v1"` (adding full 9-Graha D9 uncertainty and centroid radius metadata), that assertion was updated to:
  - `assertEquals(KundaliMethodInfo.CONVENTION_VERSION, loaded.conventionVersion)`
  - `assertTrue(loaded.conventionVersion != "5b2d-v1")`
  This strengthens cross-phase cache invalidation verification without removing or weakening any assertion.

## Existing Features Preserved
AI Pandit, Live TV/YouTube, GPS Temple Discovery, Panchangam engine, Pilgrimage Planner, Birth Profiles, Janma Kundali (D1/D9/Bhava/Graha Details), reminders, and all existing privacy/security controls remain intact and passing.
