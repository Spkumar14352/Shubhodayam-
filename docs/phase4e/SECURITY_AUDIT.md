# Shubhodayam — Phase 4E Security Audit

## Static Security Checks Executed

| Control | Result | Evidence |
|---|---|---|
| Hardcoded secrets / `service_role` in `app/src/main` | **Passed** | `0` matches for `service_role`, `sk-proj-`, `AIzaSy` |
| Restricted Android permissions | **Passed** | Manifest declares only `INTERNET`, `ACCESS_NETWORK_STATE`, `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED` |
| Exact-alarm permissions | **Passed** | `0` (`SCHEDULE_EXACT_ALARM` / `USE_EXACT_ALARM` absent) |
| Location permissions | **Passed** | `0` (`ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` absent) |
| Broad media/storage permissions | **Passed** | `0` (`READ_EXTERNAL_STORAGE` / `READ_MEDIA_IMAGES` absent) |
| Cloud backup & device-transfer allowlist | **Passed** | Both `backup_rules.xml` and `data_extraction_rules.xml` include ONLY `shubhodaya_user_prefs.xml` — automatically excluding Phase 4A/4B/4C/4D local family, event, devotional, temple, and pilgrimage prefs |
| Lock-screen notification privacy | **Passed (Fixed in 4E)** | `showPersonalEventReminder` and `showMorningPanchangNotification` enforce `VISIBILITY_PRIVATE` + generic `setPublicVersion(...)` |
| Share text privacy | **Passed (Fixed in 4E)** | `PilgrimagePlannerRepository.formatShareItinerary()` excludes private plan & stop notes unless `includeNotes = true` |
| External URL validation | **Passed (Fixed in 4E)** | `GeoDistanceEngine.isValidHttpsUrl()` requires `https` scheme + non-empty host; blocks `http:`, `javascript:`, `file:`, `data:` |
| In-app WebView hardening (`NewsScreen.kt`) | **Passed (Fixed in 4E)** | `allowFileAccess = false`, `allowContentAccess = false`, `javaScriptCanOpenWindowsAutomatically = false`, `mixedContentMode = MIXED_CONTENT_NEVER_ALLOW`, `safeBrowsingEnabled = true` (API 26+) |
| AdMob debug/release separation | **Passed** | `AdMobConfig.resolve()` forces Google test IDs on debug builds and returns `null` if unconfigured in release |
| Backend Edge Function JWT & rate-limiting contracts | **Passed (Static)** | `supabase/tests/backend_contracts.test.mjs` 6/6 passed |

## Residual / Open Items
- `SetJavaScriptEnabled` lint warning in `NewsScreen.kt` (required to render modern Telugu news publisher sites; mitigated via `allowFileAccess = false`, `allowContentAccess = false`, `MIXED_CONTENT_NEVER_ALLOW`, scheme allowlist, and SafeBrowsing).
- Live Supabase RLS and Edge Function JWT verification: **Not Executed** (requires live Supabase credentials outside this container).
- Signed release APK/AAB security verification with production AdMob IDs: **Not Executed** (not configured in container).
