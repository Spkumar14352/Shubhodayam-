# Phase 5B.2-E — Privacy and Security Report

## 1. Zero Cloud / Zero Telemetry Exposure
- **100% Offline Execution:** All Vimshottari Dasha, Antardasha, Pratyantardasha, Dasha uncertainty, Gochara transit position, Saturn classification, and transit event search computations run strictly on device.
- **Zero Network Calls:** Birth dates, times, coordinates, chart placements, Dasha dates, and transit mappings are never sent to AI models (Gemini), Supabase, analytics, crash reporters, or ads.
- **Zero New Permissions:** `AndroidManifest.xml` was not modified. Manual coordinate refinement (`birth_profile_refine_coords_btn`) uses **no GPS**.

## 2. Cryptographic & Recovery Hardening
- Encrypted local profile storage continues to use Android Keystore AES-256-GCM with zero plaintext fallback.
- Durable pending-reset marker persistence is now strictly checked **before** any Keystore alias mutation (`ResetStorageResult.MarkerPersistFailed`).
- Marker cleanup failures after key recovery keep storage locked rather than falsely reporting success.
- Static secret and manifest hygiene check (`node .github/scripts/check_static_hygiene.mjs`) passed with **0 findings**.

## 3. Responsible Astrology Guardrails
- No predictive claims (health, death, wealth, marriage, legal outcomes), no fear-based Shani/dosha warnings, and no remedy monetization.
- All Saturn transit descriptions verified by automated test against forbidden predictive terms (`death`, `disaster`, `ruin`, `curse`, `bankrupt`, `divorce`) and affirmative `"guaranteed"` claims.
