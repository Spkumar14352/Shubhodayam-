# Shubhodayam — Phase 4E Functional Test Matrix

| Feature Area | Test Case | Expected Behavior | Verification Method | Status |
|---|---|---|---|---|
| Offline Catalogs | Baseline counts & schema validity | 23 Devotional, 14 Pooja, 19 Festival, 10 Vratham, 24 Temple (12 AP / 12 TS) load offline with 0 validation errors | `Phase4EOfflineResilienceTest`, `Phase4DTempleCatalogTest` | **Passed** |
| Temple Discovery | Bilingual search (Telugu, English, alternate names) | Finds Tirumala (`తిరుమల`), Yadadri (`యాదగిరిగుట్ట`), Chilkur (`Visa Balaji`) | `Phase4EGisQualityTest`, `Phase4DTempleCatalogTest` | **Passed** |
| Temple Discovery | State, District, Deity, Category, Radius, Favorites, Visited filters | Returns exact filtered sets sorted deterministically | `Phase4EGisQualityTest`, `Phase4DTempleCatalogTest` | **Passed** |
| Temple History | Recently viewed MRU tracking & Clear History | Bounded at 20 items, deduplicates on re-view, clears cleanly | `Phase4EOfflineResilienceTest` | **Passed** |
| Temple Cross-Links | Linked devotional prayers & pooja guides | 100% of linked IDs resolve to real `DevotionalCatalog` and `PoojaCatalog` entries | `Phase4EIntegrationTest` | **Passed** |
| GIS Engine | Invalid/NaN/Inf coordinate handling | Returns `null`, excluded from rankings/totals, URI builders return `null` | `Phase4EGisQualityTest`, `Phase4DGisDistanceTest` | **Passed** |
| GIS Engine | Antimeridian & deterministic tie-breaking | Correct ~111 km across 180° meridian; equal distances sort by temple ID | `Phase4EGisQualityTest` | **Passed** |
| Pilgrimage Planner | Strict ISO date validation & migration | Rejects `"2027-02-30"`, `"2027-13-01"`, `"abc"`; clears bad legacy date without losing plan | `Phase4EDataMigrationTest` | **Passed** |
| Pilgrimage Planner | Privacy-first share text | Excludes private plan/stop notes by default; includes only on explicit opt-in | `Phase4EIntegrationTest` | **Passed** |
| Pilgrimage Planner | Add Visit Reminder to Calendar | Deterministic ID (`pilgrimage_<id>`), no duplicate on re-add, omits private notes | `Phase4EIntegrationTest` | **Passed** |
| Reminder Scheduling | Self-rescheduling non-periodic WorkManager jobs | All 4 daily schedulers enqueue `OneTimeWorkRequest` (`periodicityInfo == null`) | `Phase4EReminderRegressionTest` | **Passed** |
| Reminder Scheduling | Advance-day vs same-day deduplication | Distinct dedup keys (`offset_1` vs `offset_0`); safe ISO date pruning | `Phase4EReminderRegressionTest` | **Passed** |
| Reminder Scheduling | DST spring-forward timing | `America/New_York` 2026-03-08 01:00→08:00 computes exactly 6 real hours | `Phase4EReminderRegressionTest` | **Passed** |
| Notification Privacy | Lock-screen visibility | `VISIBILITY_PRIVATE` + generic public placeholder on personal & morning notifications | `Phase4ESecurityRegressionTest` | **Passed** |
| Security | HTTPS URL validation & AdMob separation | Blocks `http:`, `javascript:`, `file:`, `data:`; debug forces Google test IDs | `Phase4ESecurityRegressionTest` | **Passed** |
| Backend Contracts | Edge functions & RLS migrations | 6/6 static contract checks pass | `node --test supabase/tests/backend_contracts.test.mjs` | **Passed** |
| Streaming Emulator / Device UI | Full interactive walkthrough on physical Android device | Navigation, TalkBack, ads suppression, rotation, background audio | Manual device QA | **Not Executed** |
| Live Supabase Backend | Deployed migrations, JWT checks, live proxy responses | Authenticated requests succeed with rate limiting | Live cloud check | **Not Executed** |
