# Privacy and Security Report — Phase 5B.2-B

## 1. Encryption & Key Management

- **Algorithm:** Authenticated encryption `AES/GCM/NoPadding` with a **256-bit non-exportable Android Keystore symmetric key** (`shubhodaya_birth_profiles_v1`), reusing existing `AndroidKeystoreSessionCipher` / `SessionCipher`.
- **Nonce / IV Handling:** Fresh random IV generated per `encrypt()` call; envelope format `v1:<base64(iv)>:<base64(ciphertext+tag)>`. Verified in tests that consecutive writes produce distinct ciphertexts.
- **No Plaintext Fallback:** If `cipher.encrypt()` returns `null`, `BirthProfilesRepository` refuses to write plaintext and returns `SaveBirthProfileResult.Failed(StorageError.ENCRYPTION_UNAVAILABLE)`.
- **Atomic Persistence:** Single encrypted JSON envelope persisted synchronously with `.commit()` so readers never observe partially updated profile lists or mismatched active IDs.
- **Corruption Recovery:** Unreadable ciphertext or malformed JSON triggers safe wipe (`prefs.edit().clear().commit()`), sets `recoveredFromCorruption = true` + `StorageError.CORRUPTED_STORAGE_CLEARED`, and never crashes.

## 2. Backup & Device Transfer Exclusions

- Dedicated storage file: `shubhodaya_birth_profiles_enc.xml`.
- Both `app/src/main/res/xml/backup_rules.xml` and `app/src/main/res/xml/data_extraction_rules.xml` use a **strict `<include>` allowlist containing only `shubhodaya_user_prefs.xml`**.
- Encrypted birth profiles, family profiles, and session tokens are automatically excluded from Android Auto Backup (cloud) and device-to-device transfer. Verified by automated XML assertions in `Phase5B2BBirthProfileTest`.

## 3. Data Minimization, Logging & Isolation

- **No unnecessary PII:** No gender, phone number, email, Aadhaar, or street address fields.
- **No GPS permission:** Creating or editing birth profiles never invokes `LocationProvider` or requests runtime location permissions.
- **Zero telemetry / AI leakage:** Birth profiles never leave the device — zero code paths send birth profile data to Gemini, `ai-proxy`, Supabase, analytics, or crash logs.
- **Log hygiene:** Repository logs only static non-PII status messages (never names, dates, times, coordinates, or ciphertexts).
- **Location isolation:** Verified by unit test that creating/editing a birth profile never alters `UserPreferencesRepository.selectedCity` or `templeOriginCityId`.

## 4. Deletion & Account Cleanup Integration

- Users can delete any individual birth profile (with confirmation dialog) or **Clear All Birth Profiles** (with confirmation dialog).
- `AccountDeletionRepository.clearAllLocalData(context)` now synchronously clears `shubhodaya_birth_profiles_enc`, `shubhodaya_family_profiles_prefs`, and `shubhodaya_personal_events_prefs` (alongside existing files), **deletes the `shubhodaya_birth_profiles_v1` Android Keystore key** so wiped data is cryptographically unrecoverable, and notifies registered ViewModel listeners so in-memory `StateFlow` empties immediately.
- Existing account deletion safeguards (`confirm = true`, server-verified JWT, preserving session on `PartialFailure` / network errors) are completely unchanged.

## 5. Static Security Hygiene Check

- `.github/scripts/check_static_hygiene.mjs`: **PASS (`0` findings)**.
- `.github/scripts/check_static_hygiene.test.mjs`: **PASS (`7/7`)**.
