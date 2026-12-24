# Phase 5A.3-C — Geographic Data Source Register

## City & Locality Reference (`CityData.kt`, 28 Entries)
- **Attribution:** Wikipedia / GeoNames WGS-84 city & district headquarters locality coordinates.
- **Scope:** Offline reference for Panchangam solar/lunar calculations and manual Temple Discovery origin selection. Not village-level or reverse-geocoding coverage.
- **Existing Preserved Entries (14):**
  - Telangana (2): Hyderabad (`hyd`), Warangal (`wgl`)
  - Andhra Pradesh (8): Vijayawada (`vja`), Visakhapatnam (`vzg`), Tirupati (`tpt`), Guntur (`gnt`), Nellore (`nlr`), Kurnool (`knl`), Rajahmundry (`rjy`), Kakinada (`kkd`)
  - Metro (4): Bengaluru (`blr`), Chennai (`chn`), Mumbai (`mum`), Delhi (`del`)
- **Added in Phase 5A.3-C (14):**
  - Andhra Pradesh (10): Ongole (`ong`, Prakasam), Kadapa (`kdp`, YSR Kadapa), Srikakulam (`skl`), Vizianagaram (`vzm`), Eluru (`elr`), Machilipatnam (`mtm`, Krishna), Narasaraopet (`nrt`, Palnadu), Anantapur (`atp`), Chittoor (`ctr`), Nandyal (`ndl`).
  - Telangana (4): Khammam (`kmm`), Nizamabad (`nzb`), Karimnagar (`krm`), Adilabad (`adb`).

## Temple Catalogue (`TempleCatalog.kt`, 24 Entries)
- **Scope:** 12 Andhra Pradesh + 12 Telangana verified-source shrines (preserved verbatim from Phase 4D).
- **Coordinate Accuracy Honesty:** Each entry retains its explicit `coordinateAccuracy`, `locationVerificationStatus`, `coordinateSource`, and `officialSourceUrl`. Entrance pins remain marked approximate where field surveys are pending; caution dialogs remain intact before opening external directions.
- **No Fabricated Data:** No invented temples, opening hours, ticket fees, parking availability, or road driving times were added.
