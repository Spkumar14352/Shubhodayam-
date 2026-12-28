#!/usr/bin/env python3
"""
Independent Python reference fixture generator for Phase 5B.2-E Vimshottari Dasha.

Uses textbook Vimshottari rules and arbitrary-precision Decimal arithmetic — completely
independent of the Kotlin implementation. Preserves full IEEE-754 precision for longitudes
so boundary tests never suffer artificial JSON float truncation.
"""

from datetime import datetime, timezone
from decimal import Decimal, getcontext, ROUND_HALF_UP
import json
from pathlib import Path

getcontext().prec = 40

CYCLE = [
    ("KETU", 7),
    ("VENUS", 20),
    ("SUN", 6),
    ("MOON", 10),
    ("MARS", 7),
    ("RAHU", 18),
    ("JUPITER", 16),
    ("SATURN", 19),
    ("MERCURY", 17),
]

LORD_YEARS = dict(CYCLE)
TOTAL_YEARS = Decimal(120)
NAK_SPAN = Decimal(40) / Decimal(3)  # exact 13°20'

NAKSHATRAS = [
    "Ashwini", "Bharani", "Krittika", "Rohini", "Mrigashira", "Ardra",
    "Punarvasu", "Pushya", "Ashlesha", "Magha", "Purva Phalguni", "Uttara Phalguni",
    "Hasta", "Chitra", "Swati", "Vishakha", "Anuradha", "Jyeshtha",
    "Mula", "Purva Ashadha", "Uttara Ashadha", "Shravana", "Dhanishta", "Shatabhisha",
    "Purva Bhadrapada", "Uttara Bhadrapada", "Revati",
]

YEAR_CONVENTIONS = {
    "MEAN_JULIAN_365_25": 31_557_600,
    "SAVANA_360": 31_104_000,
    "MEAN_TROPICAL_365_2422": 31_556_926,
}


def rotated_cycle(lord: str):
    idx = next(i for i, (l, _) in enumerate(CYCLE) if l == lord)
    return [CYCLE[(idx + o) % len(CYCLE)] for o in range(len(CYCLE))]


def round_half_up_int(d: Decimal) -> int:
    return int(d.quantize(Decimal("1"), rounding=ROUND_HALF_UP))


def compute_dasha(birth_iso: str, moon_deg: float, conv_id: str, include_nested: bool = False):
    sec_per_year = YEAR_CONVENTIONS[conv_id]
    birth_dt = datetime.fromisoformat(birth_iso.replace("Z", "+00:00")).astimezone(timezone.utc)
    birth_sec = int(birth_dt.timestamp())

    norm_deg = moon_deg % 360.0
    nak_idx = int(Decimal(str(norm_deg)) // NAK_SPAN)
    nak_idx = max(0, min(26, nak_idx))
    nak_num = nak_idx + 1
    lord = CYCLE[nak_idx % 9][0]
    full_years = LORD_YEARS[lord]

    start_deg = Decimal(nak_idx) * NAK_SPAN
    elapsed_deg = Decimal(str(norm_deg)) - start_deg
    if elapsed_deg < 0:
        elapsed_deg = Decimal(0)
    if elapsed_deg > NAK_SPAN:
        elapsed_deg = NAK_SPAN

    elapsed_frac = elapsed_deg / NAK_SPAN
    full_sec = full_years * sec_per_year
    elapsed_sec = max(0, min(full_sec, round_half_up_int(Decimal(full_sec) * elapsed_frac)))
    remaining_sec = full_sec - elapsed_sec

    theo_start_sec = birth_sec - elapsed_sec
    first_end_sec = birth_sec + remaining_sec

    mahadashas = []
    is_partial = elapsed_sec > 0
    mahadashas.append({
        "lord": lord,
        "startSec": birth_sec,
        "endSec": first_end_sec,
        "theoreticalFullStartSec": theo_start_sec,
        "theoreticalFullEndSec": first_end_sec,
        "isPartialBirthPeriod": is_partial,
    })

    cursor = first_end_sec
    rot = rotated_cycle(lord)
    for l_name, yrs in rot[1:]:
        dur = yrs * sec_per_year
        mahadashas.append({
            "lord": l_name,
            "startSec": cursor,
            "endSec": cursor + dur,
            "theoreticalFullStartSec": cursor,
            "theoreticalFullEndSec": cursor + dur,
            "isPartialBirthPeriod": False,
        })
        cursor += dur

    if is_partial:
        mahadashas.append({
            "lord": lord,
            "startSec": cursor,
            "endSec": cursor + elapsed_sec,
            "theoreticalFullStartSec": cursor,
            "theoreticalFullEndSec": cursor + full_sec,
            "isPartialBirthPeriod": False,
        })

    nested_antars = []
    nested_pratyantars = []
    if include_nested:
        parent_full_sec = first_end_sec - theo_start_sec
        a_cursor = theo_start_sec
        a_alloc = 0
        a_rot = rotated_cycle(lord)
        for i, (al, ayrs) in enumerate(a_rot):
            if i == len(a_rot) - 1:
                adur = parent_full_sec - a_alloc
            else:
                adur = round_half_up_int((Decimal(parent_full_sec) * Decimal(ayrs)) / TOTAL_YEARS)
                adur = max(0, min(parent_full_sec - a_alloc, adur))
            a_alloc += adur
            a_end = a_cursor + adur
            if a_end > birth_sec:
                a_partial = a_cursor < birth_sec
                a_disp_start = birth_sec if a_partial else a_cursor
                a_disp_end = min(a_end, first_end_sec)
                if a_disp_end > a_disp_start:
                    nested_antars.append({
                        "lord": al,
                        "startSec": a_disp_start,
                        "endSec": a_disp_end,
                        "theoreticalFullStartSec": a_cursor,
                        "theoreticalFullEndSec": a_end,
                        "isPartialBirthPeriod": a_partial,
                    })
                    if len(nested_antars) == 1:
                        # Also record Pratyantardashas for the birth Antardasha
                        p_cursor = a_cursor
                        p_alloc = 0
                        p_rot = rotated_cycle(al)
                        for j, (pl, pyrs) in enumerate(p_rot):
                            if j == len(p_rot) - 1:
                                pdur = adur - p_alloc
                            else:
                                pdur = round_half_up_int((Decimal(adur) * Decimal(pyrs)) / TOTAL_YEARS)
                                pdur = max(0, min(adur - p_alloc, pdur))
                            p_alloc += pdur
                            p_end = p_cursor + pdur
                            if p_end > birth_sec:
                                p_partial = p_cursor < birth_sec
                                p_disp_start = birth_sec if p_partial else p_cursor
                                p_disp_end = min(p_end, a_disp_end)
                                if p_disp_end > p_disp_start:
                                    nested_pratyantars.append({
                                        "lord": pl,
                                        "startSec": p_disp_start,
                                        "endSec": p_disp_end,
                                        "theoreticalFullStartSec": p_cursor,
                                        "theoreticalFullEndSec": p_end,
                                        "isPartialBirthPeriod": p_partial,
                                    })
                            p_cursor = p_end
            a_cursor = a_end

    return {
        "birthIsoUtc": birth_iso,
        "moonSiderealDeg": norm_deg,
        "yearConvention": conv_id,
        "expectedNakshatraNumber": nak_num,
        "expectedNakshatraName": NAKSHATRAS[nak_idx],
        "expectedStartingLord": lord,
        "expectedFullYears": full_years,
        "elapsedSeconds": elapsed_sec,
        "remainingSeconds": remaining_sec,
        "theoreticalFullStartSec": theo_start_sec,
        "firstMahadashaEndSec": first_end_sec,
        "expectedTotalTimelineSeconds": 120 * sec_per_year,
        "mahadashas": mahadashas,
        "birthMahadashaAntardashas": nested_antars,
        "birthAntardashaPratyantardashas": nested_pratyantars,
    }


def main():
    # 1. All 27 Nakshatra midpoints
    nakshatra_cases = []
    for idx in range(27):
        mid_deg = float((Decimal(idx) + Decimal("0.5")) * NAK_SPAN)
        nakshatra_cases.append({
            "number": idx + 1,
            "name": NAKSHATRAS[idx],
            "midpointDeg": mid_deg,
            "expectedLord": CYCLE[idx % 9][0],
            "expectedYears": CYCLE[idx % 9][1],
        })

    # 2. 28 diverse synthetic birth profiles spanning all 9 lords, boundaries, wraparound, leap years, TZs, and conventions
    raw_profiles = [
        ("p01_ketu_exact_start", "1990-01-15T06:00:00Z", 0.0, "MEAN_JULIAN_365_25", "Asia/Kolkata", True),
        ("p02_ketu_mid_ashwini", "1985-05-10T12:30:00Z", 6.666666666666667, "MEAN_JULIAN_365_25", "Asia/Kolkata", True),
        ("p03_venus_bharani", "1992-08-21T03:15:00Z", 18.5, "MEAN_JULIAN_365_25", "Asia/Kolkata", True),
        ("p04_sun_krittika", "1978-11-04T18:45:00Z", 31.25, "MEAN_JULIAN_365_25", "America/New_York", True),
        ("p05_moon_rohini", "2000-02-29T00:00:00Z", 45.75, "MEAN_JULIAN_365_25", "UTC", True),  # leap day
        ("p06_mars_mrigashira", "2024-02-29T23:59:00Z", 58.125, "MEAN_JULIAN_365_25", "Europe/London", True),  # leap day
        ("p07_rahu_ardra", "1969-07-20T20:17:00Z", 73.33333333333333, "MEAN_JULIAN_365_25", "America/New_York", True),
        ("p08_jupiter_punarvasu", "1995-03-14T09:20:00Z", 86.0, "MEAN_JULIAN_365_25", "Asia/Kolkata", True),
        ("p09_saturn_pushya", "1988-12-31T23:30:00Z", 100.4, "MEAN_JULIAN_365_25", "Australia/Sydney", True),
        ("p10_mercury_ashlesha", "2005-06-07T04:10:00Z", 112.9, "MEAN_JULIAN_365_25", "Asia/Kolkata", True),
        ("p11_ketu_magha", "1974-09-09T11:11:00Z", 125.0, "SAVANA_360", "Asia/Kolkata", True),
        ("p12_venus_pphalguni", "1999-12-31T18:29:59Z", 141.75, "SAVANA_360", "Asia/Kolkata", True),
        ("p13_sun_uphalguni", "1950-01-26T04:30:00Z", 152.5, "MEAN_TROPICAL_365_2422", "Asia/Kolkata", True),
        ("p14_moon_hasta", "2010-10-10T10:10:10Z", 168.2, "MEAN_TROPICAL_365_2422", "Europe/London", True),
        ("p15_mars_chitra", "1982-04-02T14:22:00Z", 180.0, "MEAN_JULIAN_365_25", "UTC", False),
        ("p16_rahu_swati", "1997-08-15T00:00:00Z", 195.8, "SAVANA_360", "Asia/Kolkata", False),
        ("p17_jupiter_vishakha", "1964-02-18T06:45:00Z", 209.1, "MEAN_TROPICAL_365_2422", "America/New_York", False),
        ("p18_saturn_anuradha", "2003-07-04T15:00:00Z", 220.6, "MEAN_JULIAN_365_25", "Asia/Kolkata", False),
        ("p19_mercury_jyeshtha", "1976-11-28T07:55:00Z", 233.25, "MEAN_JULIAN_365_25", "Australia/Sydney", False),
        ("p20_ketu_mula", "2015-01-01T00:01:00Z", 240.0, "MEAN_JULIAN_365_25", "UTC", False),
        ("p21_venus_pashadha", "1991-06-21T12:00:00Z", 260.45, "MEAN_JULIAN_365_25", "Asia/Kolkata", False),
        ("p22_sun_uashadha", "1980-09-22T21:05:00Z", 271.15, "SAVANA_360", "Europe/London", False),
        ("p23_moon_shravana", "2020-03-20T03:50:00Z", 285.9, "MEAN_JULIAN_365_25", "Asia/Kolkata", False),
        ("p24_mars_dhanishta", "1958-10-12T17:15:00Z", 299.95, "MEAN_JULIAN_365_25", "America/New_York", False),
        ("p25_rahu_shatabhisha", "2030-05-05T08:08:00Z", 312.3, "MEAN_TROPICAL_365_2422", "Asia/Kolkata", False),
        ("p26_jupiter_pbhadra", "1947-08-14T18:30:00Z", 327.0, "MEAN_JULIAN_365_25", "Asia/Kolkata", False),
        ("p27_saturn_ubhadra", "2008-12-25T05:30:00Z", 340.5, "MEAN_JULIAN_365_25", "Asia/Kolkata", False),
        ("p28_mercury_revati_wrap", "2022-09-18T19:45:00Z", 359.995, "MEAN_JULIAN_365_25", "Asia/Kolkata", True),
    ]

    profiles = []
    for pid, iso, deg, conv, tz, nested in raw_profiles:
        entry = compute_dasha(iso, deg, conv, include_nested=nested)
        entry["id"] = pid
        entry["displayTimeZoneId"] = tz
        profiles.append(entry)

    out_path = Path(__file__).resolve().parent.parent / "app" / "src" / "test" / "resources" / "astrology" / "phase5b2e_reference_fixtures.json"
    out_path.parent.mkdir(parents=True, exist_ok=True)
    payload = {
        "schemaVersion": "5b2e-ref-v1",
        "source": "Independent Python Decimal Vimshottari reference implementation (textbook Parashari 120-year sequence)",
        "yearConventions": YEAR_CONVENTIONS,
        "nakshatraMidpoints": nakshatra_cases,
        "profiles": profiles,
    }
    out_path.write_text(json.dumps(payload, indent=2) + "\n", encoding="utf-8")
    print(f"Wrote {out_path} ({len(nakshatra_cases)} nakshatras, {len(profiles)} profiles)")


if __name__ == "__main__":
    main()
