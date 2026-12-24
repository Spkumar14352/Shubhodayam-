#!/usr/bin/env python3
"""
Fetches independent NASA JPL Horizons DE441 apparent geocentric ecliptic-of-date
longitudes for 28 diverse synthetic birth chart epochs (Phase 5B.2-C).

Output: app/src/test/resources/astrology/jpl_kundali_reference_fixtures.json

Notice:
- Uses ONLY public NASA JPL Horizons REST API (https://ssd.jpl.nasa.gov/api/horizons.api).
- Records UTC instant, TDB/TT awareness, apparent ecliptic longitude (ObsEcLon, deg),
  and +1h longitude for independent speed/retrograde cross-checking.
- Does NOT fabricate any values. If any request fails, exits non-zero.
"""
import datetime as dt
import json
import math
import pathlib
import sys
import time
import urllib.parse
import urllib.request

BODIES = {
    "SUN": "10",
    "MOON": "301",
    "MERCURY": "199",
    "VENUS": "299",
    "MARS": "499",
    "JUPITER": "599",
    "SATURN": "699",
}

# 28 diverse synthetic reference cases (non-PII, synthetic IDs only)
FIXTURES = [
    # AP/TS & India
    {"id": "ref_01_ongole_1995", "label": "Ongole AP morning 1995", "category": "ap_ts", "utc": "1995-05-14T03:00:00Z", "lat": 15.5057, "lon": 80.0499, "tz": "Asia/Kolkata", "localDate": "1995-05-14", "localTime": "08:30", "accuracy": "EXACT"},
    {"id": "ref_02_vijayawada_1988", "label": "Vijayawada AP evening 1988", "category": "ap_ts", "utc": "1988-11-08T13:15:00Z", "lat": 16.5062, "lon": 80.6480, "tz": "Asia/Kolkata", "localDate": "1988-11-08", "localTime": "18:45", "accuracy": "EXACT"},
    {"id": "ref_03_hyderabad_2000", "label": "Hyderabad TS J2000 dusk", "category": "ap_ts", "utc": "2000-01-01T12:00:00Z", "lat": 17.3850, "lon": 78.4867, "tz": "Asia/Kolkata", "localDate": "2000-01-01", "localTime": "17:30", "accuracy": "EXACT"},
    {"id": "ref_04_tirupati_2025", "label": "Tirupati AP sunrise 2025", "category": "ap_ts", "utc": "2025-03-30T00:45:00Z", "lat": 13.6288, "lon": 79.4192, "tz": "Asia/Kolkata", "localDate": "2025-03-30", "localTime": "06:15", "accuracy": "EXACT"},
    {"id": "ref_05_visakhapatnam_1978", "label": "Visakhapatnam AP night 1978", "category": "ap_ts", "utc": "1978-08-22T18:10:00Z", "lat": 17.6868, "lon": 83.2185, "tz": "Asia/Kolkata", "localDate": "1978-08-22", "localTime": "23:40", "accuracy": "EXACT"},
    {"id": "ref_06_nellore_2012", "label": "Nellore AP midnight edge 2012", "category": "ap_ts", "utc": "2012-12-21T18:30:00Z", "lat": 14.4426, "lon": 79.9865, "tz": "Asia/Kolkata", "localDate": "2012-12-22", "localTime": "00:00", "accuracy": "EXACT"},
    {"id": "ref_07_chennai_1965", "label": "Chennai IN 1965", "category": "india", "utc": "1965-02-10T04:20:00Z", "lat": 13.0827, "lon": 80.2707, "tz": "Asia/Kolkata", "localDate": "1965-02-10", "localTime": "09:50", "accuracy": "EXACT"},
    {"id": "ref_08_mumbai_2005", "label": "Mumbai IN monsoon 2005", "category": "india", "utc": "2005-07-26T09:00:00Z", "lat": 19.0760, "lon": 72.8777, "tz": "Asia/Kolkata", "localDate": "2005-07-26", "localTime": "14:30", "accuracy": "EXACT"},
    {"id": "ref_09_delhi_2018", "label": "New Delhi IN winter 2018", "category": "india", "utc": "2018-01-15T01:30:00Z", "lat": 28.6139, "lon": 77.2090, "tz": "Asia/Kolkata", "localDate": "2018-01-15", "localTime": "07:00", "accuracy": "EXACT"},
    {"id": "ref_10_bengaluru_2023", "label": "Bengaluru IN approx ±30m", "category": "approximate", "utc": "2023-09-19T05:30:00Z", "lat": 12.9716, "lon": 77.5946, "tz": "Asia/Kolkata", "localDate": "2023-09-19", "localTime": "11:00", "accuracy": "APPROXIMATE", "uncertaintyMinutes": 30},
    {"id": "ref_11_kolkata_1970", "label": "Kolkata IN 1970", "category": "india", "utc": "1970-10-02T00:00:00Z", "lat": 22.5726, "lon": 88.3639, "tz": "Asia/Kolkata", "localDate": "1970-10-02", "localTime": "05:30", "accuracy": "EXACT"},
    # International, Southern Hemisphere, High Latitude, Equatorial
    {"id": "ref_12_london_winter_2020", "label": "London UK winter GMT 2020", "category": "international", "utc": "2020-01-20T09:15:00Z", "lat": 51.5072, "lon": -0.1276, "tz": "Europe/London", "localDate": "2020-01-20", "localTime": "09:15", "accuracy": "EXACT"},
    {"id": "ref_13_london_summer_2022", "label": "London UK summer BST 2022", "category": "dst", "utc": "2022-06-21T11:00:00Z", "lat": 51.5072, "lon": -0.1276, "tz": "Europe/London", "localDate": "2022-06-21", "localTime": "12:00", "accuracy": "EXACT"},
    {"id": "ref_14_nyc_dst_fallback_edt", "label": "New York US DST fall-back EDT", "category": "dst_ambiguity", "utc": "2024-11-03T05:30:00Z", "lat": 40.7128, "lon": -74.0060, "tz": "America/New_York", "localDate": "2024-11-03", "localTime": "01:30", "accuracy": "EXACT", "explicitOffsetSeconds": -14400},
    {"id": "ref_15_nyc_dst_fallback_est", "label": "New York US DST fall-back EST", "category": "dst_ambiguity", "utc": "2024-11-03T06:30:00Z", "lat": 40.7128, "lon": -74.0060, "tz": "America/New_York", "localDate": "2024-11-03", "localTime": "01:30", "accuracy": "EXACT", "explicitOffsetSeconds": -18000},
    {"id": "ref_16_sydney_south_2015", "label": "Sydney AU southern hemisphere", "category": "southern_hemisphere", "utc": "2015-03-21T02:00:00Z", "lat": -33.8688, "lon": 151.2093, "tz": "Australia/Sydney", "localDate": "2015-03-21", "localTime": "13:00", "accuracy": "EXACT"},
    {"id": "ref_17_auckland_south_2019", "label": "Auckland NZ southern hemisphere", "category": "southern_hemisphere", "utc": "2019-12-25T20:00:00Z", "lat": -36.8509, "lon": 174.7645, "tz": "Pacific/Auckland", "localDate": "2019-12-26", "localTime": "09:00", "accuracy": "EXACT"},
    {"id": "ref_18_tromso_arctic_2024", "label": "Tromso NO high latitude 69.65N", "category": "high_latitude", "utc": "2024-06-21T22:00:00Z", "lat": 69.6492, "lon": 18.9553, "tz": "Europe/Oslo", "localDate": "2024-06-22", "localTime": "00:00", "accuracy": "EXACT"},
    {"id": "ref_19_singapore_equator_2021", "label": "Singapore near equator", "category": "equatorial", "utc": "2021-09-22T12:00:00Z", "lat": 1.3521, "lon": 103.8198, "tz": "Asia/Singapore", "localDate": "2021-09-22", "localTime": "20:00", "accuracy": "EXACT"},
    # Leap year, Historical TZ, Wraparound, Retrograde, Boundary stress
    {"id": "ref_20_leap_day_2024", "label": "Leap day 2024-02-29 Ongole", "category": "leap_year", "utc": "2024-02-29T06:30:00Z", "lat": 15.5057, "lon": 80.0499, "tz": "Asia/Kolkata", "localDate": "2024-02-29", "localTime": "12:00", "accuracy": "EXACT"},
    {"id": "ref_21_india_wartime_1943", "label": "India War Time 1943 (UTC+06:30)", "category": "historical_tz", "utc": "1943-07-01T05:30:00Z", "lat": 13.0827, "lon": 80.2707, "tz": "Asia/Kolkata", "localDate": "1943-07-01", "localTime": "12:00", "accuracy": "EXACT"},
    {"id": "ref_22_pre_ist_1900", "label": "Pre-IST colonial India 1900", "category": "historical_tz", "utc": "1900-06-15T06:00:00Z", "lat": 22.5726, "lon": 88.3639, "tz": "Asia/Kolkata", "localDate": "1900-06-15", "localTime": "11:53", "accuracy": "EXACT"},
    {"id": "ref_23_vernal_equinox_wrap", "label": "Vernal equinox 0°/360° wraparound", "category": "wraparound", "utc": "2025-03-20T09:01:00Z", "lat": 17.3850, "lon": 78.4867, "tz": "Asia/Kolkata", "localDate": "2025-03-20", "localTime": "14:31", "accuracy": "EXACT"},
    {"id": "ref_24_mars_retro_2025", "label": "Mars retrograde Jan 2025", "category": "retrograde", "utc": "2025-01-16T00:00:00Z", "lat": 15.5057, "lon": 80.0499, "tz": "Asia/Kolkata", "localDate": "2025-01-16", "localTime": "05:30", "accuracy": "EXACT"},
    {"id": "ref_25_mercury_retro_2024", "label": "Mercury retrograde Aug 2024", "category": "retrograde", "utc": "2024-08-15T00:00:00Z", "lat": 16.5062, "lon": 80.6480, "tz": "Asia/Kolkata", "localDate": "2024-08-15", "localTime": "05:30", "accuracy": "EXACT"},
    {"id": "ref_26_saturn_retro_2024", "label": "Saturn retrograde Sep 2024", "category": "retrograde", "utc": "2024-09-08T00:00:00Z", "lat": 17.3850, "lon": 78.4867, "tz": "Asia/Kolkata", "localDate": "2024-09-08", "localTime": "05:30", "accuracy": "EXACT"},
    {"id": "ref_27_jupiter_retro_2024", "label": "Jupiter retrograde Dec 2024", "category": "retrograde", "utc": "2024-12-07T00:00:00Z", "lat": 13.6288, "lon": 79.4192, "tz": "Asia/Kolkata", "localDate": "2024-12-07", "localTime": "05:30", "accuracy": "EXACT"},
    {"id": "ref_28_venus_retro_2025", "label": "Venus retrograde Mar 2025", "category": "retrograde", "utc": "2025-03-15T00:00:00Z", "lat": 19.0760, "lon": 72.8777, "tz": "Asia/Kolkata", "localDate": "2025-03-15", "localTime": "05:30", "accuracy": "EXACT"},
]


def query_body_ecliptic(command: str, timestamps_iso: list[str]) -> dict[str, float]:
    """Queries NASA JPL Horizons DE441 apparent ecliptic-of-date longitudes (QUANTITIES=31)."""
    tlist = ",".join(f"'{t.replace('Z', '')}'" for t in timestamps_iso)
    # Build Julian dates for Horizons TLIST? No, Horizons accepts UT timestamps or JD list via TLIST!
    jds = []
    for ts in timestamps_iso:
        parsed = dt.datetime.fromisoformat(ts.replace("Z", "+00:00"))
        jds.append(f"{unix_to_jd(parsed.timestamp()):.8f}")
    params = {
        "format": "json",
        "COMMAND": f"'{command}'",
        "OBJ_DATA": "'NO'",
        "MAKE_EPHEM": "'YES'",
        "EPHEM_TYPE": "'OBSERVER'",
        "CENTER": "'500@399'",
        "TLIST": "'" + " ".join(jds) + "'",
        "QUANTITIES": "'31'",
        "ANG_FORMAT": "'DEG'",
        "CSV_FORMAT": "'YES'",
        "APPARENT": "'AIRLESS'",
    }
    url = "https://ssd.jpl.nasa.gov/api/horizons.api?" + urllib.parse.urlencode(params)
    req = urllib.request.Request(url, headers={"User-Agent": "Shubhodayam-Astrology-Validator/1.0"})
    with urllib.request.urlopen(req, timeout=45) as resp:
        payload = json.loads(resp.read().decode("utf-8"))
    result_text = payload.get("result", "")
    if "$$SOE" not in result_text or "$$EOE" not in result_text:
        raise RuntimeError(f"Horizons missing ephemeris block for body {command}: {result_text[:300]}")
    block = result_text.split("$$SOE", 1)[1].split("$$EOE", 1)[0].strip()
    out: dict[str, float] = {}
    lines = [ln.strip() for ln in block.splitlines() if ln.strip()]
    if len(lines) != len(timestamps_iso):
        raise RuntimeError(f"Horizons returned {len(lines)} rows for {len(timestamps_iso)} timestamps (body {command})")
    for ts, ln in zip(timestamps_iso, lines):
        parts = [p.strip() for p in ln.split(",")]
        # CSV format with QUANTITIES='31': Date, solar_pres, lunar_pres, ObsEcLon, ObsEcLat
        lon = float(parts[3])
        out[ts] = lon % 360.0
    return out


def unix_to_jd(unix_sec: float) -> float:
    return unix_sec / 86400.0 + 2440587.5


def wrap_delta(a: float, b: float) -> float:
    d = (b - a + 180.0) % 360.0 - 180.0
    return d


def compute_spica_reference():
    """
    Independent IAU/Hipparcos J2000.0 coordinates for Spica (alpha Virginis, Chitra):
      RA  = 13h 25m 11.579s  = 201.2982458 deg
      Dec = -11° 09′ 40.75″  = -11.1613194 deg
    True obliquity at J2000.0 = 23.4392911 deg
    Computes ecliptic longitude of Spica at J2000.0 and compares against Mean Lahiri J2000 anchor.
    """
    ra_deg = (13.0 + 25.0 / 60.0 + 11.579 / 3600.0) * 15.0
    dec_deg = -(11.0 + 9.0 / 60.0 + 40.75 / 3600.0)
    eps_deg = 23.43929111
    ra = math.radians(ra_deg)
    dec = math.radians(dec_deg)
    eps = math.radians(eps_deg)
    y = math.sin(ra) * math.cos(eps) + math.tan(dec) * math.sin(eps)
    x = math.cos(ra)
    spica_lon_j2000 = math.degrees(math.atan2(y, x)) % 360.0
    spica_opposite_ayanamsa_j2000 = spica_lon_j2000 - 180.0
    mean_lahiri_j2000 = 23.0 + 51.0 / 60.0 + 25.532 / 3600.0
    diff_arcsec = (mean_lahiri_j2000 - spica_opposite_ayanamsa_j2000) * 3600.0
    return {
        "star": "Spica (alpha Virginis / Chitra)",
        "catalogSource": "Hipparcos / IAU J2000.0 (ICRS, RA 13h25m11.579s, Dec -11d09m40.75s; proper motion negligible at J2000.0)",
        "spicaEclipticLonJ2000Deg": round(spica_lon_j2000, 6),
        "exactOppositeSpicaAyanamsaJ2000Deg": round(spica_opposite_ayanamsa_j2000, 6),
        "shubhodayamMeanLahiriJ2000Deg": round(mean_lahiri_j2000, 6),
        "deltaMeanMinusExactSpicaArcsec": round(diff_arcsec, 3),
        "note": "Mean Lahiri IAU 1976 polynomial omits short-period nutation (up to ~17 arcsec) and differs from pure Spica-180 by a small constant convention offset defined by the Calendar Reform Committee / IAE.",
    }


def main() -> int:
    print(f"Fetching NASA JPL Horizons DE441 vectors for {len(FIXTURES)} synthetic birth chart epochs...")
    all_ts = []
    for f in FIXTURES:
        base_dt = dt.datetime.fromisoformat(f["utc"].replace("Z", "+00:00"))
        plus1h = (base_dt + dt.timedelta(hours=1)).strftime("%Y-%m-%dT%H:%M:%SZ")
        all_ts.append(f["utc"])
        all_ts.append(plus1h)
    unique_ts = sorted(set(all_ts))

    body_data: dict[str, dict[str, float]] = {}
    for body_name, naif_id in BODIES.items():
        print(f"  -> Querying {body_name} (NAIF {naif_id}) for {len(unique_ts)} timestamps...")
        body_data[body_name] = query_body_ecliptic(naif_id, unique_ts)
        time.sleep(0.4)

    enriched = []
    for f in FIXTURES:
        base_dt = dt.datetime.fromisoformat(f["utc"].replace("Z", "+00:00"))
        plus1h = (base_dt + dt.timedelta(hours=1)).strftime("%Y-%m-%dT%H:%M:%SZ")
        bodies_out = {}
        for body_name in BODIES:
            lon0 = body_data[body_name][f["utc"]]
            lon1 = body_data[body_name][plus1h]
            speed_deg_per_day = wrap_delta(lon0, lon1) * 24.0
            bodies_out[body_name] = {
                "tropicalLongitudeDeg": round(lon0, 6),
                "speedDegPerDay": round(speed_deg_per_day, 6),
                "isRetrograde": speed_deg_per_day < 0.0,
            }
        row = dict(f)
        row["bodies"] = bodies_out
        enriched.append(row)

    out_path = pathlib.Path("app/src/test/resources/astrology/jpl_kundali_reference_fixtures.json")
    out_path.parent.mkdir(parents=True, exist_ok=True)
    doc = {
        "schemaVersion": 1,
        "source": "NASA JPL Horizons System API (DE441, CENTER=500@399, QUANTITIES=31, APPARENT=AIRLESS)",
        "fetchedAtUtc": dt.datetime.now(dt.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
        "fixtureCount": len(enriched),
        "bodyCountPerFixture": len(BODIES),
        "spicaReference": compute_spica_reference(),
        "limitations": [
            "Horizons DE441 validates geocentric tropical longitudes and retrograde flags for Sun through Saturn.",
            "Horizons does NOT provide Vedic Lahiri Ayanamsa, Whole-Sign House interpretations, or Ascendant astrology tables.",
            "Printed Indian Astronomical Ephemeris (IAE) cross-check for Lahiri Ayanamsa and independent Ascendant table cross-check remain pending.",
        ],
        "fixtures": enriched,
    }
    out_path.write_text(json.dumps(doc, indent=2) + "\n", encoding="utf-8")
    print(f"Wrote {out_path} ({len(enriched)} fixtures, {len(enriched) * len(BODIES)} planetary vectors).")
    return 0


if __name__ == "__main__":
    sys.exit(main())
