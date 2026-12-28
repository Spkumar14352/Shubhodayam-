# Pending Verification & Honest Limitations

The following items remain **unverified** at the close of Phase 5B.2-D and are explicitly carried forward without fabrication:

1. **Authoritative Printed IAE Lahiri Tables:**
   - Mean Lahiri Ayanamsa formula (`LahiriAyanamsaCalculator`) has not yet been signed off against printed Indian Astronomical Ephemeris (IAE) tables. UI and `KundaliMethodInfo` retain the `PRELIMINARY` status label and `±17″` nutation + anchor uncertainty margin.
2. **Sripati / Porphyry Unequal House Cusps:**
   - Explicitly marked `UNAVAILABLE` in both engine and UI pending independent MC/IC quadrant-trisection reference fixtures and high-latitude convention rules.
3. **Physical-Device Android Keystore Hardware Testing:**
   - Pending-reset reboot durability is verified under Robolectric with a fake rebootable cipher. Real OEM/StrongBox Keystore invalidation (e.g., biometric enrollment changes, OS upgrades, device reboots) must be exercised on physical Android hardware.
4. **Emulator / Device Visual Accessibility Screenshots:**
   - No Android Emulator or ADB is available inside this cloud build container. Manual visual QA across small phones, tablets, dark mode, Telugu script rendering, and large system font scales (`1.3x–2.0x`) for the new 6-tab UI remains pending.
5. **Remote Git Push & GitHub Actions CI Run:**
   - This workspace is not a `.git` repository and does not have `gh` CLI credentials. Pushing commits and confirming the live GitHub Actions workflow (`android.yml`) must be done from the user's connected Git environment.
6. **Visakhapatnam & Delhi Centroid Conventions:**
   - `in_ap_visakhapatnam` (7.850 km offset) and `in_dl_delhi` (16.256 km offset) remain flagged (`DISCREPANCY_FLAGGED`) pending optional user-facing exact-locality refinement.

## Scope Intentionally NOT Started (Phase 5B.2-E+)
- Vimshottari Dasha & Antardasha
- Marriage compatibility / Gun Milan
- AI astrology interpretations or PDF reports
- Ads, billing, or premium gating
