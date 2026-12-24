#!/usr/bin/env python3
"""
Phase 5B.2-C.1 Birthplace Catalog Source Audit.

Parses all 47 entries from BirthplaceCatalog.kt, queries the public English Wikipedia
API (prop=coordinates|pageprops) and Wikidata entity IDs (CC0) to retrieve:
- Canonical Wikidata Q-ID (recordId)
- Canonical Wikipedia/Wikidata source URL
- Public WGS-84 coordinates
- Great-circle haversine distance (km) and max degree delta vs BirthplaceCatalog.kt

Honesty rules:
- Entries matching within <= 5.0 km AND <= 0.05 deg are tagged VERIFIED_CROSSCHECKED.
- Entries found with larger offset are tagged DISCREPANCY_FLAGGED (never silently overwritten).
- Entries not resolvable or missing coordinates are tagged UNVERIFIED.
"""

from __future__ import annotations

import json
import math
import re
import sys
import urllib.parse
import urllib.request
from datetime import datetime, timezone
from pathlib import Path

CATALOG_PATH = Path("app/src/main/java/com/example/astrology/birthplace/BirthplaceCatalog.kt")
OUT_JSON = Path("docs/phase5b2c1/birthplace_audit_results.json")
WIKI_API = "https://en.wikipedia.org/w/api.php"
VERIFIED_DATE = "2026-12-24"

# Explicit disambiguation page titles only where a city name has a well-known homonym in India.
TITLE_OVERRIDES = {
    "in_ap_eluru": "Eluru",
    "in_ap_bapatla": "Bapatla",
    "in_ap_chirala": "Chirala",
    "in_ap_markapur": "Markapur",
    "in_ap_addanki": "Addanki",
    "in_ap_narasaraopet": "Narasaraopet",
    "in_ap_nandyal": "Nandyal",
    "in_ap_anantapur": "Anantapur",
    "in_ap_rajamahendravaram": "Rajahmundry",
    "in_ap_srikakulam": "Srikakulam",
    "in_ap_vizianagaram": "Vizianagaram",
    "in_ap_kadapa": "Kadapa",
    "in_ts_siddipet": "Siddipet",
    "in_ts_suryapet": "Suryapet",
    "in_ts_mahabubnagar": "Mahabubnagar",
    "in_ts_adilabad": "Adilabad",
    "in_ts_nalgonda": "Nalgonda",
    "in_ts_nizamabad": "Nizamabad, Telangana",
    "in_ts_khammam": "Khammam",
    "in_ts_karimnagar": "Karimnagar",
    "in_ts_warangal": "Warangal",
    "in_ts_secunderabad": "Secunderabad",
    "in_ts_hyderabad": "Hyderabad",
    "in_dl_delhi": "Delhi",
    "in_ka_bengaluru": "Bangalore",
    "in_ka_mysuru": "Mysore",
}


def haversine_km(lat1: float, lon1: float, lat2: float, lon2: float) -> float:
    r = 6371.0088
    p1, p2 = math.radians(lat1), math.radians(lat2)
    dp = math.radians(lat2 - lat1)
    dl = math.radians(lon2 - lon1)
    a = math.sin(dp / 2) ** 2 + math.cos(p1) * math.cos(p2) * math.sin(dl / 2) ** 2
    return 2 * r * math.asin(math.sqrt(a))


def parse_catalog() -> list[dict]:
    text = CATALOG_PATH.read_text(encoding="utf-8")
    pattern = re.compile(
        r'BirthplaceEntry\((.*?)\n\s*\),',
        re.DOTALL,
    )
    entries = []
    for m in pattern.finditer(text):
        block = m.group(1)
        def grab(field: str) -> str:
            fm = re.search(rf'{field}\s*=\s*"([^"]*)"', block)
            return fm.group(1) if fm else ""
        def grab_num(field: str) -> float:
            fm = re.search(rf'{field}\s*=\s*(-?\d+\.\d+)', block)
            return float(fm.group(1)) if fm else float("nan")
        eid = grab("id")
        if not eid:
            continue
        entries.append(
            {
                "id": eid,
                "nameEn": grab("nameEn"),
                "nameTe": grab("nameTe"),
                "districtEn": grab("districtEn"),
                "stateEn": grab("stateEn"),
                "latitude": grab_num("latitude"),
                "longitude": grab_num("longitude"),
                "precision": (re.search(r'CoordinatePrecision\.(\w+)', block).group(1)
                              if re.search(r'CoordinatePrecision\.(\w+)', block) else "CITY_CENTROID"),
            }
        )
    return entries


def fetch_wiki_coords(titles: list[str]) -> dict[str, dict]:
    params = {
        "action": "query",
        "format": "json",
        "redirects": "1",
        "prop": "coordinates|pageprops",
        "ppprop": "wikibase_item",
        "colimit": "max",
        "titles": "|".join(titles),
    }
    url = f"{WIKI_API}?{urllib.parse.urlencode(params)}"
    req = urllib.request.Request(
        url,
        headers={"User-Agent": "Shubhodayam-BirthplaceAudit/1.0 (https://github.com/Spkumar14352/Shubhodayam-)"},
    )
    with urllib.request.urlopen(req, timeout=30) as resp:
        data = json.loads(resp.read().decode("utf-8"))

    query = data.get("query", {})
    norm_map = {n["from"]: n["to"] for n in query.get("normalized", [])}
    redir_map = {r["from"]: r["to"] for r in query.get("redirects", [])}
    pages = query.get("pages", {})

    by_title = {}
    for _, page in pages.items():
        title = page.get("title")
        if not title or "missing" in page:
            continue
        coords = (page.get("coordinates") or [None])[0]
        qid = (page.get("pageprops") or {}).get("wikibase_item")
        by_title[title] = {
            "pageTitle": title,
            "pageId": page.get("pageid"),
            "wikidataQid": qid,
            "lat": coords["lat"] if coords else None,
            "lon": coords["lon"] if coords else None,
            "wikipediaUrl": f"https://en.wikipedia.org/wiki/{urllib.parse.quote(title.replace(' ', '_'))}",
            "wikidataUrl": f"https://www.wikidata.org/wiki/{qid}" if qid else None,
        }

    resolved = {}
    for t in titles:
        cur = norm_map.get(t, t)
        cur = redir_map.get(cur, cur)
        if cur in by_title:
            resolved[t] = by_title[cur]
    return resolved


def main() -> None:
    entries = parse_catalog()
    print(f"Parsed {len(entries)} entries from {CATALOG_PATH}")
    if len(entries) != 47:
        print(f"WARN: expected 47 entries, found {len(entries)}", file=sys.stderr)

    titles = [TITLE_OVERRIDES.get(e["id"], e["nameEn"]) for e in entries]
    # Batch in chunks of 25 to respect Wikipedia API URL/title limits.
    wiki_data: dict[str, dict] = {}
    for i in range(0, len(titles), 25):
        chunk = list(dict.fromkeys(titles[i : i + 25]))
        wiki_data.update(fetch_wiki_coords(chunk))

    results = []
    counts = {"VERIFIED_CROSSCHECKED": 0, "DISCREPANCY_FLAGGED": 0, "UNVERIFIED": 0}
    for e in entries:
        title = TITLE_OVERRIDES.get(e["id"], e["nameEn"])
        w = wiki_data.get(title)
        if w and w["lat"] is not None and w["lon"] is not None and w["wikidataQid"]:
            d_lat = abs(e["latitude"] - w["lat"])
            d_lon = abs(e["longitude"] - w["lon"])
            dist_km = haversine_km(e["latitude"], e["longitude"], w["lat"], w["lon"])
            status = "VERIFIED_CROSSCHECKED" if (dist_km <= 5.0 and max(d_lat, d_lon) <= 0.05) else "DISCREPANCY_FLAGGED"
            counts[status] += 1
            results.append(
                {
                    **e,
                    "sourceTitle": w["pageTitle"],
                    "recordId": w["wikidataQid"],
                    "sourceUrl": w["wikidataUrl"],
                    "wikipediaUrl": w["wikipediaUrl"],
                    "refLatitude": round(w["lat"], 6),
                    "refLongitude": round(w["lon"], 6),
                    "deltaLatDeg": round(d_lat, 5),
                    "deltaLonDeg": round(d_lon, 5),
                    "distanceKm": round(dist_km, 3),
                    "verifiedDate": VERIFIED_DATE,
                    "coordinateConvention": "WGS-84 city/town administrative centroid",
                    "license": "Wikidata CC0 1.0 (structured Q-ID & coordinates); Wikipedia CC BY-SA 4.0",
                    "precisionNote": "City/town centroid only; not birth-hospital or street-level. Typical municipal span 3–25 km.",
                    "verificationStatus": status,
                }
            )
        else:
            counts["UNVERIFIED"] += 1
            results.append(
                {
                    **e,
                    "sourceTitle": title,
                    "recordId": (w or {}).get("wikidataQid") or "",
                    "sourceUrl": (w or {}).get("wikidataUrl") or (w or {}).get("wikipediaUrl") or "",
                    "wikipediaUrl": (w or {}).get("wikipediaUrl") or "",
                    "refLatitude": None,
                    "refLongitude": None,
                    "deltaLatDeg": None,
                    "deltaLonDeg": None,
                    "distanceKm": None,
                    "verifiedDate": VERIFIED_DATE,
                    "coordinateConvention": "WGS-84 city/town administrative centroid",
                    "license": "Unverified external lookup",
                    "precisionNote": "Automated Wikidata/Wikipedia coordinate cross-check did not return a match; manual verification required.",
                    "verificationStatus": "UNVERIFIED",
                }
            )

    OUT_JSON.parent.mkdir(parents=True, exist_ok=True)
    payload = {
        "schemaVersion": 1,
        "auditDateUtc": datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
        "catalogCount": len(results),
        "summary": counts,
        "entries": results,
    }
    OUT_JSON.write_text(json.dumps(payload, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(f"Audit complete: {counts}")
    for r in results:
        if r["verificationStatus"] != "VERIFIED_CROSSCHECKED":
            print(f"  [{r['verificationStatus']}] {r['id']} ({r['nameEn']}): dist={r['distanceKm']}km, qid={r['recordId']}")


if __name__ == "__main__":
    main()
