#!/usr/bin/env python3
"""
Phase 5B.2-C.1 Independent Accuracy Reference Fetcher.

Queries ONLY legally reusable, public astronomical authorities:
1. NASA JPL Horizons API (DE441, public domain / U.S. government work):
   a) Geocentric osculating lunar orbital elements (`EPHEM_TYPE='ELEMENTS'`, `COMMAND='301'`,
      `CENTER='500@399'`) to cross-check Mean Rahu / Ketu longitude & secular regression rate.
   b) Topocentric airless geometric sunrise events (`APPARENT='AIRLESS'`, `QUANTITIES='4,31'`)
      across 6 latitudes in both hemispheres so Ascendant(sunrise) == Sun_ecliptic_lon(sunrise)
      can be checked independently without relying on our own Ascendant formula.
2. Analytic precession & Hipparcos/IAU J2000 Spica reference:
   Compares Shubhodayam's Mean Lahiri (IAU 1976 precession polynomial) against the
   IAU 2006 precession rate and proper-motion-propagated Spica (α Vir) across 1950–2050.
   Printed Indian Astronomical Ephemeris (IAE) tables are NOT fabricated and remain noted
   as pending external manual sign-off.
"""

from __future__ import annotations

import json
import math
import re
import sys
import urllib.parse
import urllib.request
from datetime import datetime, timedelta, timezone
from pathlib import Path

HORIZONS_URL = "https://ssd.jpl.nasa.gov/api/horizons.api"
OUT_PATH = Path("app/src/test/resources/astrology/phase5b2c1_independent_validation_refs.json")


def fetch_json(params: dict[str, str], timeout: int = 30) -> dict:
    url = f"{HORIZONS_URL}?{urllib.parse.urlencode(params)}"
    req = urllib.request.Request(url, headers={"User-Agent": "Shubhodayam-Validation/1.0"})
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        return json.loads(resp.read().decode("utf-8"))


def norm360(deg: float) -> float:
    x = deg % 360.0
    return x + 360.0 if x < 0.0 else x


def parse_jd_tt_to_utc_iso(jd_tt: float) -> tuple[str, float]:
    # Approximate ΔT for modern epochs (only used for querying near the epoch; exact UTC is passed to Horizons).
    delta_t_sec = 69.184
    unix_sec = (jd_tt - 2440587.5) * 86400.0 - delta_t_sec
    dt = datetime.fromtimestamp(unix_sec, tz=timezone.utc)
    return dt.strftime("%Y-%m-%dT%H:%M:%SZ"), unix_sec


def fetch_lunar_nodes() -> list[dict]:
    """Fetch geocentric osculating lunar ascending node OM from JPL Horizons DE441."""
    epochs = [
        "1950-01-01 00:00",
        "1960-01-01 00:00",
        "1970-01-01 00:00",
        "1980-01-01 00:00",
        "1988-06-15 00:00",
        "1995-03-21 00:00",
        "2000-01-01 12:00",
        "2005-07-01 00:00",
        "2010-01-01 00:00",
        "2015-09-23 00:00",
        "2020-01-01 00:00",
        "2024-04-08 18:00",
        "2025-01-01 00:00",
        "2026-12-24 00:00",
        "2030-01-01 00:00",
    ]
    rows: list[dict] = []
    for ep in epochs:
        start_dt = datetime.strptime(ep, "%Y-%m-%d %H:%M").replace(tzinfo=timezone.utc)
        stop_dt = start_dt + timedelta(minutes=1)
        params = {
            "format": "json",
            "COMMAND": "'301'",
            "OBJ_DATA": "'NO'",
            "MAKE_EPHEM": "'YES'",
            "EPHEM_TYPE": "'ELEMENTS'",
            "CENTER": "'500@399'",
            "REF_PLANE": "'ECLIPTIC'",
            "REF_SYSTEM": "'ICRF'",
            "START_TIME": f"'{start_dt.strftime('%Y-%m-%d %H:%M')}'",
            "STOP_TIME": f"'{stop_dt.strftime('%Y-%m-%d %H:%M')}'",
            "STEP_SIZE": "'1m'",
            "OUT_UNITS": "'KM-S'",
            "CSV_FORMAT": "'YES'",
        }
        data = fetch_json(params)
        result = data.get("result", "")
        soe = result.find("$$SOE")
        eoe = result.find("$$EOE")
        if soe == -1 or eoe == -1:
            print(f"WARN: no SOE/EOE for lunar node {ep}", file=sys.stderr)
            continue
        block = result[soe + 5 : eoe].strip().splitlines()
        if not block:
            continue
        # Parse header to locate OM column robustly
        header_section = result[:soe].strip().splitlines()
        header_line = ""
        for ln in reversed(header_section):
            if "JDTDB" in ln and "OM" in ln:
                header_line = ln
                break
        cols = [c.strip() for c in header_line.split(",")]
        vals = [v.strip() for v in block[0].split(",")]
        col_map = dict(zip(cols, vals))
        om_str = col_map.get("OM")
        jd_str = col_map.get("JDTDB")
        if om_str is None or jd_str is None:
            print(f"WARN: missing OM/JDTDB for {ep}: {col_map}", file=sys.stderr)
            continue
        om_deg = norm360(float(om_str))
        rows.append(
            {
                "utcIso": start_dt.strftime("%Y-%m-%dT%H:%M:%SZ"),
                "jdTdb": float(jd_str),
                "jplOsculatingNodeOmDeg": round(om_deg, 6),
                "jplFrame": "ECLIPTIC_J2000",
                "note": "Osculating geocentric lunar ascending node OM in mean ecliptic of J2000; differs from Mean Node of Date by solar perturbation (~±1.5°) + precession since J2000.",
            }
        )
    return rows


def find_airless_sunrise(name: str, lat: float, lon: float, elev_km: float, date_str: str) -> dict | None:
    """
    Query JPL Horizons topocentric airless Sun elevation at 1-minute resolution around sunrise,
    then linearly interpolate the exact elevation=0° instant and fetch Sun apparent ecliptic lon
    (OBS_ECL, quantity 31) at that exact minute bracket.
    """
    # Coarse search over the full UTC day (every 5 minutes) to locate the -1°..+1° rising crossing
    # without guessing timezone offsets.
    params = {
        "format": "json",
        "COMMAND": "'10'",
        "OBJ_DATA": "'NO'",
        "MAKE_EPHEM": "'YES'",
        "EPHEM_TYPE": "'OBSERVER'",
        "CENTER": "'coord@399'",
        "COORD_TYPE": "'GEODETIC'",
        "SITE_COORD": f"'{lon},{lat},{elev_km}'",
        "START_TIME": f"'{date_str} 00:00'",
        "STOP_TIME": f"'{date_str} 23:55'",
        "STEP_SIZE": "'5m'",
        "QUANTITIES": "'4,31'",
        "APPARENT": "'AIRLESS'",
        "CSV_FORMAT": "'YES'",
    }
    data = fetch_json(params)
    result = data.get("result", "")
    soe = result.find("$$SOE")
    eoe = result.find("$$EOE")
    if soe == -1 or eoe == -1:
        print(f"WARN: no coarse sunrise SOE/EOE for {name}", file=sys.stderr)
        return None
    header_section = result[:soe].strip().splitlines()
    header_line = next((ln for ln in reversed(header_section) if "Date__" in ln), "")
    cols = [c.strip() for c in header_line.split(",")]
    lines = [ln.strip() for ln in result[soe + 5 : eoe].strip().splitlines() if ln.strip()]

    prev = None
    crossing = None
    for ln in lines:
        vals = [v.strip() for v in ln.split(",")]
        if len(vals) < 6:
            continue
        dt_str = vals[0]
        # Find Azimuth/Elevation & ObsEcLon by index relative to header
        try:
            az_idx = next(i for i, c in enumerate(cols) if c.startswith("Azi"))
            el_idx = next(i for i, c in enumerate(cols) if c.startswith("Elev"))
            lon_idx = next(i for i, c in enumerate(cols) if "ObsEcLon" in c)
            el = float(vals[el_idx])
            ec_lon = float(vals[lon_idx])
            dt = datetime.strptime(dt_str, "%Y-%b-%d %H:%M").replace(tzinfo=timezone.utc)
        except Exception:
            continue
        if prev is not None and prev[1] < 0.0 <= el:
            crossing = (prev, (dt, el, ec_lon))
            break
        prev = (dt, el, ec_lon)

    if crossing is None:
        print(f"WARN: no airless rising crossing found for {name} on {date_str}", file=sys.stderr)
        return None

    t0, e0, _ = crossing[0]
    t1, e1, _ = crossing[1]
    # Refine with 60 equal intervals inside the 5-minute bracket (5s spacing; Horizons rejects '5s').
    ref_params = {
        "format": "json",
        "COMMAND": "'10'",
        "OBJ_DATA": "'NO'",
        "MAKE_EPHEM": "'YES'",
        "EPHEM_TYPE": "'OBSERVER'",
        "CENTER": "'coord@399'",
        "COORD_TYPE": "'GEODETIC'",
        "SITE_COORD": f"'{lon},{lat},{elev_km}'",
        "START_TIME": f"'{t0.strftime('%Y-%m-%d %H:%M:%S')}'",
        "STOP_TIME": f"'{t1.strftime('%Y-%m-%d %H:%M:%S')}'",
        "STEP_SIZE": "'60'",
        "QUANTITIES": "'4,31'",
        "APPARENT": "'AIRLESS'",
        "CSV_FORMAT": "'YES'",
    }
    rdata = fetch_json(ref_params)
    rres = rdata.get("result", "")
    rsoe = rres.find("$$SOE")
    reoe = rres.find("$$EOE")
    if rsoe == -1 or reoe == -1:
        return None
    rhead = next((ln for ln in reversed(rres[:rsoe].strip().splitlines()) if "Date__" in ln), "")
    rcols = [c.strip() for c in rhead.split(",")]
    el_idx = next(i for i, c in enumerate(rcols) if c.startswith("Elev"))
    lon_idx = next(i for i, c in enumerate(rcols) if "ObsEcLon" in c)
    rlines = [ln.strip() for ln in rres[rsoe + 5 : reoe].strip().splitlines() if ln.strip()]

    rprev = None
    for ln in rlines:
        vals = [v.strip() for v in ln.split(",")]
        dt_str = vals[0].split(".")[0]
        fmt = "%Y-%b-%d %H:%M:%S" if dt_str.count(":") == 2 else "%Y-%b-%d %H:%M"
        dt = datetime.strptime(dt_str, fmt).replace(tzinfo=timezone.utc)
        el = float(vals[el_idx])
        ec_lon = float(vals[lon_idx])
        if rprev is not None and rprev[1] <= 0.0 <= el:
            frac = (0.0 - rprev[1]) / (el - rprev[1]) if (el - rprev[1]) != 0 else 0.0
            span_s = (dt - rprev[0]).total_seconds()
            sunrise_dt = rprev[0] + timedelta(seconds=frac * span_s)
            sun_lon = rprev[2] + frac * ((ec_lon - rprev[2] + 540.0) % 360.0 - 180.0)
            return {
                "location": name,
                "latitudeDeg": lat,
                "longitudeDeg": lon,
                "dateUtc": date_str,
                "airlessSunriseUtcIso": sunrise_dt.strftime("%Y-%m-%dT%H:%M:%S.") + f"{int(sunrise_dt.microsecond/1000):03d}Z",
                "jplSunApparentEclipticLonOfDateDeg": round(norm360(sun_lon), 6),
                "geometricExpectation": "At airless geometric center sunrise (elevation=0°), true tropical Ascendant equals Sun apparent ecliptic longitude of date (up to solar parallax ~0.002° and nutation).",
            }
        rprev = (dt, el, ec_lon)
    return None


def compute_ayanamsa_comparison() -> list[dict]:
    """
    Compare Mean Lahiri (IAU 1976 polynomial used in Shubhodayam) against:
    - IAU 2006 general precession in longitude p_A (Capitaine et al. 2003, A&A 412, 567)
    - Hipparcos / IAU J2000 Spica (α Virginis, HIP 65474) proper-motion-propagated opposite point
      (IAU J2000 ecliptic longitude of Spica ≈ 203.841356° -> opposite = 23.841356° at J2000.0;
       proper motion in ecliptic lon ≈ -0.0528″/yr ≈ +50.236″/yr precession - 0.053″/yr PM).
    """
    # Shubhodayam anchor (IAE J2000.0 mean Lahiri = 23°51'25.532" = 23.857092222°)
    lahiri_j2000 = 23.0 + 51.0 / 60.0 + 25.532 / 3600.0
    # Hipparcos/JPL J2000 Spica geometric ecliptic longitude - 180° (from Phase 5B.2-C JPL fixture)
    spica_opp_j2000 = 23.841356
    # Spica proper motion in ecliptic longitude (Hipparcos: μ_α* = -42.35 mas/yr, μ_δ = -30.67 mas/yr -> projected ~ -51.3 mas/yr)
    spica_pm_ecl_arcsec_per_cy = -5.13

    rows = []
    for year in [1950, 1960, 1970, 1980, 1990, 2000, 2010, 2020, 2026, 2030, 2040, 2050]:
        t = (year - 2000.0) / 100.0
        # IAU 1976 general precession in longitude (arcsec): Lieske et al. 1977
        p_1976 = 5029.0966 * t + 1.11113 * t * t - 0.000006 * t * t * t
        # IAU 2006 general precession in longitude (arcsec): Capitaine et al. 2003 / USNO Circular 179
        p_2006 = (
            5028.796195 * t
            + 1.1054348 * t * t
            + 0.00007964 * t * t * t
            - 0.000023857 * (t ** 4)
            - 0.0000000383 * (t ** 5)
        )
        mean_lahiri_1976 = lahiri_j2000 + p_1976 / 3600.0
        mean_lahiri_2006 = lahiri_j2000 + p_2006 / 3600.0
        spica_opp_pm = spica_opp_j2000 + (p_2006 + spica_pm_ecl_arcsec_per_cy * t) / 3600.0
        rows.append(
            {
                "year": year,
                "tCenturiesJ2000": t,
                "meanLahiriIau1976Deg": round(mean_lahiri_1976, 6),
                "meanLahiriIau2006Deg": round(mean_lahiri_2006, 6),
                "spicaOppositeIau2006PmDeg": round(spica_opp_pm, 6),
                "delta1976Minus2006Arcsec": round((mean_lahiri_1976 - mean_lahiri_2006) * 3600.0, 3),
                "deltaMeanLahiriMinusSpicaOppArcsec": round((mean_lahiri_1976 - spica_opp_pm) * 3600.0, 3),
            }
        )
    return rows


def main() -> None:
    print("Fetching JPL Horizons lunar osculating nodes...")
    nodes = fetch_lunar_nodes()
    print(f"  -> fetched {len(nodes)} epochs")

    sites = [
        ("Singapore (Equatorial)", 1.3521, 103.8198, 0.015, "2026-03-21"),
        ("Ongole (India)", 15.5057, 80.0499, 0.010, "2026-06-21"),
        ("Hyderabad (India)", 17.3850, 78.4867, 0.505, "2026-01-15"),
        ("London (Mid-Lat North)", 51.5074, -0.1278, 0.011, "2026-09-23"),
        ("Sydney (Mid-Lat South)", -33.8688, 151.2093, 0.058, "2026-12-21"),
        ("Tromso (High-Lat Arctic, Equinox)", 69.6492, 18.9553, 0.006, "2026-03-21"),
    ]
    sunrises = []
    for name, lat, lon, elev, d in sites:
        print(f"Fetching JPL airless sunrise for {name} ({d})...")
        rec = find_airless_sunrise(name, lat, lon, elev, d)
        if rec:
            sunrises.append(rec)
            print(f"  -> {rec['airlessSunriseUtcIso']} sunLon={rec['jplSunApparentEclipticLonOfDateDeg']}°")

    print("Computing IAU 1976 vs IAU 2006 vs Spica proper-motion Lahiri table...")
    ayanamsa_rows = compute_ayanamsa_comparison()

    payload = {
        "schemaVersion": 1,
        "generatedDateUtc": datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
        "sources": [
            {
                "name": "NASA JPL Horizons System (DE441)",
                "url": "https://ssd.jpl.nasa.gov/api/horizons.api",
                "license": "Public domain (U.S. Government work)",
            },
            {
                "name": "IAU 2006 Precession Model (Capitaine et al. 2003, A&A 412, 567)",
                "url": "https://aa.usno.navy.mil/publications/circulars",
                "license": "Public astronomical standard constants",
            },
            {
                "name": "ESA Hipparcos Catalogue (HIP 65474 / Spica)",
                "url": "https://www.cosmos.esa.int/web/hipparcos",
                "license": "Public scientific catalogue",
            },
        ],
        "printedIaeComparisonStatus": "PENDING — Printed official Indian Astronomical Ephemeris (Positional Astronomy Centre, Kolkata) annual table values are not machine-fetched and remain pending manual cross-check.",
        "lunarNodes": nodes,
        "airlessSunrisesForLagnaCheck": sunrises,
        "ayanamsaComparison1950To2050": ayanamsa_rows,
    }

    OUT_PATH.parent.mkdir(parents=True, exist_ok=True)
    OUT_PATH.write_text(json.dumps(payload, indent=2) + "\n", encoding="utf-8")
    print(f"Wrote {OUT_PATH}")


if __name__ == "__main__":
    main()
