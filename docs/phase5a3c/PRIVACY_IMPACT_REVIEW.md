# Phase 5A.3-C — Privacy Impact Review

## Data Minimization
- **Device GPS coordinates (`latitude`, `longitude`):** Stored **strictly in RAM** (`TempleLocationCoordinator`'s `StateFlow`) for the current session only. Never written to `SharedPreferences`, `DataStore`, files, cache, or SQLite.
- **Persistent storage (`shubhodaya_user_prefs.xml`):** Only verified non-coordinate city IDs are persisted (`city_id`, `temple_origin_city_id`, `recent_location_ids` capped at 5). Backup rules (`backup_rules.xml`, `data_extraction_rules.xml`) remain strictly allowlisted.
- **Default accuracy mode:** `LocationRequestMode.APPROXIMATE` is pre-selected in the Smart Location Selector; `PRECISE` requires an explicit user toggle.

## Zero Leakage Guarantees
| Destination | Precise Device GPS Sent? | Notes |
| --- | --- | --- |
| Android Logcat / Diagnostics | **NO** | `AndroidLocationProvider` and `TempleLocationCoordinator` never log coordinates |
| Gemini / `ai-proxy` | **NO** | AI Pandit receives city name only; `formatPanchangContext` strips coordinates |
| Supabase DB / Edge Functions | **NO** | Zero backend calls made for location |
| AdMob / Analytics | **NO** | Temple Directory, Detail, Smart Location Selector, and Pilgrimage Planner remain ad-free |
| Google Maps Directions URL | **NO** | Uses `https://www.google.com/maps/dir/?api=1&destination=<lat>,<lon>` with no `origin=` parameter |
| Shared Pilgrimage Itinerary | **NO** | Uses `"Current Location"` / `"ప్రస్తుత స్థానం"` label instead of device coordinates |

## User Transparency & Reset Controls
- Explicit bilingual rationale dialog precedes every permission prompt and states clearly that there is no background tracking and coordinates are never saved or sent to servers.
- Users can tap **Reset** in `SmartLocationSelectorDialog` to clear any device GPS fix or manual temple city override and revert to the Panchangam city.
- Offline nearest-city labeling (`CityData.findNearestCity`) avoids sending coordinates to any network reverse-geocoder.
