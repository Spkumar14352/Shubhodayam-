#!/usr/bin/env python3
"""
Independent textbook reference fixture generator for Shubhodayam Phase 5B.2-D.

Implements pure Parashari D9 Navamsa, Equal House, Equal-Span Bhava Chalit,
and Meeus Ch. 13 Midheaven (MC) equations from first principles — completely
independent of the Android Kotlin production engine being tested.

Output: app/src/test/resources/astrology/phase5b2d_reference_fixtures.json
Licence: Synthetic mathematical reference fixtures (CC0 / internal QA).
"""

import json
import math
from pathlib import Path

SIGN_NAMES = [
    "Mesha", "Vrishabha", "Mithuna", "Karka",
    "Simha", "Kanya", "Tula", "Vrischika",
    "Dhanu", "Makara", "Kumbha", "Meena",
]

# Parashari element / modality rule (equivalent formulation to Movable/Fixed/Dual):
# Fire (0,4,8) -> Aries (0); Earth (1,5,9) -> Capricorn (9);
# Air (2,6,10) -> Libra (6); Water (3,7,11) -> Cancer (3).
# Independently cross-verifies Movable/Fixed/Dual starting sign rule!
ELEMENT_START_SIGN = {
    0: 0,  # Fire signs start in Mesha
    1: 9,  # Earth signs start in Makara
    2: 6,  # Air signs start in Tula
    3: 3,  # Water signs start in Karka
}


def norm_deg(deg: float) -> float:
    return deg % 360.0


def navamsa_by_element_rule(sidereal_deg: float) -> dict:
    """Computes D9 Navamsa using the independent Fire/Earth/Air/Water element rule."""
    lon = norm_deg(sidereal_deg)
    d1_sign = int(lon // 30.0)
    deg_in_sign = lon - d1_sign * 30.0
    # Integer arcseconds avoid binary float drift at exact 3°20' = 12000" boundaries.
    arcsec_in_sign = round(deg_in_sign * 3600.0, 6)
    part_zero = min(8, max(0, int((arcsec_in_sign + 1e-4) // 12000.0)))
    start_sign = ELEMENT_START_SIGN[d1_sign % 4]
    d9_sign = (start_sign + part_zero) % 12
    global_idx = d1_sign * 9 + part_zero
    return {
        "siderealDeg": lon,
        "d1SignIndex": d1_sign,
        "d1SignName": SIGN_NAMES[d1_sign],
        "navamsaPart": part_zero + 1,
        "globalNavamsaIndex": global_idx,
        "d9SignIndex": d9_sign,
        "d9SignName": SIGN_NAMES[d9_sign],
        "isVargottama": d1_sign == d9_sign,
    }


def equal_asc_cusp_houses(asc_deg: float) -> list:
    asc = norm_deg(asc_deg)
    houses = []
    for k in range(1, 13):
        start = norm_deg(asc + (k - 1) * 30.0)
        mid = norm_deg(start + 15.0)
        end = norm_deg(start + 30.0)
        houses.append({
            "houseNumber": k,
            "startDeg": round(start, 6),
            "midDeg": round(mid, 6),
            "endDeg": round(end, 6),
        })
    return houses


def equal_lagna_midpoint_chalit(asc_deg: float) -> list:
    asc = norm_deg(asc_deg)
    houses = []
    for k in range(1, 13):
        mid = norm_deg(asc + (k - 1) * 30.0)
        start = norm_deg(mid - 15.0)
        end = norm_deg(mid + 15.0)
        houses.append({
            "houseNumber": k,
            "startDeg": round(start, 6),
            "midDeg": round(mid, 6),
            "endDeg": round(end, 6),
        })
    return houses


def meeus_midheaven_deg(ramc_deg: float, obliquity_deg: float) -> float:
    th = math.radians(norm_deg(ramc_deg))
    ep = math.radians(obliquity_deg)
    mc = math.atan2(math.sin(th), math.cos(th) * math.cos(ep))
    return round(norm_deg(math.degrees(mc)), 8)


def main():
    # 1. Exhaustive 108 Navamsa midpoints (every 3°20' subdivision across 0°..360°)
    all_108 = []
    for global_idx in range(108):
        midpoint_deg = (global_idx + 0.5) * (30.0 / 9.0)
        all_108.append(navamsa_by_element_rule(midpoint_deg))

    # Verify exact traditional count of Vargottama subdivisions = 12 (1 per Rashi)
    vargottama_count = sum(1 for row in all_108 if row["isVargottama"])
    assert vargottama_count == 12, f"Expected 12 Vargottama subdivisions, got {vargottama_count}"

    # 2. Classic boundary & wraparound test vectors
    boundary_vectors = [
        navamsa_by_element_rule(0.0),
        navamsa_by_element_rule(3.3332),
        navamsa_by_element_rule(3.3333333333333335),
        navamsa_by_element_rule(13.333333333333334),
        navamsa_by_element_rule(29.9999),
        navamsa_by_element_rule(30.0),
        navamsa_by_element_rule(45.0),     # Vrishabha 15° -> Vrishabha (Fixed Vargottama!)
        navamsa_by_element_rule(88.0),     # Mithuna 28° -> Mithuna (Dual Vargottama!)
        navamsa_by_element_rule(120.0),    # Simha 0° -> Mesha
        navamsa_by_element_rule(239.9999), # Vrischika 29°59' -> Meena
        navamsa_by_element_rule(359.9999), # Meena 29°59' -> Meena (Dual Vargottama!)
        navamsa_by_element_rule(360.0),    # Wraparound -> Mesha 0° -> Mesha
    ]

    # 3. Bhava test fixtures including zodiac wraparound (Asc = 355° & Asc = 5°)
    bhava_fixtures = [
        {
            "id": "asc_wraparound_355",
            "ascSiderealDeg": 355.0,
            "equalAscCusp": equal_asc_cusp_houses(355.0),
            "equalLagnaMidpointChalit": equal_lagna_midpoint_chalit(355.0),
        },
        {
            "id": "asc_wraparound_005",
            "ascSiderealDeg": 5.0,
            "equalAscCusp": equal_asc_cusp_houses(5.0),
            "equalLagnaMidpointChalit": equal_lagna_midpoint_chalit(5.0),
        },
        {
            "id": "asc_mid_sign_137_5",
            "ascSiderealDeg": 137.5,
            "equalAscCusp": equal_asc_cusp_houses(137.5),
            "equalLagnaMidpointChalit": equal_lagna_midpoint_chalit(137.5),
        },
    ]

    # 4. Meeus Ch. 13 Midheaven (MC) reference vectors across all 4 quadrants
    mc_fixtures = [
        {"ramcDeg": 0.0, "obliquityDeg": 23.4392911, "expectedMcTropicalDeg": meeus_midheaven_deg(0.0, 23.4392911)},
        {"ramcDeg": 45.0, "obliquityDeg": 23.4392911, "expectedMcTropicalDeg": meeus_midheaven_deg(45.0, 23.4392911)},
        {"ramcDeg": 90.0, "obliquityDeg": 23.4392911, "expectedMcTropicalDeg": meeus_midheaven_deg(90.0, 23.4392911)},
        {"ramcDeg": 135.0, "obliquityDeg": 23.4392911, "expectedMcTropicalDeg": meeus_midheaven_deg(135.0, 23.4392911)},
        {"ramcDeg": 180.0, "obliquityDeg": 23.4392911, "expectedMcTropicalDeg": meeus_midheaven_deg(180.0, 23.4392911)},
        {"ramcDeg": 250.0, "obliquityDeg": 23.44, "expectedMcTropicalDeg": meeus_midheaven_deg(250.0, 23.44)},
        {"ramcDeg": 315.0, "obliquityDeg": 23.44, "expectedMcTropicalDeg": meeus_midheaven_deg(315.0, 23.44)},
    ]

    payload = {
        "schemaVersion": "phase5b2d-ref-1.0",
        "source": "Independent synthetic textbook calculations (Fire/Earth/Air/Water element rule + Meeus Ch. 13 MC)",
        "licence": "CC0 / Internal Synthetic QA Fixtures",
        "generatedFromKotlinEngine": False,
        "all108Navamsas": all_108,
        "boundaryVectors": boundary_vectors,
        "bhavaFixtures": bhava_fixtures,
        "midheavenFixtures": mc_fixtures,
    }

    out_path = Path("app/src/test/resources/astrology/phase5b2d_reference_fixtures.json")
    out_path.parent.mkdir(parents=True, exist_ok=True)
    out_path.write_text(json.dumps(payload, indent=2) + "\n", encoding="utf-8")
    print(f"Wrote {out_path} with {len(all_108)} Navamsa subdivisions, {len(boundary_vectors)} boundaries, {len(bhava_fixtures)} Bhava sets, {len(mc_fixtures)} MC vectors.")


if __name__ == "__main__":
    main()
