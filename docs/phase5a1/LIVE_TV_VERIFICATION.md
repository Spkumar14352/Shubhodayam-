# Shubhodayam — Phase 5A.1 Live TV Verification

**Endpoint:** `https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/live-status`  
**Status:** **Code Hardened & Unit-Tested; Live Verification PENDING**

---

## Code-Level Safeguards Verified

| Area | Safeguard | Status |
|---|---|---|
| **Endpoint Origin & Path** | `LiveStatusRepository.kt` validates exact host `vdumcpaxmdgjzmfxeplu.supabase.co`, HTTPS port `443`, and exact path `/functions/v1/live-status` via `BackendConfigValidator` | **PASS** |
| **Redirect Protection** | Uses `BackendConfigValidator.createNoRedirectClient()` (`followRedirects(false)`, `followSslRedirects(false)`) | **PASS** |
| **Key Safety** | Rejects `sb_secret_*`, `service_role`/`admin` JWTs, and provider keys; accepts only valid publishable/anon public keys | **PASS** |
| **Connected Build Guard** | `app/build.gradle.kts` detects UUID placeholder URLs and supports `REQUIRE_CONNECTED_BACKEND=true` in CI for connected QA artifacts | **PASS** |
| **Truthful Live State** | Phase 5A Addendum logic prevents showing `LIVE` solely from a channel ID without backend confirmation; handles offline/unconfigured states honestly | **PASS** (`LiveStatusTest`) |
| **Splash Non-Interference** | Automatic launch notification permission request removed from `MainActivity.onCreate()` so Temple Sunrise splash renders cleanly | **PASS** |

---

## Pending Live Verification (Requires Deployed Function & Real Device)

1. Deploy `supabase/functions/live-status/index.ts` to project `vdumcpaxmdgjzmfxeplu` with YouTube API secret stored strictly in Supabase Edge Function secrets.
2. Build connected QA APK via `.github/workflows/android.yml` (`shubhodaya-connected-qa-apk`) with real `SUPABASE_ANON_KEY`.
3. Verify live response states (`LIVE`, `OFFLINE`, `UNCONFIGURED`, `RATE_LIMITED`, and network failure recovery) and embedded/external playback on a physical Android device.
