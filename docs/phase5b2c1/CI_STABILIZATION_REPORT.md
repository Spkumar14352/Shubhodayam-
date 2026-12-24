# Phase 5B.2-C.1 GitHub CI Stabilization Report

## Referenced Remote Workflow Runs

- Workflows referenced by user: **`51572091074`** and **`51578661300`**.
- **Transparency notice:** This build container is not a `.git` repository and has no GitHub CLI (`gh`) or Actions API token. Therefore, remote logs for runs `51572091074` and `51578661300` could **not** be downloaded or inspected directly here, and live GitHub Actions execution status remains **unverified** until pushed and executed on GitHub.

## Exact Local Diagnosis of Robolectric Runtime Artifact Fetch Risk

Inspecting all `@Config(...)` annotations across `app/src/test/java` identified 4 exact Robolectric `android-all-instrumented` SDK artifacts lazily fetched at **test runtime** by Robolectric's `MavenArtifactFetcher` (outside Gradle's dependency cache, so `gradle/actions/setup-gradle@v5` does NOT cache `~/.m2/repository/org/robolectric/`):

1. `7.0.0_r1-robolectric-r1-i7` (API 24 — `JavaTimeDesugaringTest.kt`, ~88 MB JAR)
2. `7.1.0_r7-robolectric-r1-i7` (API 25 — `JavaTimeDesugaringTest.kt`, ~89 MB JAR)
3. `13-robolectric-9030017-i7` (API 33 — `DailyMorningReminderTest.kt`, ~163 MB JAR)
4. `14-robolectric-10818077-i7` (API 34 — remaining Robolectric suites, ~151 MB JAR)

Total payload: ~491 MB across 4 `.pom` + 4 `.jar` files plus matching 128-char hex `.sha512` checksums.

## Hardening Applied

1. **Created `.github/scripts/prefetch_robolectric_sdks.sh` (executable)**
   - Pre-fetches the 4 exact `.pom`, `.jar`, and `.sha512` artifact sets into `~/.m2/repository/org/robolectric/android-all-instrumented/<ver>/`.
   - Uses bounded network retries (`curl --fail --location --retry 4 --retry-delay 5 --retry-all-errors --connect-timeout 20 --max-time 300`).
   - Verifies **SHA-512 checksum integrity** via `sha512sum` before accepting any cached or downloaded file; removes corrupt downloads immediately.
   - Skips downloads on valid cache hits.
   - Emits **`::error::[NETWORK/MAVEN_FETCH]`** on download or checksum failure — strictly separate from unit test assertion failures.
2. **Updated `.github/workflows/android.yml`**
   - Added `actions/cache@v4` caching `~/.m2/repository/org/robolectric/android-all-instrumented`, keyed on `gradle/libs.versions.toml` + `.github/scripts/prefetch_robolectric_sdks.sh`.
   - Added `Prefetch & Verify Robolectric SDK Artifacts (SHA-512)` step immediately before unit tests.
   - Wrapped `./gradlew :app:testDebugUnitTest --stacktrace --no-daemon` to emit **`::error::[TEST_ASSERTION_OR_RUNTIME]`** on failure without skipping, disabling, or weakening any test.

## Local Verification

Executed `ROBOLECTRIC_OFFLINE_VERIFY_ONLY=1 bash .github/scripts/prefetch_robolectric_sdks.sh` against `/root/.m2/repository/org/robolectric/android-all-instrumented`:

- **Exit code 0** — all 4 `.pom` + `.jar` artifact sets (`8/8` files) verified SHA-512 cleanly.
