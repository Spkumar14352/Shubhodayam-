# Phase 5B.2-E — Baseline Hardening Report

## A1. Keystore Recovery Reliability (`BirthProfilesRepository.kt`)
- Added `ResetStorageResult.MarkerPersistFailed(prefsCleared: Boolean, error: StorageError)`.
- Before invoking `profileCipher.resetKeyAndVerify()`, `resetLockedStorageDetailed()` now strictly checks the `commit()` return value of `persistPendingKeystoreResetMarker(StorageError.KEY_RESET_FAILED)`.
  - If marker persistence fails, the repository **aborts immediately without touching the Android Keystore alias**, sets `hasLockedEncryptedData = true` and `storageError = StorageError.PERSISTENCE_FAILED`, and returns `MarkerPersistFailed`.
- Checked `clearPendingKeystoreResetMarker()` return values on both key-reset (`KeyRecoveryResult.Ready`) and non-key-reset paths; cleanup failure keeps storage locked and returns `MarkerPersistFailed` rather than falsely reporting `Recovered`.
- Checked `persistPendingKeystoreResetMarker(...)` return values in `AliasDeleteFailed`, `KeyRecreationFailed`, and `KeyVerificationFailed` branches.
- Verified zero plaintext fallback.

### Failure-Injection Regression Tests (`Phase5B2EDashaTransitTest.kt`)
Using a `FaultInjectingSharedPreferences` wrapper that selectively fails `commit()`:
- `markerPersistFailureAbortsWithoutMutatingKeystore` — PASS (`resetCalls == 0`)
- `prefsClearFailurePreservesLockAndKey` — PASS (`resetCalls == 0`)
- `aliasDeleteAndKeyRecreationFailuresStayLockedAcrossRestart` — PASS
- `markerCleanupFailureAfterKeyReadyDoesNotReportSuccess` — PASS
- `nonKeyResetMarkerCleanupFailureReturnsMarkerPersistFailed` — PASS

## A2. Full-Graha D9 Uncertainty & Birthplace Centroid Refinement
- `BirthplaceModels.kt` adds explicit `uncertaintyRadiusKm: Double?` and WGS-84 spherical km→degree scaling (`BirthplaceInputValidator.coordinateOffsetDeg(latitudeDeg, radiusKm)`).
- `BirthplaceCatalog.kt` sets explicit approximate centroid radii: Visakhapatnam (`Q200016`) `8.0 km`, Delhi (`Q1353`) `17.0 km`.
- `BirthplacePickerDialog.kt` adds `startOnManualTab` and pre-populates manual latitude/longitude/timezone inputs from any selected entry; `BirthProfileEditorDialog.kt` displays the centroid radius and exposes **"Refine coordinates manually (no GPS)"** (`birth_profile_refine_coords_btn`).
- `IntervalBoundaryAnalyzer.kt` and `JanmaKundaliEngine.kt` populate `d9PlanetStabilities` and `d9PlanetMotionStatuses` for **all 9 Grahas**, distinguishing direct, retrograde, stationary, and mean lunar node motion (`MEAN_RETROGRADE_NODE`), alongside `birthplaceUncertaintyRadiusKm`.
- Bumped `KundaliMethodInfo.CONVENTION_VERSION` from `"5b2d-v1"` to `"5b2e-v1"`.
