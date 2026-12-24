# Phase 5B.2-C.1 Pending Verification & Limitations

The following items **cannot** be completed from this headless non-git build container and remain honestly marked **PENDING**:

1. **Printed Indian Astronomical Ephemeris (IAE) Cross-Check (High Priority before Final Release):**
   - Shubhodayam uses Mean Lahiri (Chitrapaksha) with `IAU 1976` precession (`J2000.0 = 23°51′25.532″`), cross-checked mathematically against `IAU 2006` (`≤ 0.152″` delta across 1950–2050) and Hipparcos Spica (`~54″–59″` mean-vs-true-star offset).
   - Direct manual comparison against official printed Indian Astronomical Ephemeris annual tables (Positional Astronomy Centre, Kolkata) remains **PENDING**.
   - Keep preliminary/beta precision labeling in UI until signed off.

2. **Physical Android Keystore Hardware Recovery Verification:**
   - Robolectric JVM tests verify repository state transitions, partial-failure guards, and zero plaintext fallback using deterministic fakes.
   - Real hardware-backed `AndroidKeyStore` invalidation (e.g., enrolling/removing device biometric/PIN credentials on physical API 24–36 devices), alias deletion, key regeneration, and reboot persistence remain **PENDING**.

3. **Remote GitHub Actions CI Verification (`51572091074`, `51578661300`):**
   - This workspace has no `.git` history, GitHub token, or `gh` CLI access; logs for previous failed runs `51572091074` and `51578661300` could not be inspected.
   - Pushing `.github/scripts/prefetch_robolectric_sdks.sh` and `.github/workflows/android.yml` to `Spkumar14352/Shubhodayam-` and confirming a green Actions run remains **PENDING**.

4. **Flagged Metro Centroid Coordinate Review:**
   - `in_ap_visakhapatnam` (`Q200016`, 7.850 km offset) and `in_dl_delhi` (`Q1353`, 16.256 km offset) are honestly flagged as `DISCREPANCY_FLAGGED` (not silently overwritten). Product decision on whether to retain current municipal coordinates or align to Wikidata reference centroids remains **PENDING**.

5. **Real-Device Visual / Accessibility Walkthrough:**
   - Streaming Emulator visual check and TalkBack pass for the new non-definite approximate banner, `BoundaryStability` chips, and UTC transition windows on `JanmaKundaliScreen` (English & Telugu) remain **PENDING** (no ADB/emulator access inside the agent environment).
