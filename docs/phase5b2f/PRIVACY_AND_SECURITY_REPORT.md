# Phase 5B.2-F — Privacy and Security Report

- **100% offline processing:** Zero network requests, zero AI/Gemini calls, zero Supabase writes, zero analytics events, zero ad-payload exposure.
- **Ephemeral comparisons:** Compatibility results are held ONLY in memory (`MainUiState.compatibilityUiState`). They are NEVER written to SharedPreferences, SQLite, files, cache, or Android backups.
- **Lifecycle invalidation:** `invalidateKundali()` cancels active compatibility coroutine jobs and resets `compatibilityUiState` to `Idle` on every profile edit, delete, clear-all, Keystore lock/reset, and `AccountDeletionRepository.registerOnLocalDataCleared` hook. Stale coroutine outputs are discarded if `updatedAtMs`, selection IDs, or lock state changed while computing.
- **Encrypted input reuse:** Reuses the existing Android Keystore AES-256-GCM encrypted `BirthProfilesRepository` without duplicating profiles.
- **Ad protection:** `MoreDestination.MARRIAGE_COMPATIBILITY` added to the interstitial ad-protection set in `MainActivity.kt`.
- **Static hygiene check:** `node .github/scripts/check_static_hygiene.mjs` passed with **0 findings**.
- **Manifest permissions:** Zero new permissions added.
