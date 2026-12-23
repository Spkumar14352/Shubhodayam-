# Shubhodayam — RC1 Artifact Manifest

**Build Version:** `1.0.0-rc1` (`versionCode = 2`, `applicationId = "com.spk.shubhodaya"`)  
**Build Environment:** Cloud Linux container (no emulator, no ADB, no production upload keystore).

---

## 1. Built & Verified Artifacts

| Artifact | Path | Size | SHA-256 | Signing | Status |
|---|---|---|---|---|---|
| Debug APK | `app/build/outputs/apk/debug/app-debug.apk` | **33,179,333 bytes** (31.64 MiB) | `3b90bfd181cee631f2ba0d6b2aac0ac0a507db55d3e2584ed92938a99c0a4096` | Debug key (NOT for Play Store) | **Built & Verified** |
| Unit/Robolectric Test Results | `app/build/test-results/testDebugUnitTest/` | 42 XML suites | — | — | **209 / 209 Passed** |
| Android Lint Report (Debug) | `app/build/reports/lint-results-debug.*` | — | — | — | **0 Errors / 120 Warnings / 1 Hint** |
| Backend Contract Test Output | `supabase/tests/backend_contracts.test.mjs` | 6 subtests | — | — | **6 / 6 Passed** |

## 2. Unbuilt / Blocked Release Artifacts

| Artifact | Reason Not Built | Next Step |
|---|---|---|
| Signed Release AAB (`app-release.aab`) | Production upload keystore & passwords not present in container | Trigger `release-candidate` job in GitHub Actions after configuring signing secrets |
| Signed Release APK (`app-release.apk`) | Production upload keystore & passwords not present in container | Same as above |
| Release Lint Report (`lintRelease`) | Deferred to signed/CI release job | Run `./gradlew :app:lintRelease --no-daemon` in CI |
| R8 Mapping File (`mapping.txt`) | `isMinifyEnabled = false` in RC1 (`REL-007`) | Generated only when R8 shrinking is enabled & device-tested post-QA |

## 3. Bundled Native Libraries (16 KB Page-Size Static ELF Audit)

Inspected directly inside `app/build/outputs/apk/debug/app-debug.apk`:

| Library Entry | Compression | ELF Class | `PT_LOAD` Alignment |
|---|---|---|---|
| `lib/arm64-v8a/libandroidx.graphics.path.so` | Stored (`0`) | ELF64 | `0x4000` (16 KB) |
| `lib/arm64-v8a/libdatastore_shared_counter.so` | Stored (`0`) | ELF64 | `0x4000` (16 KB) |
| `lib/armeabi-v7a/libandroidx.graphics.path.so` | Stored (`0`) | ELF32 | `0x4000` (16 KB) |
| `lib/armeabi-v7a/libdatastore_shared_counter.so` | Stored (`0`) | ELF32 | `0x4000` (16 KB) |
| `lib/x86/libandroidx.graphics.path.so` | Stored (`0`) | ELF32 | `0x4000` (16 KB) |
| `lib/x86/libdatastore_shared_counter.so` | Stored (`0`) | ELF32 | `0x4000` (16 KB) |
| `lib/x86_64/libandroidx.graphics.path.so` | Stored (`0`) | ELF64 | `0x4000` (16 KB) |
| `lib/x86_64/libdatastore_shared_counter.so` | Stored (`0`) | ELF64 | `0x4000` (16 KB) |

**Result:** All bundled `.so` binaries are uncompressed and 16 KB (`0x4000`) aligned statically. Runtime execution on a 16 KB page-size Android 15/16 device/emulator remains **Pending / Not Executed**.
