# Phase 5A.3-C — Location Permission Review

## Declared Permissions (`app/src/main/AndroidManifest.xml`)
| Permission | Scope | Justification | Runtime Prompt Trigger |
| --- | --- | --- | --- |
| `android.permission.ACCESS_COARSE_LOCATION` | Foreground only | Approximate area discovery of nearby AP/TS temples and distance estimation | Only after user taps **Use GPS / Use Current Location** and confirms the rationale dialog |
| `android.permission.ACCESS_FINE_LOCATION` | Foreground only | Optional precise straight-line distance when user explicitly selects **Precise GPS** | Only after user selects **Precise GPS**, taps **Use Current Location**, and confirms the rationale dialog |

## Explicitly Prohibited & Absent
- `ACCESS_BACKGROUND_LOCATION`: **NOT declared, NOT requested** (enforced in `.github/scripts/check_static_hygiene.mjs`).
- `ACCESS_MEDIA_LOCATION`: **NOT declared, NOT requested** (enforced in static hygiene scanner).
- No foreground location service (`FOREGROUND_SERVICE_LOCATION`).
- No location permission prompt on splash screen or initial app startup.

## User Control & Graceful Degradation
- **Approximate-only grant:** Supported cleanly; accuracy level labeled `GPS • Approximate`.
- **Permission denied:** Recovery banner explains denial and offers **Retry** or **Choose Manually** (28 offline cities).
- **Permanently denied:** Recovery banner offers **App Settings** (`ACTION_APPLICATION_DETAILS_SETTINGS`) and **Choose Manually**.
- **Device location / GPS disabled:** Recovery banner offers **Location Settings** (`ACTION_LOCATION_SOURCE_SETTINGS`) and **Choose Manually**.
- **Timeout / provider unavailable / stale fix:** Clean failure state with retry and manual fallback; never crashes or blocks temple browsing.
