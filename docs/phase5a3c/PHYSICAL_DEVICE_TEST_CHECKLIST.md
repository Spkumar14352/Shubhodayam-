# Phase 5A.3-C — Physical Device Test Checklist

Run on a physical Android device (ideally Android 12+ for approximate/precise toggle and Android 14+ for foreground checks):

- [ ] **No Startup Prompt:** Install fresh APK, open splash & Home screen → verify **zero** location permission prompt appears.
- [ ] **Temple Directory Tabs:** Open More → Temple Directory → confirm **Nearby**, **All Temples** (default), and **Favorites** tabs render cleanly in Telugu and English.
- [ ] **Rationale Dialog (Approximate):** Tap **Use GPS** → verify bilingual rationale dialog appears explaining one-time foreground use and privacy before OS dialog.
- [ ] **Approximate-Only Grant:** Grant **Approximate** only in OS prompt → verify active origin shows `GPS • Approximate`, accuracy badge (`±...`), freshness badge, and nearest temples recalculate.
- [ ] **Precise Grant & Refresh:** Open **Change City** → toggle **Precise GPS** → tap **Use Current Location** → confirm OS upgrade dialog → verify `GPS • Precise` and tighter `±... m` accuracy. Tap **Refresh GPS** and verify freshness updates.
- [ ] **Permission Denied:** Revoke permission, tap **Use GPS** → deny → confirm error banner offers **Retry** and **Choose Manually** without crashing.
- [ ] **Permanently Denied:** Deny twice (Don't ask again) → confirm **App Settings** button opens app settings screen cleanly.
- [ ] **Location Services Off:** Disable device Location toggle → tap **Use GPS** → confirm **Location Settings** button opens OS location settings and manual selection still works.
- [ ] **Offline Manual City Search:** Enable Airplane Mode → open **Change City** → search `Ongole`, `కడప`, `Palnadu`, `Khammam`, `Nizamabad`, `Karimnagar`, `Adilabad`, `Nandyal` → select one → verify distances update and city appears under **Recent Locations**.
- [ ] **Panchangam Independence:** Select a different city in Temple Directory → verify Home/Panchangam city did **not** change silently. Verify tapping **Use \<City\> for Panchangam too** updates Panchangam explicitly.
- [ ] **Nearby Radius & Empty State:** Switch to **Nearby** → test `5, 10, 25, 50, 100, 150, 300, All` chips. Select **Delhi** + `50 km` → verify meaningful empty state with **Increase Radius** button.
- [ ] **Pilgrimage Planner & Share Privacy:** Open Pilgrimage Planner → tap **Change Origin** → switch origin → verify total & leg distances recalculate. Share itinerary with GPS active → confirm text says `"Current Location"` / `"ప్రస్తుత స్థానం"` and **no** raw lat/lon appears.
- [ ] **Directions Handoff:** Tap **Directions** on a temple card → verify caution notice (if approximate pin) → confirm Google Maps opens with destination only (fallback to browser if Maps is disabled).
- [ ] **Regression Check:** Verify Live TV (Phase 5A.3-A), AI Vedic Pandit (Phase 5A.3-B), Greeting Card sharing, Panchangam, and `FlowRow` on Temple Detail screen work without crashes.
