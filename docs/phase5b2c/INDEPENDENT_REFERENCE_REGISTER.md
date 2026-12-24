# Phase 5B.2-C — Independent Reference Register

## Primary Independent Fixture Dataset
- **File:** `app/src/test/resources/astrology/jpl_kundali_reference_fixtures.json`
- **Generator:** `tools/fetch_phase5b2c_kundali_fixtures.py`
- **External Source:** NASA JPL Horizons System REST API (`https://ssd.jpl.nasa.gov/api/horizons.api`)
- **Ephemeris:** JPL DE441 (`CENTER=500@399`, `QUANTITIES=31`, `APPARENT=AIRLESS`, `ANG_FORMAT=DEG`)
- **Fetched At (UTC):** `2026-12-24T11:23:21Z`
- **Count:** **28 diverse synthetic birth chart epochs × 7 physical bodies = 196 planetary vectors** (+1h delta vectors for speed/retrograde verification).

## Coverage Matrix (28 Synthetic Non-PII Epochs)
- **Andhra Pradesh & Telangana (6):** Ongole (1995), Vijayawada (1988), Hyderabad (J2000), Tirupati (2025), Visakhapatnam (1978), Nellore midnight edge (2012).
- **India Other Regions (5):** Chennai (1965), Mumbai (2005), New Delhi (2018), Bengaluru approx ±30m (2023), Kolkata (1970).
- **International & DST (4):** London GMT winter (2020), London BST summer (2022), New York DST fall-back EDT (2024-11-03 01:30 −04:00), New York DST fall-back EST (2024-11-03 01:30 −05:00).
- **Southern Hemisphere (2):** Sydney (2015), Auckland (2019).
- **High-Latitude & Equatorial (2):** Tromsø, Norway 69.65°N (2024), Singapore 1.35°N (2021).
- **Historical TZ & Calendar Edge (4):** Leap day 2024-02-29 Ongole, India War Time 1943 (`+06:30`), Pre-IST colonial India 1900 (blocked review), Vernal equinox 0°/360° wraparound (2025-03-20).
- **Retrograde Verification (5):** Mars retrograde (Jan 2025), Mercury retrograde (Aug 2024), Saturn retrograde (Sep 2024), Jupiter retrograde (Dec 2024), Venus retrograde (Mar 2025).

## Additional Reference
- **Star Catalog:** Hipparcos / IAU J2000.0 coordinates for Spica (α Virginis / Chitra) used strictly to quantify Mean Lahiri anchor offset.

## What These References Do NOT Validate
- NASA JPL Horizons validates **tropical geocentric planetary longitudes & retrograde flags** only.
- It does **not** independently validate Vedic Lahiri Ayanamsa conventions, Whole-Sign House interpretations, or printed astrologer Ascendant tables.
