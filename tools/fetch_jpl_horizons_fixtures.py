#!/usr/bin/env python3
"""
Reproducible offline fixture generator fetching independent geocentric apparent
ecliptic longitudes (true equinox of date) from NASA JPL Horizons (Public Domain).

Usage:
  python3 tools/fetch_jpl_horizons_fixtures.py

Outputs:
  app/src/test/resources/astrology/jpl_horizons_golden_fixtures.json

NO personal data, NO birth profiles, NO GPS coordinates — strictly geocentric
(CENTER='500@399') public UTC epochs.
"""
import json
import pathlib
import re
import time
import urllib.parse
import urllib.request

API_URL = "https://ssd.jpl.nasa.gov/api/horizons.api"

BODIES = {
    "SUN": "10",
    "MOON": "301",
    "MERCURY": "199",
    "VENUS": "299",
    "MARS": "499",
    "JUPITER": "599",
    "SATURN": "699",
}

# 24 representative cases covering historical dates, modern dates, equinox/solstice
# anchors, leap days, UTC day boundaries, longitude wrap-around, retrograde arcs,
# and Nakshatra/Panchangam reference epochs.
EPOCHS = [
    ("1900_jan_01", "1900-01-01T00:00:00Z", "historical_pre_1906_india_lmt"),
    ("1943_aug_15", "1943-08-15T00:00:00Z", "historical_india_war_time_plus_630"),
    ("1956_mar_21", "1956-03-21T00:00:00Z", "lahiri_1956_crc_reference_year"),
    ("1975_jun_21", "1975-06-21T18:00:00Z", "historical_solstice_1975"),
    ("1985_nov_12", "1985-11-12T06:30:00Z", "historical_1985_diwali_era"),
    ("1999_dec_31", "1999-12-31T23:59:00Z", "utc_century_boundary"),
    ("2000_jan_01_j2000", "2000-01-01T12:00:00Z", "j2000_epoch_anchor"),
    ("2000_feb_29", "2000-02-29T18:30:00Z", "century_leap_day_utc_boundary"),
    ("2024_feb_29", "2024-02-29T00:00:00Z", "modern_leap_day"),
    ("2024_mar_19_wrap", "2024-03-19T18:00:00Z", "sun_near_359_5_deg_wrap_before"),
    ("2024_mar_20_equinox", "2024-03-20T03:06:00Z", "vernal_equinox_wrap_0_deg"),
    ("2024_mar_20_wrap_after", "2024-03-20T12:00:00Z", "sun_past_0_deg_wrap_after"),
    ("2024_apr_15_merc_retro", "2024-04-15T00:00:00Z", "mercury_retrograde_arc"),
    ("2024_jun_20_solstice", "2024-06-20T20:51:00Z", "summer_solstice_2024"),
    ("2024_aug_15_merc_retro", "2024-08-15T00:00:00Z", "mercury_retrograde_aug_2024"),
    ("2024_sep_01_sat_retro", "2024-09-01T00:00:00Z", "saturn_retrograde_arc"),
    ("2024_dec_07_jup_retro", "2024-12-07T00:00:00Z", "jupiter_retrograde_opposition"),
    ("2024_dec_21_solstice", "2024-12-21T09:20:00Z", "winter_solstice_2024"),
    ("2025_jan_15_mars_retro", "2025-01-15T00:00:00Z", "mars_retrograde_opposition"),
    ("2025_mar_20_venus_retro", "2025-03-20T00:00:00Z", "venus_retrograde_arc"),
    ("2026_jan_01_midnight", "2026-01-01T00:00:00Z", "new_year_utc_boundary"),
    ("2026_mar_20_equinox", "2026-03-20T14:46:00Z", "vernal_equinox_2026"),
    ("2026_nov_06_panchang", "2026-11-06T00:30:00Z", "hyderabad_sunrise_test_anchor"),
    ("2026_dec_24_current", "2026-12-24T10:00:00Z", "phase_5b2a_anchor_date"),
]


def horizons_fmt(iso_utc: str) -> str:
    return iso_utc.replace("T", " ").replace("Z", "")[:16]


def add_one_minute(iso_utc: str) -> str:
    import datetime as dt
    t = dt.datetime.fromisoformat(iso_utc.replace("Z", "+00:00")) + dt.timedelta(minutes=1)
    return t.strftime("%Y-%m-%d %H:%M")


def fetch_body(command: str, start_iso: str) -> dict:
    # Request a 1-minute span so we also get observed 1-minute delta if desired,
    # keeping exact START_TIME row as primary value.
    params = {
        "format": "json",
        "COMMAND": f"'{command}'",
        "OBJ_DATA": "'NO'",
        "MAKE_EPHEM": "'YES'",
        "EPHEM_TYPE": "'OBSERVER'",
        "CENTER": "'500@399'",
        "START_TIME": f"'{horizons_fmt(start_iso)}'",
        "STOP_TIME": f"'{add_one_minute(start_iso)}'",
        "STEP_SIZE": "'1m'",
        "QUANTITIES": "'31'",
        "CSV_FORMAT": "'YES'",
    }
    url = f"{API_URL}?{urllib.parse.urlencode(params)}"
    req = urllib.request.Request(url, headers={"User-Agent": "Shubhodayam-Phase5B2A/1.0"})
    with urllib.request.urlopen(req, timeout=25) as resp:
        data = json.loads(resp.read().decode("utf-8"))
    result = data.get("result", "")
    m = re.search(r"\$\$SOE\s*(.*?)\s*\$\$EOE", result, re.S)
    if not m:
        raise RuntimeError(f"No ephemeris block for body={command} t={start_iso}: {result[:400]}")
    lines = [ln.strip() for ln in m.group(1).splitlines() if ln.strip()]
    first = [p.strip() for p in lines[0].split(",")]
    # Columns: Date__(UT)__HR:MN, , , ObsEcLon, ObsEcLat,
    return {
        "lonDeg": float(first[3]),
        "latDeg": float(first[4]),
    }


def main():
    cases = []
    # Query per body over exact epoch list — wait: single call per (body, epoch) is fast and simple
    # with small pacing delay to respect JPL Horizons rate limits.
    for body_name, cmd in BODIES.items():
        # Build a single Horizons call? Horizons supports discrete TLIST for all epochs at once!
        tlist = ",".join(f"'{horizons_fmt(ts)}'" for _, ts, _ in EPOCHS)
        # Convert ISO to JD via simple datetime math so TLIST is unambiguous.
        import datetime as dt
        jds = []
        for _, ts, _ in EPOCHS:
            t = dt.datetime.fromisoformat(ts.replace("Z", "+00:00"))
            jd = 2440587.5 + t.timestamp() / 86400.0
            jds.append(f"{jd:.8f}")
        params = {
            "format": "json",
            "COMMAND": f"'{cmd}'",
            "OBJ_DATA": "'NO'",
            "MAKE_EPHEM": "'YES'",
            "EPHEM_TYPE": "'OBSERVER'",
            "CENTER": "'500@399'",
            "TLIST": ",".join(jds),
            "QUANTITIES": "'31'",
            "CSV_FORMAT": "'YES'",
        }
        url = f"{API_URL}?{urllib.parse.urlencode(params)}"
        req = urllib.request.Request(url, headers={"User-Agent": "Shubhodayam-Phase5B2A/1.0"})
        with urllib.request.urlopen(req, timeout=30) as resp:
            data = json.loads(resp.read().decode("utf-8"))
        result = data.get("result", "")
        m = re.search(r"\$\$SOE\s*(.*?)\s*\$\$EOE", result, re.S)
        if not m:
            raise RuntimeError(f"No SOE/EOE for {body_name}: {result[:500]}")
        rows = [ln.strip() for ln in m.group(1).splitlines() if ln.strip()]
        if len(rows) != len(EPOCHS):
            raise RuntimeError(f"Expected {len(EPOCHS)} rows for {body_name}, got {len(rows)}")
        print(f"Fetched {body_name}: {len(rows)} rows")
        for idx, row in enumerate(rows):
            parts = [p.strip() for p in row.split(",")]
            if len(cases) <= idx:
                case_id, ts, note = EPOCHS[idx]
                cases.append({
                    "id": case_id,
                    "utc": ts,
                    "category": note,
                    "bodies": {},
                })
            cases[idx]["bodies"][body_name] = {
                "lonDeg": float(parts[3]),
                "latDeg": float(parts[4]),
            }
        time.sleep(0.3)

    payload = {
        "source": "NASA JPL Horizons System (https://ssd.jpl.nasa.gov/api/horizons.api)",
        "license": "Public Domain (NASA/JPL)",
        "observerCenter": "500@399 (Geocentric)",
        "timeScale": "UT (UTC input timestamps)",
        "coordinateFrame": "Apparent Ecliptic Longitude & Latitude, True Equinox of Date (QUANTITIES=31)",
        "generatedBy": "tools/fetch_jpl_horizons_fixtures.py",
        "cases": cases,
    }
    out_path = pathlib.Path("app/src/test/resources/astrology/jpl_horizons_golden_fixtures.json")
    out_path.parent.mkdir(parents=True, exist_ok=True)
    out_path.write_text(json.dumps(payload, indent=2) + "\n", encoding="utf-8")
    print(f"Wrote {out_path} ({len(cases)} cases x {len(BODIES)} bodies = {len(cases)*len(BODIES)} vectors)")


if __name__ == "__main__":
    main()
