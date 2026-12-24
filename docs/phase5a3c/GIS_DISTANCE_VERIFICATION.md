# Phase 5A.3-C — GIS Distance Verification

## Algorithm
`GeoDistanceEngine` computes **straight-line great-circle distance** using the Haversine formula with mean Earth radius `R = 6371.0088 km` (WGS-84 spherical approximation).

- Invalid coordinates (`NaN`, `Infinity`, `|lat| > 90`, `|lon| > 180`) return `null` (never `0.0`) and are excluded from spatial rankings and route sums.
- Initial compass bearing is computed in `[0, 360)` and mapped to 8 bilingual cardinal directions (`N, NE, E, SE, S, SW, W, NW` / Telugu equivalents).
- UI transparently labels all distances as **straight-line (Haversine)** and discloses that road distances and travel times differ.

## Reference Verification Checks (Unit-Tested)
| Origin | Destination | Verified Formula Range | Unit Test Assertion |
| --- | --- | --- | --- |
| Hyderabad (`17.3850, 78.4867`) | Vijayawada (`16.5062, 80.6480`) | ~249.6 km | `in 248.0..252.0 km` (symmetrical within `1e-6`) |
| Hyderabad (`17.3850, 78.4867`) | Tirupati (`13.6288, 79.4192`) | ~429.4 km, bearing ~166° (S) | `in 427.0..432.0 km`, bearing `160°..172°` (`S`) |
| Identical coordinates (`17.385, 78.4867`) | Identical | `0.0 km` | Exact `0.0` |
| Vijayawada (`16.5062, 80.6480`) | Kanaka Durga Temple | Nearest within `10 km` | Ranked #1 in `KM_10` filter |
| Delhi (`28.7041, 77.1025`) | AP/TS 24-temple catalog | 0 temples within `50 km` | Empty list returned cleanly |

## Display Rounding & Accuracy Formatting
- `< 1 km`: displayed in integer meters (`450 m` / `450 మీ.`).
- `1 km .. < 100 km`: rounded to `0.1 km` (`12.3 km` / `12.3 కి.మీ.`).
- `>= 100 km`: rounded to whole km (`250 km` / `250 కి.మీ.`).
- Accuracy badge: formatted from `Location.accuracy` (`±25 m`, `±1.2 km`) or labeled honestly as approximate/precise when unavailable.
- Freshness badge: relative age from fix timestamp (`Updated just now`, `5m ago`, `1h ago`); fixes older than `15 min` are rejected as `STALE_LOCATION`.

## Pilgrimage Planner Ordering
- `optimizeStopOrder` uses a greedy nearest-neighbor Haversine heuristic starting from the active `TempleDiscoveryOrigin`.
- Disclosed in the UI as a straight-line ordering heuristic only, not an optimal road-routing solver.
