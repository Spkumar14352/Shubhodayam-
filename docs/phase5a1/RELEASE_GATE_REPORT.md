# Shubhodayam — Phase 5A.1 Release Gate Report

**Version:** `1.0.0-rc1` (`versionCode = 2`, `com.spk.shubhodaya`)  
**Base Commit:** `2f93a273d3eb6b51a98cb94d8866faddd6dcfd80`  
**Decision:** **NO-GO for Public Production Rollout** (Code Fixes Complete; Pending Live Backend Deploy, Public Anon Key, Signing, Device QA & GitHub CI)

---

## Separate Verification Results

1. **Account Deletion Security:** **CODE & CONTRACT PASS** — strict cleanup-before-Auth gate (`503` on data failure, `207` on Auth failure, `404` `FUNCTION_NOT_DEPLOYED`), `verify_jwt = true` in `supabase/config.toml`, UUID check, cross-user `403`, `confirm === true`, rate limit, and Android session preservation verified by tests.
2. **Supabase Deployment Readiness:** **READY FOR OWNER DEPLOY (NOT YET DEPLOYED)** — `supabase` CLI is unavailable in container; exact bundle documented in `BACKEND_CHANGE_SUMMARY.md` (`20261223000000_phase5a1_account_deletion.sql`, `config.toml`, `_shared/security.ts`, `delete-account/index.ts`, `live-status/index.ts`).
3. **Premium Splash Screen Visibility:** **CODE & LIFECYCLE PASS; DEVICE SCREENSHOTS PENDING** — `themes.xml` `#062F30` `windowBackground`, frame-1 visible Compose overlay, `setOnExitAnimationListener`, `1250ms` presentation + `1850ms` safety timeout, Home/AdMob/notification deferral, safe-area insets, and warm/config/deep-link/reduced-motion bypass verified.
4. **Android Build, Unit Tests & Lint:** **PASS** — `:app:assembleDebug` (`35,040,135 bytes` / `33.42 MiB`, `SHA-256: be15c92aefd9c50b8fc350d6dcd0dec41c76aeda81390c1c9584e812268a565b`, `8` uncompressed `.so`), `:app:testDebugUnitTest` (**45 suites / 238 tests passed**), `:app:lintDebug` (**0 errors / 128 warnings / 1 hint**).
5. **Backend Contract Tests:** **PASS** — `node --test supabase/tests/backend_contracts.test.mjs` (**9 / 9 passed**).

## Explicit Confirmations
- Existing Supabase project `vdumcpaxmdgjzmfxeplu` reused exclusively; zero DB resets; zero real user data deleted.
- Zero live deployments, device screenshots, or HTTP smoke tests fabricated.
- Phase 5A.2 and Phase 5B have **NOT** been started.
- Google Play publishing was **NOT** executed.
