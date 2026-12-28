# Phase 5B.2-F — Independent Accuracy Report

- **Independent generator:** `tools/generate_phase5b2f_reference_fixtures.py`
- **Generated fixture:** `app/src/test/resources/astrology/phase5b2f_reference_fixtures.json` (`schemaVersion: "5b2f-ref-v1"`)
- **Exhaustive coverage verified in `Phase5B2FCompatibilityTest`:**
  - `729` (27×27) Nakshatra pair checksums: Tara, Yoni, Gana, Nadi, and Rajju match count — **EXACT MATCH (`1e-9`)**.
  - `144` (12×12) Rashi pair checksums: Varna, Graha Maitri, Bhakoot — **EXACT MATCH (`1e-9`)**.
  - `28` diverse synthetic reference comparisons (same sign/Nakshatra, directional Varna & Gana swaps, fractional Vashya `0.5/1.5`, dual-sign `15°` Sagittarius/Capricorn splits, fractional Graha Maitri `0.5`, sworn-enemy Yoni `0`, all 3 same-Nadi pairs, Rajju & Vedha pairs) — **EXACT MATCH**.
  - Full 27×27 Yoni matrix symmetry verified.
- **Explicit limitation:** Authoritative printed Indian Astronomical Ephemeris (IAE) Lahiri table comparison remains pending; all astronomy-derived inputs remain labeled preliminary (`±0.05°` Ayanamsa margin applied).
