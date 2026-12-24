# QA Test Report — Phase 5B.2-B

## 1. Execution Summary

| Command / Suite | Result | Counts |
|---|---|---|
| `./gradlew :app:testDebugUnitTest --no-daemon` | **PASS** | `51` suites, `286` tests, `0` failures, `0` errors, `0` skipped |
| `Phase5B2BBirthProfileTest` (`@Config(sdk = [34])`) | **PASS** | `7/7` tests passed |
| `Phase5B2AAstronomyValidationTest` (`@Config(sdk = [34])`) | **PASS** | `7/7` tests passed |
| `./gradlew :app:lintDebug --no-daemon` | **PASS** | `0` errors, `138` warnings, `2` hints |
| `node .github/scripts/check_static_hygiene.mjs` | **PASS** | `0` findings |
| Node backend & hygiene test suites | **PASS** | `36/36` passed (`check_static_hygiene.test.mjs`, `ai_proxy_pandit.test.mjs`, `backend_contracts.test.mjs`, `live_status_discovery.test.mjs`) |
| `compile_applet` (connected preview) | **PASS** | Build succeeded — the applet is compiled |

## 2. Debug APK Artifact

- **Path:** `app/build/outputs/apk/debug/app-debug.apk`
- **Size:** `44,881,687` bytes (`42.80 MiB`)
- **SHA-256:** `cc631fdee60545da66ca341c5880766fea25f6d7829695afef09c277f41cecfd`

## 3. Phase 5B.2-B Automated Coverage (`Phase5B2BBirthProfileTest`)

1. `birthplaceCatalog_containsAllRequiredApTsTownsAndValidCoordinates` — verifies **47 entries**, all **28 requested AP/TS towns**, unique IDs, valid coordinates, valid timezones, and `isApproximateCentroid = true`.
2. `birthplaceSearch_supportsTeluguEnglishAliasesAndDistricts` — verifies Telugu exact/partial (`ఒంగోలు`, `హైదరాబాద్`, `రాజమండ్రి`), English aliases (`Rajahmundry`, `Bezwada`, `Vizag`, `Cuddapah`, `Indur`, `Palamuru`, `Markapuram`, `Kashi`), district matching (`Bapatla`, `Prakasam`), and Telangana state filter.
3. `manualBirthplaceValidation_rejectsInvalidAndAcceptsValid` — rejects empty name, lat `91.0`, lon `-181.0`, `NaN`, invalid timezone; accepts valid manual entry tagged `MANUAL_USER_ENTRY`.
4. `readinessValidator_coversAllSevenStatesAndTimeEdgeCases` — verifies all 7 `CalculationReadiness` states, leap day `2024-02-29`, unknown-time non-fabrication, approximate uncertainty minutes, DST fall-back ambiguity & explicit `-05:00` disambiguation, spring-forward gap, 1943 War Time `+06:30`, pre-1906 India review flag, future date rejection, and out-of-range year `1750`.
5. `repository_encryptsCrudPersistsMultiProfilesAndIsolatesUnlinking` — real `AES/GCM/NoPadding` 256-bit test cipher with fresh 12-byte IV per write; verifies ciphertext contains zero plaintext PII, distinct IVs on consecutive writes, create/edit/delete/active-switch/restart persistence, non-destructive `unlinkFamilyProfile`, and `clearAllProfiles`.
6. `repository_migratesLegacyV0EnvelopeAndRecoversFromCorruption` — migrates legacy unversioned v0 envelope to v1 preserving unknown birth times; safely clears tampered ciphertext (`CORRUPTED_STORAGE_CLEARED`); refuses plaintext fallback when cipher fails (`ENCRYPTION_UNAVAILABLE`).
7. `backupExclusions_locationIsolation_andAccountDeletionCleanup` — asserts XML strict allowlist excludes `shubhodaya_birth_profiles_enc.xml`, verifies Panchangam city stays isolated (`vzg`), and verifies `AccountDeletionRepository.clearAllLocalData(ctx)` clears encrypted prefs and notifies registered listeners.

## 4. Lint Notes for New Phase 5B.2-B Files

- `0` errors.
- `4` intentional `ApplySharedPref` + `4` `UseKtx` warnings in `BirthProfilesRepository.kt` (lines 83, 111, 364, 404) caused by deliberate synchronous atomic `.commit()` for encrypted envelope persistence and wipe.
- `1` `AutoboxingStateCreation` hint in `BirthProfileEditorDialog.kt` (line 87) for `uncertaintyMinutes`.
