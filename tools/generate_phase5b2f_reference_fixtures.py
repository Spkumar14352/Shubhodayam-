#!/usr/bin/env python3
"""Independent reference fixture generator for Phase 5B.2-F Marriage Compatibility.

Generates exhaustive 27x27 (729) Nakshatra & 12x12 (144) Rashi Ashtakoota/Porutham
checksums plus >= 28 diverse synthetic comparison cases covering:
- Exact same Nakshatra / Rashi pairs (max 36 where Nadi/etc. differ, 0 Nadi when same)
- Directional swaps (Varna & Gana asymmetry)
- Fractional Vashya (0.5 / 1.0 / 1.5) & dual-sign 15° boundaries (Sagittarius & Capricorn)
- Fractional Graha Maitri (0.5) & Tara (1.5)
- Exhaustive 14x14 Yoni symmetry & sworn-enemy 0s
- Rajju 5-group & Vedha opposing pairs
- Approximate and unknown birth-time boundary test metadata
"""
from __future__ import annotations

import json
import os
from pathlib import Path

VARNA_MAP = {
    0: 2, 1: 1, 2: 0, 3: 3, 4: 2, 5: 1,
    6: 0, 7: 3, 8: 2, 9: 1, 10: 0, 11: 3,
}

VASHYA_NAMES = ["CHATUSHPADA", "MANAVA", "JALACHARA", "VANACHARA", "KEETA"]
VASHYA_MATRIX = [
    [2.0, 1.0, 1.0, 0.5, 1.0],
    [1.0, 2.0, 1.5, 0.0, 1.0],
    [1.0, 1.5, 2.0, 1.0, 1.0],
    [0.5, 0.0, 1.0, 2.0, 0.0],
    [1.0, 1.0, 1.0, 0.0, 2.0],
]

def vashya_for_lon(lon: float) -> int:
    lon = lon % 360.0
    r = int(lon // 30.0)
    d = lon - r * 30.0
    if r in (0, 1):
        return 0
    if r in (2, 5, 6, 10):
        return 1
    if r in (3, 11):
        return 2
    if r == 4:
        return 3
    if r == 7:
        return 4
    if r == 8:
        return 1 if d < 15.0 else 0
    return 0 if d < 15.0 else 2  # r == 9

NAK_YONI = [
    0, 1, 2, 3, 3, 4, 5, 2, 5,
    6, 6, 7, 8, 9, 8, 9, 10, 10,
    4, 11, 12, 11, 13, 0, 13, 7, 1,
]
YONI_MATRIX = [
    [4, 2, 2, 3, 2, 2, 2, 1, 0, 1, 3, 3, 2, 1],
    [2, 4, 3, 3, 2, 2, 2, 2, 3, 1, 2, 3, 2, 0],
    [2, 3, 4, 2, 1, 2, 1, 3, 3, 1, 2, 0, 3, 1],
    [3, 3, 2, 4, 2, 1, 1, 1, 1, 2, 2, 2, 0, 2],
    [2, 2, 1, 2, 4, 2, 1, 2, 2, 1, 0, 2, 1, 1],
    [2, 2, 2, 1, 2, 4, 0, 2, 2, 1, 3, 3, 2, 1],
    [2, 2, 1, 1, 1, 0, 4, 2, 2, 2, 2, 2, 1, 2],
    [1, 2, 3, 1, 2, 2, 2, 4, 3, 0, 3, 2, 2, 1],
    [0, 3, 3, 1, 2, 2, 2, 3, 4, 1, 2, 2, 2, 1],
    [1, 1, 1, 2, 1, 1, 2, 0, 1, 4, 1, 1, 2, 1],
    [3, 2, 2, 2, 0, 3, 2, 3, 2, 1, 4, 2, 2, 1],
    [3, 3, 0, 2, 2, 3, 2, 2, 2, 1, 2, 4, 3, 2],
    [2, 2, 3, 0, 1, 2, 1, 2, 2, 2, 2, 3, 4, 2],
    [1, 0, 1, 2, 1, 1, 2, 1, 1, 1, 1, 2, 2, 4],
]

RASHI_LORD = {
    0: "MARS", 1: "VENUS", 2: "MERCURY", 3: "MOON", 4: "SUN", 5: "MERCURY",
    6: "VENUS", 7: "MARS", 8: "JUPITER", 9: "SATURN", 10: "SATURN", 11: "JUPITER",
}
FRIENDS = {
    "SUN": {"MOON", "MARS", "JUPITER"},
    "MOON": {"SUN", "MERCURY"},
    "MARS": {"SUN", "MOON", "JUPITER"},
    "MERCURY": {"SUN", "VENUS"},
    "JUPITER": {"SUN", "MOON", "MARS"},
    "VENUS": {"MERCURY", "SATURN"},
    "SATURN": {"MERCURY", "VENUS"},
}
ENEMIES = {
    "SUN": {"VENUS", "SATURN"},
    "MOON": set(),
    "MARS": {"MERCURY"},
    "MERCURY": {"MOON"},
    "JUPITER": {"MERCURY", "VENUS"},
    "VENUS": {"SUN", "MOON"},
    "SATURN": {"SUN", "MOON", "MARS"},
}

def rel(a: str, b: str) -> str:
    if a == b or b in FRIENDS[a]:
        return "F"
    if b in ENEMIES[a]:
        return "E"
    return "N"

def graha_maitri(r_a: int, r_b: int) -> float:
    la, lb = RASHI_LORD[r_a], RASHI_LORD[r_b]
    if la == lb:
        return 5.0
    rab, rba = rel(la, lb), rel(lb, la)
    pair = {rab, rba}
    if rab == "F" and rba == "F":
        return 5.0
    if pair == {"F", "N"}:
        return 4.0
    if rab == "N" and rba == "N":
        return 3.0
    if pair == {"F", "E"}:
        return 1.0
    if pair == {"N", "E"}:
        return 0.5
    return 0.0

DEVA = {1, 5, 7, 8, 13, 15, 17, 22, 27}
MANUSHYA = {2, 4, 6, 11, 12, 20, 21, 25, 26}

def gana(n: int) -> str:
    if n in DEVA:
        return "DEVA"
    if n in MANUSHYA:
        return "MANUSHYA"
    return "RAKSHASA"

def gana_score(b: int, g: int) -> float:
    gb, gg = gana(b), gana(g)
    if gb == gg:
        return 6.0
    if gb == "DEVA" and gg == "MANUSHYA":
        return 6.0
    if gb == "MANUSHYA" and gg == "DEVA":
        return 5.0
    if gb == "RAKSHASA" and gg == "DEVA":
        return 1.0
    return 0.0

def tara_rem(a: int, b: int) -> int:
    dist = ((b - a) % 27 + 27) % 27 + 1
    return ((dist - 1) % 9) + 1

def tara_score(a: int, b: int) -> float:
    ok_ab = tara_rem(a, b) not in {3, 5, 7}
    ok_ba = tara_rem(b, a) not in {3, 5, 7}
    if ok_ab and ok_ba:
        return 3.0
    if ok_ab or ok_ba:
        return 1.5
    return 0.0

def bhakoot_score(r_a: int, r_b: int) -> float:
    fwd = ((r_b - r_a) % 12 + 12) % 12 + 1
    rev = ((r_a - r_b) % 12 + 12) % 12 + 1
    lo, hi = min(fwd, rev), max(fwd, rev)
    return 7.0 if (lo, hi) in {(1, 1), (1, 7), (3, 11), (4, 10)} else 0.0

def nadi(n: int) -> int:
    idx = n - 1
    row, col = divmod(idx, 3)
    return col if row % 2 == 0 else (2 - col)

def nadi_score(a: int, b: int) -> float:
    return 8.0 if nadi(a) != nadi(b) else 0.0

def score_pair(b_r: int, b_n: int, b_v: int, g_r: int, g_n: int, g_v: int) -> dict:
    parts = {
        "VARNA": 1.0 if VARNA_MAP[g_r] >= VARNA_MAP[b_r] else 0.0,
        "VASHYA": VASHYA_MATRIX[b_v][g_v],
        "TARA": tara_score(b_n, g_n),
        "YONI": float(YONI_MATRIX[NAK_YONI[b_n - 1]][NAK_YONI[g_n - 1]]),
        "GRAHA_MAITRI": graha_maitri(b_r, g_r),
        "GANA": gana_score(b_n, g_n),
        "BHAKOOT": bhakoot_score(b_r, g_r),
        "NADI": nadi_score(b_n, g_n),
    }
    parts["TOTAL"] = sum(parts.values())
    return parts

RAJJU = [
    "PAADA", "KATI", "NABHI", "KANTHA", "SIRO", "KANTHA", "NABHI", "KATI", "PAADA",
    "PAADA", "KATI", "NABHI", "KANTHA", "SIRO", "KANTHA", "NABHI", "KATI", "PAADA",
    "PAADA", "KATI", "NABHI", "KANTHA", "SIRO", "KANTHA", "NABHI", "KATI", "PAADA",
]
VEDHA_PAIRS = sorted([
    [1, 18], [2, 17], [3, 16], [4, 15], [5, 14], [5, 23], [14, 23],
    [6, 22], [7, 21], [8, 20], [9, 19], [10, 27], [11, 26], [12, 25], [13, 24],
])

def main() -> None:
    # Exhaustive 27x27 checksums
    tara_sum = 0.0
    yoni_sum = 0.0
    gana_sum = 0.0
    nadi_sum = 0.0
    rajju_match_count = 0
    for a in range(1, 28):
        for b in range(1, 28):
            tara_sum += tara_score(a, b)
            yoni_sum += YONI_MATRIX[NAK_YONI[a - 1]][NAK_YONI[b - 1]]
            gana_sum += gana_score(a, b)
            nadi_sum += nadi_score(a, b)
            if RAJJU[a - 1] != RAJJU[b - 1]:
                rajju_match_count += 1

    # Exhaustive 12x12 checksums
    varna_sum = 0.0
    maitri_sum = 0.0
    bhakoot_sum = 0.0
    for a in range(12):
        for b in range(12):
            varna_sum += 1.0 if VARNA_MAP[b] >= VARNA_MAP[a] else 0.0
            maitri_sum += graha_maitri(a, b)
            bhakoot_sum += bhakoot_score(a, b)

    # 28 diverse reference cases (exact longitudes & boundary splits)
    raw_cases = [
        ("same_ashwini_aries", 5.0, 1, 5.0, 1),
        ("aries_cancer_water_swap_a", 5.0, 1, 95.0, 7),
        ("aries_cancer_water_swap_b", 95.0, 7, 5.0, 1),
        ("leo_gemini_vanachara_manava", 130.0, 10, 70.0, 6),
        ("leo_aries_fractional_vashya_0_5", 130.0, 10, 5.0, 1),
        ("gemini_cancer_fractional_vashya_1_5", 70.0, 6, 95.0, 7),
        ("sag_early_manava_vs_late_chatushpada", 245.0, 19, 260.0, 20),
        ("cap_early_chatushpada_vs_late_jalachara", 275.0, 21, 290.0, 22),
        ("deva_manushya_a", 5.0, 1, 20.0, 2),
        ("manushya_deva_b", 20.0, 2, 5.0, 1),
        ("deva_rakshasa_a", 5.0, 1, 30.0, 3),
        ("rakshasa_deva_b", 30.0, 3, 5.0, 1),
        ("sun_saturn_maitri_enemy", 130.0, 10, 295.0, 23),
        ("mercury_mars_maitri_0_5", 70.0, 6, 5.0, 1),
        ("scorpio_pisces_keeta_jalachara", 220.0, 17, 340.0, 26),
        ("taurus_libra_6_8_bhakoot", 40.0, 4, 190.0, 15),
        ("aries_taurus_2_12_bhakoot", 10.0, 1, 45.0, 4),
        ("aries_leo_5_9_bhakoot", 10.0, 1, 130.0, 10),
        ("aries_libra_1_7_bhakoot", 10.0, 1, 190.0, 15),
        ("horse_buffalo_yoni_enemy_0", 5.0, 1, 165.0, 13),
        ("elephant_lion_yoni_enemy_0", 20.0, 2, 300.0, 23),
        ("cat_rat_yoni_enemy_0", 85.0, 7, 125.0, 10),
        ("serpent_mongoose_yoni_enemy_0", 45.0, 4, 270.0, 21),
        ("cow_tiger_yoni_enemy_0", 155.0, 12, 175.0, 14),
        ("same_nadi_aadi_diff_nak", 5.0, 1, 70.0, 6),
        ("same_nadi_madhya_diff_nak", 20.0, 2, 60.0, 5),
        ("same_nadi_antya_diff_nak", 30.0, 3, 45.0, 4),
        ("vedha_ashwini_jyeshtha", 5.0, 1, 230.0, 18),
    ]

    cases = []
    for cid, b_lon, b_nak, g_lon, g_nak in raw_cases:
        b_r = int((b_lon % 360.0) // 30.0)
        g_r = int((g_lon % 360.0) // 30.0)
        b_v = vashya_for_lon(b_lon)
        g_v = vashya_for_lon(g_lon)
        expected = score_pair(b_r, b_nak, b_v, g_r, g_n := g_nak, g_v)
        cases.append({
            "id": cid,
            "brideLonDeg": b_lon,
            "brideRashiIndex": b_r,
            "brideNakNumber": b_nak,
            "brideVashya": VASHYA_NAMES[b_v],
            "groomLonDeg": g_lon,
            "groomRashiIndex": g_r,
            "groomNakNumber": g_n,
            "groomVashya": VASHYA_NAMES[g_v],
            "expected": expected,
            "vedhaExpected": [min(b_nak, g_nak), max(b_nak, g_nak)] in VEDHA_PAIRS,
            "rajjuSameExpected": RAJJU[b_nak - 1] == RAJJU[g_nak - 1],
        })

    out = {
        "schemaVersion": "5b2f-ref-v1",
        "ruleSetId": "ASHTAKOOTA_NORTH_INDIAN_V1",
        "exhaustive27x27Checksums": {
            "pairCount": 729,
            "taraSum": tara_sum,
            "yoniSum": yoni_sum,
            "ganaSum": gana_sum,
            "nadiSum": nadi_sum,
            "rajjuMatchCount": rajju_match_count,
        },
        "exhaustive12x12Checksums": {
            "pairCount": 144,
            "varnaSum": varna_sum,
            "grahaMaitriSum": maitri_sum,
            "bhakootSum": bhakoot_sum,
        },
        "cases": cases,
    }

    dest = Path("app/src/test/resources/astrology/phase5b2f_reference_fixtures.json")
    dest.parent.mkdir(parents=True, exist_ok=True)
    dest.write_text(json.dumps(out, indent=2) + "\n", encoding="utf-8")
    print(f"Wrote {dest} ({len(cases)} reference cases, 729 Nak pairs, 144 Rashi pairs)")

if __name__ == "__main__":
    main()
