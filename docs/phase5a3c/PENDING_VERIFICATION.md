# Phase 5A.3-C — Pending Verification

The following items could **not** be verified inside the cloud build container and remain **PENDING**:

1. **Physical-Device GPS Hardware & OS Dialogs**
   - Live foreground `LocationManagerCompat.getCurrentLocation` fix reception (indoors/outdoors, cold/warm start, coarse vs fine accuracy).
   - Android 12+ OS "Approximate vs Precise" dialog UX and permanent denial → `App Settings` / `Location Settings` round-trip.
   - Real-world timeout & airplane-mode fallback behavior on target OEM devices (Samsung, Xiaomi, Pixel, OnePlus).
   - Devices without Google Play Services (confirming zero GMS dependency at runtime).

2. **External Navigation Handoff**
   - Opening `com.google.android.apps.maps` directly and browser fallback when Google Maps is unavailable or disabled.

3. **AI Studio Secrets Panel Configuration (`SUPABASE_ANON_KEY`)**
   - `compile_applet` (which injects Secrets panel variables) still fails at `app/build.gradle.kts:199` because `SUPABASE_ANON_KEY` in the AI Studio Secrets panel currently contains a privileged `JWT role=service_role` key.
   - **Action required by owner:** Replace `SUPABASE_ANON_KEY` in the **AI Studio Secrets panel** with the public Supabase publishable/anon key (keeping `REQUIRE_CONNECTED_BACKEND=true`).

4. **GitHub Push & CI Verification**
   - Synchronizing the Phase 5A.3-C commit to `https://github.com/Spkumar14352/Shubhodayam-` and confirming GitHub Actions CI passes with the updated `check_static_hygiene.mjs` allowlist.
   - No GitHub push or CI run result is claimed here until triggered via the GitHub action panel.
